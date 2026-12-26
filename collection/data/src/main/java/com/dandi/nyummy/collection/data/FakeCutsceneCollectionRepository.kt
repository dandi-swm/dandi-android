package com.dandi.nyummy.collection.data

import com.dandi.nyummy.collection.domain.CutsceneCollectionRepository
import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.collection.entity.CutsceneBundleProgressVO
import com.dandi.nyummy.collection.entity.CutsceneBundleRewardStatus
import com.dandi.nyummy.collection.entity.CutsceneBundleRewardVO
import com.dandi.nyummy.collection.entity.CutsceneCollectionVO
import com.dandi.nyummy.collection.entity.CutsceneVO
import com.dandi.nyummy.common.entity.time.DeviceTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * debug 빌드에서 서버 없이 도감 화면을 확인하는 가짜 저장소(local.properties `COLLECTION_FAKE_DATA=true`).
 * 빈 도감에서 시작하고, 새 컷신 획득 화면이 열릴 때([onAcquired]) 얻은 것으로 남긴다. 앱을 끄면 사라진다.
 * 묶음별 id 범위는 서버와 같은 값, 보상 코인은 서버와 같은 값(희귀 1,000, 그 밖 300)이고, 이름은 비워 두어 화면이 앱 문자열을 쓴다.
 */
internal class FakeCutsceneCollectionRepository : CutsceneCollectionRepository {

    private val slots: List<CutsceneVO> = Bundles.flatMap { (bundle, ids) ->
        ids.mapIndexed { index, id -> CutsceneVO(cutsceneId = id, bundle = bundle, displayOrder = index + 1) }
    }
    private val collected = linkedMapOf<Int, CutsceneVO>()
    private val claimed = mutableSetOf<CutsceneBundle>()
    private val newState = MutableStateFlow(false)
    override val hasNew: StateFlow<Boolean> = newState.asStateFlow()

    override suspend fun getCollection(): CutsceneCollectionVO = synchronized(this) {
        val cutscenes = slots.map { collected[it.cutsceneId] ?: it }
        CutsceneCollectionVO(
            totalCount = slots.size,
            collectedCount = collected.size,
            hasNew = collected.values.any { it.isNew },
            bundles = Bundles.keys.mapIndexed { index, bundle ->
                val mine = cutscenes.filter { it.bundle == bundle }
                CutsceneBundleProgressVO(
                    bundle = bundle,
                    displayOrder = index + 1,
                    isRare = bundle == CutsceneBundle.RARE,
                    totalCount = mine.size,
                    collectedCount = mine.count { it.isCollected },
                    rewardCoinQuantity = RewardCoins.getValue(bundle),
                    rewardStatus = when {
                        bundle in claimed -> CutsceneBundleRewardStatus.CLAIMED
                        mine.all { it.isCollected } -> CutsceneBundleRewardStatus.CLAIMABLE
                        else -> CutsceneBundleRewardStatus.LOCKED
                    },
                    hasNew = mine.any { it.isNew },
                )
            },
            cutscenes = cutscenes,
        ).also { newState.value = it.hasNew }
    }

    override suspend fun markViewed(cutsceneId: Int) {
        synchronized(this) {
            collected[cutsceneId]?.let { collected[cutsceneId] = it.copy(isNew = false) }
            newState.value = collected.values.any { it.isNew }
        }
    }

    override suspend fun claimBundleReward(bundle: CutsceneBundle): CutsceneBundleRewardVO = synchronized(this) {
        check(slots.filter { it.bundle == bundle }.all { it.cutsceneId in collected }) { "bundle not completed" }
        claimed += bundle
        CutsceneBundleRewardVO(bundle = bundle, coinQuantity = RewardCoins.getValue(bundle), balance = 1_250L + RewardCoins.getValue(bundle))
    }

    override fun onAcquired(cutsceneId: Int) {
        synchronized(this) {
            val slot = slots.firstOrNull { it.cutsceneId == cutsceneId } ?: return
            if (cutsceneId !in collected) {
                collected[cutsceneId] = slot.copy(isCollected = true, firstMetAt = DeviceTime.now(), isNew = true)
            }
            newState.value = true
        }
    }

    /** 가짜 도감은 얻은 것을 바로 모음에 넣으므로 덧씌울 것이 없다. */
    override fun withLocalChanges(collection: CutsceneCollectionVO): CutsceneCollectionVO = collection

    /** 가짜 도감은 계정이 하나뿐이라 모은 것은 두고 점만 끈다. */
    override fun clear() {
        newState.value = false
    }

    private companion object {
        val Bundles: Map<CutsceneBundle, IntRange> = linkedMapOf(
            CutsceneBundle.EVERYDAY to 1..12,
            CutsceneBundle.MORNING to 13..24,
            CutsceneBundle.LUNCH to 25..32,
            CutsceneBundle.DINNER to 33..40,
            CutsceneBundle.LATE_NIGHT to 41..50,
            CutsceneBundle.RARE to 51..56,
            CutsceneBundle.WEEKDAY to 57..59,
        )

        val RewardCoins = mapOf(
            CutsceneBundle.EVERYDAY to 300,
            CutsceneBundle.MORNING to 300,
            CutsceneBundle.LUNCH to 300,
            CutsceneBundle.DINNER to 300,
            CutsceneBundle.LATE_NIGHT to 300,
            CutsceneBundle.RARE to 1000,
            CutsceneBundle.WEEKDAY to 300,
        )
    }
}
