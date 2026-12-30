package com.dandi.nyummy.meal.presentation

import com.dandi.nyummy.meal.entity.MealCutsceneResultVO
import com.dandi.nyummy.collection.domain.CollectionAcquiredPage
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.CreationExtras
import com.dandi.nyummy.common.domain.analytics.AnalyticsEvent
import com.dandi.nyummy.common.domain.analytics.AnalyticsHelper
import com.dandi.nyummy.common.domain.error.HttpResponseException
import com.dandi.nyummy.common.domain.error.HttpResponseStatus
import com.dandi.nyummy.common.domain.helper.MessageHelper
import com.dandi.nyummy.common.domain.helper.NavigationHelper
import com.dandi.nyummy.common.domain.helper.ResourceHelper
import com.dandi.nyummy.common.domain.helper.StringResource
import com.dandi.nyummy.common.domain.helper.TutorialHelper
import com.dandi.nyummy.common.domain.message.IconType
import com.dandi.nyummy.common.domain.message.MessageEffect
import com.dandi.nyummy.common.domain.navigation.NavRoute
import com.dandi.nyummy.common.domain.navigation.NavSignal
import com.dandi.nyummy.common.domain.navigation.Page
import com.dandi.nyummy.common.entity.tutorial.TutorialStep
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyTutorialLesson
import com.dandi.nyummy.home.domain.HomePage
import com.dandi.nyummy.meal.domain.CancelMealUseCase
import com.dandi.nyummy.meal.domain.ClaimMealCutsceneUseCase
import com.dandi.nyummy.meal.domain.ImportGalleryMealPhotoUseCase
import com.dandi.nyummy.meal.domain.MealErrorType
import com.dandi.nyummy.meal.domain.SubmitMealFoodsUseCase
import com.dandi.nyummy.meal.domain.MealRecordRepository
import com.dandi.nyummy.meal.domain.SubmitMealUseCase
import com.dandi.nyummy.meal.domain.SubmitTutorialMealUseCase
import com.dandi.nyummy.meal.entity.CreatedMealVO
import com.dandi.nyummy.meal.entity.FoundFoodVO
import com.dandi.nyummy.meal.entity.MealRecognition
import com.dandi.nyummy.meal.entity.MealImageUploadVO
import com.dandi.nyummy.meal.entity.MealPhotoSource
import com.dandi.nyummy.meal.entity.RewardBoxGrade
import com.dandi.nyummy.room.domain.GetRoomBackgroundUseCase
import com.dandi.nyummy.room.domain.RoomRepository
import com.dandi.nyummy.room.entity.OwnedRoomItemPageVO
import com.dandi.nyummy.room.entity.RoomItemCategory
import com.dandi.nyummy.room.entity.RoomPlacementVO
import com.dandi.nyummy.room.entity.RoomVO
import com.dandi.nyummy.tti.TTIHelper
import com.dandi.nyummy.tti.TTIMetaData
import com.dandi.nyummy.tti.TTIPage
import com.dandi.nyummy.tti.TimelineCategory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import java.time.LocalDateTime
import kotlin.reflect.KClass

