package com.dandi.nyummy.home.presentation

import androidx.lifecycle.viewModelScope
import com.dandi.nyummy.cat.domain.CatBrain
import com.dandi.nyummy.cat.domain.CatMood
import com.dandi.nyummy.cat.domain.CatPick
import com.dandi.nyummy.cat.domain.CatReaction
import com.dandi.nyummy.cat.domain.GetCatAnimationsUseCase
import com.dandi.nyummy.cat.domain.GetCatLinesUseCase
import com.dandi.nyummy.cat.domain.RefreshCatWeightUseCase
import com.dandi.nyummy.cat.entity.CatAnimationSetVO
import com.dandi.nyummy.cat.entity.CatLineVO
import com.dandi.nyummy.collection.domain.NotifyCutsceneAcquiredUseCase
import com.dandi.nyummy.common.domain.error.runSuspendCatching
import com.dandi.nyummy.common.domain.helper.CompanionMemoryHelper
import com.dandi.nyummy.common.domain.helper.NavigationHelper
import com.dandi.nyummy.common.domain.remoteconfig.CutsceneCollectionFeature
import com.dandi.nyummy.common.domain.helper.TutorialHelper
import com.dandi.nyummy.common.domain.navigation.AppLinks
import com.dandi.nyummy.common.entity.time.DeviceTime
import com.dandi.nyummy.common.entity.tutorial.TutorialStep
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyTutorialLesson
import com.dandi.nyummy.common.presentation.mvi.MviViewModel
import com.dandi.nyummy.home.domain.CloseHomeNoticeUseCase
import com.dandi.nyummy.home.domain.GetHomeNoticesUseCase
import com.dandi.nyummy.home.domain.GetHomeSummaryUseCase
import com.dandi.nyummy.home.domain.tti.HomeTTIPage
import com.dandi.nyummy.home.entity.HomeSummaryVO
import com.dandi.nyummy.mailbox.domain.MailboxPage
import com.dandi.nyummy.meal.domain.SubmitTutorialMealUseCase
import com.dandi.nyummy.meal.domain.TutorialMealResult
import com.dandi.nyummy.room.domain.MyRoomPage
import com.dandi.nyummy.settings.domain.SettingsPage
import com.dandi.nyummy.shop.domain.CoinChargeTracker
import com.dandi.nyummy.shop.domain.GetCoinChargeNoticeUseCase
import com.dandi.nyummy.shop.domain.ShopCoinHistoryPage
import com.dandi.nyummy.shop.entity.CoinChargeEventVO
import com.dandi.nyummy.tti.TTIHelper
import com.dandi.nyummy.tti.TimelineCategory
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val navigationHelper: NavigationHelper,
    private val getHomeSummary: GetHomeSummaryUseCase,
    private val getCatAnimations: GetCatAnimationsUseCase,
    private val refreshCatWeight: RefreshCatWeightUseCase,
    private val catBrain: CatBrain,
    private val getCatLines: GetCatLinesUseCase,
    private val companionMemory: CompanionMemoryHelper,
    private val ttiHelper: TTIHelper,
    private val tutorialHelper: TutorialHelper,
    private val submitTutorialMeal: SubmitTutorialMealUseCase,
    private val cutsceneCollectionFeature: CutsceneCollectionFeature,
    private val notifyCutsceneAcquired: NotifyCutsceneAcquiredUseCase,
    private val getHomeNotices: GetHomeNoticesUseCase,
    private val closeHomeNotice: CloseHomeNoticeUseCase,
    private val getCoinChargeNotice: GetCoinChargeNoticeUseCase,
    private val coinChargeTracker: CoinChargeTracker,
) : MviViewModel<HomeIntent, HomeUIState, HomeReducerEvent>(
    // 도감 스위치가 켜졌을 때만 마이룸이 하단 탭에서 빠지고 홈 버튼으로 간다.
    HomeUIState.empty.copy(showsMyRoomButton = cutsceneCollectionFeature.isEnabled),
) {

    init {
        // 홈 TTI: 요약 숫자와 냐미가 둘 다 보일 때까지. 요약 API 구간은 GetHomeSummaryUseCase 가 찍는다.
        ttiHelper.startTTITracking(HomeTTIPage)
    }

    private var summaryJob: Job? = null
    private var catAnimationsJob: Job? = null
    private var tutorialJob: Job? = null
    private var tutorialRecordJob: Job? = null

    /** 건너뛴 튜토리얼 식사가 서버에 늦게 남았는지 홈 요약으로 다시 확인했는지. 이 화면에서 한 번만 한다. */
    private var hasRecheckedSkippedMeal = false

    /** 새 소식 공지를 띄울지 정하는 일. 홈 요약을 처음 받은 뒤 한 번만 한다. */
    private var noticeJob: Job? = null

    /**
     * 홈 화면이 지금 보이는지. 홈 위에 다른 화면이 올라오면 홈 화면이 내려가며 [HomeIntent.ScreenPaused]가 온다.
     * 앱 링크가 홈 위에 바로 열린 동안 가려진 홈에서 공지를 띄우지 않으려고 둔다.
     */
    private val isScreenShown = MutableStateFlow(false)

    /** 지금 공지 다이얼로그에 맨 앞 장으로 끼운 코인 충전 이벤트. 없으면 null이다. 공지 단계 분석 이벤트를 남기는 데 쓴다. */
    private var noticeCoinCharge: CoinChargeEventVO? = null

    /** 홈 요약을 한 번이라도 읽었는지. 첫 진입을 "방금 기록하고 돌아옴"으로 착각하지 않게 한다. */
    private var hasLoadedSummary = false

    /** 냐미와 요약 숫자가 한 번이라도 화면에 그려졌는지. 둘 다 그려지면 홈 TTI 를 끝낸다. */
    private var isCatShown = false
    private var isSummaryShown = false
    private var isTTIFinished = false

    /**
     * 내 냐미 체형의 상황별 애니메이션(앱 에셋). 아직 읽지 못했으면 null이다.
     * 화면에는 지금 재생할 동작만 [HomeUIState.catMotion]으로 넘긴다.
     */
    private var catAnimations: CatAnimationSetVO? = null

    /** 냐미 대사 은행. 읽기 전에는 비어 있고, 그동안은 대사 없이(화면 기본 대사) 움직인다. */
    private var catLines: List<CatLineVO> = emptyList()

    /** 다음에 틀 반응(들어올 때 인사, 기록 직후 먹기). */
    private var pendingReaction: CatReaction? = null


    /** 다음에 틀 일상 동작. 지금 동작을 도는 동안 시트를 미리 받으려고 미리 골라 둔다. 고른 분위기가 바뀌면 버린다. */
    private var upcoming: Pair<CatMood, CatPick>? = null

    /** 지금 대사로 일상 동작을 끝까지 몇 번 했는지. [LINE_EVERY_MOTIONS]번마다 대사를 바꾼다. 터치로 끊긴 동작은 세지 않는다. */
    private var motionsSinceLine = 0

    /** 지금 동작이 일상 동작인지. 끝까지 재생되면 [motionsSinceLine]을 센다. */
    private var playingMood = false

    /** 연타를 알아보려고 최근 누른 시각을 둔다. */
    private val tapTimes = ArrayDeque<Long>()

    /** 연타 반응 뒤 이 시각까지는 눌러도 반응하지 않는다. 귀찮아하는 동작이 바로 끊기지 않게 한다. */
    private var tapMutedUntil = 0L

    /** 마지막으로 홈에 들어오거나 냐미를 누른 시각. 한동안 그대로면 냐미가 졸려 한다. */
    private var lastInteractionAt = System.currentTimeMillis()

    override fun onIntent(intent: HomeIntent) {
        when (intent) {
            HomeIntent.ScreenResumed -> {
                isScreenShown.value = true
                hideIntroIfMealSkipped()
                loadSummary()
                loadCatAnimationsIfNeeded()
                refreshCatWeightIfChanged()
                lastInteractionAt = System.currentTimeMillis()
                prepareGreeting()
            }
            HomeIntent.ScreenPaused -> {
                isScreenShown.value = false
                rememberLastSeen()
            }
            // 지갑은 코인 내역을 연다.
            HomeIntent.ClickWallet -> navigationHelper.navigateTo(ShopCoinHistoryPage)
            HomeIntent.ClickMail -> navigationHelper.navigateTo(MailboxPage)
            HomeIntent.ClickNotice -> Unit
            HomeIntent.ClickSettings -> navigationHelper.navigateTo(SettingsPage)
            HomeIntent.ClickMyRoom -> navigationHelper.navigateTo(MyRoomPage)
            HomeIntent.ClickCat -> onCatTapped()
            is HomeIntent.CatLineRevealed -> dispatch(HomeReducerEvent.CatLineRevealed(intent.lineId))
            is HomeIntent.CatMotionFinished -> if (intent.playId == currentState.catPlayId) finishCatMotion()
            HomeIntent.CatShown -> onCatShown()
            HomeIntent.SummaryShown -> onSummaryShown()
            HomeIntent.TutorialAdvance -> advanceTutorial()
            HomeIntent.TutorialTargetClicked -> onTutorialTargetClicked()
            HomeIntent.TutorialSkip -> dispatch(HomeReducerEvent.TutorialSkipConfirmChanged(remainingLessons()))
            HomeIntent.TutorialSkipCancelled -> dispatch(HomeReducerEvent.TutorialSkipConfirmChanged(null))
            HomeIntent.TutorialSkipConfirmed -> skipTutorial()
            HomeIntent.HealthStoryNext -> currentState.healthStory?.let {
                dispatch(HomeReducerEvent.HealthStoryChanged(it.copy(page = it.page + 1)))
            }
            HomeIntent.TutorialFinished -> {
                dispatch(HomeReducerEvent.HealthStoryChanged(null))
                tutorialRecordJob = viewModelScope.launch { tutorialHelper.finish() }
            }
            is HomeIntent.NoticeDontShowAgainChanged -> currentState.notice?.let {
                dispatch(HomeReducerEvent.NoticeChanged(it.copy(isDontShowAgainChecked = intent.checked)))
            }
            HomeIntent.NoticeClosed -> closeNotice()
            is HomeIntent.NoticeCtaClicked -> {
                val notice = currentState.notice
                val link = notice?.links?.getOrNull(intent.index)
                // 코인 충전 이벤트 장의 버튼이면 공지 클릭, 다른 장의 버튼이면 이벤트 공지는 닫힌 것으로 남긴다.
                val clickedCoinCharge = noticeCoinCharge?.takeIf { notice?.hideKeys?.getOrNull(intent.index) == it.eventId }
                if (clickedCoinCharge != null) coinChargeTracker.noticeClick(clickedCoinCharge)
                closeNotice(trackCoinChargeClose = clickedCoinCharge == null)
                // 앱 경로("/shop")나 앱 링크만 연다. 앱에 없는 경로면 이동 쪽이 무시하고 홈에 머문다.
                val appLink = when {
                    link == null -> null
                    link.startsWith("/") -> AppLinks.BASE_URL + link
                    link.startsWith(AppLinks.BASE_URL + "/") -> link
                    else -> null
                }
                if (appLink != null) navigationHelper.navigateToAppLink(appLink)
            }
        }
    }

    override fun reduce(state: HomeUIState, event: HomeReducerEvent): HomeUIState =
        when (event) {
            is HomeReducerEvent.SummaryLoaded -> state.copy(
                summary = event.summary,
                room = event.room,
                showsMailBadge = event.summary.hasMailboxBadge,
                isSummaryLoaded = true,
            )
            HomeReducerEvent.CatAnimationsLoaded -> state.copy(isCatAnimationFailed = false)
            HomeReducerEvent.CatAnimationsLoadFailed -> state.copy(isCatAnimationFailed = true)
            is HomeReducerEvent.CatMotionChanged -> state.copy(
                catState = event.state,
                catPlayId = event.playId,
                catLine = event.line,
                catLineId = if (event.line != state.catLine) state.catLineId + 1 else state.catLineId,
                isCatLineRevealed = state.isCatLineRevealed && event.line == state.catLine,
                catMotion = event.motion,
            )
            is HomeReducerEvent.CatLineRevealed ->
                if (event.lineId == state.catLineId) state.copy(isCatLineRevealed = true) else state
            is HomeReducerEvent.CatMoodChanged -> state.copy(catMood = event.mood)
            is HomeReducerEvent.TutorialChanged -> state.copy(tutorial = event.tutorial)
            is HomeReducerEvent.TutorialSkipConfirmChanged -> state.copy(tutorialSkipConfirm = event.remaining)
            is HomeReducerEvent.HealthStoryChanged -> state.copy(healthStory = event.story)
            is HomeReducerEvent.NoticeChanged -> state.copy(notice = event.notice)
        }

    /**
     * 홈 요약을 다시 읽는다. 식사를 기록하고 돌아오면 숫자가 바뀌어야 하므로 화면이 보일 때마다 부른다.
     * 이전 요청이 남아 있으면 취소하고, 실패하면 직전 값을 그대로 둔다(안내는 UseCase가 한다).
     */
    private fun loadSummary() {
        summaryJob?.cancel()
        summaryJob = viewModelScope.launch {
            getHomeSummary().onSuccess { summary ->
                val recordedJustNow = hasLoadedSummary &&
                    summary.todayRecordedCount > currentState.summary.todayRecordedCount
                hasLoadedSummary = true
                dispatch(HomeReducerEvent.SummaryLoaded(summary, room = summary.roomPlacements.toHomeRoom()))
                if (recordedJustNow) pendingReaction = CatReaction.EAT
                driveCat()
                updateTutorial(summary)
                showNoticeIfNeeded()
            }
        }
    }

    /**
     * 홈 요약을 처음 받으면 튜토리얼 판단이 끝나기를 기다렸다가 새 소식 공지를 띄울지 정한다. 이 화면에서는 한 번만 정한다.
     * 튜토리얼(코치마크, 건너뛰기 확인, 건강 이야기)이 떠 있으면 이번 실행에는 띄우지 않는다. 튜토리얼을 마친 직후 같은 실행에서
     * 공지가 연달아 뜨지 않게 한다. 이번 실행에 이미 다뤘거나 다시 보지 않기로 숨긴 공지는 UseCase가 빼고 준다.
     */
    private fun showNoticeIfNeeded() {
        if (noticeJob != null) return
        noticeJob = viewModelScope.launch {
            tutorialJob?.join()
            val tutorialShown = currentState.tutorial != null ||
                currentState.tutorialSkipConfirm != null ||
                currentState.healthStory != null
            if (tutorialShown) {
                closeHomeNotice()
                return@launch
            }
            // 홈이 다른 화면에 가려져 있으면 다시 보일 때까지 기다린다. 공지 조회(이번 실행에 다뤘다는 표시 포함)도 그때 해서,
            // 가려진 사이 바뀐 상태(코인을 받았는지 등)로 판단하고 떴다는 기록도 보일 때 남긴다.
            isScreenShown.first { it }
            // 코인 충전 이벤트 공지는 맨 앞 장에 끼우고, 다른 공지와 같이 "다시 보지 않기"로 숨긴 회차는 거른다.
            val coinCharge = getCoinChargeNotice()
            val notices = getHomeNotices(leading = listOfNotNull(coinCharge?.toHomeNotice()))
            if (notices.isEmpty()) return@launch
            noticeCoinCharge = coinCharge?.takeIf { event -> notices.any { it.id == event.eventId } }
            dispatch(HomeReducerEvent.NoticeChanged(notices.toNoticeUiState()))
            noticeCoinCharge?.let(coinChargeTracker::noticeView)
        }
    }

    /**
     * 공지를 내리고, 이번 실행에서는 다시 띄우지 않는다. "다시 보지 않기"를 체크해 두었으면 이 공지들은 앞으로도 띄우지 않는다.
     * 코인 충전 이벤트 장이 있었으면 [trackCoinChargeClose]일 때 이벤트 공지를 닫았다고 남긴다(그 장의 버튼으로 닫으면 남기지 않음).
     */
    private fun closeNotice(trackCoinChargeClose: Boolean = true) {
        val notice = currentState.notice ?: return
        noticeCoinCharge?.let { if (trackCoinChargeClose) coinChargeTracker.noticeClose(it, notice.isDontShowAgainChecked) }
        noticeCoinCharge = null
        dispatch(HomeReducerEvent.NoticeChanged(null))
        val hideKeys = if (notice.isDontShowAgainChecked) notice.hideKeys.toSet() else emptySet()
        viewModelScope.launch { closeHomeNotice(hideKeys) }
    }

    /**
     * 요약을 받을 때마다 보여 줄 튜토리얼 단계를 고른다. 같은 단계를 보여 주는 중이면 대사 위치를 지킨다.
     * 건너뛴 직후(냐미 건강 이야기만 남음) → 튜토리얼 식사 전 소개 → 우편 버튼 → 마이룸 버튼 → 냐미 건강 이야기 순으로 본다.
     * 기능 플래그가 꺼진 기능의 단계는 그 자리에서 마친다. 나중에 켜져도 지난 사용자에게 갑자기 뜨지 않게 한다.
     * 서버의 튜토리얼 완료 여부는 식사 기록 화면이 읽을 수 있게 [TutorialHelper]에 옮겨 둔다.
     * 이 기기에서 튜토리얼 식사를 건너뛴 표시가 있으면 서버가 미완료라고 해도 소개를 띄우지 않고, 조용히 다시 보낸다.
     */
    private fun updateTutorial(summary: HomeSummaryVO) {
        if (currentState.healthStory != null || tutorialJob?.isActive == true) return
        tutorialJob = viewModelScope.launch {
            tutorialHelper.setMealTutorialRequired(!summary.isTutorialCompleted)
            // 방금 마친 단계를 기록하는 중이면 끝난 뒤에 고른다. 그래야 같은 안내가 다시 뜨지 않는다.
            tutorialRecordJob?.join()
            val isMealSkipped = tutorialHelper.isMealTutorialSkipped()
            if (isMealSkipped) {
                if (summary.isTutorialCompleted) {
                    // 식사 기록 화면이 답을 다 기다리지 못하고 돌아왔지만 서버에는 남아 있었다. 이때도 빨간 점을 켠다.
                    tutorialHelper.setMealTutorialSkipped(false)
                    notifyTutorialCutsceneAcquired()
                } else {
                    resendSkippedTutorialMeal()
                }
            }
            val pending = tutorialHelper.pendingSteps()
            val stage = when {
                TutorialStep.HEALTH_STORY in pending && pending.none { it in StepsBeforeStory } -> {
                    dispatch(HomeReducerEvent.TutorialChanged(null))
                    dispatch(HomeReducerEvent.HealthStoryChanged(HomeHealthStoryUiState()))
                    return@launch
                }
                !summary.isTutorialCompleted && !isMealSkipped -> HomeTutorialStage.Intro
                TutorialStep.MAILBOX in pending -> HomeTutorialStage.MailPointer
                TutorialStep.ROOM in pending -> HomeTutorialStage.RoomTabPointer
                TutorialStep.HOME_ROOM_SAVED in pending -> HomeTutorialStage.RoomSaved
                else -> null
            }
            val current = currentState.tutorial
            if (current?.stage == stage) return@launch
            dispatch(HomeReducerEvent.TutorialChanged(stage?.let { HomeTutorialUiState(it) }))
        }
    }

    /**
     * 식사 기록 화면에서 건너뛰고 돌아왔으면 전에 띄운 소개를 바로 내린다. 홈 요약을 받지 못해도 첫 기록 안내가 남지 않게 한다.
     * 다음에 보일 안내는 홈 요약을 받은 뒤 [updateTutorial]이 고른다.
     */
    private fun hideIntroIfMealSkipped() {
        if (currentState.tutorial?.stage != HomeTutorialStage.Intro) return
        viewModelScope.launch {
            if (tutorialHelper.isMealTutorialSkipped() && currentState.tutorial?.stage == HomeTutorialStage.Intro) {
                dispatch(HomeReducerEvent.TutorialChanged(null))
            }
        }
    }

    /**
     * 건너뛰었지만 서버에 남기지 못한 튜토리얼 식사를 다시 보낸다. 화면은 기다리지 않고, 얼마나 자주 보낼지는 UseCase가 정한다.
     * 서버에 남았으면(이미 마쳤다는 응답 포함) 하단 탭 빨간 점을 켜고, 홈 요약을 다시 읽어 첫 보상 상자가 온 우편 버튼에 배지를 단다.
     * 실패하면 아무것도 보이지 않는다. 다만 앞 요청을 서버가 아직 처리하는 중이라 실패했을 수 있어, 도감이 켜져 있으면 잠시 뒤
     * 홈 요약을 한 번만 더 읽는다. 그사이 서버에 남았으면 [updateTutorial]이 빨간 점을 켠다.
     */
    private fun resendSkippedTutorialMeal() {
        viewModelScope.launch {
            if (submitTutorialMeal.resendSkipped()) {
                notifyTutorialCutsceneAcquired()
                loadSummary()
            } else if (cutsceneCollectionFeature.isEnabled && !hasRecheckedSkippedMeal) {
                hasRecheckedSkippedMeal = true
                delay(SKIPPED_MEAL_RECHECK_MILLIS)
                if (isScreenShown.value) loadSummary()
            }
        }
    }

    /** 튜토리얼 식사가 서버에 남으면 기본 컷신이 도감에 들어간다. 홈에 머물러 도감을 다시 읽지 않으므로 하단 탭 빨간 점을 바로 켠다. */
    private fun notifyTutorialCutsceneAcquired() {
        if (cutsceneCollectionFeature.isEnabled) notifyCutsceneAcquired(TUTORIAL_CUTSCENE_ID)
    }

    /** 다음 대사로 넘긴다. 방 저장 안내를 끝까지 보면 그 단계를 마치고 냐미 건강 이야기를 보인다. */
    private fun advanceTutorial() {
        val tutorial = currentState.tutorial ?: return
        when {
            tutorial.canAdvance -> dispatch(HomeReducerEvent.TutorialChanged(tutorial.copy(index = tutorial.index + 1)))
            tutorial.stage == HomeTutorialStage.RoomSaved -> {
                dispatch(HomeReducerEvent.TutorialChanged(null))
                dispatch(HomeReducerEvent.HealthStoryChanged(HomeHealthStoryUiState()))
                tutorialRecordJob = viewModelScope.launch { tutorialHelper.complete(TutorialStep.HOME_ROOM_SAVED) }
            }
        }
    }

    /**
     * 가리킨 곳을 눌렀다. 이동은 그 버튼이 한다. 우편 버튼과 마이룸 버튼 단계는 이 홈 단계를 마치고 코치마크를 내린다
     * (그 화면 단계를 마치지 않고 돌아오면 다음 요약에서 다시 가리킨다). 소개의 카메라 버튼은 서버가 마쳤다고 할 때까지 둔다.
     */
    private fun onTutorialTargetClicked() {
        val step = when (currentState.tutorial?.stage) {
            HomeTutorialStage.MailPointer -> TutorialStep.HOME_MAIL
            HomeTutorialStage.RoomTabPointer -> TutorialStep.HOME_ROOM_TAB
            else -> return
        }
        dispatch(HomeReducerEvent.TutorialChanged(null))
        tutorialRecordJob = viewModelScope.launch { tutorialHelper.complete(step) }
    }

    /** 건너뛰기 확인에 보일 남은 안내. 지금 단계 뒤의 것만 보인다. */
    private fun remainingLessons(): ImmutableList<NyummyTutorialLesson> = buildList {
        if (currentState.tutorial?.stage == HomeTutorialStage.Intro) {
            add(NyummyTutorialLesson.RecordMeal)
            add(NyummyTutorialLesson.OpenBox)
        }
        if (currentState.tutorial?.stage != HomeTutorialStage.RoomSaved) add(NyummyTutorialLesson.DecorateRoom)
        add(NyummyTutorialLesson.CatHealth)
    }.toImmutableList()

    /**
     * 건너뛰기를 확정했다. 튜토리얼 식사 전이면 튜토리얼 식사를 대신 기록해 서버에 마쳤다고 남긴다.
     * 결과와 상관없이 냐미 건강 이야기만 남기고 바로 보인다. 실패해도 안내하지 않고 다음 홈에서 다시 보낸다.
     * 응답이 늦어도 이미 본 건강 이야기가 되살아나지 않게, 남은 단계를 먼저 저장한다.
     */
    private fun skipTutorial() {
        dispatch(HomeReducerEvent.TutorialSkipConfirmChanged(null))
        dispatch(HomeReducerEvent.TutorialChanged(null))
        dispatch(HomeReducerEvent.HealthStoryChanged(HomeHealthStoryUiState()))
        val beforeMeal = !currentState.summary.isTutorialCompleted
        tutorialRecordJob = viewModelScope.launch {
            tutorialHelper.skipToHealthStory()
            if (beforeMeal) {
                submitTutorialMeal.skip().onSuccess {
                    if (it is TutorialMealResult.Accepted) notifyTutorialCutsceneAcquired()
                }
            }
        }
    }

    /** 냐미 애니메이션을 아직 읽지 못했으면 읽는다. 실패하면 기본 냐미를 두고, 다음에 화면이 보일 때 다시 읽는다. */
    private fun loadCatAnimationsIfNeeded() {
        if (catAnimations != null || catAnimationsJob?.isActive == true) return
        // 냐미가 보이기까지(애니메이션 정보 + 스프라이트 시트). 다시 읽을 때는 처음 찍은 값이 유지된다.
        ttiHelper.startTTITimeline(TimelineCategory.IMAGE_LOADED_TIME)
        catAnimationsJob = viewModelScope.launch {
            getCatAnimations()
                .onSuccess {
                    catAnimations = it
                    dispatch(HomeReducerEvent.CatAnimationsLoaded)
                    driveCat()
                }
                .onFailure { dispatch(HomeReducerEvent.CatAnimationsLoadFailed) }
        }
    }

    /**
     * 고양이 조회로 체형을 다시 읽는다. 체형이 바뀌었으면 새 체형 애니메이션을 읽어 다음 동작부터 쓴다. 지금 동작은 끊지 않는다.
     * 실패하면 지금 체형을 그대로 쓴다.
     */
    private fun refreshCatWeightIfChanged() {
        viewModelScope.launch {
            if (!refreshCatWeight()) return@launch
            getCatAnimations().onSuccess {
                catAnimations = it
                upcoming = null
            }
        }
    }

    /**
     * 냐미를 움직일 준비가 됐으면(애니메이션) 지금 할 일을 정한다.
     * 미뤄 둔 반응(들어올 때 인사, 기록 직후 먹기)이 있으면 그것을, 아직 아무 동작도 없으면 일상 동작을 튼다.
     * 이미 움직이는 중이면 끊지 않는다. 낮·밤이 바뀌면 다음 동작을 고를 때 쓴다.
     */
    private fun driveCat() {
        val set = catAnimations ?: return
        val mood = currentMood()
        if (mood != currentState.catMood) dispatch(HomeReducerEvent.CatMoodChanged(mood))
        val reaction = pendingReaction
        when {
            reaction != null -> playReaction(reaction, set, mood)
            currentState.catMotion == null -> playMood(set, mood, newLine = true)
        }
    }

    /** 지금 분위기. 기기 시각과 마지막으로 건드린 뒤 지난 시간으로 정한다. */
    private fun currentMood(): CatMood =
        catBrain.moodOf(now(), idleMillis = System.currentTimeMillis() - lastInteractionAt)

    private fun now(): LocalDateTime = DeviceTime.now().toLocalDateTime()

    /** 분위기 상황에서 다음 동작을 고른다. [line]을 주면 그 대사를, 아니면 [newLine]일 때만 새로 고른다. */
    private fun playMood(set: CatAnimationSetVO, mood: CatMood, newLine: Boolean, line: String? = null) {
        val pick = upcoming?.takeIf { it.first == mood }?.second ?: catBrain.nextMotion(mood, set) ?: return
        upcoming = null
        val changeLine = line == null && (newLine || currentState.catLine == null || motionsSinceLine >= LINE_EVERY_MOTIONS)
        if (changeLine) motionsSinceLine = 0
        val shown = line ?: if (changeLine) catBrain.moodLine(now(), catLines) ?: currentState.catLine else currentState.catLine
        play(set, mood, pick, shown, isReaction = false)
    }

    /**
     * 반응 동작을 튼다. [keepLine]이면 대사는 그대로 두고, 아니면 반응 대사로 바꾼다. 반응 대사도 일상 대사처럼 동작 몇 번 동안 보인다.
     * 반응 동작이 없으면(그 체형에 아직 없는 상황) 대사만 바꾸고 분위기 동작을 이어 간다.
     */
    private fun playReaction(reaction: CatReaction, set: CatAnimationSetVO, mood: CatMood, keepLine: Boolean = false) {
        pendingReaction = null
        val pick = catBrain.reaction(reaction, set)
        val line = if (keepLine) null else catBrain.reactionLine(reaction, now(), catLines, pick?.motion)
        if (line != null) motionsSinceLine = 0
        if (pick == null) return playMood(set, mood, newLine = false, line = line)
        play(set, mood, pick, line ?: currentState.catLine, isReaction = true)
    }

    /**
     * 고른 동작을 화면에 넘긴다. 동작이 끝나면 앉은 자세로 짧게 멈췄다가 다음 동작으로 넘어간다.
     * 반응은 더 짧게 쉰다. 잠자는 동작은 고를 때 정한 만큼 조는 조각을 돈다.
     */
    private fun play(set: CatAnimationSetVO, mood: CatMood, pick: CatPick, line: String?, isReaction: Boolean) {
        val playId = currentState.catPlayId + 1
        // 다음 일상 동작을 미리 골라 그 시트를 지금 읽어 둔다. 다음 동작이 시트를 읽느라 멈칫하지 않게 한다.
        val next = upcoming?.takeIf { it.first == mood }?.second ?: catBrain.nextMotion(mood, set)
        upcoming = next?.let { mood to it }
        val nextUrls = next?.motion?.clips?.map { it.url }.orEmpty()
        playingMood = !isReaction
        dispatch(
            HomeReducerEvent.CatMotionChanged(
                state = pick.state,
                playId = playId,
                line = line,
                motion = pick.toHomeCatMotion(
                    playId = playId,
                    restMillis = if (isReaction) REACTION_REST_MILLIS else catBrain.restMillis(mood),
                    prefetchUrls = nextUrls,
                ),
            ),
        )
    }

    /** 동작과 쉬는 시간이 끝나면 다음 동작을 고른다. */
    private fun finishCatMotion() {
        val set = catAnimations ?: return
        val mood = currentMood()
        if (playingMood) motionsSinceLine++
        pendingReaction?.let { return playReaction(it, set, mood) }
        playMood(set, mood, newLine = false)
    }

    /**
     * 냐미를 눌렀다. 바로 짧게 반응한다. 대사가 아직 찍히는 중이면 그대로 두고, 다 찍힌 뒤면 다음 대사로 넘어간다.
     * 2초 안에 다섯 번째 누름이면 귀찮아하거나 당황하고(대사도 바로 바꾼다), 그 뒤 1초 동안은 눌러도 반응하지 않는다.
     */
    private fun onCatTapped() {
        val set = catAnimations ?: return
        val now = System.currentTimeMillis()
        lastInteractionAt = now
        if (now < tapMutedUntil) return
        tapTimes.addLast(now)
        while (tapTimes.isNotEmpty() && now - tapTimes.first() > TAP_BURST_WINDOW_MILLIS) tapTimes.removeFirst()
        if (tapTimes.size >= TAP_BURST_COUNT) {
            tapTimes.clear()
            tapMutedUntil = now + TAP_MUTE_AFTER_BURST_MILLIS
            // 연타에는 대사가 찍히는 중이어도 바로 반응 대사로 바꾼다. 동작과 대사가 어긋나지 않게 한다.
            playReaction(CatReaction.IRRITATED, set, currentMood())
        } else {
            playReaction(CatReaction.TAP, set, currentMood(), keepLine = !currentState.isCatLineRevealed)
        }
    }

    /** 들어올 때의 인사를 마지막 방문 시각으로 정해 두고, 대사 은행을 읽어 둔다. */
    private fun prepareGreeting() {
        viewModelScope.launch {
            if (catLines.isEmpty()) catLines = getCatLines()
            val lastSeen = runSuspendCatching { companionMemory.lastSeenAtMillis() }.getOrNull()
                ?.let { DeviceTime.atZone(it).toLocalDateTime() }
            if (pendingReaction == null) pendingReaction = catBrain.greetingOf(lastSeen, now())
            driveCat()
        }
    }

    /** 홈을 떠날 때 마지막 방문 시각을 남긴다. 몇 분 만에 돌아오면 다시 인사하지 않는다. */
    private fun rememberLastSeen() {
        viewModelScope.launch { runSuspendCatching { companionMemory.setLastSeenAtMillis(System.currentTimeMillis()) } }
    }

    private fun onCatShown() {
        if (isCatShown) return
        isCatShown = true
        ttiHelper.endTTITimeline(TimelineCategory.IMAGE_LOADED_TIME)
        finishTTIIfShown()
    }

    private fun onSummaryShown() {
        if (isSummaryShown) return
        isSummaryShown = true
        finishTTIIfShown()
    }

    /**
     * 요약 숫자와 냐미가 둘 다 그려졌으면 홈 TTI 를 끝내고 바로 보고한다. 홈은 루트라 오래 살아 있어서 이탈을 기다리지 않는다.
     * API 완료가 아니라 화면이 그렸다고 알린 시점을 쓴다(요약이 늦게 오면 그 숫자가 보인 때가 끝이다).
     */
    private fun finishTTIIfShown() {
        if (isTTIFinished || !isSummaryShown || !isCatShown) return
        isTTIFinished = true
        ttiHelper.endTTITracking()
        ttiHelper.shotTTILogging()
    }

    private companion object {
        /** 건너뛴 튜토리얼 식사를 서버가 마저 처리하기를 기다렸다가 다시 확인하기까지. */
        const val SKIPPED_MEAL_RECHECK_MILLIS = 5_000L
        const val REACTION_REST_MILLIS = 600L
        const val TAP_BURST_WINDOW_MILLIS = 2_000L
        const val TAP_BURST_COUNT = 5
        const val TAP_MUTE_AFTER_BURST_MILLIS = 1_000L
        const val LINE_EVERY_MOTIONS = 2
    }
}

/** 냐미 건강 이야기보다 먼저 보여 주는 단계. 하나라도 남아 있으면 건강 이야기를 미룬다. */
private val StepsBeforeStory = setOf(
    TutorialStep.HOME_MAIL,
    TutorialStep.MAILBOX,
    TutorialStep.HOME_ROOM_TAB,
    TutorialStep.ROOM,
    TutorialStep.HOME_ROOM_SAVED,
)

/** 튜토리얼 식사 뒤 서버가 도감에 넣는 기본 컷신(기본 띠욧). */
private const val TUTORIAL_CUTSCENE_ID = 1
