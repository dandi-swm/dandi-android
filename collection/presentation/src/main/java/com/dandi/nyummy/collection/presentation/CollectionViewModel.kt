package com.dandi.nyummy.collection.presentation

import androidx.lifecycle.viewModelScope
import com.dandi.nyummy.collection.domain.ClaimCutsceneBundleRewardUseCase
import com.dandi.nyummy.collection.domain.GetCutsceneCollectionUseCase
import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.collection.entity.CutsceneBundleRewardStatus
import com.dandi.nyummy.common.presentation.mvi.MviViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CollectionViewModel @Inject constructor(
    private val getCollection: GetCutsceneCollectionUseCase,
    private val claimReward: ClaimCutsceneBundleRewardUseCase,
) : MviViewModel<CollectionIntent, CollectionUIState, CollectionReducerEvent>(CollectionUIState.empty) {

    /** 링크로 받은 묶음은 처음 한 번만 고른다. 다시 보기에서 돌아올 때 사용자가 고른 칩을 덮지 않는다. */
    private var initialBundleApplied = false

    /** 화면이 보일 때마다 다시 읽으므로 앞 조회는 취소한다. */
    private var loadJob: Job? = null

    override fun onIntent(intent: CollectionIntent) {
        when (intent) {
            is CollectionIntent.ScreenResumed -> {
                if (!initialBundleApplied) {
                    initialBundleApplied = true
                    intent.initialBundle?.let { dispatch(CollectionReducerEvent.BundleSelected(it)) }
                }
                load()
            }
            CollectionIntent.Retry -> load()
            is CollectionIntent.SelectBundle -> dispatch(CollectionReducerEvent.BundleSelected(intent.bundle))
            is CollectionIntent.ClickCutscene -> openCutscene(intent.cutsceneId)
            CollectionIntent.ClickCountPill -> dispatch(CollectionReducerEvent.SheetOpened(CollectionSheet.Overview))
            is CollectionIntent.ClickOverviewBundle -> {
                dispatch(CollectionReducerEvent.SheetOpened(null))
                dispatch(CollectionReducerEvent.BundleSelected(intent.bundle))
            }
            is CollectionIntent.ClickClaim -> claim(intent.bundle)
            CollectionIntent.DismissSheet -> dispatch(CollectionReducerEvent.SheetOpened(null))
        }
    }

    override fun reduce(state: CollectionUIState, event: CollectionReducerEvent): CollectionUIState = when (event) {
        CollectionReducerEvent.LoadStarted -> state.copy(isLoadFailed = false)
        is CollectionReducerEvent.Loaded -> state.copy(collection = event.collection, isLoaded = true, isLoadFailed = false)
        // 이미 읽은 도감이 있으면 새로 고침이 실패해도 그대로 둔다.
        CollectionReducerEvent.LoadFailed -> state.copy(isLoadFailed = !state.isLoaded)
        is CollectionReducerEvent.BundleSelected -> state.copy(selectedBundle = event.bundle)
        is CollectionReducerEvent.SheetOpened -> state.copy(sheet = event.sheet)
        is CollectionReducerEvent.ClaimStarted -> state.copy(claimingBundle = event.bundle)
        // 한 곳에서 받으면 도감 행과 모은 현황 행이 같은 상태를 보므로 둘 다 받음으로 바뀐다.
        is CollectionReducerEvent.ClaimSucceeded -> state.copy(
            claimingBundle = null,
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
    }

    private fun load() {
        loadJob?.cancel()
        dispatch(CollectionReducerEvent.LoadStarted)
        loadJob = viewModelScope.launch {
            getCollection()
                .onSuccess { dispatch(CollectionReducerEvent.Loaded(it)) }
                .onFailure { dispatch(CollectionReducerEvent.LoadFailed) }
        }
    }

    /** 모은 컷신은 상세 시트를, 못 모은 컷신은 안내 시트를 연다. */
    private fun openCutscene(cutsceneId: Int) {
        val collected = currentState.cutsceneOf(cutsceneId)?.isCollected == true
        dispatch(CollectionReducerEvent.SheetOpened(if (collected) CollectionSheet.Collected(cutsceneId) else CollectionSheet.Locked(cutsceneId)))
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
