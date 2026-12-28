package com.dandi.nyummy.mailbox.presentation.list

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
import com.dandi.nyummy.common.presentation.helper.StringProvider
import com.dandi.nyummy.common.presentation.reward.scene.ChestGrade
import com.dandi.nyummy.mailbox.domain.ClaimAllMailsUseCase
import com.dandi.nyummy.mailbox.domain.ClaimMailUseCase
import com.dandi.nyummy.mailbox.domain.DeleteMailUseCase
import com.dandi.nyummy.mailbox.domain.GetMailsUseCase
import com.dandi.nyummy.mailbox.domain.MailboxRepository
import com.dandi.nyummy.mailbox.domain.RestoreMailUseCase
import com.dandi.nyummy.mailbox.entity.MailCategory
import com.dandi.nyummy.mailbox.entity.MailPageVO
import com.dandi.nyummy.mailbox.entity.MailVO
import com.dandi.nyummy.mailbox.entity.RewardBoxVO
import com.dandi.nyummy.mailbox.entity.RewardCoinVO
import com.dandi.nyummy.mailbox.entity.RewardItemVO
import com.dandi.nyummy.mailbox.entity.RewardVO
import com.dandi.nyummy.mailbox.presentation.R
import com.dandi.nyummy.tti.TTIHelper
import com.dandi.nyummy.tti.TTIMetaData
import com.dandi.nyummy.tti.TTIPage
import com.dandi.nyummy.tti.TimelineCategory
import kotlinx.collections.immutable.persistentListOf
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
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class MailboxItemTabViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val repository = FakeMailboxRepository()
    private val messageHelper = RecordingMessageHelper()
    private val navigationHelper = RecordingNavigationHelper()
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
    fun `화면이 보일 때 우편을 받는다`() = runTest(testDispatcher) {
        repository.mailPage = MailPageVO(mails = listOf(mail(1), mail(2, isClaimed = true)))
        val viewModel = createViewModel()

        viewModel.onIntent(MailboxIntent.ScreenResumed)
        advanceUntilIdle()

        val items = viewModel.uiState.value.items
        assertEquals(listOf(1L, 2L), items.mails.map { it.mailId })
        assertTrue(items.hasUnclaimed)
    }

    @Test
    fun `첫 목록을 불러오지 못하면 빈 화면이 아니라 다시 시도를 보인다`() = runTest(testDispatcher) {
        repository.mailsOverride = { throw IOException("offline") }

        val items = loadedViewModel().uiState.value.items

        assertTrue(items.isLoadFailed)
        assertFalse(items.isEmpty)
    }

    @Test
    fun `다시 시도를 여러 번 눌러도 요청은 하나고 읽는 동안에는 안내를 내린다`() = runTest(testDispatcher) {
        repository.mailsOverride = { throw IOException("offline") }
        val viewModel = loadedViewModel()
        val response = CompletableDeferred<MailPageVO>()
        repository.mailsOverride = { response.await() }

        repeat(3) { viewModel.onIntent(MailboxIntent.RetryLoad) }
        runCurrent()

        assertEquals(2, repository.mailRequests.size)
        assertFalse(viewModel.uiState.value.items.isLoadFailed)
        assertFalse(viewModel.uiState.value.items.isLoaded)

        response.complete(MailPageVO(mails = listOf(mail(1))))
        advanceUntilIdle()

        assertEquals(listOf(1L), viewModel.uiState.value.items.mails.map { it.mailId })
        assertFalse(viewModel.uiState.value.items.isLoadFailed)
    }

    @Test
    fun `다시 시도도 실패하면 다시 시도를 또 보인다`() = runTest(testDispatcher) {
        repository.mailsOverride = { throw IOException("offline") }
        val viewModel = loadedViewModel()

        viewModel.onIntent(MailboxIntent.RetryLoad)
        advanceUntilIdle()

        assertEquals(2, repository.mailRequests.size)
        assertTrue(viewModel.uiState.value.items.isLoadFailed)
    }

    @Test
    fun `목록이 보이는데 다시 읽기나 다음 묶음이 실패하면 목록을 그대로 둔다`() = runTest(testDispatcher) {
        repository.mailPage = MailPageVO(mails = listOf(mail(1), mail(2)), nextCursor = 2)
        val viewModel = loadedViewModel()
        repository.mailsOverride = { throw IOException("offline") }

        listOf(MailboxIntent.ReachMailListEnd, MailboxIntent.ScreenResumed).forEach { intent ->
            viewModel.onIntent(intent)
            advanceUntilIdle()

            val items = viewModel.uiState.value.items
            assertEquals(listOf(1L, 2L), items.mails.map { it.mailId })
            assertFalse(items.isLoadFailed)
            assertFalse(items.isLoadingMore)
        }
        assertEquals(3, repository.mailRequests.size)
    }

    @Test
    fun `행 그림은 우편 종류의 CDN 경로에 그림 번호를 붙인 주소다`() = runTest(testDispatcher) {
        repository.mailPage = MailPageVO(
            mails = listOf(
                mail(1).copy(category = MailCategory.REWARD_BOX, imageId = 3L),
                mail(2).copy(category = MailCategory.ITEM, imageId = 12L),
                mail(3).copy(imageId = null),
            ),
        )
        val viewModel = createViewModel()

        viewModel.onIntent(MailboxIntent.ScreenResumed)
        advanceUntilIdle()

        assertEquals(
            listOf("https://cdn.nyummy.co.kr/reward-boxes/closed/3.webp", "https://cdn.nyummy.co.kr/items/12.webp", ""),
            viewModel.uiState.value.items.mails.map { it.imageUrl },
        )
    }

    @Test
    fun `남은 기간은 올림한 날 수이고 받은 우편이면 없다`() = runTest(testDispatcher) {
        val now = System.currentTimeMillis()
        repository.mailPage = MailPageVO(
            mails = listOf(
                mail(1, expiresAtMillis = now + DAY_MILLIS + DAY_MILLIS / 2),
                mail(2, isClaimed = true, expiresAtMillis = now + DAY_MILLIS),
                mail(3, expiresAtMillis = null),
            ),
        )
        val viewModel = loadedViewModel()

        val mails = viewModel.uiState.value.items.mails
        assertEquals(2, mails[0].remainingDays)
        assertNull(mails[1].remainingDays)
        assertNull(mails[2].remainingDays)
    }

    @Test
    fun `받은 우편은 장면을 닫을 때 그 행만 받았어요로 바뀐다`() = runTest(testDispatcher) {
        repository.mailPage = MailPageVO(mails = listOf(mail(1), mail(2)))
        repository.claimOverride = { RewardVO(coin = RewardCoinVO(quantity = 100)) }
        val viewModel = loadedViewModel()

        viewModel.onIntent(MailboxIntent.ClaimMail(1))
        advanceUntilIdle()
        assertFalse("장면이 덮기 전에 목록이 바뀌어 보이면 안 된다", viewModel.uiState.value.items.mails.any { it.isClaimed })

        viewModel.onIntent(MailboxIntent.CloseBoxOpening)

        val items = viewModel.uiState.value.items
        assertEquals(listOf(true, false), items.mails.map { it.isClaimed })
        assertTrue(items.claimingMailIds.isEmpty())
    }

    @Test
    fun `받는 중에 다시 눌러도 한 번만 요청한다`() = runTest(testDispatcher) {
        repository.mailPage = MailPageVO(mails = listOf(mail(1)))
        val gate = CompletableDeferred<RewardVO>()
        repository.claimOverride = { gate.await() }
        val viewModel = loadedViewModel()

        viewModel.onIntent(MailboxIntent.ClaimMail(1))
        runCurrent()
        assertTrue(viewModel.uiState.value.items.isClaiming(1))
        viewModel.onIntent(MailboxIntent.ClaimMail(1))
        gate.complete(RewardVO.empty)
        advanceUntilIdle()

        assertEquals(listOf(1L), repository.claimedMailIds)
    }

    @Test
    fun `모두 받기를 누르면 받을 상자 중 가장 높은 등급으로 연출을 띄우고 받은 보상의 합계로 연다`() = runTest(testDispatcher) {
        repository.mailPage = MailPageVO(
            mails = listOf(box(1, imageId = 1L), box(2, imageId = 3L).copy(isClaimed = true), box(3, imageId = 2L), mail(4)),
        )
        val claimGate = CompletableDeferred<RewardVO>()
        repository.claimAllOverride = { claimGate.await() }
        val viewModel = loadedViewModel()
        val requestsBefore = repository.mailRequests.size

        viewModel.onIntent(MailboxIntent.ClaimAllMails)
        runCurrent()

        // 이미 받은 골드 상자는 빼고, 받을 상자 중 가장 높은 실버 상자다.
        val waiting = viewModel.uiState.value.boxOpening!!
        assertNull(waiting.rewards)
        assertEquals(ChestGrade.Silver, waiting.chest)
        assertTrue(viewModel.uiState.value.items.isClaimingAll)

        claimGate.complete(
            RewardVO(
                coin = RewardCoinVO(quantity = 300, imageId = 1L),
                items = listOf(RewardItemVO(imageId = 5L, name = "가을 담요", quantity = 2)),
            ),
        )
        runCurrent()

        val opening = viewModel.uiState.value.boxOpening!!
        assertEquals(
            listOf(
                BoxRewardUiModel.Coin(quantity = 300),
                BoxRewardUiModel.Item(imageUrl = "https://cdn.nyummy.co.kr/items/5.webp", name = "가을 담요", quantity = 2),
            ),
            opening.rewards,
        )
        assertEquals(requestsBefore, repository.mailRequests.size)

        // 다시 받기 전에 화면 상태를 보려고 목록 응답을 멈춰 둔다.
        val mailsGate = CompletableDeferred<MailPageVO>()
        repository.mailsOverride = { mailsGate.await() }
        viewModel.onIntent(MailboxIntent.CloseBoxOpening)
        runCurrent()

        val items = viewModel.uiState.value.items
        assertTrue(items.mails.all { it.isClaimed })
        assertFalse(items.isClaimingAll)
        assertEquals(1, repository.claimAllCount)
        assertEquals(requestsBefore + 1, repository.mailRequests.size)
        assertTrue(messageHelper.snackBars.isEmpty())
        mailsGate.complete(MailPageVO.empty)
        advanceUntilIdle()
    }

    @Test
    fun `상자 우편 없이 모두 받으면 상자 그림 없이 연다`() = runTest(testDispatcher) {
        repository.mailPage = MailPageVO(mails = listOf(mail(1)))
        repository.claimAllOverride = { RewardVO(coin = RewardCoinVO(quantity = 100)) }
        val viewModel = loadedViewModel()

        viewModel.onIntent(MailboxIntent.ClaimAllMails)
        advanceUntilIdle()

        val opening = viewModel.uiState.value.boxOpening!!
        assertNull(opening.chest)
        assertTrue(opening.isClaimAll)
        assertEquals(listOf(BoxRewardUiModel.Coin(quantity = 100)), opening.rewards)
    }

    @Test
    fun `모두 받기로 받은 보상이 없으면 장면에 적고 닫을 때 목록을 다시 받는다`() = runTest(testDispatcher) {
        repository.mailPage = MailPageVO(mails = listOf(mail(1)))
        val viewModel = loadedViewModel()
        val requestsBefore = repository.mailRequests.size

        viewModel.onIntent(MailboxIntent.ClaimAllMails)
        advanceUntilIdle()

        assertEquals(BoxOpeningFailure.AlreadyGone, viewModel.uiState.value.boxOpening?.failure)
        assertFalse(viewModel.uiState.value.items.mails.single().isClaimed)
        assertTrue(messageHelper.snackBars.isEmpty())
        assertEquals(requestsBefore, repository.mailRequests.size)

        viewModel.onIntent(MailboxIntent.CloseBoxOpening)
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.boxOpening)
        assertTrue(messageHelper.snackBars.isEmpty())
        assertEquals(requestsBefore + 1, repository.mailRequests.size)
    }

    @Test
    fun `받다가 로그인이 만료되면 장면을 닫아 만료 안내를 덮지 않는다`() = runTest(testDispatcher) {
        repository.mailPage = MailPageVO(mails = listOf(mail(1)))
        repository.claimAllOverride = { throw httpException(401) }
        val viewModel = loadedViewModel()

        viewModel.onIntent(MailboxIntent.ClaimAllMails)
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.boxOpening)
    }

    @Test
    fun `모두 받기에 실패하면 스낵바와 공통 창 없이 장면에만 적는다`() = runTest(testDispatcher) {
        repository.mailPage = MailPageVO(mails = listOf(mail(1)))
        repository.claimAllOverride = { throw httpException(500) }
        val viewModel = loadedViewModel()

        viewModel.onIntent(MailboxIntent.ClaimAllMails)
        advanceUntilIdle()

        assertEquals(BoxOpeningFailure.Error, viewModel.uiState.value.boxOpening?.failure)
        val items = viewModel.uiState.value.items
        assertFalse(items.isClaimingAll)
        assertFalse(items.mails.single().isClaimed)

        viewModel.onIntent(MailboxIntent.CloseBoxOpening)

        assertNull(viewModel.uiState.value.boxOpening)
        assertTrue(messageHelper.snackBars.isEmpty())
        assertTrue(messageHelper.dialogs.isEmpty())
    }

    @Test
    fun `상자 연출 중에는 모두 받기를 하지 않는다`() = runTest(testDispatcher) {
        repository.mailPage = MailPageVO(mails = listOf(box(1), mail(2)))
        val viewModel = loadedViewModel()

        viewModel.onIntent(MailboxIntent.ClaimMail(1))
        advanceUntilIdle()
        viewModel.onIntent(MailboxIntent.ClaimAllMails)
        advanceUntilIdle()

        assertEquals(0, repository.claimAllCount)
        assertEquals(1L, viewModel.uiState.value.boxOpening?.mailId)
    }

    @Test
    fun `장면을 닫고 0점7초 동안은 받기와 모두 받기를 무시하고 버튼은 그대로 둔다`() = runTest(testDispatcher) {
        repository.mailPage = MailPageVO(mails = listOf(mail(1), mail(2), box(3)))
        val viewModel = loadedViewModel()
        // 받은 장면의 계속하기와 받지 못한 장면의 확인이 같다.
        val answers = listOf<suspend (Long) -> RewardVO>(
            { RewardVO(coin = RewardCoinVO(quantity = 100)) },
            { throw httpException(500) },
        )
        for ((index, answer) in answers.withIndex()) {
            repository.claimOverride = answer
            viewModel.onIntent(MailboxIntent.ClaimMail(index + 1L))
            advanceUntilIdle()
            viewModel.onIntent(MailboxIntent.CloseBoxOpening)

            for (wait in listOf(0L, 699L)) {
                advanceTimeBy(wait)
                viewModel.onIntent(MailboxIntent.ClaimAllMails)
                viewModel.onIntent(MailboxIntent.ClaimMail(3))
                assertNull(viewModel.uiState.value.boxOpening)
                assertFalse(viewModel.uiState.value.items.isClaiming(3))
            }
            advanceTimeBy(2)
        }
        assertEquals(listOf(1L, 2L), repository.claimedMailIds)
        assertEquals(0, repository.claimAllCount)

        viewModel.onIntent(MailboxIntent.ClaimAllMails)
        advanceUntilIdle()
        assertEquals(1, repository.claimAllCount)
    }

    @Test
    fun `상점에서 산 물건을 하나 받을 때만 제목이 다르다`() = runTest(testDispatcher) {
        repository.mailPage = MailPageVO(mails = listOf(mail(1), box(2), mail(3).copy(category = MailCategory.ITEM)))
        repository.claimOverride = { RewardVO(coin = RewardCoinVO(quantity = 100)) }
        repository.claimAllOverride = { RewardVO(coin = RewardCoinVO(quantity = 100)) }
        val viewModel = loadedViewModel()

        val titles = listOf(MailboxIntent.ClaimMail(1), MailboxIntent.ClaimMail(2), MailboxIntent.ClaimAllMails, MailboxIntent.ClaimMail(3))
            .map { intent ->
                // 모두 받은 뒤에도 목록을 다시 받아 안 받은 우편으로 되돌린다.
                viewModel.onIntent(MailboxIntent.ScreenResumed)
                advanceUntilIdle()
                viewModel.onIntent(intent)
                advanceUntilIdle()
                viewModel.uiState.value.boxOpening?.titleRes.also { viewModel.onIntent(MailboxIntent.CloseBoxOpening) }
            }

        val reward = R.string.mailbox_box_open_title
        assertEquals(listOf(reward, reward, reward, R.string.mailbox_box_purchase_title), titles)
    }

    @Test
    fun `행은 지우거나 되살릴 때만 미끄러지고 우편을 받거나 목록을 다시 받으면 바로 옮긴다`() = runTest(testDispatcher) {
        repository.mailPage = MailPageVO(mails = listOf(mail(1, isClaimed = true), mail(2)))
        repository.claimAllOverride = { RewardVO(coin = RewardCoinVO(quantity = 100)) }
        val viewModel = loadedViewModel()
        assertFalse(viewModel.uiState.value.items.slidesRows)

        viewModel.onIntent(MailboxIntent.DeleteMail(1))
        assertTrue(viewModel.uiState.value.items.slidesRows)

        viewModel.onIntent(MailboxIntent.ScreenResumed)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.items.slidesRows)

        viewModel.onIntent(MailboxIntent.DeleteMail(1))
        viewModel.onIntent(MailboxIntent.ClaimAllMails)
        advanceUntilIdle()
        viewModel.onIntent(MailboxIntent.CloseBoxOpening)
        assertFalse(viewModel.uiState.value.items.slidesRows)
    }

    @Test
    fun `안 받은 우편이 없으면 모두 받기를 요청하지 않는다`() = runTest(testDispatcher) {
        repository.mailPage = MailPageVO(mails = listOf(mail(1, isClaimed = true)))
        val viewModel = loadedViewModel()

        viewModel.onIntent(MailboxIntent.ClaimAllMails)
        advanceUntilIdle()

        assertEquals(0, repository.claimAllCount)
    }

    @Test
    fun `안 받은 우편은 지울 수 없다`() = runTest(testDispatcher) {
        repository.mailPage = MailPageVO(mails = listOf(mail(1)))
        val viewModel = loadedViewModel()

        viewModel.onIntent(MailboxIntent.DeleteMail(1))
        advanceUntilIdle()

        assertTrue(repository.deletedMailIds.isEmpty())
        assertEquals(1, viewModel.uiState.value.items.mails.size)
    }

    @Test
    fun `받은 우편을 지우면 목록에서 빼고 되돌리기로 원래 자리에 되살린다`() = runTest(testDispatcher) {
        repository.mailPage = MailPageVO(mails = listOf(mail(1, isClaimed = true), mail(2, isClaimed = true)))
        val viewModel = loadedViewModel()

        viewModel.onIntent(MailboxIntent.DeleteMail(1))
        advanceUntilIdle()

        assertEquals(listOf(2L), viewModel.uiState.value.items.mails.map { it.mailId })
        val snackBar = messageHelper.snackBars.single()
        assertEquals(TestMailboxStrings.get(R.string.mailbox_undo), snackBar.callToActionText)

        snackBar.onClickCTA?.invoke()
        advanceUntilIdle()

        assertEquals(listOf(1L, 2L), viewModel.uiState.value.items.mails.map { it.mailId })
        assertEquals(listOf(1L), repository.restoredMailIds)
    }

    @Test
    fun `지우기 전에 보낸 목록 읽기가 늦게 와도 지운 우편이 되살아나지 않는다`() = runTest(testDispatcher) {
        repository.mailPage = MailPageVO(mails = listOf(mail(1, isClaimed = true), mail(2)))
        val viewModel = loadedViewModel()
        val lateMails = holdNextMails(viewModel)

        viewModel.onIntent(MailboxIntent.DeleteMail(1))
        assertEquals(listOf(2L), viewModel.uiState.value.items.mails.map { it.mailId })
        lateMails.complete(MailPageVO(mails = listOf(mail(1, isClaimed = true), mail(2))))
        advanceUntilIdle()

        // 멈춘 읽기는 지운 뒤에 다시 한다.
        assertEquals(3, repository.mailRequests.size)
        assertEquals(listOf(2L, 3L), viewModel.uiState.value.items.mails.map { it.mailId })
    }

    @Test
    fun `되돌리기 전에 보낸 목록 읽기가 늦게 와도 되살린 우편이 사라지지 않는다`() = runTest(testDispatcher) {
        repository.mailPage = MailPageVO(mails = listOf(mail(2, isClaimed = true), mail(3)))
        val viewModel = loadedViewModel()
        viewModel.onIntent(MailboxIntent.DeleteMail(2))
        advanceUntilIdle()
        val lateMails = holdNextMails(viewModel)

        messageHelper.snackBars.single().onClickCTA?.invoke()
        lateMails.complete(MailPageVO(mails = listOf(mail(3))))
        runCurrent()

        assertEquals(listOf(2L, 3L), viewModel.uiState.value.items.mails.map { it.mailId })
    }

    @Test
    fun `받기 전에 보낸 목록 읽기가 늦게 와도 받은 우편이 받기 전으로 돌아가지 않는다`() = runTest(testDispatcher) {
        repository.mailPage = MailPageVO(mails = listOf(mail(2)))
        repository.claimOverride = { RewardVO(coin = RewardCoinVO(quantity = 10)) }
        val viewModel = loadedViewModel()
        val lateMails = holdNextMails(viewModel)

        viewModel.onIntent(MailboxIntent.ClaimMail(2))
        runCurrent()
        // 장면이 떠 있는 동안 화면이 다시 보여도 장면을 닫은 뒤에 읽는다.
        viewModel.onIntent(MailboxIntent.ScreenResumed)
        runCurrent()
        assertEquals(2, repository.mailRequests.size)

        viewModel.onIntent(MailboxIntent.CloseBoxOpening)
        lateMails.complete(MailPageVO(mails = listOf(mail(2))))
        assertTrue(viewModel.uiState.value.items.mails.single().isClaimed)

        advanceUntilIdle()
        assertEquals(3, repository.mailRequests.size)
    }

    /** 화면이 다시 보여 보낸 목록 읽기의 답을 붙잡아 둔다. 그 뒤의 읽기는 우편 2(받음)와 3을 바로 준다. */
    private fun TestScope.holdNextMails(viewModel: MailboxViewModel): CompletableDeferred<MailPageVO> {
        val held = CompletableDeferred<MailPageVO>()
        repository.mailsOverride = { held.await() }
        viewModel.onIntent(MailboxIntent.ScreenResumed)
        runCurrent()
        repository.mailsOverride = { MailPageVO(mails = listOf(mail(2, isClaimed = true), mail(3))) }
        return held
    }

    @Test
    fun `보상 상자를 열면 바로 그 상자로 연출을 시작하고 응답이 오면 받은 보상으로 열린다`() = runTest(testDispatcher) {
        repository.mailPage = MailPageVO(mails = listOf(box(1, imageId = 2L)))
        val gate = CompletableDeferred<RewardVO>()
        repository.claimOverride = { gate.await() }
        val viewModel = loadedViewModel()

        viewModel.onIntent(MailboxIntent.ClaimMail(1))
        runCurrent()

        val waiting = viewModel.uiState.value.boxOpening!!
        assertNull(waiting.rewards)
        assertEquals(ChestGrade.Silver, waiting.chest)
        assertEquals("상자 1", waiting.mailTitle)

        gate.complete(
            RewardVO(
                coin = RewardCoinVO(quantity = 100, imageId = 1L),
                items = listOf(RewardItemVO(imageId = 5L, name = "가을 담요", quantity = 2)),
                rewardBox = RewardBoxVO(imageId = 3L),
            ),
        )
        advanceUntilIdle()

        val opening = viewModel.uiState.value.boxOpening!!
        // 응답의 상자 번호가 목록의 번호보다 우선이다.
        assertEquals(ChestGrade.Gold, opening.chest)
        assertEquals(
            listOf(
                BoxRewardUiModel.Coin(quantity = 100),
                BoxRewardUiModel.Item(imageUrl = "https://cdn.nyummy.co.kr/items/5.webp", name = "가을 담요", quantity = 2),
            ),
            opening.rewards,
        )
        viewModel.onIntent(MailboxIntent.CloseBoxOpening)
        val row = viewModel.uiState.value.items.mails.single()
        assertTrue(row.isClaimed)
        assertEquals("https://cdn.nyummy.co.kr/reward-boxes/opened/2.webp", row.imageUrl)
        assertTrue(messageHelper.snackBars.isEmpty())
    }

    @Test
    fun `답을 기다리는 동안에는 닫지 않고 보상을 받은 뒤에 닫는다`() = runTest(testDispatcher) {
        repository.mailPage = MailPageVO(mails = listOf(box(1)))
        val gate = CompletableDeferred<RewardVO>()
        repository.claimOverride = { gate.await() }
        val viewModel = loadedViewModel()

        viewModel.onIntent(MailboxIntent.ClaimMail(1))
        runCurrent()
        viewModel.onIntent(MailboxIntent.CloseBoxOpening)
        assertEquals(1L, viewModel.uiState.value.boxOpening?.mailId)

        gate.complete(RewardVO(coin = RewardCoinVO(quantity = 59)))
        advanceUntilIdle()
        viewModel.onIntent(MailboxIntent.CloseBoxOpening)
        assertNull(viewModel.uiState.value.boxOpening)
    }

    @Test
    fun `앱이 모르는 상자 번호면 목록의 번호로 열고 그것도 모르면 브론즈로 연다`() = runTest(testDispatcher) {
        repository.mailPage = MailPageVO(mails = listOf(box(1, imageId = 2L), box(2, imageId = 99L)))
        repository.claimOverride = { RewardVO(coin = RewardCoinVO(quantity = 59), rewardBox = RewardBoxVO(imageId = 99L)) }
        val viewModel = loadedViewModel()

        for ((mailId, chest) in listOf(1L to ChestGrade.Silver, 2L to ChestGrade.Bronze)) {
            viewModel.onIntent(MailboxIntent.ClaimMail(mailId))
            advanceUntilIdle()
            assertEquals(chest, viewModel.uiState.value.boxOpening?.chest)
            viewModel.onIntent(MailboxIntent.CloseBoxOpening)
            advanceUntilIdle()
        }
    }

    @Test
    fun `연출 중에는 다른 상자를 열지 않는다`() = runTest(testDispatcher) {
        repository.mailPage = MailPageVO(mails = listOf(box(1), box(2)))
        val viewModel = loadedViewModel()

        viewModel.onIntent(MailboxIntent.ClaimMail(1))
        advanceUntilIdle()
        viewModel.onIntent(MailboxIntent.ClaimMail(2))
        advanceUntilIdle()

        assertEquals(listOf(1L), repository.claimedMailIds)
        assertEquals(1L, viewModel.uiState.value.boxOpening?.mailId)
    }

    @Test
    fun `이미 받았거나 사라진 우편이면 장면에 적고 닫을 때 목록을 다시 받는다`() = runTest(testDispatcher) {
        repository.mailPage = MailPageVO(mails = listOf(mail(1)))
        val viewModel = loadedViewModel()
        val requestsBefore = repository.mailRequests.size
        repository.claimOverride = { throw httpException(409, "api.mail.alreadyClaimed") }

        viewModel.onIntent(MailboxIntent.ClaimMail(1))
        advanceUntilIdle()

        val failed = viewModel.uiState.value.boxOpening!!
        assertEquals(BoxOpeningFailure.AlreadyGone, failed.failure)
        assertTrue(messageHelper.snackBars.isEmpty())
        assertEquals(requestsBefore, repository.mailRequests.size)

        viewModel.onIntent(MailboxIntent.CloseBoxOpening)
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.boxOpening)
        assertTrue(messageHelper.snackBars.isEmpty())
        assertEquals(requestsBefore + 1, repository.mailRequests.size)
        assertFalse(viewModel.uiState.value.items.mails.single().isClaimed)
    }

    @Test
    fun `우편을 받지 못하면 스낵바와 공통 창 없이 장면에만 적고 다시 받을 수 있게 남긴다`() = runTest(testDispatcher) {
        repository.mailPage = MailPageVO(mails = listOf(mail(1)))
        val viewModel = loadedViewModel()
        repository.claimOverride = { throw httpException(500) }

        viewModel.onIntent(MailboxIntent.ClaimMail(1))
        advanceUntilIdle()
        assertEquals(BoxOpeningFailure.Error, viewModel.uiState.value.boxOpening?.failure)

        viewModel.onIntent(MailboxIntent.CloseBoxOpening)

        assertNull(viewModel.uiState.value.boxOpening)
        assertTrue(messageHelper.snackBars.isEmpty())
        assertTrue(messageHelper.dialogs.isEmpty())
        assertTrue(viewModel.uiState.value.items.claimingMailIds.isEmpty())
        assertFalse(viewModel.uiState.value.items.mails.single().isClaimed)
    }

    @Test
    fun `답만 못 받고 서버가 이미 줬으면 닫을 때 다시 읽은 목록에 받았어요로 보인다`() = runTest(testDispatcher) {
        listOf(MailboxIntent.ClaimMail(1), MailboxIntent.ClaimAllMails).forEach { claim ->
            repository.mailPage = MailPageVO(mails = listOf(mail(1)))
            val viewModel = loadedViewModel()
            val lost: () -> RewardVO = {
                repository.mailPage = MailPageVO(mails = listOf(mail(1).copy(isClaimed = true)))
                throw IOException("lost")
            }
            repository.claimOverride = { lost() }
            repository.claimAllOverride = { lost() }

            viewModel.onIntent(claim)
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.items.mails.single().isClaimed)
            viewModel.onIntent(MailboxIntent.CloseBoxOpening)
            advanceUntilIdle()

            assertTrue(viewModel.uiState.value.items.mails.single().isClaimed)
            assertFalse(viewModel.uiState.value.items.hasUnclaimed)
        }
    }

    @Test
    fun `받지 못한 뒤 목록도 다시 읽지 못하면 안내를 겹치지 않고 지금 목록을 그대로 둔다`() = runTest(testDispatcher) {
        repository.mailPage = MailPageVO(mails = listOf(mail(1), mail(2)))
        val viewModel = loadedViewModel()
        val requestsBefore = repository.mailRequests.size
        repository.claimOverride = { throw IOException("offline") }
        repository.mailsOverride = { throw IOException("offline") }

        viewModel.onIntent(MailboxIntent.ClaimMail(1))
        advanceUntilIdle()
        viewModel.onIntent(MailboxIntent.CloseBoxOpening)
        advanceUntilIdle()

        val items = viewModel.uiState.value.items
        assertEquals(requestsBefore + 1, repository.mailRequests.size)
        assertEquals(listOf(1L, 2L), items.mails.map { it.mailId })
        assertTrue(items.mails.none { it.isClaimed })
        assertFalse(items.isLoadFailed)
        assertTrue(messageHelper.snackBars.isEmpty())
        assertTrue(messageHelper.dialogs.isEmpty())
    }

    @Test
    fun `받지 못한 뒤 다시 읽기는 서버 오류면 창 없이 목록을 두고 로그인 만료만 한 번 안내한다`() = runTest(testDispatcher) {
        repository.mailPage = MailPageVO(mails = listOf(mail(1), mail(2)))
        repository.claimOverride = { throw httpException(500) }

        listOf(500 to 0, 404 to 0, 401 to 1).forEach { (code, dialogs) ->
            repository.mailsOverride = { repository.mailPage }
            val viewModel = loadedViewModel()
            repository.mailsOverride = { throw httpException(code) }

            viewModel.onIntent(MailboxIntent.ClaimMail(1))
            advanceUntilIdle()
            viewModel.onIntent(MailboxIntent.CloseBoxOpening)
            advanceUntilIdle()

            assertEquals("$code", dialogs, messageHelper.dialogs.size)
            assertEquals(listOf(1L, 2L), viewModel.uiState.value.items.mails.map { it.mailId })
            assertEquals(0, navigationHelper.backCount)
        }
    }

    @Test
    fun `코인과 아이템 우편은 하나를 받아도 상자 없이 받은 것만 보인다`() = runTest(testDispatcher) {
        // 아이템 번호가 상자 번호와 같아도 상자로 보지 않는다.
        repository.mailPage = MailPageVO(mails = listOf(mail(1), mail(2).copy(category = MailCategory.ITEM, imageId = 3L)))
        val item = RewardItemVO(imageId = 3L, name = "가을 담요", quantity = 1)
        repository.claimOverride = { id -> if (id == 1L) RewardVO(coin = RewardCoinVO(quantity = 100)) else RewardVO(items = listOf(item)) }
        val viewModel = loadedViewModel()

        val expected = listOf(
            1L to BoxRewardUiModel.Coin(quantity = 100),
            2L to BoxRewardUiModel.Item(imageUrl = "https://cdn.nyummy.co.kr/items/3.webp", name = "가을 담요", quantity = 1),
        )
        for ((mailId, reward) in expected) {
            viewModel.onIntent(MailboxIntent.ClaimMail(mailId))
            assertNull(viewModel.uiState.value.boxOpening!!.chest)
            advanceUntilIdle()
            assertEquals(persistentListOf(reward), viewModel.uiState.value.boxOpening?.rewards)
            viewModel.onIntent(MailboxIntent.CloseBoxOpening)
            advanceUntilIdle()
        }
    }

    // region 첫 사용자 튜토리얼

    @Test
    fun `우편함 단계가 없으면 안내하지 않는다`() = runTest(testDispatcher) {
        repository.mailPage = MailPageVO(mails = listOf(box(1)))

        val viewModel = loadedViewModel()

        assertNull(viewModel.uiState.value.tutorial)
    }

    @Test
    fun `받지 않은 상자가 있으면 목록에서 가장 위의 받지 않은 상자의 열기를 가리킨다`() = runTest(testDispatcher) {
        tutorialHelper.pending += TutorialStep.MAILBOX
        repository.mailPage = MailPageVO(mails = listOf(mail(1), box(2).copy(isClaimed = true), box(3), box(4)))

        val viewModel = loadedViewModel()

        assertEquals(MailboxTutorialUiState(MailboxTutorialStage.OpenBox, boxMailId = 3), viewModel.uiState.value.tutorial)
    }

    @Test
    fun `받을 상자가 없으면 우편함을 소개하고 넘기면 우편함 단계를 마치고 뒤로가기를 가리킨다`() = runTest(testDispatcher) {
        tutorialHelper.pending += TutorialStep.MAILBOX
        repository.mailPage = MailPageVO(mails = listOf(mail(1)))
        val viewModel = loadedViewModel()
        assertEquals(MailboxTutorialStage.Intro, viewModel.uiState.value.tutorial?.stage)

        viewModel.onIntent(MailboxIntent.TutorialAdvance)
        advanceUntilIdle()

        assertEquals(MailboxTutorialStage.GoBack, viewModel.uiState.value.tutorial?.stage)
        assertFalse(TutorialStep.MAILBOX in tutorialHelper.pending)
    }

    @Test
    fun `안내대로 상자를 열고 연출을 닫으면 우편함 단계를 마치고 뒤로가기를 가리킨다`() = runTest(testDispatcher) {
        tutorialHelper.pending += TutorialStep.MAILBOX
        repository.mailPage = MailPageVO(mails = listOf(box(1)))
        val viewModel = loadedViewModel()

        viewModel.onIntent(MailboxIntent.ClaimMail(1))
        viewModel.onIntent(MailboxIntent.TutorialTargetClicked)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.tutorial!!.isWaitingForBox)
        assertTrue(TutorialStep.MAILBOX in tutorialHelper.pending)

        viewModel.onIntent(MailboxIntent.CloseBoxOpening)
        advanceUntilIdle()

        assertEquals(MailboxTutorialUiState(MailboxTutorialStage.GoBack), viewModel.uiState.value.tutorial)
        assertFalse(TutorialStep.MAILBOX in tutorialHelper.pending)
    }

    @Test
    fun `안내한 상자를 받지 못하면 장면을 닫은 뒤 같은 상자를 다시 가리킨다`() = runTest(testDispatcher) {
        tutorialHelper.pending += TutorialStep.MAILBOX
        repository.mailPage = MailPageVO(mails = listOf(box(1)))
        val viewModel = loadedViewModel()
        repository.claimOverride = { throw httpException(400) }

        viewModel.onIntent(MailboxIntent.ClaimMail(1))
        viewModel.onIntent(MailboxIntent.TutorialTargetClicked)
        advanceUntilIdle()
        viewModel.onIntent(MailboxIntent.CloseBoxOpening)

        assertEquals(MailboxTutorialUiState(MailboxTutorialStage.OpenBox, boxMailId = 1), viewModel.uiState.value.tutorial)
        assertTrue(TutorialStep.MAILBOX in tutorialHelper.pending)

        // 닫자마자 누른 열기는 무시하므로 안내도 그대로 둔다.
        viewModel.onIntent(MailboxIntent.ClaimMail(1))
        viewModel.onIntent(MailboxIntent.TutorialTargetClicked)
        assertFalse(viewModel.uiState.value.tutorial!!.isWaitingForBox)
    }

    @Test
    fun `안내한 상자를 답만 못 받고 이미 받았으면 다시 읽은 목록으로 안내를 새로 고른다`() = runTest(testDispatcher) {
        tutorialHelper.pending += TutorialStep.MAILBOX
        repository.mailPage = MailPageVO(mails = listOf(box(1), box(2)))
        val viewModel = loadedViewModel()
        repository.claimOverride = { throw IOException("lost") }

        fun loseAnswer(mailId: Long, after: List<MailVO>) {
            repository.mailPage = MailPageVO(mails = after)
            viewModel.onIntent(MailboxIntent.ClaimMail(mailId))
            viewModel.onIntent(MailboxIntent.TutorialTargetClicked)
            advanceUntilIdle()
            viewModel.onIntent(MailboxIntent.CloseBoxOpening)
            advanceUntilIdle()
        }

        loseAnswer(1, after = listOf(box(1).copy(isClaimed = true), box(2)))
        assertEquals(MailboxTutorialUiState(MailboxTutorialStage.OpenBox, boxMailId = 2), viewModel.uiState.value.tutorial)

        loseAnswer(2, after = listOf(box(1).copy(isClaimed = true), box(2).copy(isClaimed = true)))
        assertEquals(MailboxTutorialUiState(MailboxTutorialStage.Intro), viewModel.uiState.value.tutorial)
        assertTrue(TutorialStep.MAILBOX in tutorialHelper.pending)
    }

    @Test
    fun `건너뛰기를 누르면 남은 안내와 함께 확인을 띄우고 계속 배우면 닫는다`() = runTest(testDispatcher) {
        tutorialHelper.pending += TutorialStep.MAILBOX
        repository.mailPage = MailPageVO(mails = listOf(box(1)))
        val viewModel = loadedViewModel()

        viewModel.onIntent(MailboxIntent.TutorialSkip)

        assertEquals(
            listOf(NyummyTutorialLesson.OpenBox, NyummyTutorialLesson.DecorateRoom, NyummyTutorialLesson.CatHealth),
            viewModel.uiState.value.tutorial?.skipConfirm,
        )

        viewModel.onIntent(MailboxIntent.TutorialSkipCancelled)

        assertNull(viewModel.uiState.value.tutorial?.skipConfirm)
        assertEquals(MailboxTutorialStage.OpenBox, viewModel.uiState.value.tutorial?.stage)
    }

    @Test
    fun `건너뛰기를 확정하면 냐미 건강 이야기만 남기고 홈으로 돌아간다`() = runTest(testDispatcher) {
        tutorialHelper.pending += TutorialStep.entries
        repository.mailPage = MailPageVO(mails = listOf(box(1)))
        val viewModel = loadedViewModel()
        viewModel.onIntent(MailboxIntent.TutorialSkip)

        viewModel.onIntent(MailboxIntent.TutorialSkipConfirmed)
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.tutorial)
        assertEquals(setOf(TutorialStep.HEALTH_STORY), tutorialHelper.pending)
        assertEquals(1, navigationHelper.backCount)
    }

    // endregion

    private fun TestScope.loadedViewModel(): MailboxViewModel {
        val viewModel = createViewModel()
        viewModel.onIntent(MailboxIntent.ScreenResumed)
        advanceUntilIdle()
        return viewModel
    }

    private fun TestScope.createViewModel(): MailboxViewModel {
        fun <T : Any> deps(build: (MailboxRepository, ResourceHelper, MessageHelper, NavigationHelper, TTIHelper) -> T) =
            build(repository, FakeResourceHelper, messageHelper, navigationHelper, FakeTTIHelper)
        return MailboxViewModel(
            getMails = deps(::GetMailsUseCase),
            claimMail = deps(::ClaimMailUseCase),
            claimAllMails = deps(::ClaimAllMailsUseCase),
            deleteMail = deps(::DeleteMailUseCase),
            restoreMail = deps(::RestoreMailUseCase),
            navigationHelper = navigationHelper,
            messageHelper = messageHelper,
            tutorialHelper = tutorialHelper,
            strings = TestMailboxStrings,
            ioScope = this,
        )
    }

    private fun mail(id: Long, isClaimed: Boolean = false, expiresAtMillis: Long? = null) = MailVO(
        mailId = id,
        category = MailCategory.COIN,
        title = "코인 $id",
        isClaimed = isClaimed,
        expiresAtMillis = expiresAtMillis,
        createdAtMillis = System.currentTimeMillis(),
    )

    private fun box(id: Long, imageId: Long = 1L) = mail(id).copy(
        category = MailCategory.REWARD_BOX,
        title = "상자 $id",
        imageId = imageId,
    )

    private companion object {
        const val DAY_MILLIS = 24 * 60 * 60 * 1000L
    }
}

