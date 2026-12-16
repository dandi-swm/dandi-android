package com.dandi.nyummy.collection.presentation

import com.dandi.nyummy.collection.entity.CutsceneVO
import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.collection.entity.CutsceneBundleProgressVO
import com.dandi.nyummy.collection.entity.CutsceneBundleRewardVO
import com.dandi.nyummy.collection.entity.CutsceneCollectionVO
import com.dandi.nyummy.common.presentation.mvi.UiState

/** 도감 위에 뜨는 시트. */
sealed interface CollectionSheet {
    /** 모은 컷신 상세. */
    data class Collected(val cutsceneId: Int) : CollectionSheet

    /** 못 모은 컷신 상세. */
    data class Locked(val cutsceneId: Int) : CollectionSheet

    /** 모은 현황. */
    data object Overview : CollectionSheet
}

/**
 * 냐미 이야기 도감 화면 상태.
 *
 * @property collection 서버가 준 도감. 상세를 열면 응답을 기다리지 않고 그 컷신의 NEW를 먼저 끈다
 * @property isLoaded 첫 조회가 끝났는지. 끝나기 전에도 빈 도감 모양으로 그린다
 * @property selectedBundle 고른 묶음 칩
 * @property claimingBundle 보상을 받는 중인 묶음. 그동안 그 받기 버튼을 다시 누를 수 없다
 * @property claimedReward 방금 받은 보상. 있으면 보상 받는 순간 화면이 뜬다
 */
data class CollectionUIState(
    val collection: CutsceneCollectionVO = CutsceneCollectionVO.empty,
    val isLoaded: Boolean = false,
    val selectedBundle: CutsceneBundle = CutsceneBundle.EVERYDAY,
    val sheet: CollectionSheet? = null,
    val claimingBundle: CutsceneBundle? = null,
    val claimedReward: CutsceneBundleRewardVO? = null,
) : UiState {

    fun progressOf(bundle: CutsceneBundle): CutsceneBundleProgressVO =
        collection.bundles.firstOrNull { it.bundle == bundle } ?: CutsceneBundleProgressVO(bundle)

    /** 서버가 준 칸 [cutsceneId]. 모았는지와 상관없이 찾는다. */
    fun cutsceneOf(cutsceneId: Int): CutsceneVO? =
        collection.cutscenes.firstOrNull { it.cutsceneId == cutsceneId }

    /** 고른 묶음의 칸들(서버 순서). */
    val selectedCutscenes: List<CutsceneVO>
        get() = collection.cutscenes.filter { it.bundle == selectedBundle }

    companion object {
        val empty = CollectionUIState()
    }
}

/** [cutsceneId]의 NEW를 끄고, 묶음과 전체의 새 컷신 여부를 다시 계산한다. */
internal fun CutsceneCollectionVO.viewed(cutsceneId: Int): CutsceneCollectionVO {
    val cutscenes = cutscenes.map { if (it.cutsceneId == cutsceneId) it.copy(isNew = false) else it }
    return copy(
        cutscenes = cutscenes,
        hasNew = cutscenes.any { it.isNew },
        bundles = bundles.map { progress -> progress.copy(hasNew = cutscenes.any { it.bundle == progress.bundle && it.isNew }) },
    )
}
