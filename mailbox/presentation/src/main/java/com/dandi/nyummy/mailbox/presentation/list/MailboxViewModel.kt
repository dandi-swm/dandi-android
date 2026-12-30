package com.dandi.nyummy.mailbox.presentation.list

import androidx.lifecycle.viewModelScope
import com.dandi.nyummy.common.domain.error.CommonErrorPolicy
import com.dandi.nyummy.common.domain.error.HttpResponseException
import com.dandi.nyummy.common.domain.error.isSessionExpired
import com.dandi.nyummy.common.domain.coroutine.IoScope
import com.dandi.nyummy.common.domain.helper.MessageHelper
import com.dandi.nyummy.common.domain.helper.NavigationHelper
import com.dandi.nyummy.common.domain.helper.TutorialHelper
import com.dandi.nyummy.common.domain.message.IconType
import com.dandi.nyummy.common.entity.tutorial.TutorialStep
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyTutorialLesson
import com.dandi.nyummy.common.presentation.helper.StringProvider
import com.dandi.nyummy.common.presentation.image.NyummyCdn
import com.dandi.nyummy.common.presentation.mvi.MviViewModel
import com.dandi.nyummy.common.presentation.reward.scene.ChestGrade
import com.dandi.nyummy.common.presentation.time.listTimeLabel
import com.dandi.nyummy.mailbox.domain.ClaimAllMailsUseCase
import com.dandi.nyummy.mailbox.domain.ClaimMailUseCase
import com.dandi.nyummy.mailbox.domain.DeleteMailUseCase
import com.dandi.nyummy.mailbox.domain.GetMailsUseCase
import com.dandi.nyummy.mailbox.domain.RestoreMailUseCase
import com.dandi.nyummy.mailbox.entity.MailCategory
import com.dandi.nyummy.mailbox.entity.MailVO
import com.dandi.nyummy.mailbox.entity.RewardVO
import com.dandi.nyummy.mailbox.presentation.R
import com.dandi.nyummy.mailbox.presentation.model.mailImageUrl
import com.dandi.nyummy.mailbox.presentation.model.mailRemainingDays
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentSet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@HiltViewModel
class MailboxViewModel @Inject constructor(
    private val getMails: GetMailsUseCase,
    private val claimMail: ClaimMailUseCase,
    private val claimAllMails: ClaimAllMailsUseCase,
    private val deleteMail: DeleteMailUseCase,
    private val restoreMail: RestoreMailUseCase,
    private val navigationHelper: NavigationHelper,
    private val messageHelper: MessageHelper,
    private val tutorialHelper: TutorialHelper,
    private val strings: StringProvider,
    @IoScope private val ioScope: CoroutineScope,
) : MviViewModel<MailboxIntent, MailboxUIState, MailboxReducerEvent>(MailboxUIState.empty) {

    private var mailLoadJob: Job? = null
    private var mailLoadMoreJob: Job? = null
    private var tutorialJob: Job? = null

    /** 받기 장면을 막 닫은 동안([CLAIM_BLOCK_MILLIS]) 돈다. */
    private var claimBlockJob: Job? = null

    /** 서버에 보내고 답을 기다리는 지우기와 되돌리기 수. */
    private var rowChangeCount = 0

    /** 지우거나 받는 동안 목록 읽기를 멈췄거나 미뤘다. 끝나면 다시 읽는다. */
    private var needsReload = false

    override fun onIntent(intent: MailboxIntent) {
        when (intent) {
            MailboxIntent.ScreenResumed -> loadMails()
            // 다시 읽는 중이면 화면에 버튼이 없지만, 겹쳐 눌린 입력까지 막는다.
            MailboxIntent.RetryLoad -> if (mailLoadJob?.isActive != true) loadMails(isRetry = true)
            MailboxIntent.ClickBack -> navigationHelper.navigateToBack()
            MailboxIntent.ReachMailListEnd -> loadMoreMails()
            is MailboxIntent.ClaimMail -> claim(intent.mailId)
            MailboxIntent.ClaimAllMails -> claimAll()
            is MailboxIntent.DeleteMail -> deleteMailRow(intent.mailId)
            is MailboxIntent.UndoDeleteMail -> undoDeleteMail(intent.row, intent.index)
            MailboxIntent.CloseBoxOpening -> closeBoxOpening()
            MailboxIntent.TutorialAdvance -> if (currentState.tutorial?.stage == MailboxTutorialStage.Intro) finishMailboxStep()
            MailboxIntent.TutorialTargetClicked -> currentState.tutorial?.takeIf { claimBlockJob?.isActive != true }?.let {
                dispatch(MailboxReducerEvent.TutorialChanged(it.copy(isWaitingForBox = true)))
            }
            MailboxIntent.TutorialSkip -> currentState.tutorial?.let {
                dispatch(MailboxReducerEvent.TutorialChanged(it.copy(skipConfirm = remainingTutorialLessons())))
            }
            MailboxIntent.TutorialSkipCancelled -> currentState.tutorial?.let {
                dispatch(MailboxReducerEvent.TutorialChanged(it.copy(skipConfirm = null)))
            }
            MailboxIntent.TutorialSkipConfirmed -> skipTutorial()
        }
    }

    override fun reduce(state: MailboxUIState, event: MailboxReducerEvent): MailboxUIState =
        when (event) {
            is MailboxReducerEvent.BoxOpeningEvent -> state.copy(boxOpening = reduceBoxOpening(state.boxOpening, event))
            is MailboxReducerEvent.TutorialChanged -> state.copy(tutorial = event.tutorial)
            else -> state.copy(items = reduceItems(state.items, event))
        }

    private fun reduceBoxOpening(
        opening: BoxOpeningUiState?,
        event: MailboxReducerEvent.BoxOpeningEvent,
    ): BoxOpeningUiState? = when (event) {
        is MailboxReducerEvent.BoxOpeningStarted -> event.opening
        is MailboxReducerEvent.BoxOpeningOpened -> opening?.copy(chest = event.chest, rewards = event.rewards)
        is MailboxReducerEvent.BoxOpeningFailed -> opening?.copy(failure = event.failure)
        MailboxReducerEvent.BoxOpeningEnded -> null
    }

    private fun reduceItems(items: MailItemsUiState, event: MailboxReducerEvent): MailItemsUiState =
        when (event) {
            MailboxReducerEvent.MailsLoadStarted -> items.copy(isLoadFailed = false)
            MailboxReducerEvent.MailsLoadFailed -> items.copy(isLoadFailed = !items.isLoaded)
            is MailboxReducerEvent.MailsLoaded -> items.copy(
                mails = event.mails,
                isLoaded = true,
                nextCursor = event.nextCursor,
                isLoadingMore = false,
                slidesRows = false,
            )
            MailboxReducerEvent.MailLoadMoreStarted -> items.copy(isLoadingMore = true)
            is MailboxReducerEvent.MoreMailsLoaded -> {
                // 이어 붙이기만 한다. 다시 정렬하면 LazyColumn key가 흔들린다.
                val knownIds = items.mails.mapTo(HashSet()) { it.mailId }
                items.copy(
                    mails = (items.mails + event.mails.filterNot { it.mailId in knownIds }).toImmutableList(),
                    nextCursor = event.nextCursor,
                    isLoadingMore = false,
                )
            }
            MailboxReducerEvent.MailLoadMoreStopped -> items.copy(isLoadingMore = false)
            is MailboxReducerEvent.MailClaimStarted ->
                items.copy(claimingMailIds = (items.claimingMailIds + event.mailId).toPersistentSet())
            is MailboxReducerEvent.MailClaimFinished -> items.copy(
                mails = if (event.isClaimed) items.mails.markClaimed { it.mailId == event.mailId } else items.mails,
                slidesRows = false,
                claimingMailIds = (items.claimingMailIds - event.mailId).toPersistentSet(),
            )
            MailboxReducerEvent.ClaimAllStarted -> items.copy(isClaimingAll = true)
            is MailboxReducerEvent.ClaimAllFinished -> items.copy(
                mails = if (event.isClaimed) items.mails.markClaimed { true } else items.mails,
                slidesRows = false,
                isClaimingAll = false,
            )
            is MailboxReducerEvent.MailRemoved ->
                items.copy(mails = items.mails.filterNot { it.mailId == event.mailId }.toImmutableList(), slidesRows = true)
            is MailboxReducerEvent.MailRestored -> {
                val rows = items.mails.filterNot { it.mailId == event.row.mailId }.toPersistentList()
                items.copy(mails = rows.add(event.index.coerceIn(0, rows.size), event.row), slidesRows = true)
            }
            is MailboxReducerEvent.BoxOpeningEvent,
            is MailboxReducerEvent.TutorialChanged,
            -> items
        }

    /**
     * 우편 첫 묶음부터 다시 읽는다. 이미 받아 둔 만큼(서버 최대치까지)을 한 번에 읽어 스크롤 위치를 지킨다.
     * 연결이 끊겨 바로 실패해도 다시 시도한 것이 보이게, [isRetry]면 안내를 [RETRY_LOADING_MILLIS] 뒤에 다시 띄운다.
     * 지우거나 받는 중이면 끝난 뒤에 읽는다. 그 전에 읽은 목록에는 지우거나 받은 우편이 옛 모습으로 들어 있을 수 있다.
     */
    private fun loadMails(isRetry: Boolean = false, commonErrors: CommonErrorPolicy = CommonErrorPolicy.ALL) {
        needsReload = isChangingMails()
        if (needsReload) return
        mailLoadJob?.cancel()
        if (mailLoadMoreJob?.isActive == true) {
            mailLoadMoreJob?.cancel()
            dispatch(MailboxReducerEvent.MailLoadMoreStopped)
        }
        val size = currentState.items.mails.size.coerceIn(GetMailsUseCase.PAGE_SIZE, GetMailsUseCase.MAX_PAGE_SIZE)
        dispatch(MailboxReducerEvent.MailsLoadStarted)
        mailLoadJob = viewModelScope.launch {
            // 실패하면 공통 처리는 UseCase가 한다. 화면은 받아 둔 목록을 그대로 두고, 받아 둔 것이 없으면 다시 시도를 보여 준다.
            getMails(size = size, commonErrors = commonErrors)
                .onSuccess { page ->
                    dispatch(MailboxReducerEvent.MailsLoaded(page.mails.toMailRowUiModels(), page.nextCursor))
                    updateTutorial()
                }
                .onFailure {
                    if (isRetry) delay(RETRY_LOADING_MILLIS)
                    dispatch(MailboxReducerEvent.MailsLoadFailed)
                }
        }
    }

    private fun isChangingMails(): Boolean = rowChangeCount > 0 || currentState.boxOpening != null

    /** 우편을 지우거나 받기 시작하면, 그 전에 보낸 목록 읽기를 멈춘다. 늦게 온 옛 목록이 바뀐 우편을 되살리지 않게 한다. */
    private fun stopLoadingMails() {
        if (mailLoadJob?.isActive != true) return
        mailLoadJob?.cancel()
        needsReload = true
    }

    /** 지우기와 받기가 모두 끝났으면 멈추거나 미룬 목록을 읽는다. */
    private fun reloadMailsIfNeeded() {
        if (needsReload && !isChangingMails()) loadMails()
    }

    private fun startRowChange() {
        rowChangeCount++
        stopLoadingMails()
    }

    private fun finishRowChange() {
        rowChangeCount--
        reloadMailsIfNeeded()
    }

    /**
     * 우편함 안내가 남아 있으면 띄운다. 받지 않은 상자가 있으면 맨 위 상자의 열기를 가리키고, 없으면 우편함을 소개한다.
     * 이미 띄워 두었으면 그대로 두고, 가리키던 상자가 이미 받았거나 사라졌으면 새로 고른다.
     */
    private fun updateTutorial() {
        val shown = currentState.tutorial
        val isBoxGone = shown?.stage == MailboxTutorialStage.OpenBox && !shown.isWaitingForBox &&
            currentState.items.mails.none { it.mailId == shown.boxMailId && !it.isClaimed }
        if ((shown != null && !isBoxGone) || tutorialJob?.isActive == true) return
        tutorialJob = viewModelScope.launch {
            if (!tutorialHelper.isPending(TutorialStep.MAILBOX)) return@launch
            val box = currentState.items.mails.firstOrNull { !it.isClaimed && it.category == MailCategory.REWARD_BOX }
            val tutorial = if (box != null) {
                MailboxTutorialUiState(MailboxTutorialStage.OpenBox, boxMailId = box.mailId)
            } else {
                MailboxTutorialUiState(MailboxTutorialStage.Intro)
            }
            dispatch(MailboxReducerEvent.TutorialChanged(tutorial))
        }
    }

    /** 우편함 단계를 마치고, 뒤로가기를 가리켜 홈(마이룸 버튼 단계)으로 이끈다. */
    private fun finishMailboxStep() {
        dispatch(MailboxReducerEvent.TutorialChanged(MailboxTutorialUiState(stage = MailboxTutorialStage.GoBack)))
        tutorialJob = viewModelScope.launch { tutorialHelper.complete(TutorialStep.MAILBOX) }
    }

    /** 건너뛰기 확인에 보일 남은 안내. 상자를 열기 전이면 상자 열기부터 보인다. */
    private fun remainingTutorialLessons(): ImmutableList<NyummyTutorialLesson> = buildList {
        if (currentState.tutorial?.stage != MailboxTutorialStage.GoBack) add(NyummyTutorialLesson.OpenBox)
        add(NyummyTutorialLesson.DecorateRoom)
        add(NyummyTutorialLesson.CatHealth)
    }.toImmutableList()

    /** 건너뛰기를 확정했다. 냐미 건강 이야기만 남기고 홈으로 돌아간다(홈이 건강 이야기를 보인다). */
    private fun skipTutorial() {
        if (currentState.tutorial == null) return
        dispatch(MailboxReducerEvent.TutorialChanged(null))
        tutorialJob = viewModelScope.launch {
            tutorialHelper.skipToHealthStory()
            navigationHelper.navigateToBack()
        }
    }

    /** 우편 다음 묶음을 읽어 이어 붙인다. 첫 묶음을 읽는 중이거나 이미 읽는 중이면 기다린다. */
    private fun loadMoreMails() {
        val items = currentState.items
        val cursor = items.nextCursor
        if (!items.isLoaded || items.isLoadingMore || cursor == null || mailLoadJob?.isActive == true) return
        dispatch(MailboxReducerEvent.MailLoadMoreStarted)
        mailLoadMoreJob = viewModelScope.launch {
            getMails(cursor = cursor)
                .onSuccess { page ->
                    dispatch(MailboxReducerEvent.MoreMailsLoaded(page.mails.toMailRowUiModels(), page.nextCursor))
                }
                .onFailure { dispatch(MailboxReducerEvent.MailLoadMoreStopped) }
        }
    }

    /**
     * 우편 하나를 받는다. 누르는 즉시 받기 장면을 띄우고, 받지 못한 까닭도 그 장면에 적는다.
     * 보상 상자는 상자에서 꺼내고, 코인과 아이템 우편은 상자 없이 모두 받을 때처럼 받은 것만 보인다.
     */
    private fun claim(mailId: Long) {
        val items = currentState.items
        val row = items.mails.firstOrNull { it.mailId == mailId } ?: return
        if (row.isClaimed || items.isClaiming(mailId) || currentState.boxOpening != null || claimBlockJob?.isActive == true) return
        val chest = row.chest()
        stopLoadingMails()
        dispatch(MailboxReducerEvent.MailClaimStarted(mailId))
        dispatch(
            MailboxReducerEvent.BoxOpeningStarted(
                BoxOpeningUiState(
                    mailId = mailId,
                    chest = chest,
                    // 상자가 없으면 모두 받을 때처럼 우편 제목을 적지 않는다.
                    mailTitle = if (chest != null) row.title else "",
                    // 서버는 상점에서 산 물건만 ITEM으로 보낸다. 산 물건을 보상이라고 하지 않는다.
                    titleRes = if (row.category == MailCategory.ITEM) R.string.mailbox_box_purchase_title else R.string.mailbox_box_open_title,
                ),
            ),
        )
        viewModelScope.launch {
            claimMail(mailId)
                .onSuccess { reward ->
                    val rewards = reward?.toBoxRewards()
                    if (rewards == null || (chest == null && rewards.isEmpty())) {
                        // 이미 받았거나 없거나 기한이 지난 우편이다. 장면이 닫히면 목록을 다시 받는다.
                        dispatch(MailboxReducerEvent.MailClaimFinished(mailId, isClaimed = false))
                        dispatch(MailboxReducerEvent.BoxOpeningFailed(BoxOpeningFailure.AlreadyGone))
                    } else {
                        // 응답의 상자 번호가 우선이다. 없거나 앱이 모르는 번호면 목록의 번호로 정한다.
                        val opened = chest?.let { chestGradeOf(reward.rewardBox?.imageId) ?: it }
                        dispatch(MailboxReducerEvent.BoxOpeningOpened(opened, rewards))
                    }
                }
                .onFailure {
                    dispatch(MailboxReducerEvent.MailClaimFinished(mailId, isClaimed = false))
                    failBoxOpening(it)
                }
        }
    }

    /** 우편을 받지 못했다. 로그인이 만료됐으면 장면이 만료 안내를 덮지 않게 바로 닫는다. */
    private fun failBoxOpening(cause: Throwable) {
        val isExpired = (cause as? HttpResponseException)?.isSessionExpired() == true
        dispatch(if (isExpired) MailboxReducerEvent.BoxOpeningEnded else MailboxReducerEvent.BoxOpeningFailed(BoxOpeningFailure.Error))
    }

    /**
     * 받기 장면을 닫는다. 답을 기다리는 동안에는 닫지 않는다.
     * 받은 우편은 장면이 목록을 덮기 전에 바뀌어 보이지 않게 이때 받았어요로 바꾸고, 받지 못했으면 까닭에 맞게 목록과 안내를 되돌린다.
     * 장면의 버튼과 목록의 모두 받기가 같은 자리에 있어, 두 번 누른 것이 목록에 닿지 않게 잠깐 받기를 막는다.
     */
    private fun closeBoxOpening() {
        val opening = currentState.boxOpening ?: return
        if (opening.rewards == null && opening.failure == null) return
        claimBlockJob = viewModelScope.launch { delay(CLAIM_BLOCK_MILLIS) }
        if (opening.failure == null) {
            if (opening.isClaimAll) {
                dispatch(MailboxReducerEvent.ClaimAllFinished(isClaimed = true))
                needsReload = true
            } else {
                dispatch(MailboxReducerEvent.MailClaimFinished(opening.mailId, isClaimed = true))
            }
        }
        dispatch(MailboxReducerEvent.BoxOpeningEnded)
        val tutorial = currentState.tutorial?.takeIf { it.isWaitingForBox }
        when (opening.failure) {
            // 안내대로 상자를 열어 끝까지 봤다.
            null -> {
                if (tutorial != null) finishMailboxStep()
                reloadMailsIfNeeded()
            }
            BoxOpeningFailure.AlreadyGone -> {
                // 안내하던 상자가 사라졌다. 목록을 다시 받은 뒤 새로 고른다.
                if (tutorial != null) dispatch(MailboxReducerEvent.TutorialChanged(null))
                loadMails()
            }
            BoxOpeningFailure.Error -> {
                // 받지 못했으니 같은 상자의 열기를 다시 가리킨다.
                if (tutorial != null) dispatch(MailboxReducerEvent.TutorialChanged(tutorial.copy(isWaitingForBox = false)))
                // 답만 오지 않고 서버는 이미 줬을 수 있다. 받지 못했다고 장면이 이미 알렸으니, 다시 읽지 못해도
                // 로그인 만료만 안내하고 지금 목록을 그대로 둔다.
                loadMails(commonErrors = CommonErrorPolicy.SESSION_ONLY)
            }
        }
    }

    /**
     * 안 받은 우편을 모두 받는다. 상자 하나를 열 때와 같은 연출로, 누르는 즉시 상자가 무대에 나와 응답을 기다리고
     * 받은 보상의 합계를 상자에서 꺼내 보여 준다. 상자는 받을 우편 중 가장 높은 등급이고, 상자 우편이 없으면 상자 없이 물건만 보인다.
     * 서버는 불러오지 않은 묶음까지 받으므로, 장면을 닫을 때 화면의 우편을 받았어요로 바꾸고 목록을 다시 받는다.
     */
    private fun claimAll() {
        val items = currentState.items
        if (items.isClaimingAll || !items.hasUnclaimed || currentState.boxOpening != null || claimBlockJob?.isActive == true) return
        val chest = items.mails.filterNot { it.isClaimed }.mapNotNull { it.chest() }.maxOrNull()
        stopLoadingMails()
        dispatch(MailboxReducerEvent.ClaimAllStarted)
        dispatch(
            MailboxReducerEvent.BoxOpeningStarted(
                BoxOpeningUiState(mailId = CLAIM_ALL_OPENING_ID, chest = chest, isClaimAll = true),
            ),
        )
        viewModelScope.launch {
            claimAllMails()
                .onSuccess { reward ->
                    val rewards = reward.toBoxRewards()
                    if (rewards.isEmpty()) {
                        // 그사이 다른 기기에서 받았거나 기한이 지나 받을 우편이 없었다. 장면이 닫히면 목록을 다시 받는다.
                        dispatch(MailboxReducerEvent.ClaimAllFinished(isClaimed = false))
                        dispatch(MailboxReducerEvent.BoxOpeningFailed(BoxOpeningFailure.AlreadyGone))
                    } else {
                        dispatch(MailboxReducerEvent.BoxOpeningOpened(chest, rewards))
                    }
                }
                .onFailure {
                    dispatch(MailboxReducerEvent.ClaimAllFinished(isClaimed = false))
                    failBoxOpening(it)
                }
        }
    }

    /** 받은 우편을 목록에서 바로 빼고 서버에서 지운다. 실패하면 원래 자리에 되살리고 안내한다. 안 받은 우편은 지울 수 없다. */
    private fun deleteMailRow(mailId: Long) {
        val index = currentState.items.mails.indexOfFirst { it.mailId == mailId }
        if (index < 0) return
        val row = currentState.items.mails[index]
        if (!row.isClaimed) return
        startRowChange()
        dispatch(MailboxReducerEvent.MailRemoved(mailId))
        viewModelScope.launch {
            deleteMail(mailId)
                .onSuccess {
                    messageHelper.showSnackBar(
                        messageRes = R.string.mailbox_deleted,
                        callToActionText = strings.get(R.string.mailbox_undo),
                        onClickCTA = { onIntent(MailboxIntent.UndoDeleteMail(row, index)) },
                    )
                }
                .onFailure {
                    dispatch(MailboxReducerEvent.MailRestored(row, index))
                    messageHelper.showSnackBar(iconType = IconType.ERROR, messageRes = R.string.mailbox_delete_failed)
                }
            finishRowChange()
        }
    }

    /** 우편 되돌리기. 화면에는 바로 되살리고, 스낵바는 화면을 떠난 뒤에도 눌릴 수 있어 복구 요청은 [ioScope]에서 보낸다. */
    private fun undoDeleteMail(row: MailRowUiModel, index: Int) {
        startRowChange()
        dispatch(MailboxReducerEvent.MailRestored(row, index))
        val restoring = ioScope.launch {
            restoreMail(row.mailId).onFailure {
                dispatch(MailboxReducerEvent.MailRemoved(row.mailId))
                messageHelper.showSnackBar(iconType = IconType.ERROR, messageRes = R.string.mailbox_restore_failed)
            }
        }
        viewModelScope.launch {
            restoring.join()
            finishRowChange()
        }
    }

    private companion object {
        /** 모두 받기 연출의 [BoxOpeningUiState.mailId]. 서버 우편 id는 양수라 겹치지 않는다. */
        const val CLAIM_ALL_OPENING_ID = -1L

        /** 다시 시도가 바로 실패해도 불러오는 중을 보여 주는 시간. */
        const val RETRY_LOADING_MILLIS = 500L

        /** 받기 장면을 닫은 뒤 받기를 무시하는 시간. 버튼 모양은 바꾸지 않는다. */
        const val CLAIM_BLOCK_MILLIS = 700L
    }
}