/** 우편 API를 흉내 내는 저장소. 응답을 멈추거나 실패시키려면 override를 바꾼다. */
private class FakeMailboxRepository : MailboxRepository {
    var mailPage: MailPageVO = MailPageVO.empty
    var mailsOverride: suspend () -> MailPageVO = { mailPage }
    var claimOverride: suspend (Long) -> RewardVO = { RewardVO.empty }
    val mailRequests = mutableListOf<Pair<Long?, Int>>()
    val claimedMailIds = mutableListOf<Long>()
    var claimAllOverride: suspend () -> RewardVO = { RewardVO.empty }
    var claimAllCount = 0
    val deletedMailIds = mutableListOf<Long>()
    val restoredMailIds = mutableListOf<Long>()

    override suspend fun getMails(cursor: Long?, size: Int): MailPageVO {
        mailRequests += cursor to size
        return mailsOverride()
    }

    override suspend fun claimMail(mailId: Long): RewardVO {
        claimedMailIds += mailId
        return claimOverride(mailId)
    }

    override suspend fun claimAllMails(): RewardVO {
        claimAllCount++
        return claimAllOverride()
    }

    override suspend fun deleteMail(mailId: Long) {
        deletedMailIds += mailId
    }

    override suspend fun restoreMail(mailId: Long) {
        restoredMailIds += mailId
    }
}

