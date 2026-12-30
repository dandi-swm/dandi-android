package com.dandi.nyummy.collection.presentation

import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.collection.entity.CutsceneBundleRewardVO
import com.dandi.nyummy.collection.entity.CutsceneCollectionVO
import com.dandi.nyummy.common.presentation.mvi.ReducerEvent

/** 냐미 이야기 도감 화면 상태를 변이시키는 내부 이벤트. */
sealed interface CollectionReducerEvent : ReducerEvent {
    data object LoadStarted : CollectionReducerEvent

    data class Loaded(val collection: CutsceneCollectionVO) : CollectionReducerEvent

    data object LoadFailed : CollectionReducerEvent

    data class BundleSelected(val bundle: CutsceneBundle) : CollectionReducerEvent

    data class SheetOpened(val sheet: CollectionSheet?) : CollectionReducerEvent

    data class CutsceneViewed(val cutsceneId: Int) : CollectionReducerEvent

    data class ClaimStarted(val bundle: CutsceneBundle) : CollectionReducerEvent

    data class ClaimSucceeded(val reward: CutsceneBundleRewardVO) : CollectionReducerEvent

    data object ClaimFailed : CollectionReducerEvent

    data object ClaimedDismissed : CollectionReducerEvent
}
