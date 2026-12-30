package com.dandi.nyummy.meal.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.dandi.nyummy.common.domain.analytics.AnalyticsEvent
import com.dandi.nyummy.common.domain.analytics.AnalyticsHelper
import com.dandi.nyummy.common.domain.helper.MessageHelper
import com.dandi.nyummy.common.domain.helper.NavigationHelper
import com.dandi.nyummy.common.domain.helper.TutorialHelper
import com.dandi.nyummy.common.domain.message.IconType
import com.dandi.nyummy.common.domain.remoteconfig.CutsceneCollectionFeature
import com.dandi.nyummy.common.entity.time.DeviceTime
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyTutorialLesson
import com.dandi.nyummy.common.presentation.mvi.MviViewModel
import com.dandi.nyummy.home.domain.HomePage
import com.dandi.nyummy.collection.domain.CollectionAcquiredPage
import com.dandi.nyummy.meal.entity.MealCutsceneResultVO
import com.dandi.nyummy.meal.domain.CancelMealUseCase
import com.dandi.nyummy.meal.domain.ImportGalleryMealPhotoUseCase
import com.dandi.nyummy.meal.domain.ClaimMealCutsceneUseCase
import com.dandi.nyummy.meal.domain.MealCutsceneClaim
import com.dandi.nyummy.meal.domain.SubmitMealFoodsResult
import com.dandi.nyummy.meal.domain.SubmitMealFoodsUseCase
import com.dandi.nyummy.meal.domain.SubmitMealUseCase
import com.dandi.nyummy.meal.domain.SubmitTutorialMealUseCase
import com.dandi.nyummy.meal.domain.TutorialMealResult
import com.dandi.nyummy.meal.entity.CreatedMealVO
import com.dandi.nyummy.meal.entity.MealPhotoSource
import com.dandi.nyummy.meal.entity.MealRecognition
import com.dandi.nyummy.meal.entity.RewardBoxGrade
import com.dandi.nyummy.meal.presentation.model.FoodPickDraft
import com.dandi.nyummy.room.domain.GetRoomBackgroundUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.IOException
import javax.inject.Inject
import kotlin.time.TimeSource