private fun httpException(code: Int, errorCode: String? = null): HttpResponseException = HttpResponseException(
    status = HttpResponseStatus.create(code),
    rawCode = code,
    errorRequestUrl = "https://test/api/v1/mails",
    msg = "Http Request Failed ($code)",
    cause = errorCode?.let(::Throwable),
)

/** 문구 id를 그대로 드러내는 대역. 기기 언어와 상관없이 어떤 문구를 골랐는지만 본다. */
private val TestMailboxStrings = StringProvider { id, _ -> "string:$id" }

private class RecordingMessageHelper : MessageHelper {
    data class SnackBarCall(
        val iconType: IconType,
        val messageText: String?,
        val callToActionText: String?,
        val onClickCTA: (() -> Unit)?,
        val messageRes: Int? = null,
    )

    data class DialogCall(val descText: String, val cantIgnore: Boolean, val onClickButton: (() -> Unit)?)

    val snackBars = mutableListOf<SnackBarCall>()
    val dialogs = mutableListOf<DialogCall>()

    override val effect: Flow<MessageEffect> = emptyFlow()
    override fun showToast(toastMsg: String) = Unit
    override fun showToast(messageRes: Int) = Unit
    override fun showSnackBar(
        iconType: IconType,
        messageText: String,
        callToActionText: String?,
        onClickCTA: (() -> Unit)?,
    ) {
        snackBars += SnackBarCall(iconType, messageText, callToActionText, onClickCTA)
    }