@OptIn(ExperimentalCoroutinesApi::class)
class MealRecordViewModelTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()
    private val mealRepository = FakeMealRecordRepository()
    private val foodRepository = FakeMealFoodRepository()
    private val navigationHelper = RecordingNavigationHelper()
    private val messageHelper = RecordingMessageHelper()
    private val roomRepository = FakeRoomRepository()
    private val analytics = RecordingAnalyticsHelper()
    private val tutorialHelper = FakeTutorialHelper()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `기록이 접수되면 상자 등급이 연출 상태에 실린다`() = runTest(testDispatcher) {
        mealRepository.created = foundMeal(RewardBoxGrade.GOLD)
        val viewModel = createViewModel()

        submit(viewModel)

        val ceremony = viewModel.ceremony()
        assertEquals(MealSubmitStatus.Accepted(RewardBoxGrade.GOLD), ceremony.submit)
        assertTrue(viewModel.uiState.value.isSubmitSucceeded)
    }

    @Test
    fun `제출에 실패하면 연출을 멈추고 곧장 홈으로 간다`() = runTest(testDispatcher) {
        mealRepository.createError = IOException("network")
        val viewModel = createViewModel()

        submit(viewModel)

        val state = viewModel.uiState.value
        assertEquals(MealSubmitStatus.Failed, viewModel.ceremony().submit)
        assertTrue(state.isFinishing)
        assertEquals(BACK_TO_HOME, navigationHelper.calls)
    }

    @Test
    fun `실패한 뒤 닫기를 눌러도 한 번만 홈으로 간다`() = runTest(testDispatcher) {
        mealRepository.createError = IOException("network")
        val viewModel = createViewModel()
        submit(viewModel)

        viewModel.onIntent(MealRecordIntent.ClickClose)
        viewModel.onIntent(MealRecordIntent.ClickDone)

        assertEquals(BACK_TO_HOME, navigationHelper.calls)
    }

    @Test
    fun `접수되기 전에는 닫기와 완료로 화면을 닫을 수 없다`() = runTest(testDispatcher) {
        mealRepository.createGate = CompletableDeferred()
        val viewModel = createViewModel()
        submit(viewModel)

        viewModel.onIntent(MealRecordIntent.ClickClose)
        viewModel.onIntent(MealRecordIntent.ClickDone)

        assertTrue(navigationHelper.calls.isEmpty())
        assertFalse(viewModel.uiState.value.isFinishing)
    }

    @Test
    fun `완료를 여러 번 눌러도 한 번만 홈으로 간다`() = runTest(testDispatcher) {
        val viewModel = createViewModel()
        submit(viewModel)

        viewModel.onIntent(MealRecordIntent.ClickDone)
        viewModel.onIntent(MealRecordIntent.ClickDone)
        viewModel.onIntent(MealRecordIntent.ClickClose)

        assertEquals(BACK_TO_HOME, navigationHelper.calls)
    }

    @Test
    fun `찍기 전에 닫으면 홈이 아니라 열었던 화면으로 돌아간다`() = runTest(testDispatcher) {
        val viewModel = createViewModel()

        viewModel.onIntent(MealRecordIntent.ClickClose)

        assertEquals(listOf("back"), navigationHelper.calls)
    }

    @Test
    fun `사진을 확인하다 닫으면 사진을 지우고 열었던 화면으로 돌아간다`() = runTest(testDispatcher) {
        val photo = tempFolder.newFile("captured.jpeg")
        val viewModel = createViewModel()
        capture(viewModel, photo.absolutePath)

        viewModel.onIntent(MealRecordIntent.ClickClose)

        assertFalse(photo.exists())
        assertEquals(listOf("back"), navigationHelper.calls)
    }

    @Test
    fun `음식을 찾으면 찾은 음식을 모두 체크한 고르기 화면으로 간다`() = runTest(testDispatcher) {
        mealRepository.created = foundMeal(RewardBoxGrade.SILVER)
        val viewModel = createViewModel()

        submitPhoto(viewModel)

        val pick = viewModel.foodPick()
        assertEquals(MEAL_ID, pick.mealId)
        assertEquals(RewardBoxGrade.SILVER, pick.rewardBoxGrade)
        assertEquals(listOf("밥", "된장찌개", "배추김치"), pick.draft.lines.map { it.name })
        assertEquals(3, pick.draft.checkedCount)
        assertFalse(viewModel.uiState.value.isSubmitSucceeded)
    }

    @Test
    fun `응답을 기다리는 장면에서 음식을 찾으면 고르기 화면으로 간다`() = runTest(testDispatcher) {
        val gate = CompletableDeferred<Unit>().also { mealRepository.createGate = it }
        val viewModel = createViewModel()
        submitPhoto(viewModel)

        viewModel.finishStage(MealCeremonyStage.Serving)
        assertEquals(MealCeremonyStage.Waiting, viewModel.ceremony().stage)

        gate.complete(Unit)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.phase is MealCameraPhase.FoodPick)
    }

    @Test
    fun `응답이 빨리 와도 3초를 기다린 뒤 인식 결과를 반영한다`() = runTest(testDispatcher) {
        val viewModel = createViewModel()
        capture(viewModel)

        viewModel.onIntent(MealRecordIntent.ClickSubmit)
        advanceTimeBy(2_900L)

        assertEquals(MealSubmitStatus.Uploading, viewModel.ceremony().submit)

        advanceTimeBy(200L)

        assertTrue(viewModel.uiState.value.phase is MealCameraPhase.FoodPick)
    }

    @Test
    fun `음식을 가져가면 체크한 음식만 보내고 띠욧부터 연출을 잇는다`() = runTest(testDispatcher) {
        mealRepository.created = foundMeal(RewardBoxGrade.GOLD)
        val viewModel = createViewModel()
        submitPhoto(viewModel)
        viewModel.onIntent(MealRecordIntent.ToggleFood(3))

        viewModel.onIntent(MealRecordIntent.ClickTakeFoods)
        advanceUntilIdle()

        assertEquals(listOf(MEAL_ID to FoundFoods.take(2)), foodRepository.submitted)
        val ceremony = viewModel.ceremony()
        // 사진 카드가 올라오고 기다리는 장면은 이미 봤다.
        assertEquals(MealCeremonyStage.Reaction, ceremony.stage)
        assertEquals(MealSubmitStatus.Accepted(RewardBoxGrade.GOLD), ceremony.submit)
        assertTrue(viewModel.uiState.value.isSubmitSucceeded)
        assertTrue(navigationHelper.calls.isEmpty())
    }

    @Test
    fun `서버가 고른 컷신 id면 그 컷신을 튼다`() = runTest(testDispatcher) {
        foodRepository.claimCutscene = MealCutsceneResultVO(cutsceneId = 45)
        val viewModel = createViewModel()
        submitPhoto(viewModel)

        viewModel.onIntent(MealRecordIntent.ClickTakeFoods)
        advanceUntilIdle()

        assertEquals(MealCutscene.ConvenienceStore, viewModel.ceremony().cutscene)
        assertEquals(MealCeremonyStage.Reaction, viewModel.ceremony().stage)
    }

    @Test
    fun `서버가 앱이 모르는 컷신 id를 고르면 다른 편을 틀지 않고 리액션을 건너뛴다`() = runTest(testDispatcher) {
        foodRepository.claimCutscene = MealCutsceneResultVO(cutsceneId = 999)
        val viewModel = createViewModel()
        submitPhoto(viewModel)

        viewModel.onIntent(MealRecordIntent.ClickTakeFoods)
        advanceUntilIdle()

        assertEquals(null, viewModel.ceremony().cutscene)
        assertEquals(MealCeremonyStage.Ate, viewModel.ceremony().stage)
        assertTrue(viewModel.uiState.value.isSubmitSucceeded)
    }

    @Test
    fun `서버가 숫자 컷신 id를 주지 않으면 앱이 고르지 않고 리액션을 건너뛴다`() = runTest(testDispatcher) {
        foodRepository.claimCutscene = null
        val viewModel = createViewModel()
        submitPhoto(viewModel)

        viewModel.onIntent(MealRecordIntent.ClickTakeFoods)
        advanceUntilIdle()

        assertEquals(null, viewModel.ceremony().cutscene)
        assertEquals(MealCeremonyStage.Ate, viewModel.ceremony().stage)
    }

    @Test
    fun `도감 스위치가 꺼졌으면 컷신 받기를 부르지 않고 앱이 고른 컷신을 튼다`() = runTest(testDispatcher) {
        val viewModel = createViewModel(collectionEnabled = false)
        submitPhoto(viewModel)

        viewModel.onIntent(MealRecordIntent.ClickTakeFoods)
        advanceUntilIdle()

        assertEquals(1, foodRepository.submitted.size)
        assertTrue(foodRepository.claimed.isEmpty())
        assertTrue(viewModel.ceremony().cutscene != null)
        assertEquals(MealCeremonyStage.Reaction, viewModel.ceremony().stage)
        assertTrue(analytics.events.filterIsInstance<AnalyticsEvent.CutsceneClaim>().isEmpty())
    }

    @Test
    fun `가져가기 진행 표시는 도감 스위치가 켜졌을 때만 둔다`() = runTest(testDispatcher) {
        assertTrue(createViewModel(collectionEnabled = true).uiState.value.showsSubmittingProgress)
        assertFalse(createViewModel(collectionEnabled = false).uiState.value.showsSubmittingProgress)
    }

    @Test
    fun `도감 스위치가 꺼졌으면 튜토리얼 식사 뒤에도 앱이 고른 컷신을 튼다`() = runTest(testDispatcher) {
        tutorialHelper.mealRequired = true
        val viewModel = createViewModel(collectionEnabled = false)
        advanceUntilIdle()

        viewModel.onIntent(MealRecordIntent.ClickSubmit)
        advanceUntilIdle()

        assertTrue(viewModel.ceremony().cutscene != null)
        assertTrue(foodRepository.claimed.isEmpty())
    }

    @Test
    fun `음식 목록을 보낸 뒤에 그 식사의 컷신을 받는다`() = runTest(testDispatcher) {
        val viewModel = createViewModel()
        submitPhoto(viewModel)

        viewModel.onIntent(MealRecordIntent.ClickTakeFoods)
        advanceUntilIdle()

        assertEquals(1, foodRepository.submitted.size)
        assertEquals(listOf(foodRepository.submitted.single().first), foodRepository.claimed)
        assertEquals(
            listOf("record" to "success"),
            analytics.events.filterIsInstance<AnalyticsEvent.CutsceneClaim>().map { it.params["source"] to it.params["result"] },
        )
    }

    @Test
    fun `받기가 5초를 넘기면 안내 없이 컷신 없이 넘어가고 시간 초과로 남긴다`() = runTest(testDispatcher) {
        foodRepository.claimGate = CompletableDeferred()
        val viewModel = createViewModel()
        submitPhoto(viewModel)

        viewModel.onIntent(MealRecordIntent.ClickTakeFoods)
        advanceUntilIdle()

        assertEquals(null, viewModel.ceremony().cutscene)
        assertEquals(MealCeremonyStage.Ate, viewModel.ceremony().stage)
        assertTrue(messageHelper.snackBars.isEmpty())
        assertEquals(
            listOf("timeout"),
            analytics.events.filterIsInstance<AnalyticsEvent.CutsceneClaim>().map { it.params["result"] },
        )
    }

    @Test
    fun `음식 목록 보내기가 실패하면 받기를 부르지 않는다`() = runTest(testDispatcher) {
        foodRepository.submitError = IOException()
        val viewModel = createViewModel()
        submitPhoto(viewModel)

        viewModel.onIntent(MealRecordIntent.ClickTakeFoods)
        advanceUntilIdle()

        assertTrue(foodRepository.claimed.isEmpty())
    }

    @Test
    fun `처음 얻은 컷신이면 연출을 마친 뒤 홈 대신 새 컷신 획득 화면으로 간다`() = runTest(testDispatcher) {
        mealRepository.created = foundMeal(RewardBoxGrade.NONE)
        foodRepository.claimCutscene = MealCutsceneResultVO(
            cutsceneId = 45,
            bundleId = "LATE_NIGHT",
            isFirst = true,
            bundleCollectedCount = 2,
            bundleTotalCount = 10,
        )
        val viewModel = createViewModel()
        submitPhoto(viewModel)
        viewModel.onIntent(MealRecordIntent.ClickTakeFoods)
        advanceUntilIdle()

        viewModel.onIntent(MealRecordIntent.ClickDone)

        assertEquals(listOf("back", "to:${CollectionAcquiredPage.PATH}"), navigationHelper.calls)
        assertEquals(1, analytics.events.count { it is AnalyticsEvent.CutsceneAcquired })
    }

    @Test
    fun `이미 얻은 컷신이면 연출을 마친 뒤 홈으로 간다`() = runTest(testDispatcher) {
        mealRepository.created = foundMeal(RewardBoxGrade.NONE)
        foodRepository.claimCutscene = MealCutsceneResultVO(cutsceneId = 45, bundleId = "LATE_NIGHT", isFirst = false)
        val viewModel = createViewModel()
        submitPhoto(viewModel)
        viewModel.onIntent(MealRecordIntent.ClickTakeFoods)
        advanceUntilIdle()

        viewModel.onIntent(MealRecordIntent.ClickDone)

        assertEquals(BACK_TO_HOME, navigationHelper.calls)
    }

    @Test
    fun `처음 얻은 컷신이면 연출 중에 닫아도 새 컷신 획득 화면으로 간다`() = runTest(testDispatcher) {
        mealRepository.created = foundMeal(RewardBoxGrade.NONE)
        foodRepository.claimCutscene = MealCutsceneResultVO(cutsceneId = 45, bundleId = "LATE_NIGHT", isFirst = true)
        val viewModel = createViewModel()
        submitPhoto(viewModel)
        viewModel.onIntent(MealRecordIntent.ClickTakeFoods)
        advanceUntilIdle()

        viewModel.onIntent(MealRecordIntent.ClickClose)

        assertEquals(listOf("back", "to:${CollectionAcquiredPage.PATH}"), navigationHelper.calls)
    }

    @Test
    fun `켰다가 끈 뒤 되살아난 연출은 처음 얻은 컷신이어도 홈으로 간다`() = runTest(testDispatcher) {
        mealRepository.created = foundMeal(RewardBoxGrade.NONE)
        foodRepository.claimCutscene = MealCutsceneResultVO(cutsceneId = 45, bundleId = "LATE_NIGHT", isFirst = true)
        val savedState = SavedStateHandle()
        val before = createViewModel(savedState = savedState, collectionEnabled = true)
        submitPhoto(before)
        before.onIntent(MealRecordIntent.ClickTakeFoods)
        advanceUntilIdle()

        // 시스템이 앱을 종료했고, 돌아왔을 때는 스위치가 꺼져 있다.
        val restored = createViewModel(savedState = savedState, collectionEnabled = false)
        advanceUntilIdle()
        navigationHelper.calls.clear()
        restored.onIntent(MealRecordIntent.ClickClose)

        assertEquals(BACK_TO_HOME, navigationHelper.calls)
    }

    @Test
    fun `이미 얻은 컷신이면 연출 중에 닫으면 홈으로 간다`() = runTest(testDispatcher) {
        mealRepository.created = foundMeal(RewardBoxGrade.NONE)
        foodRepository.claimCutscene = MealCutsceneResultVO(cutsceneId = 45, bundleId = "LATE_NIGHT", isFirst = false)
        val viewModel = createViewModel()
        submitPhoto(viewModel)
        viewModel.onIntent(MealRecordIntent.ClickTakeFoods)
        advanceUntilIdle()

        viewModel.onIntent(MealRecordIntent.ClickClose)

        assertEquals(BACK_TO_HOME, navigationHelper.calls)
    }

    @Test
    fun `앱이 모르는 컷신을 처음 얻었으면 획득 화면 없이 홈으로 간다`() = runTest(testDispatcher) {
        mealRepository.created = foundMeal(RewardBoxGrade.NONE)
        foodRepository.claimCutscene = MealCutsceneResultVO(cutsceneId = 60, bundleId = "SEASON", isFirst = true)
        val viewModel = createViewModel()
        submitPhoto(viewModel)
        viewModel.onIntent(MealRecordIntent.ClickTakeFoods)
        advanceUntilIdle()

        viewModel.onIntent(MealRecordIntent.ClickDone)

        assertEquals(BACK_TO_HOME, navigationHelper.calls)
    }

    @Test
    fun `이름으로 추가한 음식도 같이 가져간다`() = runTest(testDispatcher) {
        val viewModel = createViewModel()
        submitPhoto(viewModel)
        viewModel.onIntent(MealRecordIntent.OpenFoodNameInput)
        viewModel.onIntent(MealRecordIntent.ChangeFoodNameInput("김밥"))
        viewModel.onIntent(MealRecordIntent.ConfirmFoodNameInput)

        viewModel.onIntent(MealRecordIntent.ClickTakeFoods)
        advanceUntilIdle()

        assertEquals(FoundFoods + FoundFoodVO(name = "김밥"), foodRepository.submitted.single().second)
    }

    @Test
    fun `가져간 뒤에는 띠욧, 먹었어요, 상자 순서로 이어지고 끝나면 홈으로 간다`() = runTest(testDispatcher) {
        mealRepository.created = foundMeal(RewardBoxGrade.SILVER)
        val viewModel = createViewModel()
        submit(viewModel)

        viewModel.finishStage(MealCeremonyStage.Reaction)
        assertEquals(MealCeremonyStage.Ate, viewModel.ceremony().stage)
        viewModel.finishStage(MealCeremonyStage.Ate)
        assertEquals(MealCeremonyStage.BoxReveal, viewModel.ceremony().stage)
        viewModel.finishStage(MealCeremonyStage.BoxReveal)
        viewModel.finishStage(MealCeremonyStage.BoxSend)

        assertEquals(BACK_TO_HOME, navigationHelper.calls)
    }

    @Test
    fun `하나도 고르지 않으면 가져갈 수 없다`() = runTest(testDispatcher) {
        val viewModel = createViewModel()
        submitPhoto(viewModel)
        (1..3).forEach { viewModel.onIntent(MealRecordIntent.ToggleFood(it)) }

        viewModel.onIntent(MealRecordIntent.ClickTakeFoods)
        advanceUntilIdle()

        assertTrue(foodRepository.submitted.isEmpty())
        assertTrue(viewModel.uiState.value.phase is MealCameraPhase.FoodPick)
    }

    @Test
    fun `가져가는 사이 서버가 계산을 시작했으면 연출 없이 홈으로 간다`() = runTest(testDispatcher) {
        foodRepository.submitError = httpException(409, MealErrorType.MEAL_FOODS_NOT_UPDATABLE.type)
        val viewModel = createViewModel()
        submitPhoto(viewModel)

        viewModel.onIntent(MealRecordIntent.ClickTakeFoods)
        advanceUntilIdle()

        assertEquals(BACK_TO_HOME, navigationHelper.calls)
        assertTrue(viewModel.uiState.value.phase is MealCameraPhase.FoodPick)
    }

    @Test
    fun `음식을 보내지 못하면 고르기 화면에 머물고 다시 가져갈 수 있다`() = runTest(testDispatcher) {
        foodRepository.submitError = IOException("network")
        val viewModel = createViewModel()
        submitPhoto(viewModel)

        viewModel.onIntent(MealRecordIntent.ClickTakeFoods)
        advanceUntilIdle()

        assertFalse(viewModel.foodPick().isBusy)
        assertTrue(navigationHelper.calls.isEmpty())

        foodRepository.submitError = null
        viewModel.onIntent(MealRecordIntent.ClickTakeFoods)
        advanceUntilIdle()

        assertEquals(MealCeremonyStage.Reaction, viewModel.ceremony().stage)
    }

    @Test
    fun `음식을 보내는 중에는 고치거나 다시 보내거나 닫을 수 없다`() = runTest(testDispatcher) {
        foodRepository.submitGate = CompletableDeferred()
        val viewModel = createViewModel()
        submitPhoto(viewModel)
        viewModel.onIntent(MealRecordIntent.ClickTakeFoods)
        advanceUntilIdle()

        viewModel.onIntent(MealRecordIntent.ToggleFood(1))
        viewModel.onIntent(MealRecordIntent.ClickTakeFoods)
        viewModel.onIntent(MealRecordIntent.ClickClose)
        advanceUntilIdle()

        assertTrue(viewModel.foodPick().isBusy)
        assertEquals(3, viewModel.foodPick().draft.checkedCount)
        assertTrue(foodRepository.canceled.isEmpty())
        assertTrue(navigationHelper.calls.isEmpty())
    }

    @Test
    fun `고르기 화면에서 닫으면 기록을 취소하고 연출 없이 홈으로 간다`() = runTest(testDispatcher) {
        val photo = tempFolder.newFile("meal.jpeg")
        val viewModel = createViewModel()
        capture(viewModel, photo.absolutePath)
        viewModel.onIntent(MealRecordIntent.ClickSubmit)
        advanceUntilIdle()

        viewModel.onIntent(MealRecordIntent.ClickClose)
        advanceUntilIdle()

        assertEquals(listOf(MEAL_ID), foodRepository.canceled)
        assertEquals(BACK_TO_HOME, navigationHelper.calls)
        assertTrue(foodRepository.submitted.isEmpty())
        assertFalse(photo.exists())
    }

    @Test
    fun `기록을 취소하지 못해도 홈으로 간다`() = runTest(testDispatcher) {
        foodRepository.cancelError = IOException("network")
        val viewModel = createViewModel()
        submitPhoto(viewModel)

        viewModel.onIntent(MealRecordIntent.ClickClose)
        advanceUntilIdle()

        assertEquals(BACK_TO_HOME, navigationHelper.calls)
    }

    @Test
    fun `음식이 아니면 연출 없이 음식 아님 화면으로 간다`() = runTest(testDispatcher) {
        mealRepository.created = CreatedMealVO(mealId = MEAL_ID, recognition = MealRecognition.NOT_FOOD, rewardBoxGrade = RewardBoxGrade.BRONZE)
        val viewModel = createViewModel()

        submitPhoto(viewModel)

        assertTrue(viewModel.uiState.value.phase is MealCameraPhase.NotFood)
        assertFalse(viewModel.uiState.value.isSubmitSucceeded)
        assertTrue(navigationHelper.calls.isEmpty())
    }

    @Test
    fun `음식 아님 화면에서 다시 찍기를 누르면 사진을 버리고 촬영으로 돌아간다`() = runTest(testDispatcher) {
        mealRepository.created = CreatedMealVO(mealId = MEAL_ID, recognition = MealRecognition.NOT_FOOD)
        val photo = tempFolder.newFile("meal.jpeg")
        val viewModel = createViewModel()
        capture(viewModel, photo.absolutePath)
        viewModel.onIntent(MealRecordIntent.ClickSubmit)
        advanceUntilIdle()

        viewModel.onIntent(MealRecordIntent.ClickRetakeNotFood)

        assertEquals(MealCameraPhase.Preview, viewModel.uiState.value.phase)
        assertFalse(photo.exists())
        assertTrue(navigationHelper.calls.isEmpty())
        // 실패한 기록은 지우지 않는다. 기록 탭에 실패 카드로 남는다.
        assertTrue(foodRepository.canceled.isEmpty())
    }

    @Test
    fun `음식 아님 화면에서 홈으로나 닫기를 누르면 홈으로 간다`() = runTest(testDispatcher) {
        mealRepository.created = CreatedMealVO(mealId = MEAL_ID, recognition = MealRecognition.NOT_FOOD)
        val viewModel = createViewModel()
        submitPhoto(viewModel)

        viewModel.onIntent(MealRecordIntent.ClickGoHome)
        viewModel.onIntent(MealRecordIntent.ClickClose)

        assertEquals(BACK_TO_HOME, navigationHelper.calls)
    }

    @Test
    fun `인식이 늦어지면 홈에서 기다리라는 안내로 가고 홈으로를 누르면 홈으로 간다`() = runTest(testDispatcher) {
        mealRepository.created = CreatedMealVO(mealId = MEAL_ID, recognition = MealRecognition.RECOGNIZING, rewardBoxGrade = RewardBoxGrade.GOLD)
        val viewModel = createViewModel()

        submitPhoto(viewModel)

        assertTrue(viewModel.uiState.value.phase is MealCameraPhase.SlowNotice)

        viewModel.onIntent(MealRecordIntent.ClickGoHome)

        assertEquals(BACK_TO_HOME, navigationHelper.calls)
    }

    @Test
    fun `음식을 찾았다면서 목록이 비었으면 홈에서 기다리게 한다`() = runTest(testDispatcher) {
        mealRepository.created = CreatedMealVO(mealId = MEAL_ID, recognition = MealRecognition.CONFIRMING)
        val viewModel = createViewModel()

        submitPhoto(viewModel)

        assertTrue(viewModel.uiState.value.phase is MealCameraPhase.SlowNotice)
    }

    @Test
    fun `고르기 화면에서 앱이 종료됐다 돌아오면 되살리지 않고 기록됐다고 알린 뒤 홈으로 간다`() = runTest(testDispatcher) {
        val photo = tempFolder.newFile("meal.jpeg")
        val savedState = SavedStateHandle()
        val beforeKill = createViewModel(savedState = savedState)
        capture(beforeKill, photo.absolutePath)
        beforeKill.onIntent(MealRecordIntent.ClickSubmit)
        advanceUntilIdle()
        assertTrue(beforeKill.uiState.value.phase is MealCameraPhase.FoodPick)

        createViewModel(savedState = savedState.afterProcessDeath())

        assertEquals(BACK_TO_HOME, navigationHelper.calls)
        assertEquals(listOf(R.string.meal_record_recorded_check_history), messageHelper.snackBarRes)
        assertFalse(photo.exists())
        assertEquals(1, mealRepository.createCount)
        // 고르던 기록을 취소하지 않는다. 서버가 찾은 음식 전부로 계산한다.
        assertTrue(foodRepository.canceled.isEmpty())
    }

    @Test
    fun `음식 아님 화면에서 앱이 종료됐다 돌아와도 다시 기록하지 않고 홈으로 간다`() = runTest(testDispatcher) {
        mealRepository.created = CreatedMealVO(mealId = MEAL_ID, recognition = MealRecognition.NOT_FOOD)
        val savedState = SavedStateHandle()
        submitPhoto(createViewModel(savedState = savedState))

        createViewModel(savedState = savedState.afterProcessDeath())

        assertEquals(BACK_TO_HOME, navigationHelper.calls)
        assertEquals(listOf(R.string.meal_record_recorded_check_history), messageHelper.snackBarRes)
        assertEquals(1, mealRepository.createCount)
    }

    @Test
    fun `상자가 없는 기록은 먹었어요에서 끝 장면으로 가고 완료를 기다린다`() = runTest(testDispatcher) {
        mealRepository.created = foundMeal(RewardBoxGrade.NONE)
        val viewModel = createViewModel()
        submit(viewModel)

        viewModel.finishStage(MealCeremonyStage.Serving)
        viewModel.finishStage(MealCeremonyStage.Reaction)
        viewModel.finishStage(MealCeremonyStage.Ate)
        viewModel.finishStage(MealCeremonyStage.Finished)

        assertEquals(MealCeremonyStage.Finished, viewModel.ceremony().stage)
        assertTrue(navigationHelper.calls.isEmpty())
    }

    @Test
    fun `상자를 보내면 상자가 우편함에 들어간 뒤 곧장 홈으로 간다`() = runTest(testDispatcher) {
        mealRepository.created = foundMeal(RewardBoxGrade.SILVER)
        val viewModel = createViewModel()
        submit(viewModel)

        listOf(
            MealCeremonyStage.Serving,
            MealCeremonyStage.Reaction,
            MealCeremonyStage.Ate,
            MealCeremonyStage.BoxReveal,
        ).forEach { viewModel.finishStage(it) }
        assertEquals(MealCeremonyStage.BoxSend, viewModel.ceremony().stage)
        assertTrue(navigationHelper.calls.isEmpty())

        viewModel.finishStage(MealCeremonyStage.BoxSend)

        assertEquals(BACK_TO_HOME, navigationHelper.calls)
    }

    @Test
    fun `이미 지난 장면의 끝 알림이 늦게 오면 무시한다`() = runTest(testDispatcher) {
        val viewModel = createViewModel()
        submit(viewModel)
        viewModel.finishStage(MealCeremonyStage.Serving)
        viewModel.finishStage(MealCeremonyStage.Reaction)

        // 화면이 다시 만들어지며 앞 장면을 다시 재생하다 끝났다고 알려 온 경우
        viewModel.finishStage(MealCeremonyStage.Serving)

        assertEquals(MealCeremonyStage.Ate, viewModel.ceremony().stage)
    }

    @Test
    fun `띠욧에서 건너뛰면 컷신만 건너뛰고 먹었어요로 간다`() = runTest(testDispatcher) {
        val viewModel = createViewModel()
        submit(viewModel)
        viewModel.finishStage(MealCeremonyStage.Serving)

        viewModel.onIntent(MealRecordIntent.ClickSkipCeremony)

        assertEquals(MealCeremonyStage.Ate, viewModel.ceremony().stage)
        assertTrue(navigationHelper.calls.isEmpty())
    }

    @Test
    fun `상자를 보내는 기록은 건너뛰어도 상자 연출은 그대로 보여 준다`() = runTest(testDispatcher) {
        mealRepository.created = foundMeal(RewardBoxGrade.BRONZE)
        val viewModel = createViewModel()
        submit(viewModel)
        viewModel.finishStage(MealCeremonyStage.Serving)

        viewModel.onIntent(MealRecordIntent.ClickSkipCeremony)
        // 먹었어요와 상자 장면에서는 건너뛰기가 먹지 않는다.
        viewModel.onIntent(MealRecordIntent.ClickSkipCeremony)
        assertEquals(MealCeremonyStage.Ate, viewModel.ceremony().stage)
        viewModel.finishStage(MealCeremonyStage.Ate)
        viewModel.onIntent(MealRecordIntent.ClickSkipCeremony)

        assertEquals(MealCeremonyStage.BoxReveal, viewModel.ceremony().stage)
        assertTrue(navigationHelper.calls.isEmpty())
    }

    @Test
    fun `접수 전에는 건너뛸 수 없다`() = runTest(testDispatcher) {
        mealRepository.createGate = CompletableDeferred()
        val viewModel = createViewModel()
        submit(viewModel)
        viewModel.finishStage(MealCeremonyStage.Serving)

        viewModel.onIntent(MealRecordIntent.ClickSkipCeremony)

        assertEquals(MealCeremonyStage.Waiting, viewModel.ceremony().stage)
    }

    @Test
    fun `셔터를 누르지 않았는데 온 촬영 결과는 버리고 파일을 지운다`() = runTest(testDispatcher) {
        val stray = tempFolder.newFile("stray.jpeg")
        val viewModel = createViewModel()

        viewModel.onIntent(MealRecordIntent.PhotoCaptured(stray.absolutePath))

        assertEquals(MealCameraPhase.Preview, viewModel.uiState.value.phase)
        assertFalse(stray.exists())
    }

    @Test
    fun `한 번의 셔터에 결과가 두 번 오면 처음 것만 쓰고 나중 파일은 지운다`() = runTest(testDispatcher) {
        val first = tempFolder.newFile("first.jpeg")
        val second = tempFolder.newFile("second.jpeg")
        val viewModel = createViewModel()

        capture(viewModel, first.absolutePath)
        viewModel.onIntent(MealRecordIntent.PhotoCaptured(second.absolutePath))

        assertEquals(MealCameraPhase.Captured(first.absolutePath, MealPhotoSource.CAMERA), viewModel.uiState.value.phase)
        assertFalse(second.exists())
    }

    @Test
    fun `사진 확인 중 앱이 종료됐다 돌아오면 그 사진으로 확인 단계를 되살린다`() = runTest(testDispatcher) {
        val photo = tempFolder.newFile("meal.jpeg")
        val savedState = SavedStateHandle()
        val beforeKill = createViewModel(savedState = savedState)
        capture(beforeKill, photo.absolutePath)
        advanceUntilIdle()
        analytics.events.clear()

        val restored = createViewModel(savedState = savedState.afterProcessDeath())

        assertEquals(MealCameraPhase.Captured(photo.absolutePath, MealPhotoSource.CAMERA), restored.uiState.value.phase)
        assertTrue(mealEvents().none { it.name == "meal_record_open" })
    }

    @Test
    fun `되살릴 사진이 캐시에서 지워졌으면 다시 찍게 한다`() = runTest(testDispatcher) {
        val photo = tempFolder.newFile("meal.jpeg")
        val savedState = SavedStateHandle()
        capture(createViewModel(savedState = savedState), photo.absolutePath)
        advanceUntilIdle()
        photo.delete()

        val restored = createViewModel(savedState = savedState.afterProcessDeath())

        assertEquals(MealCameraPhase.Preview, restored.uiState.value.phase)
    }

    @Test
    fun `접수된 뒤 앱이 종료됐다 돌아오면 다시 기록하지 않고 연출 끝 장면을 보여 준다`() = runTest(testDispatcher) {
        mealRepository.created = foundMeal(RewardBoxGrade.SILVER)
        val savedState = SavedStateHandle()
        submit(createViewModel(savedState = savedState))

        val restored = createViewModel(savedState = savedState.afterProcessDeath())

        val ceremony = restored.ceremony()
        assertEquals(MealSubmitStatus.Accepted(RewardBoxGrade.SILVER), ceremony.submit)
        assertEquals(MealCeremonyStage.Finished, ceremony.stage)
        assertTrue(navigationHelper.calls.isEmpty())
        assertEquals(1, mealRepository.createCount)
    }

    @Test
    fun `접수 결과를 받기 전에 앱이 종료됐다 돌아오면 기록 탭에서 확인하라고 안내하고 홈으로 간다`() = runTest(testDispatcher) {
        mealRepository.createGate = CompletableDeferred()
        val photo = tempFolder.newFile("meal.jpeg")
        val savedState = SavedStateHandle()
        val beforeKill = createViewModel(savedState = savedState)
        capture(beforeKill, photo.absolutePath)
        beforeKill.onIntent(MealRecordIntent.ClickSubmit)
        advanceUntilIdle()

        createViewModel(savedState = savedState.afterProcessDeath())

        assertEquals(BACK_TO_HOME, navigationHelper.calls)
        assertEquals(listOf(R.string.meal_record_submit_interrupted), messageHelper.snackBarRes)
        assertFalse(photo.exists())
        assertEquals(1, mealRepository.createCount)
    }

    @Test
    fun `앱이 종료됐다 돌아오면 카메라 권한은 저장해 두지 않고 다시 확인한다`() = runTest(testDispatcher) {
        val photo = tempFolder.newFile("meal.jpeg")
        val savedState = SavedStateHandle()
        val beforeKill = createViewModel(savedState = savedState)
        capture(beforeKill, photo.absolutePath)
        advanceUntilIdle()
        assertEquals(MealCameraPermission.Granted, beforeKill.uiState.value.cameraPermission)

        val restored = createViewModel(savedState = savedState.afterProcessDeath())

        assertEquals(MealCameraPermission.Requesting, restored.uiState.value.cameraPermission)
    }

    @Test
    fun `연출의 고양이방은 지금 마이룸에 깔린 배경으로 그린다`() = runTest(testDispatcher) {
        roomRepository.room = RoomVO(
            placements = listOf(
                RoomPlacementVO(roomItemId = 10, category = RoomItemCategory("BED"), itemId = 2),
                RoomPlacementVO(roomItemId = 11, category = RoomItemCategory.BACKGROUND, itemId = 7),
            ),
        )
        val viewModel = createViewModel()
        advanceUntilIdle()

        assertEquals(7L, viewModel.uiState.value.roomBackgroundItemId)
    }

    @Test
    fun `마이룸을 읽지 못하면 안내 없이 기본 빈 방으로 둔다`() = runTest(testDispatcher) {
        roomRepository.error = IOException("network")
        val viewModel = createViewModel()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.roomBackgroundItemId)
        assertTrue(navigationHelper.calls.isEmpty())
    }

    @Test
    fun `들어와서 찍고 내서 저장되면 퍼널을 차례로 남기고 걸린 초를 붙인다`() = runTest(testDispatcher) {
        val viewModel = createViewModel()

        submit(viewModel)
        clear(viewModel)

        assertEquals(
            listOf("meal_record_open", "meal_photo_ready", "meal_submit", "meal_submit_success"),
            mealEvents().map { it.name },
        )
        assertEquals("camera", mealEvents()[1].params["source"])
        val success = mealEvents().last()
        assertEquals("camera", success.params["source"])
        assertTrue(success.numberParams.getValue("duration_sec") >= 0)
    }

    @Test
    fun `저장하지 않고 떠나면 떠난 단계를 남긴다`() = runTest(testDispatcher) {
        val atCamera = createViewModel()
        clear(atCamera)
        val atConfirm = createViewModel()
        capture(atConfirm)
        clear(atConfirm)
        mealRepository.createError = IOException("network")
        val afterFailure = createViewModel()
        submit(afterFailure)
        clear(afterFailure)

        assertEquals(
            listOf("camera", "confirm", "failed"),
            mealEvents().filter { it.name == "meal_record_exit" }.map { it.params.getValue("stage") },
        )
    }

    @Test
    fun `다시 찍기를 남긴다`() = runTest(testDispatcher) {
        val viewModel = createViewModel()

        capture(viewModel)
        viewModel.onIntent(MealRecordIntent.ClickRetake)

        assertEquals(mapOf("source" to "camera"), mealEvents().single { it.name == "meal_retake" }.params)
    }

    @Test
    fun `튜토리얼이 아니면 카메라 미리보기에서 시작하고 권한을 물을 수 있다`() = runTest(testDispatcher) {
        val viewModel = createViewModel()
        assertFalse(viewModel.uiState.value.isTutorialChecked)

        advanceUntilIdle()

        assertEquals(MealCameraPhase.Preview, viewModel.uiState.value.phase)
        assertTrue(viewModel.uiState.value.isTutorialChecked)
    }

    @Test
    fun `튜토리얼이면 예시 사진 확인 단계에서 시작하고 다시 찍기는 무시한다`() = runTest(testDispatcher) {
        tutorialHelper.mealRequired = true
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onIntent(MealRecordIntent.ClickRetake)

        val phase = viewModel.uiState.value.phase
        assertTrue(phase.isTutorial)
        assertTrue(phase is MealCameraPhase.Captured)
    }

    @Test
    fun `튜토리얼에서 담기를 누르면 사진 없이 튜토리얼 식사로 기록하고 골드 상자로 연출을 이어 간다`() = runTest(testDispatcher) {
        tutorialHelper.mealRequired = true
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onIntent(MealRecordIntent.ClickSubmit)
        advanceUntilIdle()

        assertEquals(1, mealRepository.tutorialCount)
        assertEquals(0, mealRepository.createCount)
        assertEquals(MealSubmitStatus.Accepted(RewardBoxGrade.GOLD), viewModel.ceremony().submit)
        assertFalse(tutorialHelper.mealRequired)
        assertTrue(tutorialHelper.started)
    }

    @Test
    fun `튜토리얼 식사 뒤에는 무작위로 고르지 않고 늘 기본 띠욧을 튼다`() = runTest(testDispatcher) {
        tutorialHelper.mealRequired = true
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onIntent(MealRecordIntent.ClickSubmit)
        advanceUntilIdle()

        assertEquals(MealCutscene.Tiyot, viewModel.ceremony().cutscene)
        assertEquals(1, viewModel.ceremony().cutscene?.id)
    }

    @Test
    fun `튜토리얼 식사는 응답이 빨리 와도 3초를 기다린 뒤 접수 결과를 반영한다`() = runTest(testDispatcher) {
        tutorialHelper.mealRequired = true
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onIntent(MealRecordIntent.ClickSubmit)
        advanceTimeBy(2_900L)

        assertEquals(1, mealRepository.tutorialCount)
        assertEquals(MealSubmitStatus.Uploading, viewModel.ceremony().submit)

        advanceTimeBy(200L)

        assertEquals(MealSubmitStatus.Accepted(RewardBoxGrade.GOLD), viewModel.ceremony().submit)
    }

    @Test
    fun `이미 튜토리얼 식사를 했다고 하면 연출 없이 홈으로 간다`() = runTest(testDispatcher) {
        tutorialHelper.mealRequired = true
        mealRepository.tutorialError = HttpResponseException(
            status = HttpResponseStatus.create(409),
            rawCode = 409,
            errorRequestUrl = "https://test/api/v1/meals/tutorial",
            cause = Throwable("api.meal.tutorialAlreadyCompleted"),
        )
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onIntent(MealRecordIntent.ClickSubmit)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isSubmitSucceeded)
        assertEquals(BACK_TO_HOME, navigationHelper.calls)
        assertFalse(tutorialHelper.mealRequired)
    }

    @Test
    fun `튜토리얼 확인 단계는 앱이 종료됐다 돌아와도 예시 사진으로 되살아난다`() = runTest(testDispatcher) {
        tutorialHelper.mealRequired = true
        val savedState = SavedStateHandle()
        createViewModel(savedState = savedState)
        advanceUntilIdle()

        val restored = createViewModel(savedState = savedState.afterProcessDeath())

        assertTrue(restored.uiState.value.phase.isTutorial)
        assertTrue(restored.uiState.value.isTutorialChecked)
    }

    @Test
    fun `튜토리얼에서 건너뛰기를 누르면 남은 안내와 함께 확인을 띄우고 계속 배우면 닫는다`() = runTest(testDispatcher) {
        tutorialHelper.mealRequired = true
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onIntent(MealRecordIntent.TutorialSkip)

        assertEquals(
            listOf(
                NyummyTutorialLesson.RecordMeal,
                NyummyTutorialLesson.OpenBox,
                NyummyTutorialLesson.DecorateRoom,
                NyummyTutorialLesson.CatHealth,
            ),
            viewModel.uiState.value.tutorialSkipConfirm,
        )

        viewModel.onIntent(MealRecordIntent.TutorialSkipCancelled)

        assertNull(viewModel.uiState.value.tutorialSkipConfirm)
        assertTrue(viewModel.uiState.value.phase.isTutorial)
    }

    @Test
    fun `튜토리얼에서 건너뛰기를 확정하면 튜토리얼 식사를 대신 기록하고 건강 이야기만 남긴 채 홈으로 간다`() = runTest(testDispatcher) {
        tutorialHelper.mealRequired = true
        val viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.onIntent(MealRecordIntent.TutorialSkip)

        viewModel.onIntent(MealRecordIntent.TutorialSkipConfirmed)
        advanceUntilIdle()

        assertEquals(1, mealRepository.tutorialCount)
        assertTrue(tutorialHelper.skipped)
        assertTrue(viewModel.uiState.value.phase is MealCameraPhase.Captured)
        assertEquals(BACK_TO_HOME, navigationHelper.calls)
    }

    @Test
    fun `튜토리얼 식사 기록에 실패해도 건너뛰기를 확정하면 건강 이야기를 남기고 홈으로 간다`() = runTest(testDispatcher) {
        tutorialHelper.mealRequired = true
        mealRepository.tutorialError = IOException("network")
        val viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.onIntent(MealRecordIntent.TutorialSkip)

        viewModel.onIntent(MealRecordIntent.TutorialSkipConfirmed)
        advanceUntilIdle()

        assertTrue(tutorialHelper.skipped)
        assertTrue(tutorialHelper.mealSkipped)
        assertTrue(messageHelper.dialogs.isEmpty())
        assertEquals(BACK_TO_HOME, navigationHelper.calls)
    }

    @Test
    fun `건너뛰기 응답이 늦으면 3초까지만 기다리고 표시를 남긴 채 홈으로 간다`() = runTest(testDispatcher) {
        tutorialHelper.mealRequired = true
        mealRepository.tutorialGate = CompletableDeferred()
        val viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.onIntent(MealRecordIntent.TutorialSkip)
        viewModel.onIntent(MealRecordIntent.TutorialSkipConfirmed)

        advanceTimeBy(2_900L)
        assertTrue(navigationHelper.calls.isEmpty())

        advanceTimeBy(200L)
        assertEquals(BACK_TO_HOME, navigationHelper.calls)
        assertTrue(tutorialHelper.mealSkipped)
        assertTrue(messageHelper.dialogs.isEmpty())
    }

    @Test
    fun `건너뛰기 응답이 3초 안에 오면 바로 홈으로 가고 표시를 지운다`() = runTest(testDispatcher) {
        tutorialHelper.mealRequired = true
        val gate = CompletableDeferred<Unit>()
        mealRepository.tutorialGate = gate
        val viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.onIntent(MealRecordIntent.TutorialSkip)
        viewModel.onIntent(MealRecordIntent.TutorialSkipConfirmed)

        advanceTimeBy(1_000L)
        gate.complete(Unit)
        advanceTimeBy(1L)

        assertEquals(BACK_TO_HOME, navigationHelper.calls)
        assertFalse(tutorialHelper.mealSkipped)
    }

    @Test
    fun `건너뛰기 응답을 기다리는 동안 담기를 눌러도 요청을 더 보내거나 연출을 시작하지 않는다`() = runTest(testDispatcher) {
        tutorialHelper.mealRequired = true
        mealRepository.tutorialGate = CompletableDeferred()
        val viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.onIntent(MealRecordIntent.TutorialSkip)
        viewModel.onIntent(MealRecordIntent.TutorialSkipConfirmed)
        advanceTimeBy(1_000L)

        viewModel.onIntent(MealRecordIntent.ClickSubmit)
        advanceUntilIdle()

        assertEquals(1, mealRepository.tutorialCount)
        assertTrue(viewModel.uiState.value.phase is MealCameraPhase.Captured)
        assertEquals(BACK_TO_HOME, navigationHelper.calls)
    }

    @Test
    fun `건너뛰기는 요청이 실패해도 성공했을 때와 같은 분석 이벤트를 한 번씩만 남긴다`() = runTest(testDispatcher) {
        fun skipAndGetEvents(error: Exception?): List<AnalyticsEvent> {
            analytics.events.clear()
            tutorialHelper.mealRequired = true
            mealRepository.tutorialError = error
            val viewModel = createViewModel()
            advanceUntilIdle()
            viewModel.onIntent(MealRecordIntent.TutorialSkip)
            viewModel.onIntent(MealRecordIntent.TutorialSkipConfirmed)
            advanceUntilIdle()
            return analytics.events.toList()
        }

        assertEquals(listOf(AnalyticsEvent.MealRecordOpen), skipAndGetEvents(error = null))
        assertEquals(listOf(AnalyticsEvent.MealRecordOpen), skipAndGetEvents(error = IOException("network")))
    }

    @Test
    fun `튜토리얼이 아니면 건너뛰기를 무시한다`() = runTest(testDispatcher) {
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onIntent(MealRecordIntent.TutorialSkip)

        assertNull(viewModel.uiState.value.tutorialSkipConfirm)
    }

    private fun mealEvents(): List<AnalyticsEvent> = analytics.events.filter { it.name.startsWith("meal_") }

    private fun MealRecordViewModel.ceremony(): MealCameraPhase.Ceremony =
        uiState.value.phase as MealCameraPhase.Ceremony

    private fun MealRecordViewModel.foodPick(): MealCameraPhase.FoodPick =
        uiState.value.phase as MealCameraPhase.FoodPick

    private fun httpException(code: Int, errorCode: String? = null) = HttpResponseException(
        status = HttpResponseStatus.create(code),
        rawCode = code,
        errorRequestUrl = "https://test/api/v2/meals/1/foods",
        msg = "Http Request Failed ($code)",
        cause = errorCode?.let(::Throwable),
    )

    private fun MealRecordViewModel.finishStage(stage: MealCeremonyStage) {
        onIntent(MealRecordIntent.CeremonyStageFinished(stage))
    }

    /** 앱이 종료될 때 OS가 저장해 둔 값만 가지고 새로 만든 저장소. */
    private fun SavedStateHandle.afterProcessDeath(): SavedStateHandle =
        SavedStateHandle(keys().associateWith { get<Any?>(it) })

    /** 화면을 떠날 때처럼 ViewModel을 정리한다. */
    private fun clear(viewModel: MealRecordViewModel) {
        val store = ViewModelStore()
        ViewModelProvider.create(
            store,
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: KClass<T>, extras: CreationExtras): T = viewModel as T
            },
        )[MealRecordViewModel::class]
        store.clear()
    }

    /** 카메라를 허용하고 셔터를 눌러 한 장 찍는다. */
    private fun capture(viewModel: MealRecordViewModel, photoPath: String = PHOTO_PATH) {
        viewModel.onIntent(MealRecordIntent.PermissionResult(granted = true))
        viewModel.onIntent(MealRecordIntent.ClickShutter)
        viewModel.onIntent(MealRecordIntent.PhotoCaptured(photoPath))
    }

    /** 찍은 사진을 주고, 서버가 찾은 음식을 그대로 가져가 연출까지 간다. */
    private fun TestScope.submit(viewModel: MealRecordViewModel) {
        submitPhoto(viewModel)
        if (viewModel.uiState.value.phase is MealCameraPhase.FoodPick) {
            viewModel.onIntent(MealRecordIntent.ClickTakeFoods)
            advanceUntilIdle()
        }
    }

    /** 찍은 사진을 주고 서버의 음식 인식 결과가 반영될 때까지 간다. */
    private fun TestScope.submitPhoto(viewModel: MealRecordViewModel) {
        capture(viewModel)
        viewModel.onIntent(MealRecordIntent.ClickSubmit)
        advanceUntilIdle()
    }

    private fun createViewModel(
        savedState: SavedStateHandle = SavedStateHandle(),
        collectionEnabled: Boolean = true,
    ): MealRecordViewModel = MealRecordViewModel(
        submitMeal = SubmitMealUseCase(
            repository = mealRepository,
            analyticsHelper = RecordingAnalyticsHelper(),
            widgetHelper = NoOpWidgetHelper,
            resourceHelper = FakeResourceHelper(),
            messageHelper = messageHelper,
            navigationHelper = navigationHelper,
            ttiHelper = FakeTTIHelper(),
        ),
        submitMealFoods = SubmitMealFoodsUseCase(foodRepository, FakeResourceHelper(), messageHelper, navigationHelper, FakeTTIHelper()),
        claimMealCutscene = ClaimMealCutsceneUseCase(foodRepository, FakeResourceHelper(), messageHelper, navigationHelper, FakeTTIHelper()),
        cutsceneCollectionFeature = cutsceneCollectionFeatureOf(collectionEnabled),
        cancelMeal = CancelMealUseCase(foodRepository, FakeResourceHelper(), messageHelper, navigationHelper, FakeTTIHelper()),
        importGalleryMealPhoto = ImportGalleryMealPhotoUseCase(
            repository = mealRepository,
            analyticsHelper = RecordingAnalyticsHelper(),
            resourceHelper = FakeResourceHelper(),
            messageHelper = messageHelper,
            navigationHelper = navigationHelper,
            ttiHelper = FakeTTIHelper(),
        ),
        navigationHelper = navigationHelper,
        messageHelper = messageHelper,
        analyticsHelper = analytics,
        savedStateHandle = savedState,
        submitTutorialMeal = SubmitTutorialMealUseCase(
            repository = mealRepository,
            tutorialHelper = tutorialHelper,
            resourceHelper = FakeResourceHelper(),
            messageHelper = messageHelper,
            navigationHelper = navigationHelper,
            ttiHelper = FakeTTIHelper(),
        ),
        tutorialHelper = tutorialHelper,
        getRoomBackground = GetRoomBackgroundUseCase(roomRepository),
    )

    private class FakeTutorialHelper : TutorialHelper {
        var mealRequired = false
        var started = false
        var skipped = false
        var mealSkipped = false
        override suspend fun pendingSteps(): Set<TutorialStep> = emptySet()
        override suspend fun startAfterMeal() {
            started = true
        }
        override suspend fun complete(step: TutorialStep) = Unit
        override suspend fun skipToHealthStory() {
            skipped = true
        }
        override suspend fun finish() = Unit
        override suspend fun clear() = Unit
        override suspend fun isMealTutorialRequired() = mealRequired
        override suspend fun setMealTutorialRequired(required: Boolean) {
            mealRequired = required
        }
        override suspend fun isMealTutorialSkipped() = mealSkipped
        override suspend fun setMealTutorialSkipped(skipped: Boolean) {
            mealSkipped = skipped
        }
    }

    private class FakeRoomRepository : RoomRepository {
        var room: RoomVO = RoomVO()
        var error: Exception? = null

        override suspend fun getRoom(size: Int): RoomVO = error?.let { throw it } ?: room
        override suspend fun getOwnedItems(category: RoomItemCategory, cursor: Long?, size: Int) = OwnedRoomItemPageVO()
        override suspend fun saveRoom(placements: List<RoomPlacementVO>) = Unit
    }

    private class FakeMealRecordRepository : MealRecordRepository {
        var created: CreatedMealVO = foundMeal()
        var createError: Exception? = null

        /** 값이 있으면 이 값이 채워질 때까지 접수 응답을 미룬다. */
        var createGate: CompletableDeferred<Unit>? = null
        var createCount = 0

        override suspend fun readGalleryPhotoTakenAt(photoUri: String): LocalDateTime? = null
        override suspend fun importGalleryPhoto(photoUri: String) = photoUri
        override suspend fun prepareUploadImage(photoPath: String, source: MealPhotoSource) = Unit
        override suspend fun issueImageUploadUrl(photoPath: String): MealImageUploadVO = MealImageUploadVO()
        override suspend fun uploadImage(uploadTarget: MealImageUploadVO, photoPath: String) = Unit
        override suspend fun createMeal(imageKey: String): CreatedMealVO {
            createCount++
            createGate?.await()
            createError?.let { throw it }
            return created
        }

        var tutorialCount = 0
        var tutorialError: Exception? = null

        /** 값이 있으면 이 값이 채워질 때까지 튜토리얼 식사 응답을 미룬다. */
        var tutorialGate: CompletableDeferred<Unit>? = null

        override suspend fun createTutorialMeal() {
            tutorialCount++
            tutorialGate?.await()
            tutorialError?.let { throw it }
        }
    }

    private companion object {
        const val PHOTO_PATH = "/cache/meal_ceremony_test.jpg"
        const val MEAL_ID = 1L

        /** 이 화면을 닫고 홈 탭을 여는 이동. 장바구니, 코인 내역, 다른 탭에서 열었어도 홈에 닿는다. */
        val BACK_TO_HOME = listOf("back", "to:${HomePage.PATH}")

        val FoundFoods = listOf(FoundFoodVO(11, "밥"), FoundFoodVO(12, "된장찌개"), FoundFoodVO(13, "배추김치"))

        /** 서버가 사진에서 음식을 찾은 기록. */
        fun foundMeal(rewardBoxGrade: RewardBoxGrade = RewardBoxGrade.NONE) = CreatedMealVO(
            mealId = MEAL_ID,
            recognition = MealRecognition.CONFIRMING,
            rewardBoxGrade = rewardBoxGrade,
            name = "한정식",
            foods = FoundFoods,
        )
    }
}