@HiltViewModel
class MealRecordViewModel @Inject constructor(
    private val submitMeal: SubmitMealUseCase,
    private val submitMealFoods: SubmitMealFoodsUseCase,
    private val claimMealCutscene: ClaimMealCutsceneUseCase,
    private val cutsceneCollectionFeature: CutsceneCollectionFeature,
    private val cancelMeal: CancelMealUseCase,
    private val submitTutorialMeal: SubmitTutorialMealUseCase,
    private val tutorialHelper: TutorialHelper,
    private val importGalleryMealPhoto: ImportGalleryMealPhotoUseCase,
    private val navigationHelper: NavigationHelper,
    private val messageHelper: MessageHelper,
    private val analyticsHelper: AnalyticsHelper,
    private val savedStateHandle: SavedStateHandle,
    getRoomBackground: GetRoomBackgroundUseCase,
) : MviViewModel<MealRecordIntent, MealRecordUIState, MealRecordReducerEvent>(
    MealRecordUIState(
        // 앱이 백그라운드에서 종료됐다 돌아왔으면 저장해 둔 사실로 하던 단계를 되살린다.
        phase = MealRecordSnapshot.readFrom(savedStateHandle)?.toPhase() ?: MealCameraPhase.Preview,
        // 되살린 화면은 저장해 둔 사진 경로로 튜토리얼인지 이미 안다.
        isTutorialChecked = MealRecordSnapshot.readFrom(savedStateHandle) != null,
        showsSubmittingProgress = cutsceneCollectionFeature.isEnabled,
    ),
) {

    /** 화면에 들어온 순간. 저장까지 걸린 시간을 잰다. */
    private val openedAt = TimeSource.Monotonic.markNow()

    /** 앱이 종료됐다 되살아난 화면인지. 진입은 종료 전에 이미 기록했다. */
    private val isRestored = MealRecordSnapshot.readFrom(savedStateHandle) != null

    /** 종료되기 전에 서버가 기록을 받았지만 연출까지 가지 못했는지(음식을 고르던 중 등). 되살리지 않고 홈으로 보낸다. */
    private val wasRecordedWithoutCeremony =
        MealRecordSnapshot.readFrom(savedStateHandle)?.isRecordedWithoutCeremony == true

    init {
        if (!isRestored) analyticsHelper.logEvent(AnalyticsEvent.MealRecordOpen)
        // 앱이 백그라운드에서 종료돼도 돌아와서 이어 갈 수 있게, 되살리는 데 필요한 사실을 저장해 둔다.
        viewModelScope.launch {
            uiState.map { MealRecordSnapshot.of(it.phase) }
                .distinctUntilChanged()
                .collect { it.writeTo(savedStateHandle) }
        }
        leaveIfSubmitInterrupted()
        if (!isRestored) checkTutorial()
        // 연출의 고양이방은 지금 마이룸에 깔린 배경으로 그린다. 촬영하는 동안 미리 읽어 두고, 못 읽으면 기본 빈 방이다.
        viewModelScope.launch {
            getRoomBackground()?.let { dispatch(MealRecordReducerEvent.RoomBackgroundLoaded(it)) }
        }
    }

    override fun onIntent(intent: MealRecordIntent) {
        when (intent) {
            is MealRecordIntent.PermissionResult -> dispatch(
                MealRecordReducerEvent.PermissionChanged(
                    when {
                        intent.granted -> MealCameraPermission.Granted
                        intent.canAskAgain -> MealCameraPermission.Denied
                        else -> MealCameraPermission.Blocked
                    },
                ),
            )

            MealRecordIntent.ClickRequestPermission ->
                dispatch(MealRecordReducerEvent.PermissionChanged(MealCameraPermission.Requesting))

            MealRecordIntent.ClickShutter -> {
                val state = uiState.value
                val canCapture = !state.isCapturing &&
                    !state.isImportingGalleryPhoto &&
                    state.phase is MealCameraPhase.Preview &&
                    state.cameraPermission == MealCameraPermission.Granted
                if (canCapture) dispatch(MealRecordReducerEvent.CaptureStarted)
            }

            is MealRecordIntent.PhotoCaptured -> {
                // 화면이 다시 만들어지며 겹친 촬영처럼 기다리지 않던 결과는 버리고 파일도 지운다.
                if (!currentState.isCapturing || currentState.phase !is MealCameraPhase.Preview) {
                    deletePhotoFile(intent.photoPath)
                    return
                }
                dispatch(MealRecordReducerEvent.CaptureSucceeded(intent.photoPath))
                analyticsHelper.logEvent(AnalyticsEvent.MealPhotoReady(MealPhotoSource.CAMERA.analyticsName))
            }

            MealRecordIntent.CaptureFailed -> {
                if (!currentState.isCapturing) return
                dispatch(MealRecordReducerEvent.CaptureEnded)
                messageHelper.showSnackBar(
                    iconType = IconType.ERROR,
                    messageRes = R.string.meal_record_capture_failed,
                )
            }

            is MealRecordIntent.GalleryPhotoPicked -> importGalleryPhoto(intent.photoUri)

            MealRecordIntent.ClickRetake -> {
                // 연출(업로드) 중에는 업로드 대상 파일을 지우면 안 되므로 재촬영을 막는다. 튜토리얼은 찍지 않는다.
                val phase = currentState.phase as? MealCameraPhase.Captured ?: return
                if (phase.isTutorial) return
                analyticsHelper.logEvent(AnalyticsEvent.MealRetake(phase.source.analyticsName))
                deletePhotoFile(phase.photoPath)
                dispatch(MealRecordReducerEvent.ReturnedToPreview)
            }

            MealRecordIntent.ClickSubmit -> if (currentState.phase.isTutorial) submitTutorial() else submitCapturedMeal()

            is MealRecordIntent.ToggleFood -> whenFoodPickIdle { dispatch(MealRecordReducerEvent.FoodToggled(intent.key)) }

            MealRecordIntent.OpenFoodNameInput -> whenFoodPickIdle { dispatch(MealRecordReducerEvent.FoodNameInputOpened) }

            is MealRecordIntent.ChangeFoodNameInput ->
                whenFoodPickIdle { dispatch(MealRecordReducerEvent.FoodNameInputChanged(intent.text)) }

            MealRecordIntent.ConfirmFoodNameInput ->
                whenFoodPickIdle { dispatch(MealRecordReducerEvent.FoodNameInputConfirmed) }

            MealRecordIntent.ClickTakeFoods -> takeFoods()

            MealRecordIntent.ClickRetakeNotFood -> retakeAfterNotFood()

            MealRecordIntent.ClickGoHome -> when (currentState.phase) {
                is MealCameraPhase.NotFood, is MealCameraPhase.SlowNotice -> finishRecord()
                else -> Unit
            }

            MealRecordIntent.ClickDone -> if (currentState.isSubmitSucceeded) finishRecord()

            is MealRecordIntent.CeremonyStageFinished -> advanceCeremony(intent.stage)

            MealRecordIntent.ClickSkipCeremony -> skipCeremony()

            is MealRecordIntent.DeviceNotificationChecked -> dispatch(MealRecordReducerEvent.DeviceNotificationChanged(intent.isEnabled))

            MealRecordIntent.TutorialSkip -> if (currentState.phase.isTutorial && currentState.phase is MealCameraPhase.Captured) {
                dispatch(MealRecordReducerEvent.TutorialSkipConfirmChanged(remainingTutorialLessons()))
            }

            MealRecordIntent.TutorialSkipCancelled -> dispatch(MealRecordReducerEvent.TutorialSkipConfirmChanged(null))

            MealRecordIntent.TutorialSkipConfirmed -> skipTutorial()

            MealRecordIntent.ClickClose -> when (currentState.phase) {
                // 업로드 진행 중 이탈은 차단하고, 접수된 뒤에는 연출을 건너뛰고 곧장 마무리한다(처음 얻은 컷신이면 획득 화면을 연다).
                is MealCameraPhase.Ceremony -> if (currentState.isSubmitSucceeded) finishRecord()

                // 기록 직후의 고르기에서 닫으면 이 기록을 취소한다.
                is MealCameraPhase.FoodPick -> cancelRecordedMeal()

                is MealCameraPhase.NotFood, is MealCameraPhase.SlowNotice -> finishRecord()

                // 보내기 전(촬영, 사진 확인)에 닫으면 남은 기록이 없으니 홈이 아니라 열었던 화면으로 돌아간다.
                else -> {
                    deleteCapturedFile()
                    navigationHelper.navigateToBack()
                }
            }
        }
    }

    override fun reduce(state: MealRecordUIState, event: MealRecordReducerEvent): MealRecordUIState =
        when (event) {
            is MealRecordReducerEvent.PermissionChanged ->
                state.copy(cameraPermission = event.permission)

            MealRecordReducerEvent.CaptureStarted -> state.copy(isCapturing = true)

            is MealRecordReducerEvent.CaptureSucceeded ->
                state.copy(phase = MealCameraPhase.Captured(event.photoPath, MealPhotoSource.CAMERA), isCapturing = false)

            MealRecordReducerEvent.CaptureEnded -> state.copy(isCapturing = false)

            MealRecordReducerEvent.GalleryImportStarted -> state.copy(isImportingGalleryPhoto = true)

            is MealRecordReducerEvent.GalleryImportSucceeded -> state.copy(
                phase = MealCameraPhase.Captured(event.photoPath, MealPhotoSource.GALLERY),
                isImportingGalleryPhoto = false,
            )

            MealRecordReducerEvent.GalleryImportFailed -> state.copy(isImportingGalleryPhoto = false)

            MealRecordReducerEvent.ReturnedToPreview -> state.copy(phase = MealCameraPhase.Preview, isCapturing = false)

            MealRecordReducerEvent.SubmitStarted ->
                (state.phase as? MealCameraPhase.Captured)?.let { captured ->
                    state.copy(phase = MealCameraPhase.Ceremony(captured.photoPath, captured.source))
                } ?: state

            is MealRecordReducerEvent.SubmitSucceeded ->
                state.updateCeremony { it.accepted(event.rewardBoxGrade, event.cutscene) }

            MealRecordReducerEvent.SubmitFailed ->
                state.updateCeremony { it.copy(submit = MealSubmitStatus.Failed) }

            is MealRecordReducerEvent.FoodsFound -> (state.phase as? MealCameraPhase.Ceremony)?.let { ceremony ->
                state.copy(
                    phase = MealCameraPhase.FoodPick(
                        photoPath = ceremony.photoPath,
                        source = ceremony.source,
                        mealId = event.mealId,
                        rewardBoxGrade = event.rewardBoxGrade,
                        draft = FoodPickDraft.of(event.foods),
                    ),
                )
            } ?: state

            MealRecordReducerEvent.NotFoodJudged -> (state.phase as? MealCameraPhase.Ceremony)?.let {
                state.copy(phase = MealCameraPhase.NotFood(it.photoPath, it.source))
            } ?: state

            MealRecordReducerEvent.RecognitionDelayed -> (state.phase as? MealCameraPhase.Ceremony)?.let {
                state.copy(phase = MealCameraPhase.SlowNotice(it.photoPath, it.source))
            } ?: state

            is MealRecordReducerEvent.FoodToggled -> state.updateFoodPick { it.copy(draft = it.draft.toggle(event.key)) }

            MealRecordReducerEvent.FoodNameInputOpened -> state.updateFoodPick { it.copy(draft = it.draft.openNameInput()) }

            is MealRecordReducerEvent.FoodNameInputChanged ->
                state.updateFoodPick { it.copy(draft = it.draft.changeNameInput(event.text)) }

            MealRecordReducerEvent.FoodNameInputConfirmed ->
                state.updateFoodPick { it.copy(draft = it.draft.confirmNameInput()) }

            MealRecordReducerEvent.FoodPickBusy -> state.updateFoodPick { it.copy(isBusy = true) }

            MealRecordReducerEvent.FoodsSubmitFailed -> state.updateFoodPick { it.copy(isBusy = false) }

            // 사진 카드가 올라오고 기다리는 장면은 음식을 찾는 동안 이미 봤으니 맛 리액션부터 잇는다.
            is MealRecordReducerEvent.FoodsTaken -> (state.phase as? MealCameraPhase.FoodPick)?.let { pick ->
                state.copy(
                    phase = MealCameraPhase.Ceremony(
                        photoPath = pick.photoPath,
                        source = pick.source,
                        submit = MealSubmitStatus.Accepted(pick.rewardBoxGrade),
                        stage = if (event.cutscene == null) MealCeremonyStage.Ate else MealCeremonyStage.Reaction,
                        cutscene = event.cutscene,
                        acquisition = event.acquisition,
                    ),
                )
            } ?: state

            is MealRecordReducerEvent.CeremonyStageChanged ->
                state.updateCeremony { it.copy(stage = event.stage) }

            MealRecordReducerEvent.FinishStarted -> state.copy(isFinishing = true)

            is MealRecordReducerEvent.RoomBackgroundLoaded -> state.copy(roomBackgroundItemId = event.itemId)

            is MealRecordReducerEvent.DeviceNotificationChanged -> state.copy(isDeviceNotificationEnabled = event.isEnabled)

            is MealRecordReducerEvent.TutorialSkipConfirmChanged -> state.copy(tutorialSkipConfirm = event.remaining)

            is MealRecordReducerEvent.TutorialChecked -> state.copy(
                isTutorialChecked = true,
                phase = if (event.isTutorial && state.phase is MealCameraPhase.Preview) {
                    MealCameraPhase.Captured(TUTORIAL_PHOTO_PATH, MealPhotoSource.CAMERA)
                } else {
                    state.phase
                },
            )
        }

    /** 연출 단계일 때만 [block] 으로 연출 상태를 바꾼다. */
    private inline fun MealRecordUIState.updateCeremony(
        block: (MealCameraPhase.Ceremony) -> MealCameraPhase.Ceremony,
    ): MealRecordUIState = (phase as? MealCameraPhase.Ceremony)?.let { copy(phase = block(it)) } ?: this

    /** 찾은 음식 고르기 단계일 때만 [block] 으로 그 상태를 바꾼다. */
    private inline fun MealRecordUIState.updateFoodPick(
        block: (MealCameraPhase.FoodPick) -> MealCameraPhase.FoodPick,
    ): MealRecordUIState = (phase as? MealCameraPhase.FoodPick)?.let { copy(phase = block(it)) } ?: this

    /** 찾은 음식 고르기에서 보내거나 취소하는 중이 아닐 때만 [block] 을 한다. */
    private inline fun whenFoodPickIdle(block: () -> Unit) {
        val pick = currentState.phase as? MealCameraPhase.FoodPick ?: return
        if (!pick.isBusy && !currentState.isFinishing) block()
    }

    /**
     * 갤러리에서 고른 사진을 검증해 확인 단계로 가져온다.
     * 선택을 취소했거나, 선택기가 열린 사이 촬영이 진행됐거나, 이미 다른 사진을 가져오는 중이면 무시한다.
     */
    private fun importGalleryPhoto(photoUri: String?) {
        if (photoUri == null) return
        val state = currentState
        val canImport = state.phase is MealCameraPhase.Preview &&
            !state.isCapturing &&
            !state.isImportingGalleryPhoto
        if (!canImport) return
        dispatch(MealRecordReducerEvent.GalleryImportStarted)
        viewModelScope.launch {
            importGalleryMealPhoto(photoUri)
                // 실패 스낵바는 UseCase 가 이미 띄우므로 여기서는 상태 복귀만 한다.
                .onSuccess {
                    dispatch(MealRecordReducerEvent.GalleryImportSucceeded(it))
                    analyticsHelper.logEvent(AnalyticsEvent.MealPhotoReady(MealPhotoSource.GALLERY.analyticsName))
                }
                .onFailure { dispatch(MealRecordReducerEvent.GalleryImportFailed) }
        }
    }

    /**
     * 촬영본을 업로드해 식사를 생성한다. 서버는 응답 전에 사진에서 음식을 찾고, 그 결과가 다음 화면을 정한다.
     *
     * - 음식을 찾았으면 찾은 음식 고르기로 간다. 가져가면 맛 리액션부터 연출이 이어진다.
     * - 음식이 아니면 다시 찍기를 권하는 화면으로, 기한 안에 찾지 못했으면 홈에서 기다리라는 안내로 간다.
     *
     * 응답이 빨라도 결과는 [MIN_WAIT_MILLIS]가 지난 뒤에 반영해, 냐미가 숟가락을 들고 기다리는 장면을 보여 준다.
     * 기록하지 못하면 UseCase 가 안내 스낵바를 띄우고, 연출을 멈추고 곧장 홈으로 간다.
     */
    private fun submitCapturedMeal() {
        val phase = currentState.phase as? MealCameraPhase.Captured ?: return
        dispatch(MealRecordReducerEvent.SubmitStarted)
        val startedAt = TimeSource.Monotonic.markNow()
        val source = phase.source.analyticsName
        analyticsHelper.logEvent(AnalyticsEvent.MealSubmit(source))
        viewModelScope.launch {
            submitMeal(phase.photoPath, phase.source)
                .onSuccess { created ->
                    // 걸린 시간은 기다림을 더하기 전, 실제 응답 기준으로 남긴다.
                    analyticsHelper.logEvent(
                        AnalyticsEvent.MealSubmitSuccess(source = source, durationSec = openedAt.elapsedNow().inWholeSeconds),
                    )
                    waitMinimum(startedAt)
                    dispatch(recognitionEventOf(created))
                }
                .onFailure {
                    dispatch(MealRecordReducerEvent.SubmitFailed)
                    finishRecord()
                }
        }
    }

    /** 서버의 음식 인식 결과를 다음 화면으로 옮긴다. 음식을 찾았다면서 목록이 비었으면 고를 것이 없으므로 홈에서 기다리게 한다. */
    private fun recognitionEventOf(created: CreatedMealVO): MealRecordReducerEvent = when (created.recognition) {
        MealRecognition.CONFIRMING ->
            if (created.foods.isEmpty()) {
                MealRecordReducerEvent.RecognitionDelayed
            } else {
                MealRecordReducerEvent.FoodsFound(created.mealId, created.rewardBoxGrade, created.foods)
            }
        MealRecognition.NOT_FOOD -> MealRecordReducerEvent.NotFoodJudged
        MealRecognition.RECOGNIZING -> MealRecordReducerEvent.RecognitionDelayed
    }

    /**
     * 고른 음식을 보낸다. 서버가 받으면 이어서 컷신을 받고([ClaimMealCutsceneUseCase.afterRecord], 최대 5초, 실패는 안내 없이 컷신 없이 간다)
     * 맛 리액션부터 연출을 잇는다. 영양 계산이 끝나기를 기다리지 않는다. 보내는 동안과 받는 동안 고르기 버튼은 잠긴다.
     * 고르는 사이 서버가 계산을 시작했거나 식사가 지워졌으면 UseCase 가 안내하고 홈으로 간다.
     * 그 밖의 실패는 UseCase 가 안내하고 고르기 화면에 머문다.
     */
    private fun takeFoods() {
        val pick = currentState.phase as? MealCameraPhase.FoodPick ?: return
        if (pick.isBusy || currentState.isFinishing || !pick.draft.canSubmit) return
        dispatch(MealRecordReducerEvent.FoodPickBusy)
        viewModelScope.launch {
            submitMealFoods(pick.mealId, pick.draft.toFoods())
                .onSuccess { result ->
                    when (result) {
                        SubmitMealFoodsResult.ACCEPTED -> {
                            // 도감 스위치가 꺼졌으면 지금 출시된 앱처럼 앱이 고르고, 컷신 받기 API를 부르지 않는다.
                            if (!cutsceneCollectionFeature.isEnabled) {
                                dispatch(MealRecordReducerEvent.FoodsTaken(pickCutsceneOnDevice()))
                                return@onSuccess
                            }
                            val claim = claimMealCutscene.afterRecord(pick.mealId)
                            analyticsHelper.logEvent(AnalyticsEvent.CutsceneClaim(source = CLAIM_SOURCE_RECORD, result = claim.analyticsResult))
                            val cutscene = (claim as? MealCutsceneClaim.Claimed)?.cutscene
                            cutscene?.takeIf { it.isFirst }?.let { analyticsHelper.logEvent(it.acquiredEvent()) }
                            dispatch(MealRecordReducerEvent.FoodsTaken(cutsceneOf(cutscene), cutscene))
                        }
                        SubmitMealFoodsResult.CLOSED -> finishRecord()
                    }
                }
                .onFailure { dispatch(MealRecordReducerEvent.FoodsSubmitFailed) }
        }
    }

    /**
     * 기록 직후의 고르기에서 닫았다. 이 기록을 취소하고 홈으로 간다. 컷신과 상자 연출은 하지 않는다.
     * 취소하지 못해도 홈으로 간다(서버가 5분 뒤 찾은 음식 전부로 계산하고, 기록 탭에서 지울 수 있다).
     * 화면을 떠나면 요청이 끊기므로 응답을 받은 뒤에 떠난다.
     */
    private fun cancelRecordedMeal() {
        val pick = currentState.phase as? MealCameraPhase.FoodPick ?: return
        if (pick.isBusy || currentState.isFinishing) return
        dispatch(MealRecordReducerEvent.FoodPickBusy)
        viewModelScope.launch {
            cancelMeal(pick.mealId)
            finishRecord()
        }
    }

    /** 음식이 아니라는 화면에서 다시 찍는다. 실패한 기록은 지우지 않고(기록 탭에 실패 카드로 남는다) 사진만 버린다. */
    private fun retakeAfterNotFood() {
        val phase = currentState.phase as? MealCameraPhase.NotFood ?: return
        if (currentState.isFinishing) return
        deletePhotoFile(phase.photoPath)
        dispatch(MealRecordReducerEvent.ReturnedToPreview)
    }

    /** 홈이 옮겨 둔 서버 값으로 식사 기록 튜토리얼인지 정한다. 읽지 못하면 평소처럼 찍는다. */
    private fun checkTutorial() {
        viewModelScope.launch {
            val isTutorial = try {
                tutorialHelper.isMealTutorialRequired()
            } catch (_: IOException) {
                false
            }
            dispatch(MealRecordReducerEvent.TutorialChecked(isTutorial))
        }
    }

    /**
     * 냐미가 준비한 예시 사진으로 튜토리얼 식사를 기록한다. 사진은 올리지 않는다.
     * 접수되면 평소처럼 연출을 이어 가고, 이미 했다고 하면 연출 없이 홈으로 간다. 실패하면 UseCase 가 안내하고 홈으로 간다.
     * 사진을 올리지 않아 응답이 바로 오므로, 평소 기록처럼 접수 결과는 [MIN_WAIT_MILLIS]가 지난 뒤에 반영한다.
     */
    private fun submitTutorial() {
        // 건너뛰기 응답을 기다리는 동안([skipTutorial]) 눌러도 같은 요청을 또 보내지 않는다.
        if (currentState.isFinishing || currentState.phase !is MealCameraPhase.Captured) return
        dispatch(MealRecordReducerEvent.SubmitStarted)
        val startedAt = TimeSource.Monotonic.markNow()
        viewModelScope.launch {
            submitTutorialMeal()
                .onSuccess { result ->
                    when (result) {
                        is TutorialMealResult.Accepted -> {
                            waitMinimum(startedAt)
                            dispatch(MealRecordReducerEvent.SubmitSucceeded(result.meal.rewardBoxGrade, tutorialCutscene()))
                        }
                        TutorialMealResult.AlreadyCompleted -> finishRecord()
                    }
                }
                .onFailure {
                    dispatch(MealRecordReducerEvent.SubmitFailed)
                    finishRecord()
                }
        }
    }

    /** 기록을 보낸 지 [MIN_WAIT_MILLIS]가 될 때까지 기다린다. 이미 지났으면 곧장 돌아온다. */
    private suspend fun waitMinimum(startedAt: TimeSource.Monotonic.ValueTimeMark) {
        delay((MIN_WAIT_MILLIS - startedAt.elapsedNow().inWholeMilliseconds).coerceAtLeast(0L))
    }

    /**
     * 틀 컷신. 서버가 고른 숫자 id의 컷신이다. 서버가 컷신을 주지 않았으면(null) 컷신이 없는 것이라 앱이 대신 고르지 않는다.
     * 서버가 이 앱이 모르는 id(앱보다 나중에 추가된 컷신)를 골랐을 때도 null이다. 둘 다 리액션을 건너뛴다.
     */
    private fun cutsceneOf(server: MealCutsceneResultVO?): MealCutscene? =
        server?.let { MealCutscene.fromId(it.cutsceneId) }

    /** 도감 스위치가 꺼졌을 때 앱이 고르는 컷신(지금 출시된 앱의 방식). 시간대는 기기 타임존 기준이다. */
    private fun pickCutsceneOnDevice(): MealCutscene = DeviceTime.now().let { now -> pickMealCutscene(now.hour, now.dayOfWeek) }

    /** 튜토리얼 식사 뒤 컷신. 도감이 켜졌으면 서버가 도감에 넣는 기본 편이고, 꺼졌으면 앱이 고른다. */
    private fun tutorialCutscene(): MealCutscene =
        if (cutsceneCollectionFeature.isEnabled) TutorialCutscene else pickCutsceneOnDevice()

    /**
     * 연출 장면 [finished] 의 움직임이 끝나면 다음 장면으로 넘긴다. 다음 장면이 없으면 연출을 마치고 홈으로 간다.
     * 화면이 다시 만들어지며 늦게 온 지난 장면의 알림은 무시한다.
     */
    private fun advanceCeremony(finished: MealCeremonyStage) {
        val ceremony = currentState.phase as? MealCameraPhase.Ceremony ?: return
        if (ceremony.stage != finished) return
        when (val next = ceremony.nextStage()) {
            null -> finishRecord()
            ceremony.stage -> Unit
            else -> dispatch(MealRecordReducerEvent.CeremonyStageChanged(next))
        }
    }

    /** 띠욧 컷신은 건너뛰기로 넘긴다. 컷신만 건너뛰고, 이어지는 먹었어요와 상자 연출은 그대로 보여 준다. */
    private fun skipCeremony() {
        val ceremony = currentState.phase as? MealCameraPhase.Ceremony ?: return
        if (ceremony.stage.isSkippable) advanceCeremony(ceremony.stage)
    }

    /**
     * 업로드를 시작했지만 연출까지 가지 못한 채 앱이 종료됐다 돌아왔으면 홈으로 보낸다.
     * - 접수 결과를 받기 전이었으면 서버에는 기록됐을 수 있어 다시 보내지 않고(다시 보내면 같은 끼니가 두 번 기록될 수 있다)
     *   기록 탭에서 확인하도록 안내한다.
     * - 기록은 받았고 음식을 고르던 중이었으면(또는 음식 아님·인식 지연 화면이었으면) 고르던 화면을 되살리지 않고,
     *   기록됐다고 알린다.
     */
    private fun leaveIfSubmitInterrupted() {
        val phase = currentState.phase as? MealCameraPhase.Ceremony ?: return
        if (phase.submit != MealSubmitStatus.Uploading) return
        if (wasRecordedWithoutCeremony) {
            // 기록은 됐다. 음식을 고르던 중이었으면 서버가 5분 뒤 찾은 음식 전부로 계산한다.
            messageHelper.showSnackBar(iconType = IconType.SUCCESS, messageRes = R.string.meal_record_recorded_check_history)
        } else {
            messageHelper.showSnackBar(iconType = IconType.WARNING, messageRes = R.string.meal_record_submit_interrupted)
        }
        finishRecord()
    }

    /**
     * 기록 플로우를 마치고 화면을 닫은 뒤 홈으로 간다. 연출에 쓰던 촬영 파일도 이때 지운다.
     * 접수된 뒤라면 완료, 닫기, 뒤로 가기, 연출 끝 어느 것으로 마쳐도 처음 얻은 컷신이면 홈 대신 새 컷신 획득 화면을 연다
     * (앱이 모르는 컷신은 열지 않는다, [acquiredPageOrNull]).
     * 완료·닫기·백·연출 끝이 같은 프레임에 겹쳐도 이동 신호는 한 번만 나가도록 래치한다.
     */
    private fun finishRecord() {
        if (currentState.isFinishing) return
        // 켰다가 끈 뒤 되살아난 연출이면 저장해 둔 획득 정보가 남아 있어도 평소처럼 홈으로 간다(꺼지면 도감 화면이 없다).
        val acquired = (currentState.phase as? MealCameraPhase.Ceremony)?.acquisition?.acquiredPageOrNull()
            ?.takeIf { cutsceneCollectionFeature.isEnabled }
        currentState.phase.submittedPhotoPath?.let(::deletePhotoFile)
        dispatch(MealRecordReducerEvent.FinishStarted)
        if (acquired != null) closeToAcquired(acquired) else closeToHome()
    }

    /** 컷신을 처음 얻었으면 홈 대신 새 컷신 획득 화면을 연다. 그 화면의 확인이 홈으로 간다. */
    private fun closeToAcquired(acquired: CollectionAcquiredPage) {
        navigationHelper.navigateToBack()
        navigationHelper.navigateTo(acquired)
    }

    /**
     * 이 화면을 닫고 홈 탭을 연다. 기록 버튼은 하단 바(어느 탭에서든), 기록 탭, 장바구니, 코인 내역에서도 열리므로
     * 뒤로 가기만으로는 홈에 가지 않는다. 닫지 않고 홈만 열면 이 화면이 홈 아래에 남아, 홈에서 뒤로 가면 끝난 기록 화면이 다시 뜬다.
     * 홈에서 들어왔으면 뒤로 간 것과 같다.
     */
    private fun closeToHome() {
        navigationHelper.navigateToBack()
        navigationHelper.navigateTo(HomePage)
    }

    /** 확인 단계에서 이탈할 때 캐시에 남은 촬영 파일을 정리한다. */
    private fun deleteCapturedFile() {
        val phase = uiState.value.phase
        if (phase is MealCameraPhase.Captured) {
            deletePhotoFile(phase.photoPath)
        }
    }

    /** 건너뛰기 확인에 보일 남은 안내. */
    private fun remainingTutorialLessons(): ImmutableList<NyummyTutorialLesson> = buildList {
        add(NyummyTutorialLesson.RecordMeal)
        add(NyummyTutorialLesson.OpenBox)
        add(NyummyTutorialLesson.DecorateRoom)
        add(NyummyTutorialLesson.CatHealth)
    }.toImmutableList()

    /**
     * 건너뛰기를 확정했다. 연출 없이 튜토리얼 식사를 대신 기록해 서버에 마쳤다고 남기고(첫 보상 상자도 받는다),
     * 냐미 건강 이야기만 남긴 뒤 홈으로 돌아간다. 기록 결과와 상관없이 홈이 건강 이야기를 보인다.
     * 건너뛴 표시는 보내기 전에 남으므로 응답은 [SKIP_WAIT_MILLIS]까지만 기다린다. 실패했거나 그때까지 답이 없으면 안내 없이 홈이 다시 보낸다.
     */
    private fun skipTutorial() {
        if (currentState.isFinishing) return
        dispatch(MealRecordReducerEvent.TutorialSkipConfirmChanged(null))
        dispatch(MealRecordReducerEvent.FinishStarted)
        viewModelScope.launch {
            try {
                tutorialHelper.skipToHealthStory()
            } catch (_: IOException) {
            }
            withTimeoutOrNull(SKIP_WAIT_MILLIS) { submitTutorialMeal.skip() }
            closeToHome()
        }
    }

    private fun deletePhotoFile(photoPath: String) {
        if (photoPath == TUTORIAL_PHOTO_PATH) return
        runCatching { File(photoPath).delete() }
    }

    override fun onCleared() {
        // 닫기, 시스템 뒤로가기, 실패 뒤 홈으로 가기 모두 여기를 지난다. 저장하지 못하고 떠났으면 떠난 단계를 남긴다.
        if (!currentState.phase.isRecorded) {
            analyticsHelper.logEvent(AnalyticsEvent.MealRecordExit(currentState.analyticsStage))
        }
        super.onCleared()
    }
}

