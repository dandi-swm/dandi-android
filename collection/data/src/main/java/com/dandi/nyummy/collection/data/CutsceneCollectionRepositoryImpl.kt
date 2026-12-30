package com.dandi.nyummy.collection.data

import com.dandi.nyummy.collection.domain.CutsceneCollectionRepository
import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.collection.entity.CutsceneBundleRewardStatus
import com.dandi.nyummy.collection.entity.CutsceneBundleRewardVO
import com.dandi.nyummy.collection.entity.CutsceneCollectionVO
import com.dandi.nyummy.common.entity.time.DeviceTime
import java.time.ZonedDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class CutsceneCollectionRepositoryImpl(
    private val dataSource: CutsceneCollectionDataSource,
) : CutsceneCollectionRepository {

    /** 아래 기억과 순번은 모두 이 잠금 안에서만 읽고 쓴다. */
    private val lock = Any()

    private val newState = MutableStateFlow(false)
    override val hasNew: StateFlow<Boolean> = newState.asStateFlow()

    /** 마지막 조회에서 NEW였던 컷신과 그 뒤 식사로 얻은 컷신. 상세를 열면 빼서, 다시 읽지 않아도 하단 탭 점을 끌 수 있게 한다. */
    private val newIds = mutableSetOf<Int>()

    /** 이번 로그인에서 상세를 연 컷신. 열람과 받기는 되돌아가지 않으므로 모든 조회 응답에 덧씌운다. */
    private val viewedIds = mutableSetOf<Int>()

    /** 이번 로그인에서 식사로 얻은 컷신과 얻은 때. 서버가 아직 모르는 응답(얻기 전에 보낸 조회, 읽어 둔 도감)에도 덧씌운다. */
    private val acquiredAt = mutableMapOf<Int, ZonedDateTime>()

    /** 이번 로그인에서 받은 묶음과 받은 코인. */
    private val claimedCoins = mutableMapOf<CutsceneBundle, Int>()

    /** [clear] 때마다 올린다. 앞 계정에서 보낸 요청의 응답이 다음 계정의 기억에 적히지 않게 보낼 때 값과 비교한다. */
    private var generation = 0L

    /** 조회를 보낼 때마다 올리는 순번. */
    private var issuedSeq = 0L

    /** 새 컷신 점에 반영한 가장 늦은 순번. 이보다 먼저 보낸 조회가 늦게 오면 점을 건드리지 않는다. */
    private var appliedSeq = 0L

    override suspend fun getCollection(): CutsceneCollectionVO {
        val (sentGeneration, seq) = synchronized(lock) { generation to ++issuedSeq }
        val response = dataSource.getCollection().toVO()
        return synchronized(lock) {
            if (sentGeneration != generation) throw CancellationException("로그아웃 전에 보낸 조회")
            response.applyLocalChanges().also { collection ->
                if (seq > appliedSeq) {
                    appliedSeq = seq
                    newIds.clear()
                    newIds += collection.cutscenes.filter { it.isNew }.map { it.cutsceneId }
                    newState.value = collection.hasNew
                }
            }
        }
    }

    /** 응답을 기다리지 않고 점을 먼저 끄도록, 서버에 알리기 전에 들고 있는 NEW에서 뺀다. */
    override suspend fun markViewed(cutsceneId: Int) {
        val sentGeneration = synchronized(lock) {
            viewedIds += cutsceneId
            if (newIds.remove(cutsceneId)) newState.value = newIds.isNotEmpty()
            generation
        }
        try {
            dataSource.markViewed(cutsceneId)
        } catch (e: Throwable) {
            // 서버에 남지 않았을 수 있으니 다음 조회는 서버 값을 따른다(그 사이 비웠으면 다음 계정 기억은 두고).
            synchronized(lock) { if (sentGeneration == generation) viewedIds -= cutsceneId }
            throw e
        }
    }

    override suspend fun claimBundleReward(bundle: CutsceneBundle): CutsceneBundleRewardVO {
        val sentGeneration = synchronized(lock) { generation }
        return dataSource.claimBundleReward(bundle.id).toVO(bundle).also { reward ->
            synchronized(lock) { if (sentGeneration == generation) claimedCoins[reward.bundle] = reward.coinQuantity }
        }
    }

    /**
     * 식사로 얻었다. 그 전에 보낸 조회에는 이 컷신이 없을 수 있으니, 늦게 와도 점을 끄지 못하게 한다.
     * 이번 로그인에서 이미 연 컷신을 받기가 다시 주면(재분석 뒤 다시 고른 식사) 점을 켜지 않는다.
     */
    override fun onAcquired(cutsceneId: Int) {
        synchronized(lock) {
            acquiredAt.putIfAbsent(cutsceneId, DeviceTime.now())
            if (cutsceneId in viewedIds) return
            newIds += cutsceneId
            newState.value = true
            appliedSeq = issuedSeq
        }
    }

    override fun clear() {
        synchronized(lock) {
            generation++
            newIds.clear()
            viewedIds.clear()
            acquiredAt.clear()
            claimedCoins.clear()
            newState.value = false
        }
    }

    override fun withLocalChanges(collection: CutsceneCollectionVO): CutsceneCollectionVO =
        synchronized(lock) { collection.applyLocalChanges() }

    private fun CutsceneCollectionVO.applyLocalChanges(): CutsceneCollectionVO {
        if (viewedIds.isEmpty() && claimedCoins.isEmpty() && acquiredAt.isEmpty()) return this
        // 서버가 아직 모은 것으로 모르는 얻은 컷신만 모음으로 바꾸고 수를 더한다. 이미 연 컷신은 NEW가 아니다.
        val gained = cutscenes.filter { !it.isCollected && it.cutsceneId in acquiredAt }.map { it.cutsceneId }.toSet()
        val slots = cutscenes.map { slot ->
            val acquired = if (slot.cutsceneId in gained) {
                slot.copy(isCollected = true, firstMetAt = acquiredAt[slot.cutsceneId], isNew = true)
            } else {
                slot
            }
            if (acquired.cutsceneId in viewedIds) acquired.copy(isNew = false) else acquired
        }
        return copy(
            collectedCount = collectedCount + gained.size,
            cutscenes = slots,
            hasNew = slots.any { it.isNew },
            bundles = bundles.map { progress ->
                val coins = claimedCoins[progress.bundle]
                val added = slots.count { it.bundle == progress.bundle && it.cutsceneId in gained }
                val collected = progress.collectedCount + added
                // 얻은 컷신으로 다 찼으면 받기를 켠다. 이미 받은 묶음과 얻은 것이 없는 묶음은 서버 값 그대로.
                val status = when {
                    coins != null -> CutsceneBundleRewardStatus.CLAIMED
                    added > 0 && collected >= progress.totalCount && progress.rewardStatus == CutsceneBundleRewardStatus.LOCKED ->
                        CutsceneBundleRewardStatus.CLAIMABLE
                    else -> progress.rewardStatus
                }
                progress.copy(
                    collectedCount = collected,
                    hasNew = slots.any { it.bundle == progress.bundle && it.isNew },
                    rewardStatus = status,
                    rewardCoinQuantity = coins?.takeIf { it > 0 } ?: progress.rewardCoinQuantity,
                )
            },
        )
    }
}