/** 받은 우편으로 바꾼다. 보상 상자는 열린 상자 그림으로 바뀐다. */
private fun ImmutableList<MailRowUiModel>.markClaimed(predicate: (MailRowUiModel) -> Boolean): ImmutableList<MailRowUiModel> =
    map { if (predicate(it)) it.claimed() else it }.toImmutableList()

private fun MailRowUiModel.claimed(): MailRowUiModel = copy(
    isClaimed = true,
    remainingDays = null,
    imageUrl = if (category == MailCategory.REWARD_BOX && imageId != null) {
        mailImageUrl(category, imageId, isClaimed = true)
    } else {
        imageUrl
    },
)

/** 서버의 상자 번호에 맞는 등급. 번호가 없거나 앱이 모르는 번호면 null이다. */
private fun chestGradeOf(imageId: Long?): ChestGrade? = when (imageId) {
    1L -> ChestGrade.Bronze
    2L -> ChestGrade.Silver
    3L -> ChestGrade.Gold
    else -> null
}

/** 우편을 받을 때 여는 상자. 보상 상자가 아니면 null이다. */
private fun MailRowUiModel.chest(): ChestGrade? =
    if (category == MailCategory.REWARD_BOX) chestGradeOf(imageId) ?: FallbackChest else null

/** 상자 우편인데 등급을 모를 때 여는 상자. */
private val FallbackChest = ChestGrade.Bronze

