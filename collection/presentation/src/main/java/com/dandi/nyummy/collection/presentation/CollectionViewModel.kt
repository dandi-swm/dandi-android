package com.dandi.nyummy.collection.presentation

import androidx.lifecycle.viewModelScope
import com.dandi.nyummy.collection.domain.ClaimCutsceneBundleRewardUseCase
import com.dandi.nyummy.collection.domain.GetCutsceneCollectionUseCase
import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.collection.entity.CutsceneBundleRewardStatus
import com.dandi.nyummy.collection.entity.CutsceneCollectionVO
import com.dandi.nyummy.collection.entity.CutsceneVO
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

    /**
     * 새로 들어왔는지. 화면이 처음 그려질 때와, 떠났다가(다른 탭, 뒤로 가기) 다시 들어올 때 true다.
     * 앱을 오가거나 화면을 돌리거나 잠갔다 켜는 것은 들어온 것이 아니라서 고른 칩을 그대로 둔다.
     */
    private var entryPending = true

    /**
     * 들어온 뒤 첫 조회가 오면 새 컷신이 있는 묶음을, 없으면 평소를 골라 보여 준다([newestBundle]). 링크로 묶음을 정해 들어왔거나,
     * 사용자가 칩을 골랐거나, 한 번 골랐으면 그 뒤의 조회(앱을 오감, 새로 고침)는 보던 묶음을 바꾸지 않는다.
     */
    private var autoSelectPending = true

    /** 링크로 정한 묶음은 이 화면에서 한 번만 쓴다. 그 뒤의 진입(다른 화면에서 돌아옴)은 새 컷신의 묶음을 고른다. */
    private var linkedBundleUsed = false


    /** 화면이 보일 때마다 다시 읽으므로 앞 조회는 취소한다. */
    private var loadJob: Job? = null

    override fun onIntent(intent: CollectionIntent) {
        when (intent) {
            is CollectionIntent.ScreenResumed -> {
                if (entryPending) {
                    entryPending = false
                    val linked = intent.initialBundle.takeUnless { linkedBundleUsed }
                    linkedBundleUsed = true
                    autoSelectPending = linked == null
                    linked?.let { dispatch(CollectionReducerEvent.BundleSelected(it)) }
                }
                load()
            }
            CollectionIntent.ScreenLeft -> {
                entryPending = true
                // 돌아왔을 때 보던 묶음이 보였다가 조회 뒤에 바뀌지 않게, 읽어 둔 도감으로 고를 묶음을 미리 고른다.
                dispatch(CollectionReducerEvent.BundleSelected(currentState.collection.newestBundle() ?: CutsceneBundle.EVERYDAY))
            }
            CollectionIntent.Retry -> load()
            is CollectionIntent.SelectBundle -> {
                autoSelectPending = false
                dispatch(CollectionReducerEvent.BundleSelected(intent.bundle))
            }
            is CollectionIntent.ClickClaim -> claim(intent.bundle)
        }
    }

    override fun reduce(state: CollectionUIState, event: CollectionReducerEvent): CollectionUIState = when (event) {
        CollectionReducerEvent.LoadStarted -> state.copy(isLoadFailed = false)
        is CollectionReducerEvent.Loaded -> state.copy(collection = event.collection, isLoaded = true, isLoadFailed = false)
        // 이미 읽은 도감이 있으면 새로 고침이 실패해도 그대로 둔다.
        CollectionReducerEvent.LoadFailed -> state.copy(isLoadFailed = !state.isLoaded)
        is CollectionReducerEvent.BundleSelected -> state.copy(selectedBundle = event.bundle)
        is CollectionReducerEvent.ClaimStarted -> state.copy(claimingBundle = event.bundle)
        // 한 곳에서 받으면 도감 행과 모은 현황 행이 같은 상태를 보므로 둘 다 받음으로 바뀐다.
        is CollectionReducerEvent.ClaimSucceeded -> state.copy(
            claimingBundle = null,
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
                .onSuccess { collection ->
                    dispatch(CollectionReducerEvent.Loaded(collection))
                    if (autoSelectPending) {
                        autoSelectPending = false
                        // 새 컷신이 없으면 평소를 고른다(떠났다 돌아왔을 때 보던 묶음을 남기지 않는다).
                        dispatch(CollectionReducerEvent.BundleSelected(collection.newestBundle() ?: CutsceneBundle.EVERYDAY))
                    }
                }
                .onFailure {
                    // 읽어 둔 도감을 보고 있으면, 한참 뒤 다음 조회가 성공했을 때 보던 묶음을 바꾸지 않는다.
                    if (currentState.isLoaded) autoSelectPending = false
                    dispatch(CollectionReducerEvent.LoadFailed)
                }
        }
    }

    private fun claim(bundle: CutsceneBundle) {
        if (currentState.claimingBundle != null) return
        if (currentState.progressOf(bundle).rewardStatus != CutsceneBundleRewardStatus.CLAIMABLE) return
        // 조회를 기다리는 동안 무언가 눌렀으면 그 뒤에 묶음을 바꾸지 않는다.
        autoSelectPending = false
        dispatch(CollectionReducerEvent.ClaimStarted(bundle))
        viewModelScope.launch {
            claimReward(bundle)
                .onSuccess { dispatch(CollectionReducerEvent.ClaimSucceeded(it)) }
                .onFailure { dispatch(CollectionReducerEvent.ClaimFailed) }
        }
    }
}

/**
 * 가장 최근에 만난 새 컷신(상세를 열지 않은 컷신 중 처음 만난 때가 가장 늦은 것)의 묶음. 같은 때면 묶음 순서가 앞선 쪽이다.
 * 새 컷신이 없으면 null이고, 화면은 기본 묶음(평소)을 그대로 둔다.
 */
internal fun CutsceneCollectionVO.newestBundle(): CutsceneBundle? {
    val order = bundles.associate { it.bundle to it.displayOrder }
    return cutscenes
        .filter { it.isNew }
        .sortedWith(
            compareByDescending<CutsceneVO> { it.firstMetAt?.toInstant() }
                .thenBy { order[it.bundle] ?: Int.MAX_VALUE },
        )
        .firstOrNull()
        ?.bundle
}