    override fun showSnackBar(
        iconType: IconType,
        messageRes: Int,
        callToActionText: String?,
        onClickCTA: (() -> Unit)?,
    ) {
        snackBars += SnackBarCall(iconType, null, callToActionText, onClickCTA, messageRes)
    }

    override fun showOneButtonDialog(
        titleText: String?,
        descText: String,
        cantIgnore: Boolean,
        buttonText: String,
        onClickButton: (() -> Unit)?,
    ) {
        dialogs += DialogCall(descText, cantIgnore, onClickButton)
    }

    override fun showTwoButtonDialog(
        titleText: String?,
        descText: String,
        cantIgnore: Boolean,
        leftButtonText: String,
        onClickLeftButton: (() -> Unit)?,
        rightButtonText: String,
        onClickRightButton: (() -> Unit)?,
    ) = Unit
}

private class RecordingNavigationHelper : NavigationHelper {
    var initialCount = 0
    var backCount = 0

    override val navigationFlow: Flow<NavSignal> = emptyFlow()
    override fun navigateByRoute(route: NavRoute) = Unit
    override fun navigateTo(page: Page) = Unit
    override fun navigateToAppLink(link: String, asRoot: Boolean) = Unit
    override fun navigateToBack() {
        backCount++
    }

    override fun navigateToAsRoot(page: Page) = Unit
    override fun navigateToInitial() {
        initialCount++
    }

