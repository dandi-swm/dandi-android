package com.dandi.nyummy.collection.presentation

import androidx.lifecycle.viewModelScope
import com.dandi.nyummy.collection.domain.ClaimCutsceneBundleRewardUseCase
import com.dandi.nyummy.collection.domain.CollectionReplayPage
import com.dandi.nyummy.collection.domain.GetCutsceneCollectionUseCase
import com.dandi.nyummy.collection.domain.MarkCutsceneViewedUseCase
import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.collection.entity.CutsceneBundleRewardStatus
import com.dandi.nyummy.common.domain.helper.NavigationHelper
import com.dandi.nyummy.common.presentation.mvi.MviViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CollectionViewModel @Inject constructor(
    private val getCollection: GetCutsceneCollectionUseCase,
    private val markViewed: MarkCutsceneViewedUseCase,
    private val claimReward: ClaimCutsceneBundleRewardUseCase,
    private val navigationHelper: NavigationHelper,
) : MviViewModel<CollectionIntent, CollectionUIState, CollectionReducerEvent>(CollectionUIState.empty) {

    /** 링크로 받은 묶음은 처음 한 번만 고른다. 다시 보기에서 돌아올 때 사용자가 고른 칩을 덮지 않는다. */
    private var initialBundleApplied = false

    override fun onIntent(intent: CollectionIntent) {
        when (intent) {
            is CollectionIntent.ScreenResumed -> {
                if (!initialBundleApplied) {
                    initialBundleApplied = true
                    intent.initialBundle?.let { dispatch(CollectionReducerEvent.BundleSelected(it)) }
                }
                load()
            }
            is CollectionIntent.SelectBundle -> dispatch(CollectionReducerEvent.BundleSelected(intent.bundle))
            is CollectionIntent.ClickCutscene -> openCutscene(intent.cutsceneId)
            CollectionIntent.ClickCountPill -> dispatch(CollectionReducerEvent.SheetOpened(CollectionSheet.Overview))
            is CollectionIntent.ClickOverviewBundle -> {
                dispatch(CollectionReducerEvent.SheetOpened(null))
                dispatch(CollectionReducerEvent.BundleSelected(intent.bundle))
            }
            is CollectionIntent.ClickReplay -> navigationHelper.navigateTo(CollectionReplayPage(intent.cutsceneId))
            is CollectionIntent.ClickClaim -> claim(intent.bundle)
            CollectionIntent.DismissSheet -> dispatch(CollectionReducerEvent.SheetOpened(null))
            CollectionIntent.DismissClaimed -> dispatch(CollectionReducerEvent.ClaimedDismissed)
        }
    }

    override fun reduce(state: CollectionUIState, event: CollectionReducerEvent): CollectionUIState = when (event) {
        is CollectionReducerEvent.Loaded -> state.copy(collection = event.collection, isLoaded = true)
        is CollectionReducerEvent.BundleSelected -> state.copy(selectedBundle = event.bundle)
        is CollectionReducerEvent.SheetOpened -> state.copy(sheet = event.sheet)
        is CollectionReducerEvent.CutsceneViewed -> state.copy(collection = state.collection.viewed(event.cutsceneId))
        is CollectionReducerEvent.ClaimStarted -> state.copy(claimingBundle = event.bundle)
        // 한 곳에서 받으면 도감 행과 모은 현황 행이 같은 상태를 보므로 둘 다 받음으로 바뀐다.
        is CollectionReducerEvent.ClaimSucceeded -> state.copy(
            claimingBundle = null,
            claimedReward = event.reward,
            sheet = null,
            collection = state.collection.copy(
                bundles = state.collection.bundles.map { progress ->
                    if (progress.bundle == event.reward.bundle) {
                        progress.copy(
                            rewardStatus = CutsceneBundleRewardStatus.CLAIMED,
                            rewardCoinQuantity = event.reward.coinQuantity.takeIf { it > 0 } ?: progress.rewardCoinQuantity,
                        )
                    } else {
                        progress
                    }
                },
            ),
        )
        CollectionReducerEvent.ClaimFailed -> state.copy(claimingBundle = null)
        CollectionReducerEvent.ClaimedDismissed -> state.copy(claimedReward = null)
    }

    private fun load() {
        viewModelScope.launch {
            getCollection().onSuccess { dispatch(CollectionReducerEvent.Loaded(it)) }
        }
    }

    /** 모은 컷신은 상세를 열며 NEW를 먼저 지우고 서버에 알린다(응답을 기다리지 않는다). 못 모은 컷신은 안내 시트만 연다. */
    private fun openCutscene(cutsceneId: Int) {
        val collected = currentState.cutsceneOf(cutsceneId)?.takeIf { it.isCollected }
        if (collected == null) {
            dispatch(CollectionReducerEvent.SheetOpened(CollectionSheet.Locked(cutsceneId)))
            return
        }
        dispatch(CollectionReducerEvent.SheetOpened(CollectionSheet.Collected(cutsceneId)))
        if (collected.isNew) {
            dispatch(CollectionReducerEvent.CutsceneViewed(cutsceneId))
            viewModelScope.launch { markViewed(cutsceneId) }
        }
    }

    private fun claim(bundle: CutsceneBundle) {
        if (currentState.claimingBundle != null) return
        if (currentState.progressOf(bundle).rewardStatus != CutsceneBundleRewardStatus.CLAIMABLE) return
        dispatch(CollectionReducerEvent.ClaimStarted(bundle))
        viewModelScope.launch {
            claimReward(bundle)
                .onSuccess { dispatch(CollectionReducerEvent.ClaimSucceeded(it)) }
                .onFailure { dispatch(CollectionReducerEvent.ClaimFailed) }
        }
    }
}