/** 상자에서 나온 보상. 코인을 먼저, 아이템은 받은 순서대로 둔다. */
private fun RewardVO.toBoxRewards(): ImmutableList<BoxRewardUiModel> = buildList {
    coin?.takeIf { it.quantity > 0 }?.let { coin ->
        add(BoxRewardUiModel.Coin(quantity = coin.quantity))
    }
    items.forEach { item ->
        add(
            BoxRewardUiModel.Item(
                imageUrl = item.imageId?.let(NyummyCdn::itemUrl).orEmpty(),
                name = item.name,
                quantity = item.quantity,
            ),
        )
    }
}.toImmutableList()

private fun List<MailVO>.toMailRowUiModels(): ImmutableList<MailRowUiModel> {
    val now = System.currentTimeMillis()
    return map { it.toRowUiModel(now) }.toImmutableList()
}

private fun MailVO.toRowUiModel(nowMillis: Long) = MailRowUiModel(
    mailId = mailId,
    category = category,
    title = title,
    content = content,
    imageUrl = mailImageUrl(category, imageId, isClaimed),
    timeLabel = listTimeLabel(createdAtMillis, nowMillis),
    remainingDays = expiresAtMillis?.takeUnless { isClaimed }?.let { mailRemainingDays(it, nowMillis) },
    isClaimed = isClaimed,
    imageId = imageId,
)
