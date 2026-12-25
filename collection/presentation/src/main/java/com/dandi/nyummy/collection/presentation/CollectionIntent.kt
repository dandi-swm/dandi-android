package com.dandi.nyummy.collection.presentation

import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.common.presentation.mvi.MviIntent

/** 냐미 이야기 도감 화면에서 발생하는 사용자 입력. */
sealed interface CollectionIntent : MviIntent {
    /** 화면이 보였다. 도감을 다시 읽는다. [initialBundle]은 링크로 고를 묶음이다(들어올 때만 고른다). */
    data class ScreenResumed(val initialBundle: CutsceneBundle? = null) : CollectionIntent

    /** 화면을 떠났다(다른 탭, 뒤로 가기). 화면 회전은 떠난 것이 아니다. 다음에 보이면 새로 들어온 것으로 본다. */
    data object ScreenLeft : CollectionIntent

    /** 첫 조회 실패 화면의 다시 시도. */
    data object Retry : CollectionIntent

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
