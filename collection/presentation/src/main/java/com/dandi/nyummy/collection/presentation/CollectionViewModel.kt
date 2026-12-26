package com.dandi.nyummy.collection.presentation

import androidx.lifecycle.viewModelScope
import com.dandi.nyummy.collection.domain.ClaimCutsceneBundleRewardUseCase
import com.dandi.nyummy.collection.domain.CollectionReplayPage
import com.dandi.nyummy.collection.domain.GetCutsceneCollectionUseCase
import com.dandi.nyummy.collection.domain.MarkCutsceneViewedUseCase
import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.collection.entity.CutsceneBundleRewardStatus
import com.dandi.nyummy.collection.entity.CutsceneCollectionVO
import com.dandi.nyummy.collection.entity.CutsceneVO
import com.dandi.nyummy.common.domain.analytics.AnalyticsEvent
import com.dandi.nyummy.common.domain.analytics.AnalyticsHelper
import com.dandi.nyummy.common.domain.helper.NavigationHelper
import com.dandi.nyummy.common.presentation.mvi.MviViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CollectionViewModel @Inject constructor(
    private val getCollection: GetCutsceneCollectionUseCase,
    private val markViewed: MarkCutsceneViewedUseCase,
    private val claimReward: ClaimCutsceneBundleRewardUseCase,
    private val navigationHelper: NavigationHelper,
    private val analyticsHelper: AnalyticsHelper,
) : MviViewModel<CollectionIntent, CollectionUIState, CollectionReducerEvent>(CollectionUIState.empty) {

    /**
     * 새로 들어왔는지. 화면이 처음 그려질 때와, 떠났다가(다른 탭, 뒤로 가기) 다시 들어올 때 true다.
     * 앱을 오가거나 화면을 돌리거나 잠갔다 켜는 것은 들어온 것이 아니라서 고른 칩을 그대로 둔다.
     */
    private var entryPending = true

    /** 다시 보기를 열었다. 그 화면에서 돌아오는 것은 새로 들어온 것이 아니라서 다음 [CollectionIntent.ScreenLeft] 한 번을 넘긴다. */
    private var leavingForReplay = false

    /**
     * 들어온 뒤 첫 조회가 오면 새 컷신이 있는 묶음을, 없으면 평소를 골라 보여 준다([newestBundle]). 링크로 묶음을 정해 들어왔거나,
     * 사용자가 칩을 골랐거나, 한 번 골랐으면 그 뒤의 조회(앱을 오감, 새로 고침)는 보던 묶음을 바꾸지 않는다.
     */
    private var autoSelectPending = true

    /** 링크로 정한 묶음은 이 화면에서 한 번만 쓴다. 그 뒤의 진입(다른 화면에서 돌아옴)은 새 컷신의 묶음을 고른다. */
    private var linkedBundleUsed = false

    /** 다음 조회가 성공하면 도감 진입 이벤트를 남긴다. 새로 들어왔을 때만 켠다(앱 전환, 다시 보기에서 돌아옴은 진입이 아니다). */
    private var logViewOnLoad = false

    /** 화면이 보일 때마다 다시 읽으므로 앞 조회는 취소한다. */
    private var loadJob: Job? = null

    /** 도감이 보이는지. 보상 받기의 실패 안내는 도감을 보고 있을 때만 띄운다. */
    private var isOnScreen = false

    override fun onIntent(intent: CollectionIntent) {
        when (intent) {
            is CollectionIntent.ScreenResumed -> {
                isOnScreen = true
                if (entryPending) {
                    entryPending = false
                    val linked = intent.initialBundle.takeUnless { linkedBundleUsed }
                    linkedBundleUsed = true
                    autoSelectPending = linked == null
                    // 떠난 사이 식사로 얻은 컷신을 읽어 둔 도감에 먼저 덧씌워, 응답 전에도 새 숫자와 새 묶음이 보이게 한다.
                    if (currentState.isLoaded) {
                        val overlaid = getCollection.withLocalChanges(currentState.collection)
                        dispatch(CollectionReducerEvent.Loaded(overlaid))
                        if (linked == null) dispatch(CollectionReducerEvent.BundleSelected(overlaid.newestBundle() ?: CutsceneBundle.EVERYDAY))
                    }
                    linked?.let { dispatch(CollectionReducerEvent.BundleSelected(it)) }
                    // 보상 화면이 떠 있으면(떠나 있는 동안 받은 것도) 그 묶음을 보여 준다. 떠날 때 미리 고른 묶음보다 앞선다.
                    currentState.claimedReward?.let {
                        autoSelectPending = false
                        dispatch(CollectionReducerEvent.BundleSelected(it.bundle))
                    }
                    logViewOnLoad = true
                }
                load()
            }
            CollectionIntent.ScreenLeft -> {
                isOnScreen = false
                if (leavingForReplay) {
                    leavingForReplay = false
                } else {
                    entryPending = true
                    // 돌아왔을 때 보던 묶음이 보였다가 조회 뒤에 바뀌지 않게, 읽어 둔 도감으로 고를 묶음을 미리 고른다.
                    dispatch(CollectionReducerEvent.BundleSelected(currentState.collection.newestBundle() ?: CutsceneBundle.EVERYDAY))
                }
            }
            CollectionIntent.Retry -> load()
            is CollectionIntent.SelectBundle -> {
                autoSelectPending = false
                dispatch(CollectionReducerEvent.BundleSelected(intent.bundle))
            }
            is CollectionIntent.ClickCutscene -> openCutscene(intent.cutsceneId)
            CollectionIntent.ClickCountPill -> {
                autoSelectPending = false
                dispatch(CollectionReducerEvent.SheetOpened(CollectionSheet.Overview))
            }
            is CollectionIntent.ClickOverviewBundle -> {
                autoSelectPending = false
                dispatch(CollectionReducerEvent.SheetOpened(null))
                dispatch(CollectionReducerEvent.BundleSelected(intent.bundle))
            }
            is CollectionIntent.ClickReplay -> {
                // 보상을 받는 중에는 다시 보기로 가지 않는다. 그 위에 보상 화면이나 실패 안내가 뜬다.
                if (currentState.claimingBundle != null) return
                analyticsHelper.logEvent(AnalyticsEvent.CollectionReplay(intent.cutsceneId))
                leavingForReplay = true
                navigationHelper.navigateTo(CollectionReplayPage(intent.cutsceneId))
            }
            is CollectionIntent.ClickClaim -> claim(intent.bundle)
            CollectionIntent.DismissSheet -> dispatch(CollectionReducerEvent.SheetOpened(null))
            CollectionIntent.DismissClaimed -> dispatch(CollectionReducerEvent.ClaimedDismissed)
        }
    }

    override fun reduce(state: CollectionUIState, event: CollectionReducerEvent): CollectionUIState = when (event) {
        CollectionReducerEvent.LoadStarted -> state.copy(isLoadFailed = false)
        is CollectionReducerEvent.Loaded -> state.copy(collection = event.collection, isLoaded = true, isLoadFailed = false)
        // 이미 읽은 도감이 있으면 새로 고침이 실패해도 그대로 둔다.
        CollectionReducerEvent.LoadFailed -> state.copy(isLoadFailed = !state.isLoaded)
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
        // 모은 현황 시트는 앱 화면 위의 다른 창이라 실패 안내가 가려진다. 시트를 닫고 안내를 보이게 한다(도감 행의 받기는 남는다).
        CollectionReducerEvent.ClaimFailed ->
            state.copy(claimingBundle = null, sheet = state.sheet.takeUnless { it == CollectionSheet.Overview })
        CollectionReducerEvent.ClaimedDismissed -> state.copy(claimedReward = null)
    }

    private fun load() {
        loadJob?.cancel()
        dispatch(CollectionReducerEvent.LoadStarted)
        loadJob = viewModelScope.launch {
            getCollection()
                .onSuccess { collection ->
                    if (logViewOnLoad) {
                        logViewOnLoad = false
                        analyticsHelper.logEvent(AnalyticsEvent.CollectionView(hasNew = collection.hasNew, collectedCount = collection.collectedCount))
                    }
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

    /** 모은 컷신은 상세를 열며 NEW를 먼저 지우고 서버에 알린다(응답을 기다리지 않는다). 못 모은 컷신은 안내 시트만 연다. */
    private fun openCutscene(cutsceneId: Int) {
        // 조회를 기다리는 동안 카드를 열었으면(다시 보기로 이어질 수 있다) 그 뒤에 묶음을 바꾸지 않는다.
        autoSelectPending = false
        val collected = currentState.cutsceneOf(cutsceneId)?.takeIf { it.isCollected }
        analyticsHelper.logEvent(AnalyticsEvent.CollectionCutsceneOpen(cutsceneId, collected = collected != null))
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

    /**
     * 보상을 받는다. 응답 전에 떠나도 요청을 거두지 않는다(거두면 코인만 들어오고 보상 화면이 없거나, 다시 눌러 409가 난다).
     * 버튼은 응답이 올 때까지 잠겨 있고, 성공하면 언제나 보상 화면과 그 묶음을 보인다(떠나 있었으면 돌아왔을 때).
     * 실패 안내는 도감을 보고 있을 때만 띄운다.
     */
    private fun claim(bundle: CutsceneBundle) {
        if (currentState.claimingBundle != null) return
        if (currentState.progressOf(bundle).rewardStatus != CutsceneBundleRewardStatus.CLAIMABLE) return
        // 조회를 기다리는 동안 무언가 눌렀으면 그 뒤에 묶음을 바꾸지 않는다.
        autoSelectPending = false
        dispatch(CollectionReducerEvent.ClaimStarted(bundle))
        viewModelScope.launch {
            claimReward(bundle, canNotify = { isOnScreen })
                .onSuccess {
                    analyticsHelper.logEvent(AnalyticsEvent.CollectionRewardClaim(bundle.id, it.coinQuantity, CLAIM_SUCCESS))
                    // 언제 성공했든 받은 묶음을 보이고, 뒤에 온 조회가 묶음을 바꾸지 않게 한다.
                    autoSelectPending = false
                    dispatch(CollectionReducerEvent.BundleSelected(bundle))
                    dispatch(CollectionReducerEvent.ClaimSucceeded(it))
                }
                .onFailure {
                    // 화면을 떠나 취소된 것은 실패로 세지 않는다.
                    if (it !is CancellationException) {
                        analyticsHelper.logEvent(AnalyticsEvent.CollectionRewardClaim(bundle.id, 0, CLAIM_FAILED))
                    }
                    dispatch(CollectionReducerEvent.ClaimFailed)
                }
        }
    }
}

private const val CLAIM_SUCCESS = "success"
private const val CLAIM_FAILED = "failed"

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
