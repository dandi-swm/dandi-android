package com.dandi.nyummy.meal.presentation.foodpick

import com.dandi.nyummy.common.domain.remoteconfig.CutsceneCollectionFeature
import androidx.lifecycle.viewModelScope
import com.dandi.nyummy.collection.domain.CollectionReplayPage
import com.dandi.nyummy.collection.domain.NotifyCutsceneAcquiredUseCase
import com.dandi.nyummy.common.domain.analytics.AnalyticsEvent
import com.dandi.nyummy.common.domain.analytics.AnalyticsHelper
import com.dandi.nyummy.common.domain.helper.NavigationHelper
import com.dandi.nyummy.common.presentation.mvi.MviViewModel
import com.dandi.nyummy.history.domain.HistoryPage
import com.dandi.nyummy.meal.domain.ClaimMealCutsceneUseCase
import com.dandi.nyummy.meal.domain.GetFoundFoodsUseCase
import com.dandi.nyummy.meal.domain.MealCutsceneClaim
import com.dandi.nyummy.meal.domain.SubmitMealFoodsResult
import com.dandi.nyummy.meal.domain.SubmitMealFoodsUseCase
import com.dandi.nyummy.meal.entity.MealCutsceneResultVO
import com.dandi.nyummy.meal.presentation.MealCutscene
import com.dandi.nyummy.meal.presentation.acquiredEvent
import com.dandi.nyummy.meal.presentation.acquiredPageOrNull
import com.dandi.nyummy.meal.presentation.model.FoodPickDraft
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 기록 탭의 확인 대기 식사나 알림 링크에서 들어온 찾은 음식 고르기.
 *
 * - 들어오면 그 식사에서 찾은 음식을 불러온다. 그 사이 서버가 영양 계산을 시작했거나 식사가 지워졌으면
 *   UseCase가 안내하고, 화면은 기록 탭으로 돌아간다.
 * - 가져가면 연출 없이 기록 탭으로 돌아간다. 기록 탭은 돌아올 때 목록을 다시 읽어 분석 중 카드로 바뀐다.
 *   서버가 받은 뒤에는 이어서 컷신을 받는다(고르기 화면은 잠긴 채, 최대 5초, 실패는 안내 없이 컷신 없이 닫는다).
 *   받은 컷신은 기록 탭 위에서 재생하고, 처음 얻었으면 재생이 끝난 뒤 새 컷신 획득 화면을 보인다(확인은 기록 탭으로 돌아온다).
 * - 닫기와 뒤로 가기는 기록을 지우지 않는다(기록 직후의 고르기와 다르다). 들어오기 전 화면으로 돌아간다.
 */
