package com.dandi.nyummy.collection.presentation

import com.dandi.nyummy.collection.entity.CutsceneVO
import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.collection.entity.CutsceneBundleProgressVO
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
 * @property collection 서버가 준 도감
 * @property isLoaded 첫 조회가 끝났는지. false면 칩, 진척도, 격자 자리에 로딩이나 실패를 그린다
 * @property isLoadFailed 첫 조회가 실패했다(다시 시도 버튼). 이미 읽은 도감이 있으면 새로 고침이 실패해도 false다
 * @property selectedBundle 고른 묶음 칩
 * @property claimingBundle 보상을 받는 중인 묶음. 그동안 그 받기 버튼을 다시 누를 수 없다
 */
data class CollectionUIState(
    val collection: CutsceneCollectionVO = CutsceneCollectionVO.empty,
    val isLoaded: Boolean = false,
    val isLoadFailed: Boolean = false,
    val selectedBundle: CutsceneBundle = CutsceneBundle.EVERYDAY,
    val sheet: CollectionSheet? = null,
    val claimingBundle: CutsceneBundle? = null,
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