/** 분석에 남기는 사진 출처 이름(camera, gallery). */
private val MealPhotoSource.analyticsName: String
    get() = name.lowercase()

/** 분석에 남기는 지금 단계(camera, confirm, uploading, failed). */
private val MealRecordUIState.analyticsStage: String
    get() = when (val phase = phase) {
        MealCameraPhase.Preview -> "camera"
        is MealCameraPhase.Captured -> "confirm"
        is MealCameraPhase.Ceremony -> if (phase.submit == MealSubmitStatus.Failed) "failed" else "uploading"
        is MealCameraPhase.FoodPick -> "food_pick"
        is MealCameraPhase.NotFood -> "not_food"
        is MealCameraPhase.SlowNotice -> "slow_recognition"
    }

/** 튜토리얼 건너뛰기를 서버에 남기는 요청의 응답을 기다리는 가장 긴 시간. */
private const val SKIP_WAIT_MILLIS = 3_000L

/**
 * 기록을 보내고 접수 결과를 반영하기까지 기다리는 최소 시간. 사진 카드가 올라오고(약 1초)
 * 냐미가 숟가락을 들고 두근두근 기다리는 장면을 2초쯤 보여 준다.
 */
private const val MIN_WAIT_MILLIS = 3_000L

/** 분석 이벤트 `cutscene_claim`의 `source`. 기록 직후 고르기에서 받았다. */
private const val CLAIM_SOURCE_RECORD = "record"

/**
 * 튜토리얼 식사 뒤에 트는 컷신. 서버는 튜토리얼 응답(204)에 컷신을 주지 않고 기본 편(id 1, 기본 띠욧)을 도감에 넣으므로,
 * 무작위로 고르지 않고 늘 그 편을 튼다. 도감에는 들어가지만 획득 화면은 띄우지 않는다.
 */
private val TutorialCutscene = MealCutscene.Tiyot
