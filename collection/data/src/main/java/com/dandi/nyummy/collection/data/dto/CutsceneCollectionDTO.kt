package com.dandi.nyummy.collection.data.dto

import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.collection.entity.CutsceneBundleProgressVO
import com.dandi.nyummy.collection.entity.CutsceneBundleRewardStatus
import com.dandi.nyummy.collection.entity.CutsceneBundleRewardVO
import com.dandi.nyummy.collection.entity.CutsceneCollectionVO
import com.dandi.nyummy.collection.entity.CutsceneVO
import com.dandi.nyummy.common.entity.time.DeviceTime
import kotlinx.serialization.Serializable

/**
 * GET /api/v1/cutscene-collection 응답.
 *
 * @property totalCount 전체 컷신 수
 * @property collectedCount 모은 컷신 수
 * @property hasNew 상세를 열지 않은 컷신이 하나라도 있다
 * @property bundles 묶음 전체(displayOrder 순서)
 * @property cutscenes 못 모은 편까지 모든 칸(묶음 순서 → 묶음 안 displayOrder 순서)
 */
@Serializable
data class CutsceneCollectionDTO(
    val totalCount: Int? = null,
    val collectedCount: Int? = null,
    val hasNew: Boolean? = null,
    val bundles: List<CutsceneBundleDTO>? = null,
    val cutscenes: List<CutsceneDTO>? = null,
) {
    /**
     * 앱이 모르는 묶음은 칩을 그릴 수 없어 그 묶음과 그 칸들을 버린다. 앱이 모르는 컷신 id는 버리지 않는다(그림 없이 자리만 보인다).
     * 순서는 서버 displayOrder로 다시 맞춘다.
     */
    fun toVO(): CutsceneCollectionVO {
        val progress = bundles.orEmpty().mapNotNull { it.toVO() }.sortedBy { it.displayOrder }
        val bundleOrder = progress.withIndex().associate { (index, it) -> it.bundle to index }
        val slots = cutscenes.orEmpty().mapNotNull { it.toVO() }
            .filter { it.bundle in bundleOrder }
            .sortedWith(compareBy({ bundleOrder.getValue(it.bundle) }, { it.displayOrder }))
        return CutsceneCollectionVO(
            // 모르는 묶음을 버렸을 수 있어 서버 합계 대신 남은 칸으로 센다(서버도 같은 목록에서 센다).
            totalCount = slots.size,
            collectedCount = slots.count { it.isCollected },
            hasNew = slots.any { it.isNew },
            bundles = progress,
            cutscenes = slots,
        )
    }
}

/**
 * 묶음 하나의 진행.
 *
 * @property bundleId 묶음 id(EVERYDAY 등)
 * @property displayOrder 묶음 순서
 * @property isRare 희귀 묶음이다
 * @property totalCount 묶음의 컷신 수
 * @property collectedCount 모은 수
 * @property rewardCoinQuantity 보상 코인. 받은 묶음은 받을 때 준 코인 수
 * @property rewardStatus LOCKED / CLAIMABLE / CLAIMED
 * @property hasNew 이 묶음에 NEW 컷신이 있다
 * @property lockedDescription 못 모은 칸 상세의 안내 글(서버가 언어를 고른다)
 */
@Serializable
data class CutsceneBundleDTO(
    val bundleId: String? = null,
    val displayOrder: Int? = null,
    val isRare: Boolean? = null,
    val totalCount: Int? = null,
    val collectedCount: Int? = null,
    val rewardCoinQuantity: Int? = null,
    val rewardStatus: String? = null,
    val hasNew: Boolean? = null,
    val lockedDescription: String? = null,
) {
    fun toVO(): CutsceneBundleProgressVO? {
        val bundle = CutsceneBundle.fromId(bundleId) ?: return null
        return CutsceneBundleProgressVO(
            bundle = bundle,
            displayOrder = displayOrder ?: (bundle.ordinal + 1),
            isRare = isRare ?: false,
            totalCount = totalCount ?: 0,
            collectedCount = collectedCount ?: 0,
            rewardCoinQuantity = rewardCoinQuantity ?: 0,
            rewardStatus = CutsceneBundleRewardStatus.from(rewardStatus),
            hasNew = hasNew ?: false,
            lockedDescription = lockedDescription.orEmpty(),
        )
    }
}

/**
 * 도감 칸 하나.
 *
 * @property cutsceneId 컷신 숫자 id
 * @property bundleId 묶음 id
 * @property displayOrder 묶음 안 순서
 * @property name X-Language에 맞춘 이름
 * @property isCollected 모았다
 * @property firstMetAt 처음 만난 때(UTC ISO-8601). 못 모았으면 null
 * @property isNew 모았고 상세를 아직 열지 않았다
 */
@Serializable
data class CutsceneDTO(
    val cutsceneId: Int? = null,
    val bundleId: String? = null,
    val displayOrder: Int? = null,
    val name: String? = null,
    val isCollected: Boolean? = null,
    val firstMetAt: String? = null,
    val isNew: Boolean? = null,
) {
    fun toVO(): CutsceneVO? {
        val id = cutsceneId ?: return null
        val bundle = CutsceneBundle.fromId(bundleId) ?: return null
        val collected = isCollected ?: false
        return CutsceneVO(
            cutsceneId = id,
            bundle = bundle,
            displayOrder = displayOrder ?: 0,
            name = name.orEmpty(),
            isCollected = collected,
            firstMetAt = if (collected) DeviceTime.parseIsoOrNull(firstMetAt) else null,
            isNew = collected && (isNew ?: false),
        )
    }
}

/**
 * POST /api/v1/cutscene-collection/bundles/{bundleId}/reward 응답.
 *
 * @property bundleId 묶음 id
 * @property coinQuantity 받은 코인(이미 받았으면 처음 받은 수)
 * @property balance 지금 보유 코인
 * @property claimedAt 받은 때(UTC)
 */
@Serializable
data class CutsceneBundleRewardDTO(
    val bundleId: String? = null,
    val coinQuantity: Int? = null,
    val balance: Long? = null,
    val claimedAt: String? = null,
) {
    fun toVO(requested: CutsceneBundle): CutsceneBundleRewardVO = CutsceneBundleRewardVO(
        bundle = CutsceneBundle.fromId(bundleId) ?: requested,
        coinQuantity = coinQuantity ?: 0,
        balance = balance ?: 0L,
    )
}