    override fun navigateToExternalLink(url: String) = Unit
}

private object FakeResourceHelper : ResourceHelper {
    override fun getString(resource: StringResource): String = ""
}

private object FakeTTIHelper : TTIHelper {
    override fun startTTITracking(page: TTIPage) = Unit
    override fun startTTITimeline(category: TimelineCategory) = Unit
    override fun endTTITimeline(category: TimelineCategory) = Unit
    override fun endTTITracking() = Unit
    override fun shotTTILogging() = Unit
    override fun addTTIMetaData(metadata: TTIMetaData, value: Any?) = Unit
}

/** 메모리로 동작하는 튜토리얼 진행 기록. */
private class FakeTutorialHelper : TutorialHelper {
    val pending = mutableSetOf<TutorialStep>()

    override suspend fun pendingSteps(): Set<TutorialStep> = pending.toSet()
    override suspend fun startAfterMeal() {
        pending.clear()
        pending += TutorialStep.entries
    }

    override suspend fun complete(step: TutorialStep) {
        pending -= step
    }

    override suspend fun skipToHealthStory() {
        pending.clear()
        pending += TutorialStep.HEALTH_STORY
    }

    override suspend fun finish() = pending.clear()
    override suspend fun clear() = pending.clear()
    override suspend fun isMealTutorialRequired() = false
    override suspend fun setMealTutorialRequired(required: Boolean) = Unit
    override suspend fun isMealTutorialSkipped(): Boolean = false
    override suspend fun setMealTutorialSkipped(skipped: Boolean) = Unit
}