@HiltViewModel
class MealFoodPickViewModel @Inject constructor(
    private val getFoundFoods: GetFoundFoodsUseCase,
    private val submitMealFoods: SubmitMealFoodsUseCase,
    private val claimMealCutscene: ClaimMealCutsceneUseCase,
    private val cutsceneCollectionFeature: CutsceneCollectionFeature,
    private val notifyCutsceneAcquired: NotifyCutsceneAcquiredUseCase,
    private val analyticsHelper: AnalyticsHelper,
    private val navigationHelper: NavigationHelper,
) : MviViewModel<MealFoodPickIntent, MealFoodPickUIState, MealFoodPickReducerEvent>(
    MealFoodPickUIState(showsSubmittingProgress = cutsceneCollectionFeature.isEnabled),
) {

    private var mealId: Long? = null

    override fun onIntent(intent: MealFoodPickIntent) {
        when (intent) {
            is MealFoodPickIntent.Enter -> enter(intent.mealId)
            MealFoodPickIntent.ClickRetry -> load()
            MealFoodPickIntent.ClickClose -> close()
            is MealFoodPickIntent.ToggleFood -> whenEditable { dispatch(MealFoodPickReducerEvent.FoodToggled(intent.key)) }
            MealFoodPickIntent.OpenNameInput -> whenEditable { dispatch(MealFoodPickReducerEvent.NameInputOpened) }
            is MealFoodPickIntent.ChangeNameInput ->
                whenEditable { dispatch(MealFoodPickReducerEvent.NameInputChanged(intent.text)) }
            MealFoodPickIntent.ConfirmNameInput -> whenEditable { dispatch(MealFoodPickReducerEvent.NameInputConfirmed) }
            MealFoodPickIntent.ClickSubmit -> submit()
        }
    }

    override fun reduce(state: MealFoodPickUIState, event: MealFoodPickReducerEvent): MealFoodPickUIState =
        when (event) {
            MealFoodPickReducerEvent.LoadStarted -> state.copy(isLoading = true, isLoadFailed = false)
            is MealFoodPickReducerEvent.Loaded ->
                state.copy(isLoading = false, isLoadFailed = false, draft = FoodPickDraft.of(event.foods))
            MealFoodPickReducerEvent.LoadFailed -> state.copy(isLoading = false, isLoadFailed = true)
            is MealFoodPickReducerEvent.FoodToggled -> state.copy(draft = state.draft.toggle(event.key))
            MealFoodPickReducerEvent.NameInputOpened -> state.copy(draft = state.draft.openNameInput())
            is MealFoodPickReducerEvent.NameInputChanged -> state.copy(draft = state.draft.changeNameInput(event.text))
            MealFoodPickReducerEvent.NameInputConfirmed -> state.copy(draft = state.draft.confirmNameInput())
            MealFoodPickReducerEvent.SubmitStarted -> state.copy(isSubmitting = true)
            MealFoodPickReducerEvent.SubmitFailed -> state.copy(isSubmitting = false)
            MealFoodPickReducerEvent.SubmitFinished -> state.copy(isSubmitting = false, isTaken = true)
        }

    /** 화면이 다시 그려져 같은 식사로 또 들어와도 한 번만 불러온다. */
    private fun enter(mealId: Long) {
        if (this.mealId == mealId) return
        this.mealId = mealId
        load()
    }

    private fun load() {
        val id = mealId ?: return
        dispatch(MealFoodPickReducerEvent.LoadStarted)
        viewModelScope.launch {
            getFoundFoods(id)
                .onSuccess { confirm ->
                    // 더는 고를 수 없는 식사는 UseCase가 이미 안내했다.
                    if (confirm.isConfirmable && confirm.foods.isNotEmpty()) {
                        dispatch(MealFoodPickReducerEvent.Loaded(confirm.foods))
                    } else {
                        closeToHistory()
                    }
                }
                .onFailure { dispatch(MealFoodPickReducerEvent.LoadFailed) }
        }
    }

    private fun submit() {
        val id = mealId ?: return
        val state = currentState
        // 이미 가져간 화면이 스택에 남아 있던 경우다. 다시 보내지 않는다.
        if (state.isTaken) return closeToHistory()
        if (state.isLoading || state.isLoadFailed || state.isSubmitting || !state.draft.canSubmit) return
        dispatch(MealFoodPickReducerEvent.SubmitStarted)
        viewModelScope.launch {
            submitMealFoods(id, state.draft.toFoods())
                // 받았든 더는 고를 수 없든 이 화면에서 할 일은 끝났다.
                .onSuccess { result ->
                    // 도감 스위치가 꺼졌으면 지금 출시된 앱처럼 컷신 없이 기록 탭으로 돌아간다(컷신 받기 API를 부르지 않는다).
                    val claims = result == SubmitMealFoodsResult.ACCEPTED && cutsceneCollectionFeature.isEnabled
                    val cutscene = if (claims) claimCutscene(id) else null
                    dispatch(MealFoodPickReducerEvent.SubmitFinished)
                    closeToHistory()
                    cutscene?.let(::showCutscene)
                }
                .onFailure { dispatch(MealFoodPickReducerEvent.SubmitFailed) }
        }
    }

    /** 음식 목록을 받은 뒤 컷신을 받는다. 결과는 분석에만 남기고, 받지 못했으면 null이다(식사 상세에 받기 버튼이 남는다). */
    private suspend fun claimCutscene(mealId: Long): MealCutsceneResultVO? {
        val claim = claimMealCutscene.afterRecord(mealId)
        analyticsHelper.logEvent(AnalyticsEvent.CutsceneClaim(source = CLAIM_SOURCE_HISTORY, result = claim.analyticsResult))
        val cutscene = (claim as? MealCutsceneClaim.Claimed)?.cutscene ?: return null
        if (cutscene.isFirst) {
            notifyCutsceneAcquired(cutscene.cutsceneId)
            analyticsHelper.logEvent(cutscene.acquiredEvent())
        }
        return cutscene
    }

    /**
     * 기록 탭 위에서 받은 컷신을 재생한다. 처음 얻었으면 획득 화면을 재생 화면 아래에 두어, 재생이 끝나거나 X로 건너뛰면
     * 획득 화면이 보이고 그 확인이 기록 탭으로 돌아온다. 앱이 모르는 컷신은 재생도 획득 화면도 건너뛴다.
     */
    private fun showCutscene(cutscene: MealCutsceneResultVO) {
        if (MealCutscene.fromId(cutscene.cutsceneId) == null) return
        cutscene.acquiredPageOrNull()?.copy(returnsToPrevious = true)?.let(navigationHelper::navigateTo)
        navigationHelper.navigateTo(CollectionReplayPage(cutscene.cutsceneId, closesAtEnd = true))
    }

    /**
     * 이 화면을 닫고 기록 탭을 연다. 앱이 켜진 채 링크로 들어오면 아래 화면이 기록 탭이 아닐 수 있어(홈 등)
     * 뒤로 가기만으로는 바뀐 카드를 볼 수 없다. 기록 탭에서 들어왔으면 뒤로 간 것과 같다.
     */
    private fun closeToHistory() {
        navigationHelper.navigateToBack()
        navigationHelper.navigateTo(HistoryPage)
    }

    /** 보내는 중에는 닫지 않는다. 이미 가져간 화면이 남아 있었으면 기록 탭으로 간다. */
    private fun close() {
        val state = currentState
        when {
            state.isSubmitting -> Unit
            state.isTaken -> closeToHistory()
            else -> navigationHelper.navigateToBack()
        }
    }

    /** 불러오는 중이거나 보내는 중, 이미 가져간 뒤에는 목록을 고치지 않는다. */
    private inline fun whenEditable(block: () -> Unit) {
        val state = currentState
        if (!state.isLoading && !state.isLoadFailed && !state.isSubmitting && !state.isTaken) block()
    }
}

/** 분석 이벤트 `cutscene_claim`의 `source`. 기록 탭에서 고른 뒤 받았다. */
private const val CLAIM_SOURCE_HISTORY = "history"
