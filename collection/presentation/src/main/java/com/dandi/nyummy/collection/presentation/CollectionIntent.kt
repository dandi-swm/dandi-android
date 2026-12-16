package com.dandi.nyummy.collection.presentation

import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.common.presentation.mvi.MviIntent

/** 냐미 이야기 도감 화면에서 발생하는 사용자 입력. */
sealed interface CollectionIntent : MviIntent {
    /** 화면이 보였다. 도감을 다시 읽는다. [initialBundle]은 링크로 고를 묶음이다(처음 한 번만). */
    data class ScreenResumed(val initialBundle: CutsceneBundle? = null) : CollectionIntent

    data class SelectBundle(val bundle: CutsceneBundle) : CollectionIntent

    data class ClickCutscene(val cutsceneId: Int) : CollectionIntent

    data object ClickCountPill : CollectionIntent

    /** 모은 현황 시트에서 묶음 행을 눌렀다. 시트를 닫고 그 칩을 고른다. */
    data class ClickOverviewBundle(val bundle: CutsceneBundle) : CollectionIntent

    data class ClickReplay(val cutsceneId: Int) : CollectionIntent

    data class ClickClaim(val bundle: CutsceneBundle) : CollectionIntent

    data object DismissSheet : CollectionIntent

    /** 보상 받는 순간 화면의 계속하기. */
    data object DismissClaimed : CollectionIntent
}
