package com.dandi.nyummy.history.presentation.detail.v2

import com.dandi.nyummy.history.presentation.cutsceneCollectionFeatureOf
import com.dandi.nyummy.collection.domain.CollectionAcquiredPage
import com.dandi.nyummy.collection.domain.CollectionReplayPage
import com.dandi.nyummy.meal.domain.KnownCutscenes
import com.dandi.nyummy.collection.domain.NotifyCutsceneAcquiredUseCase
import com.dandi.nyummy.collection.domain.RecordingCutsceneCollectionRepository
import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.common.domain.error.HttpResponseException
import com.dandi.nyummy.common.domain.error.HttpResponseStatus
import com.dandi.nyummy.history.domain.AwaitMealAnalysisUseCase
import com.dandi.nyummy.history.domain.DeleteMealFoodUseCase
import com.dandi.nyummy.history.domain.DeleteMealV2UseCase
import com.dandi.nyummy.history.domain.GetMealDetailV2UseCase
import com.dandi.nyummy.history.domain.SaveMealFoodListUseCase
import com.dandi.nyummy.history.domain.SubmitAnalysisFeedbackUseCase
import com.dandi.nyummy.history.domain.UpdateMealFoodUseCase
import com.dandi.nyummy.history.domain.UpdateMealNameV2UseCase
import com.dandi.nyummy.history.entity.MealAnalysisStatus
import com.dandi.nyummy.history.entity.MealAnalysisVersion
import com.dandi.nyummy.history.entity.MealDetailV2VO
import com.dandi.nyummy.history.entity.MealFoodVO
import com.dandi.nyummy.history.entity.MealHistoryVO
import com.dandi.nyummy.history.presentation.FakeAnalyticsHelper
import com.dandi.nyummy.history.presentation.FakeCompanionMemoryHelper
import com.dandi.nyummy.history.presentation.FakeHistoryRepository
import com.dandi.nyummy.history.presentation.FakeMealFoodRepository
import com.dandi.nyummy.history.presentation.FakeMealV2Repository
import com.dandi.nyummy.history.presentation.FakeMessageHelper
import com.dandi.nyummy.history.presentation.FakeNavigationHelper
import com.dandi.nyummy.history.presentation.FakeResourceHelper
import com.dandi.nyummy.history.presentation.FakeTTIHelper
import com.dandi.nyummy.history.presentation.R
import com.dandi.nyummy.meal.domain.ClaimMealCutsceneUseCase
import com.dandi.nyummy.meal.entity.MealCutsceneResultVO
import com.dandi.nyummy.history.presentation.detail.MealDetailMode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

/** 식사 상세의 `이야기 보기` 버튼: 언제 보이고, 눌러 받은 결과마다 무엇을 하는지 확인한다. */
@OptIn(ExperimentalCoroutinesApi::class)
class MealDetailV2ClaimCutsceneTest {

    private val testDispatcher = StandardTestDispatcher()
    private val rice = MealFoodVO(1, "밥", 1.0, true, 300, 66, 6, 1, foodIconId = "5")
    private val soup = MealFoodVO(2, "된장찌개", 1.0, true, 110, 8, 7, 5, foodIconId = "15")
    private val repository = FakeMealV2Repository(detailOf(canClaim = true))
    private val navigationHelper = FakeNavigationHelper()
    private val messageHelper = FakeMessageHelper()
    private val mealFoodRepository = FakeMealFoodRepository()
    private val collectionRepository = RecordingCutsceneCollectionRepository()
    private val analyticsHelper = FakeAnalyticsHelper()
    private val knownIds = setOf(12)
    private val firstCutscene = MealCutsceneResultVO(
        cutsceneId = 12,
        bundleId = "EVERYDAY",
        isFirst = true,
        bundleCollectedCount = 3,
        bundleTotalCount = 10,
    )

