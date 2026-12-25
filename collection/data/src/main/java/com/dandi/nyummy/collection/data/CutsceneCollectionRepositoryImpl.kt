package com.dandi.nyummy.collection.data

import com.dandi.nyummy.collection.domain.CutsceneCollectionRepository
import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.collection.entity.CutsceneBundleRewardStatus
import com.dandi.nyummy.collection.entity.CutsceneBundleRewardVO
import com.dandi.nyummy.collection.entity.CutsceneCollectionVO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class CutsceneCollectionRepositoryImpl(
    private val dataSource: CutsceneCollectionDataSource,
) : CutsceneCollectionRepository {

    private val newState = MutableStateFlow(false)
    override val hasNew: StateFlow<Boolean> = newState.asStateFlow()

    /** 마지막 조회에서 NEW였던 컷신과 그 뒤 식사로 얻은 컷신. 상세를 열면 빼서, 다시 읽지 않아도 하단 탭 점을 끌 수 있게 한다. */
    private val newIds = mutableSetOf<Int>()

    /** 이번 로그인에서 상세를 연 컷신. 열람과 받기는 되돌아가지 않으므로 모든 조회 응답에 덧씌운다. */
    private val viewedIds = mutableSetOf<Int>()

    /** 이번 로그인에서 받은 묶음과 받은 코인. */
    private val claimedCoins = mutableMapOf<CutsceneBundle, Int>()

    override suspend fun getCollection(): CutsceneCollectionVO {
        val response = dataSource.getCollection().toVO()
        return synchronized(newIds) {
            response.withLocalChanges().also { collection ->
                newIds.clear()
                newIds += collection.cutscenes.filter { it.isNew }.map { it.cutsceneId }
                newState.value = collection.hasNew
            }
        }
    }

    /** 응답을 기다리지 않고 점을 먼저 끄도록, 서버에 알리기 전에 들고 있는 NEW에서 뺀다. */
    override suspend fun markViewed(cutsceneId: Int) {
        synchronized(newIds) {
            viewedIds += cutsceneId
            if (newIds.remove(cutsceneId)) newState.value = newIds.isNotEmpty()
        }
        try {
            dataSource.markViewed(cutsceneId)
        } catch (e: Throwable) {
            // 서버에 남지 않았을 수 있으니 다음 조회는 서버 값을 따른다.
            synchronized(newIds) { viewedIds -= cutsceneId }
            throw e
        }
    }

    override suspend fun claimBundleReward(bundle: CutsceneBundle): CutsceneBundleRewardVO =
        dataSource.claimBundleReward(bundle.id).toVO(bundle).also { reward ->
            synchronized(newIds) { claimedCoins[reward.bundle] = reward.coinQuantity }
        }

    override fun onAcquired(cutsceneId: Int) {
        synchronized(newIds) {
            newIds += cutsceneId
            newState.value = true
        }
    }

    override fun clear() {
        synchronized(newIds) {
            newIds.clear()
            viewedIds.clear()
            claimedCoins.clear()
            newState.value = false
        }
    }

    private fun CutsceneCollectionVO.withLocalChanges(): CutsceneCollectionVO {
        if (viewedIds.isEmpty() && claimedCoins.isEmpty()) return this
        val slots = cutscenes.map { if (it.cutsceneId in viewedIds) it.copy(isNew = false) else it }
        return copy(
            cutscenes = slots,
            hasNew = slots.any { it.isNew },
            bundles = bundles.map { progress ->
                val coins = claimedCoins[progress.bundle]
                progress.copy(
                    hasNew = slots.any { it.bundle == progress.bundle && it.isNew },
                    rewardStatus = if (coins != null) CutsceneBundleRewardStatus.CLAIMED else progress.rewardStatus,
                    rewardCoinQuantity = coins?.takeIf { it > 0 } ?: progress.rewardCoinQuantity,
                )
            },
        )
    }
}