    @Before
    fun setUp() = Dispatchers.setMain(testDispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `받을 수 있고 계산이 끝난 식사에만 버튼을 그린다`() = runTest(testDispatcher) {
        assertTrue(enter().uiState.value.showsClaimCutscene)

        repository.detail = detailOf(canClaim = false)
        assertFalse(enter().uiState.value.showsClaimCutscene)

        repository.detail = detailOf(canClaim = true, status = MealAnalysisStatus.ANALYZING)
        repository.statuses += List(40) { MealAnalysisStatus.ANALYZING }
        val calculating = createViewModel().also { it.onIntent(MealDetailV2Intent.Enter(7L)) }
        testScheduler.runCurrent()
        assertFalse(calculating.uiState.value.showsClaimCutscene)
    }

    @Test
    fun `도감 스위치가 꺼졌으면 받을 수 있는 식사여도 버튼을 그리지 않는다`() = runTest(testDispatcher) {
        assertFalse(enter(collectionEnabled = false).uiState.value.showsClaimCutscene)
        assertTrue(mealFoodRepository.claimed.isEmpty())
    }

    @Test
    fun `처음 얻은 컷신이면 버튼을 없애고 획득 화면을 깔아 둔 채 재생한다`() = runTest(testDispatcher) {
        mealFoodRepository.cutscene = firstCutscene
        val viewModel = enter()

        viewModel.onIntent(MealDetailV2Intent.ClickClaimCutscene)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.showsClaimCutscene)
        assertEquals(
            listOf(
                CollectionAcquiredPage(12, CutsceneBundle.EVERYDAY, 3, 10, false, returnsToPrevious = true),
                CollectionReplayPage(12, closesAtEnd = true),
            ),
            navigationHelper.pages,
        )
        assertEquals(listOf(12), collectionRepository.ids)
        assertEquals("detail", analyticsHelper.events.first().params["source"])
        assertEquals(
            listOf("cutscene_claim" to "success", "cutscene_acquired" to null),
            analyticsHelper.events.map { it.name to it.params["result"] },
        )
    }

    @Test
    fun `이미 얻은 컷신이면 획득 화면 없이 재생만 한다`() = runTest(testDispatcher) {
        mealFoodRepository.cutscene = firstCutscene.copy(isFirst = false)
        val viewModel = enter()

        viewModel.onIntent(MealDetailV2Intent.ClickClaimCutscene)
        advanceUntilIdle()

        assertEquals(listOf(CollectionReplayPage(12, closesAtEnd = true)), navigationHelper.pages)
        assertTrue(collectionRepository.ids.isEmpty())
    }

    @Test
    fun `앱이 모르는 컷신이면 재생하지 않고 업데이트를 안내한다`() = runTest(testDispatcher) {
        mealFoodRepository.cutscene = firstCutscene.copy(cutsceneId = 99)
        val viewModel = enter()

        viewModel.onIntent(MealDetailV2Intent.ClickClaimCutscene)
        advanceUntilIdle()

        assertTrue(navigationHelper.pages.isEmpty())
        assertEquals(listOf(R.string.history_detail_v2_cutscene_update_app), messageHelper.snackBarResources)
        assertFalse(viewModel.uiState.value.showsClaimCutscene)
        // 서버 도감에는 들어갔다.
        assertEquals(listOf(99), collectionRepository.ids)
    }

    @Test
    fun `결과를 모르면 버튼을 남기고 다시 누르면 같은 요청을 보낸다`() = runTest(testDispatcher) {
        mealFoodRepository.cutscene = firstCutscene
        mealFoodRepository.claimErrors += IOException("끊김")
        val viewModel = enter()
        val getsBefore = repository.getRequests

        viewModel.onIntent(MealDetailV2Intent.ClickClaimCutscene)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.showsClaimCutscene)
        assertFalse(viewModel.uiState.value.isClaimingCutscene)
        assertEquals(listOf(mapOf("source" to "detail", "result" to "failed")), analyticsHelper.events.map { it.params })

        viewModel.onIntent(MealDetailV2Intent.ClickClaimCutscene)
        advanceUntilIdle()

        assertEquals(listOf(7L, 7L), mealFoodRepository.claimed)
        // 다시 누를 때 식사를 다시 받지 않는다.
        assertEquals(getsBefore, repository.getRequests)
        assertFalse(viewModel.uiState.value.showsClaimCutscene)
    }

    @Test
    fun `행 잠금 충돌도 결과를 모르는 것으로 보고 버튼을 남긴다`() = runTest(testDispatcher) {
        mealFoodRepository.claimErrors += httpException(409, "api.common.requestConflict")
        val viewModel = enter()

        viewModel.onIntent(MealDetailV2Intent.ClickClaimCutscene)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.showsClaimCutscene)
    }

    @Test
    fun `받을 수 없는 식사면 식사를 다시 받아 계산이 실패했으면 안내하고 나간다`() = runTest(testDispatcher) {
        mealFoodRepository.claimErrors += httpException(409, "api.cutscene.notClaimable")
        val viewModel = enter()
        val getsBefore = repository.getRequests
        // 버튼이 보였는데 받을 수 없으면 그 사이 계산이 실패한 것이다.
        repository.detail = detailOf(canClaim = false, status = MealAnalysisStatus.FAILED)

        viewModel.onIntent(MealDetailV2Intent.ClickClaimCutscene)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.showsClaimCutscene)
        assertEquals(getsBefore + 1, repository.getRequests)
        assertEquals(listOf(R.string.history_detail_v2_calculation_failed), messageHelper.snackBarResources)
        assertEquals(1, navigationHelper.backCount)
        assertEquals(listOf(mapOf("source" to "detail", "result" to "not_claimable")), analyticsHelper.events.map { it.params })
    }

    @Test
    fun `받는 중에는 식사를 지울 수 없다`() = runTest(testDispatcher) {
        mealFoodRepository.cutscene = firstCutscene
        mealFoodRepository.claimGate = CompletableDeferred()
        val viewModel = enter()

        viewModel.onIntent(MealDetailV2Intent.ClickClaimCutscene)
        runCurrent()
        viewModel.onIntent(MealDetailV2Intent.ClickDelete)
        viewModel.onIntent(MealDetailV2Intent.ConfirmDelete)
        runCurrent()

        assertEquals(MealDetailMode.Viewing, viewModel.uiState.value.mode)
        assertTrue(repository.deleteMealRequests.isEmpty())

        mealFoodRepository.claimGate?.complete(Unit)
        advanceUntilIdle()
        // 재생 화면을 닫는 뒤로 가기가 없다.
        assertEquals(0, navigationHelper.backCount)
        assertEquals(2, navigationHelper.pages.size)
    }

    @Test
    fun `받는 중에는 음식을 추가하거나 고칠 수 없다`() = runTest(testDispatcher) {
        mealFoodRepository.claimGate = CompletableDeferred()
        val viewModel = enter()

        viewModel.onIntent(MealDetailV2Intent.ClickClaimCutscene)
        runCurrent()
        viewModel.onIntent(MealDetailV2Intent.ClickAddFood)
        viewModel.onIntent(MealDetailV2Intent.ClickEditFood(1))
        viewModel.onIntent(MealDetailV2Intent.MoveFood(0, 1))
        runCurrent()

        assertFalse(viewModel.uiState.value.canEditFoods)
        assertEquals(null, viewModel.uiState.value.addNameInput)
        assertEquals(null, viewModel.uiState.value.foodSheet)
        assertTrue(repository.submittedFoods.isEmpty())
    }

    @Test
    fun `음식 목록을 보내는 중이거나 삭제 창이 떠 있으면 받기를 보내지 않는다`() = runTest(testDispatcher) {
        val viewModel = enter()

        viewModel.onIntent(MealDetailV2Intent.ClickDelete)
        viewModel.onIntent(MealDetailV2Intent.ClickClaimCutscene)
        advanceUntilIdle()
        viewModel.onIntent(MealDetailV2Intent.CancelDelete)

        // 순서를 바꾼 직후, 목록을 보내는 동안 누른다.
        val gate = CompletableDeferred<Unit>()
        repository.submitOverride = { gate.await(); MealAnalysisStatus.COMPLETED }
        viewModel.onIntent(MealDetailV2Intent.MoveFood(0, 1))
        viewModel.onIntent(MealDetailV2Intent.ClickClaimCutscene)
        runCurrent()
        assertFalse(viewModel.uiState.value.canClaimCutscene)
        gate.complete(Unit)
        advanceUntilIdle()

        assertTrue(mealFoodRepository.claimed.isEmpty())
    }

    @Test
    fun `음식을 추가해 다시 계산하는 동안 카드는 남기고 버튼만 잠근다`() = runTest(testDispatcher) {
        val viewModel = enter()
        repository.submitOverride = { MealAnalysisStatus.ANALYZING }
        repository.statuses += MealAnalysisStatus.ANALYZING

        viewModel.onIntent(MealDetailV2Intent.ClickAddFood)
        viewModel.onIntent(MealDetailV2Intent.ChangeAddName("김치"))
        viewModel.onIntent(MealDetailV2Intent.ConfirmAddFood)
        runCurrent()

        assertTrue(viewModel.uiState.value.isCalculating)
        assertTrue(viewModel.uiState.value.showsClaimCutscene)
        assertFalse(viewModel.uiState.value.canClaimCutscene)
        viewModel.onIntent(MealDetailV2Intent.ClickClaimCutscene)
        runCurrent()
        assertTrue(mealFoodRepository.claimed.isEmpty())

        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.canClaimCutscene)
    }

    @Test
    fun `한 줄을 고쳐 다시 받은 식사가 계산 중이어도 카드는 남는다`() = runTest(testDispatcher) {
        val viewModel = enter()
        repository.detail = detailOf(canClaim = true, status = MealAnalysisStatus.ANALYZING)
        repository.statuses += MealAnalysisStatus.ANALYZING

        viewModel.onIntent(MealDetailV2Intent.ClickEditFood(1))
        viewModel.onIntent(MealDetailV2Intent.StepPortion(increase = true))
        viewModel.onIntent(MealDetailV2Intent.SaveFoodSheet)
        runCurrent()

        assertTrue(viewModel.uiState.value.showsClaimCutscene)
        assertFalse(viewModel.uiState.value.canClaimCutscene)

        repository.detail = detailOf(canClaim = false)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.canClaimCutscene)
    }

    @Test
    fun `받는 중에는 받기와 휴지통이 모두 꺼진다`() = runTest(testDispatcher) {
        mealFoodRepository.cutscene = firstCutscene.copy(isFirst = false)
        mealFoodRepository.claimGate = CompletableDeferred()
        val viewModel = enter()
        assertTrue(viewModel.uiState.value.canClaimCutscene)
        assertTrue(viewModel.uiState.value.canDelete)

        viewModel.onIntent(MealDetailV2Intent.ClickClaimCutscene)
        runCurrent()

        assertFalse(viewModel.uiState.value.canClaimCutscene)
        assertFalse(viewModel.uiState.value.canDelete)
        mealFoodRepository.claimGate?.complete(Unit)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.canDelete)
    }

    @Test
    fun `음식을 보내지 못해 다시 받는 동안에도 고치기를 잠가 둔다`() = runTest(testDispatcher) {
        val viewModel = enter()
        repository.updateFoodOverride = { throw IOException("끊김") }
        val reload = CompletableDeferred<Unit>()
        repository.getOverride = { reload.await(); repository.detail }

        viewModel.onIntent(MealDetailV2Intent.ClickEditFood(1))
        viewModel.onIntent(MealDetailV2Intent.StepPortion(increase = true))
        viewModel.onIntent(MealDetailV2Intent.SaveFoodSheet)
        runCurrent()

        assertTrue(viewModel.uiState.value.isSavingFoods)
        assertFalse(viewModel.uiState.value.canEditFoods)
        assertFalse(viewModel.uiState.value.canClaimCutscene)
        // 저장과 지우기는 잠겨 있지만 시트는 닫을 수 있다.
        viewModel.onIntent(MealDetailV2Intent.SaveFoodSheet)
        viewModel.onIntent(MealDetailV2Intent.ClickDeleteFood)
        runCurrent()
        assertTrue(repository.deletedFoods.isEmpty())
        assertTrue(viewModel.uiState.value.isSavingFoods)
        viewModel.onIntent(MealDetailV2Intent.CancelFoodSheet)
        assertEquals(null, viewModel.uiState.value.foodSheet)

        reload.complete(Unit)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isSavingFoods)
        assertTrue(viewModel.uiState.value.canEditFoods)
    }

    @Test
    fun `도감 스위치가 꺼졌으면 보내지 못한 뒤 바로 다시 고칠 수 있다`() = runTest(testDispatcher) {
        val viewModel = enter(collectionEnabled = false)
        repository.updateFoodOverride = { throw IOException("끊김") }
        val reload = CompletableDeferred<Unit>()
        repository.getOverride = { reload.await(); repository.detail }

        viewModel.onIntent(MealDetailV2Intent.ClickEditFood(1))
        viewModel.onIntent(MealDetailV2Intent.StepPortion(increase = true))
        viewModel.onIntent(MealDetailV2Intent.SaveFoodSheet)
        runCurrent()

        // 지금 출시된 앱처럼 다시 받기를 기다리지 않고 잠금을 푼다.
        assertFalse(viewModel.uiState.value.isSavingFoods)
        assertFalse(viewModel.uiState.value.isResyncingFoods)
        reload.complete(Unit)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.canEditFoods)
    }

    @Test
    fun `연타해도 한 번만 보낸다`() = runTest(testDispatcher) {
        mealFoodRepository.cutscene = firstCutscene
        val viewModel = enter()

        viewModel.onIntent(MealDetailV2Intent.ClickClaimCutscene)
        viewModel.onIntent(MealDetailV2Intent.ClickClaimCutscene)
        viewModel.onIntent(MealDetailV2Intent.ClickClaimCutscene)
        advanceUntilIdle()

        assertEquals(listOf(7L), mealFoodRepository.claimed)
    }

    @Test
    fun `화면에 있는 동안 다시 받은 식사가 false여도 버튼을 남긴다`() = runTest(testDispatcher) {
        val viewModel = enter()
        repository.detail = detailOf(canClaim = false)

        // 한 줄을 고치면 식사를 다시 받는다.
        viewModel.onIntent(MealDetailV2Intent.ClickEditFood(1))
        viewModel.onIntent(MealDetailV2Intent.StepPortion(increase = true))
        viewModel.onIntent(MealDetailV2Intent.SaveFoodSheet)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.showsClaimCutscene)
    }

    @Test
    fun `음식 목록을 고쳐도 컷신 받기를 부르지 않는다`() = runTest(testDispatcher) {
        val viewModel = enter()

        viewModel.onIntent(MealDetailV2Intent.ClickEditFood(1))
        viewModel.onIntent(MealDetailV2Intent.StepPortion(increase = true))
        viewModel.onIntent(MealDetailV2Intent.SaveFoodSheet)
        advanceUntilIdle()
        viewModel.onIntent(MealDetailV2Intent.MoveFood(0, 1))
        advanceUntilIdle()
        viewModel.onIntent(MealDetailV2Intent.ClickAddFood)
        viewModel.onIntent(MealDetailV2Intent.ChangeAddName("김치"))
        viewModel.onIntent(MealDetailV2Intent.ConfirmAddFood)
        advanceUntilIdle()

        assertTrue(repository.foodChanges.isNotEmpty())
        assertTrue(repository.submittedFoods.isNotEmpty())
        assertTrue(mealFoodRepository.claimed.isEmpty())
        assertTrue(analyticsHelper.events.isEmpty())
    }

    private fun detailOf(canClaim: Boolean, status: MealAnalysisStatus = MealAnalysisStatus.COMPLETED) = MealDetailV2VO(
        meal = MealHistoryVO(
            id = "7",
            name = "한정식",
            status = status,
            analysisVersion = MealAnalysisVersion.V2,
            canClaimCutscene = canClaim,
        ),
        foods = listOf(rice, soup),
    )

    private fun httpException(code: Int, errorCode: String) = HttpResponseException(
        status = HttpResponseStatus.create(code),
        rawCode = code,
        errorRequestUrl = "https://test/api/v2/meals/7/cutscene",
        msg = "Http Request Failed ($code)",
        cause = Throwable(errorCode),
    )

    private fun TestScope.enter(collectionEnabled: Boolean = true): MealDetailV2ViewModel = createViewModel(collectionEnabled).also {
        it.onIntent(MealDetailV2Intent.Enter(7L))
        advanceUntilIdle()
    }

    private fun createViewModel(collectionEnabled: Boolean = true): MealDetailV2ViewModel {
        val resourceHelper = FakeResourceHelper()
        val ttiHelper = FakeTTIHelper()
        return MealDetailV2ViewModel(
            getMealDetail = GetMealDetailV2UseCase(repository, resourceHelper, messageHelper, navigationHelper, ttiHelper),
            updateMealName = UpdateMealNameV2UseCase(repository, resourceHelper, messageHelper, navigationHelper, ttiHelper),
            deleteMeal = DeleteMealV2UseCase(repository, resourceHelper, messageHelper, navigationHelper, ttiHelper),
            submitAnalysisFeedback = SubmitAnalysisFeedbackUseCase(
                FakeHistoryRepository(), FakeCompanionMemoryHelper(), resourceHelper, messageHelper, navigationHelper, ttiHelper,
            ),
            saveMealFoodList = SaveMealFoodListUseCase(repository, resourceHelper, messageHelper, navigationHelper, ttiHelper),
            updateMealFood = UpdateMealFoodUseCase(repository, resourceHelper, messageHelper, navigationHelper, ttiHelper),
            deleteMealFood = DeleteMealFoodUseCase(repository, resourceHelper, messageHelper, navigationHelper, ttiHelper),
            awaitMealAnalysis = AwaitMealAnalysisUseCase(repository, resourceHelper, messageHelper, navigationHelper, ttiHelper),
            claimMealCutscene = ClaimMealCutsceneUseCase(mealFoodRepository, resourceHelper, messageHelper, navigationHelper, ttiHelper),
            cutsceneCollectionFeature = cutsceneCollectionFeatureOf(collectionEnabled),
            notifyCutsceneAcquired = NotifyCutsceneAcquiredUseCase(collectionRepository),
            knownCutscenes = KnownCutscenes { it in knownIds },
            analyticsHelper = analyticsHelper,
            navigationHelper = navigationHelper,
            messageHelper = messageHelper,
        )
    }
}
