package com.dandi.nyummy.collection.presentation

import com.dandi.nyummy.collection.domain.ClaimCutsceneBundleRewardUseCase
import com.dandi.nyummy.collection.domain.CollectionReplayPage
import com.dandi.nyummy.collection.domain.GetCutsceneCollectionUseCase
import com.dandi.nyummy.collection.domain.MarkCutsceneViewedUseCase
import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.collection.entity.CutsceneBundleRewardStatus
import com.dandi.nyummy.collection.entity.CutsceneBundleRewardVO
import com.dandi.nyummy.collection.entity.CutsceneCollectionVO
import com.dandi.nyummy.common.domain.analytics.AnalyticsEvent
import com.dandi.nyummy.common.domain.error.HttpResponseException
import com.dandi.nyummy.common.domain.error.HttpResponseStatus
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.time.ZoneId
import java.time.ZonedDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class CollectionViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val repository = FakeCollectionRepository()
    private val navigationHelper = RecordingNavigationHelper()
    private val messageHelper = CountingMessageHelper()
    private val analyticsHelper = RecordingAnalyticsHelper()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // ---- 첫 조회 ----

    @Test
    fun `첫 조회 응답 전에는 읽는 중이고 실패도 아니다`() = runTest(testDispatcher) {
        repository.loadGate = CompletableDeferred()
        val viewModel = enter()

        assertFalse(viewModel.state.isLoaded)
        assertFalse(viewModel.state.isLoadFailed)
    }

    @Test
    fun `첫 조회가 실패하면 다시 시도 화면이고 다시 시도가 성공하면 도감을 그린다`() = runTest(testDispatcher) {
        repository.loadError = IOException()
        val viewModel = enter()
        assertTrue(viewModel.state.isLoadFailed)
        assertFalse(viewModel.state.isLoaded)

        repository.loadError = null
        repository.collection = collectionOf()
        viewModel.onIntent(CollectionIntent.Retry)
        advanceUntilIdle()

        assertTrue(viewModel.state.isLoaded)
        assertFalse(viewModel.state.isLoadFailed)
        assertEquals(24, viewModel.state.collection.totalCount)
    }

    @Test
    fun `이미 읽은 뒤 새로 고침이 실패하면 이전 도감을 그대로 둔다`() = runTest(testDispatcher) {
        repository.collection = collectionOf()
        val viewModel = enter()

        repository.loadError = IOException()
        viewModel.onIntent(CollectionIntent.ScreenResumed())
        advanceUntilIdle()

        assertTrue(viewModel.state.isLoaded)
        assertFalse(viewModel.state.isLoadFailed)
        assertEquals(12, viewModel.state.collection.collectedCount)
    }

    @Test
    fun `링크로 받은 묶음은 들어올 때만 고르고 앱을 오가면 고른 칩을 지킨다`() = runTest(testDispatcher) {
        repository.collection = collectionOf()
        val viewModel = enter(initialBundle = CutsceneBundle.MORNING)
        assertEquals(CutsceneBundle.MORNING, viewModel.state.selectedBundle)

        viewModel.onIntent(CollectionIntent.SelectBundle(CutsceneBundle.EVERYDAY))
        viewModel.onIntent(CollectionIntent.ScreenResumed(CutsceneBundle.MORNING))
        advanceUntilIdle()

        assertEquals(CutsceneBundle.EVERYDAY, viewModel.state.selectedBundle)
    }

    // ---- 상세 ----

    @Test
    fun `NEW 컷신을 열면 칸과 묶음과 전체 점을 끄고 열람 표시를 한 번만 보낸다`() = runTest(testDispatcher) {
        repository.collection = collectionOf(newIds = setOf(4))
        val viewModel = enter()

        viewModel.onIntent(CollectionIntent.ClickCutscene(4))
        viewModel.onIntent(CollectionIntent.DismissSheet)
        viewModel.onIntent(CollectionIntent.ClickCutscene(4))
        advanceUntilIdle()

        assertEquals(listOf(4), repository.viewed)
        assertEquals(CollectionSheet.Collected(4), viewModel.state.sheet)
        assertFalse(viewModel.state.cutsceneOf(4)!!.isNew)
        assertFalse(viewModel.state.progressOf(CutsceneBundle.EVERYDAY).hasNew)
        assertFalse(viewModel.state.collection.hasNew)
    }

    @Test
    fun `못 모은 컷신은 안내 시트만 열고 열람 표시를 보내지 않는다`() = runTest(testDispatcher) {
        repository.collection = collectionOf()
        val viewModel = enter()

        viewModel.onIntent(CollectionIntent.ClickCutscene(13))
        advanceUntilIdle()

        assertEquals(CollectionSheet.Locked(13), viewModel.state.sheet)
        assertTrue(repository.viewed.isEmpty())
    }

    // ---- 보상 받기 ----

    @Test
    fun `받기를 연달아 눌러도 요청은 한 번이다`() = runTest(testDispatcher) {
        repository.collection = collectionOf()
        repository.claimGate = CompletableDeferred()
        val viewModel = enter()

        viewModel.onIntent(CollectionIntent.ClickClaim(CutsceneBundle.EVERYDAY))
        viewModel.onIntent(CollectionIntent.ClickClaim(CutsceneBundle.EVERYDAY))
        advanceUntilIdle()
        assertEquals(CutsceneBundle.EVERYDAY, viewModel.state.claimingBundle)

        repository.claimGate!!.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf(CutsceneBundle.EVERYDAY), repository.claimed)
    }

    @Test
    fun `받는 중에는 다른 묶음 받기도 막는다`() = runTest(testDispatcher) {
        repository.collection = collectionOf().let { c ->
            c.copy(bundles = c.bundles.map { it.copy(rewardStatus = CutsceneBundleRewardStatus.CLAIMABLE) })
        }
        repository.claimGate = CompletableDeferred()
        val viewModel = enter()

        viewModel.onIntent(CollectionIntent.ClickClaim(CutsceneBundle.EVERYDAY))
        viewModel.onIntent(CollectionIntent.ClickClaim(CutsceneBundle.MORNING))
        advanceUntilIdle()

        assertEquals(listOf(CutsceneBundle.EVERYDAY), repository.claimed)
    }

    @Test
    fun `받을 수 없는 묶음이나 이미 받은 묶음은 요청하지 않는다`() = runTest(testDispatcher) {
        repository.collection = collectionOf(everydayStatus = CutsceneBundleRewardStatus.CLAIMED)
        val viewModel = enter()

        viewModel.onIntent(CollectionIntent.ClickClaim(CutsceneBundle.EVERYDAY))
        viewModel.onIntent(CollectionIntent.ClickClaim(CutsceneBundle.MORNING))
        advanceUntilIdle()

        assertTrue(repository.claimed.isEmpty())
    }

    @Test
    fun `받으면 받음으로 바뀌고 시트를 닫고 받은 코인 화면을 띄운다`() = runTest(testDispatcher) {
        repository.collection = collectionOf()
        val viewModel = enter()
        viewModel.onIntent(CollectionIntent.ClickCountPill)

        viewModel.onIntent(CollectionIntent.ClickClaim(CutsceneBundle.EVERYDAY))
        advanceUntilIdle()

        val everyday = viewModel.state.progressOf(CutsceneBundle.EVERYDAY)
        assertEquals(CutsceneBundleRewardStatus.CLAIMED, everyday.rewardStatus)
        assertEquals(100, everyday.rewardCoinQuantity)
        assertNull(viewModel.state.sheet)
        assertNull(viewModel.state.claimingBundle)
        assertNotNull(viewModel.state.claimedReward)
    }

    @Test
    fun `다 모으지 않았다는 응답이면 안내하고 버튼을 다시 켜며 보상 화면은 없다`() = runTest(testDispatcher) {
        repository.collection = collectionOf()
        repository.claimError = httpException(409, "api.cutscene.bundleNotCompleted")
        val viewModel = enter()

        viewModel.onIntent(CollectionIntent.ClickClaim(CutsceneBundle.EVERYDAY))
        advanceUntilIdle()

        assertNull(viewModel.state.claimingBundle)
        assertNull(viewModel.state.claimedReward)
        assertEquals(CutsceneBundleRewardStatus.CLAIMABLE, viewModel.state.progressOf(CutsceneBundle.EVERYDAY).rewardStatus)
        assertEquals(1, messageHelper.dialogs)
    }

    @Test
    fun `받는 중에 떠났다가 성공하면 돌아왔을 때 보상 화면과 그 묶음을 보인다`() = runTest(testDispatcher) {
        repository.collection = collectionOf()
        repository.claimGate = CompletableDeferred()
        val viewModel = enter()
        viewModel.onIntent(CollectionIntent.SelectBundle(CutsceneBundle.MORNING))
        viewModel.onIntent(CollectionIntent.ClickClaim(CutsceneBundle.EVERYDAY))
        runCurrent()

        viewModel.onIntent(CollectionIntent.ScreenLeft)
        repository.claimGate!!.complete(Unit)
        advanceUntilIdle()
        viewModel.onIntent(CollectionIntent.ScreenResumed())
        advanceUntilIdle()

        assertEquals(listOf(CutsceneBundle.EVERYDAY), repository.claimed)
        assertNotNull(viewModel.state.claimedReward)
        assertEquals(CutsceneBundle.EVERYDAY, viewModel.state.selectedBundle)
    }

    @Test
    fun `새 컷신이 다른 묶음에 있어도 떠난 동안 받은 묶음을 돌아온 뒤 조회가 끝나도 보인다`() = runTest(testDispatcher) {
        repository.collection = collectionOf(collected = (1..24).toSet(), newIds = setOf(14)).metAt(14 to 9)
        repository.claimGate = CompletableDeferred()
        val viewModel = enter()
        viewModel.onIntent(CollectionIntent.SelectBundle(CutsceneBundle.EVERYDAY))
        viewModel.onIntent(CollectionIntent.ClickClaim(CutsceneBundle.EVERYDAY))
        runCurrent()

        viewModel.onIntent(CollectionIntent.ScreenLeft)
        repository.claimGate!!.complete(Unit)
        advanceUntilIdle()
        viewModel.onIntent(CollectionIntent.ScreenResumed())
        advanceUntilIdle()

        assertNotNull(viewModel.state.claimedReward)
        assertEquals(CutsceneBundle.EVERYDAY, viewModel.state.selectedBundle)
        viewModel.onIntent(CollectionIntent.DismissClaimed)
        assertEquals(CutsceneBundle.EVERYDAY, viewModel.state.selectedBundle)
    }

    @Test
    fun `새 컷신이 다른 묶음에 있어도 응답 전에 돌아온 뒤 받으면 조회가 끝나도 받은 묶음을 보인다`() = runTest(testDispatcher) {
        repository.collection = collectionOf(collected = (1..24).toSet(), newIds = setOf(14)).metAt(14 to 9)
        repository.claimGate = CompletableDeferred()
        val viewModel = enter()
        viewModel.onIntent(CollectionIntent.SelectBundle(CutsceneBundle.EVERYDAY))
        viewModel.onIntent(CollectionIntent.ClickClaim(CutsceneBundle.EVERYDAY))
        runCurrent()

        // 떠나면 새 컷신의 묶음(아침)을 미리 고르고, 응답 전에 돌아온다.
        viewModel.onIntent(CollectionIntent.ScreenLeft)
        viewModel.onIntent(CollectionIntent.ScreenResumed())
        advanceUntilIdle()
        assertEquals(CutsceneBundle.MORNING, viewModel.state.selectedBundle)
        repository.claimGate!!.complete(Unit)
        advanceUntilIdle()

        assertNotNull(viewModel.state.claimedReward)
        assertEquals(CutsceneBundle.EVERYDAY, viewModel.state.selectedBundle)
        viewModel.onIntent(CollectionIntent.DismissClaimed)
        assertEquals(CutsceneBundle.EVERYDAY, viewModel.state.selectedBundle)
    }

    @Test
    fun `떠난 사이 식사로 얻은 컷신은 조회 응답 전에 새 숫자와 그 묶음으로 보이고 응답 뒤에도 바뀌지 않는다`() = runTest(testDispatcher) {
        repository.collection = collectionOf(collected = (1..24).toSet() - 14)
        val viewModel = enter()
        assertEquals(CutsceneBundle.EVERYDAY, viewModel.state.selectedBundle)

        viewModel.onIntent(CollectionIntent.ScreenLeft)
        val gained = collectionOf(collected = (1..24).toSet(), newIds = setOf(14)).metAt(14 to 9)
        repository.localChanges = { gained }
        repository.collection = gained
        repository.loadGate = CompletableDeferred()
        viewModel.onIntent(CollectionIntent.ScreenResumed())
        runCurrent()

        assertEquals(gained.collectedCount, viewModel.state.collection.collectedCount)
        val gainedBundle = gained.cutscenes.first { it.cutsceneId == 14 }.bundle
        assertEquals(gainedBundle, viewModel.state.selectedBundle)
        repository.loadGate!!.complete(Unit)
        advanceUntilIdle()
        assertEquals(gainedBundle, viewModel.state.selectedBundle)
    }

    @Test
    fun `받는 중에 떠났다가 실패하면 안내 없이 잠금만 푼다`() = runTest(testDispatcher) {
        repository.collection = collectionOf()
        repository.claimGate = CompletableDeferred()
        repository.claimError = IllegalStateException("알 수 없는 오류")
        val viewModel = enter()
        viewModel.onIntent(CollectionIntent.ClickClaim(CutsceneBundle.EVERYDAY))
        runCurrent()

        viewModel.onIntent(CollectionIntent.ScreenLeft)
        repository.claimGate!!.complete(Unit)
        advanceUntilIdle()

        assertNull(viewModel.state.claimingBundle)
        assertNull(viewModel.state.claimedReward)
        assertEquals(0, messageHelper.dialogs)
    }

    @Test
    fun `받는 중에 떠났다가 연결이 끊기거나 시간이 지나 실패하면 안내 없이 잠금만 푼다`() = runTest(testDispatcher) {
        repository.collection = collectionOf()
        repository.claimGate = CompletableDeferred()
        repository.claimError = IOException()
        val viewModel = enter()
        viewModel.onIntent(CollectionIntent.ClickClaim(CutsceneBundle.EVERYDAY))
        runCurrent()

        viewModel.onIntent(CollectionIntent.ScreenLeft)
        repository.claimGate!!.complete(Unit)
        advanceUntilIdle()

        assertNull(viewModel.state.claimingBundle)
        assertEquals(0, messageHelper.dialogs)
        assertEquals(0, messageHelper.snackBars)
    }

    @Test
    fun `받는 중에 떠났다가 서버가 오류로 답해 실패하면 안내 없이 잠금만 푼다`() = runTest(testDispatcher) {
        repository.collection = collectionOf()
        repository.claimGate = CompletableDeferred()
        repository.claimError = httpException(409, "api.cutscene.bundleNotCompleted")
        val viewModel = enter()
        viewModel.onIntent(CollectionIntent.ClickClaim(CutsceneBundle.EVERYDAY))
        runCurrent()

        viewModel.onIntent(CollectionIntent.ScreenLeft)
        repository.claimGate!!.complete(Unit)
        advanceUntilIdle()

        assertNull(viewModel.state.claimingBundle)
        assertEquals(0, messageHelper.dialogs)
        assertEquals(0, messageHelper.snackBars)
    }

    @Test
    fun `보고 있을 때 실패하면 안내한다`() = runTest(testDispatcher) {
        repository.collection = collectionOf()
        repository.claimError = IllegalStateException("알 수 없는 오류")
        val viewModel = enter()

        viewModel.onIntent(CollectionIntent.ClickClaim(CutsceneBundle.EVERYDAY))
        advanceUntilIdle()

        assertEquals(1, messageHelper.dialogs)
    }

    @Test
    fun `떠났다가 바로 돌아와 다시 눌러도 요청은 한 번이다`() = runTest(testDispatcher) {
        repository.collection = collectionOf()
        repository.claimGate = CompletableDeferred()
        val viewModel = enter()
        viewModel.onIntent(CollectionIntent.ClickClaim(CutsceneBundle.EVERYDAY))
        runCurrent()

        viewModel.onIntent(CollectionIntent.ScreenLeft)
        viewModel.onIntent(CollectionIntent.ScreenResumed())
        runCurrent()
        assertEquals(CutsceneBundle.EVERYDAY, viewModel.state.claimingBundle)
        viewModel.onIntent(CollectionIntent.ClickClaim(CutsceneBundle.EVERYDAY))
        repository.claimGate!!.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf(CutsceneBundle.EVERYDAY), repository.claimed)
        assertNotNull(viewModel.state.claimedReward)
    }

    @Test
    fun `받는 중에는 다시 보기로 가지 않는다`() = runTest(testDispatcher) {
        repository.collection = collectionOf()
        repository.claimGate = CompletableDeferred()
        val viewModel = enter()

        viewModel.onIntent(CollectionIntent.ClickClaim(CutsceneBundle.EVERYDAY))
        runCurrent()
        viewModel.onIntent(CollectionIntent.ClickReplay(1))

        assertTrue(navigationHelper.pages.none { it is CollectionReplayPage })
        repository.claimGate!!.complete(Unit)
        advanceUntilIdle()
        viewModel.onIntent(CollectionIntent.ClickReplay(1))
        assertEquals(listOf(CollectionReplayPage(1)), navigationHelper.pages.filterIsInstance<CollectionReplayPage>())
    }

    @Test
    fun `네트워크가 끊겨 실패하면 버튼을 다시 켜고 보상 화면은 없다`() = runTest(testDispatcher) {
        repository.collection = collectionOf()
        repository.claimError = IOException()
        val viewModel = enter()

        viewModel.onIntent(CollectionIntent.ClickClaim(CutsceneBundle.EVERYDAY))
        advanceUntilIdle()

        assertNull(viewModel.state.claimingBundle)
        assertNull(viewModel.state.claimedReward)
    }

    @Test
    fun `이미 받은 묶음이라 서버가 처음 값을 주면 성공으로 그린다`() = runTest(testDispatcher) {
        repository.collection = collectionOf()
        repository.reward = CutsceneBundleRewardVO(CutsceneBundle.EVERYDAY, coinQuantity = 100, balance = 900)
        val viewModel = enter()

        viewModel.onIntent(CollectionIntent.ClickClaim(CutsceneBundle.EVERYDAY))
        advanceUntilIdle()

        assertEquals(CutsceneBundleRewardStatus.CLAIMED, viewModel.state.progressOf(CutsceneBundle.EVERYDAY).rewardStatus)
        assertEquals(0, messageHelper.dialogs)
    }

    // ---- 분석 ----

    @Test
    fun `도감 진입은 들어올 때 한 번 남기고 다시 보기에서 돌아오거나 앱을 오간 것은 세지 않는다`() = runTest(testDispatcher) {
        repository.collection = collectionOf(newIds = setOf(4))
        val viewModel = enter()

        viewModel.onIntent(CollectionIntent.ClickReplay(4))
        viewModel.onIntent(CollectionIntent.ScreenLeft)
        viewModel.onIntent(CollectionIntent.ScreenResumed())
        advanceUntilIdle()
        // 앱을 오가면 화면이 떠나지 않고 다시 보이기만 한다.
        viewModel.onIntent(CollectionIntent.ScreenResumed())
        advanceUntilIdle()

        val views = analyticsHelper.events.filterIsInstance<AnalyticsEvent.CollectionView>()
        assertEquals(1, views.size)
        assertEquals("true", views.single().params["has_new"])
        assertEquals(12L, views.single().numberParams["collected_count"])
        assertEquals(listOf("to:${CollectionReplayPage.PATH}"), navigationHelper.calls)

        // 다른 탭으로 갔다가 다시 들어오면 새 진입이다.
        viewModel.onIntent(CollectionIntent.ScreenLeft)
        viewModel.onIntent(CollectionIntent.ScreenResumed())
        advanceUntilIdle()
        assertEquals(2, analyticsHelper.events.filterIsInstance<AnalyticsEvent.CollectionView>().size)
    }

    @Test
    fun `카드 상세와 다시 보기와 받기 결과를 남긴다`() = runTest(testDispatcher) {
        repository.collection = collectionOf()
        val viewModel = enter()

        viewModel.onIntent(CollectionIntent.ClickCutscene(4))
        viewModel.onIntent(CollectionIntent.ClickCutscene(13))
        viewModel.onIntent(CollectionIntent.ClickReplay(4))
        viewModel.onIntent(CollectionIntent.ClickClaim(CutsceneBundle.EVERYDAY))
        advanceUntilIdle()

        val names = analyticsHelper.events.map { it.name to (it.params + it.numberParams.mapValues { (_, v) -> v.toString() }) }
        assertTrue(names.contains("collection_cutscene_open" to mapOf("collected" to "true", "cutscene_id" to "4")))
        assertTrue(names.contains("collection_cutscene_open" to mapOf("collected" to "false", "cutscene_id" to "13")))
        assertTrue(names.contains("collection_replay" to mapOf("cutscene_id" to "4")))
        assertTrue(names.contains("collection_reward_claim" to mapOf("bundle_id" to "EVERYDAY", "result" to "success", "coins" to "100")))
    }

    @Test
    fun `받기가 실패하면 실패로 남긴다`() = runTest(testDispatcher) {
        repository.collection = collectionOf()
        repository.claimError = IOException()
        val viewModel = enter()

        viewModel.onIntent(CollectionIntent.ClickClaim(CutsceneBundle.EVERYDAY))
        advanceUntilIdle()

        val claim = analyticsHelper.events.filterIsInstance<AnalyticsEvent.CollectionRewardClaim>().single()
        assertEquals("failed", claim.params["result"])
    }

    // ---- 처음 고르는 묶음 ----

    @Test
    fun `새 컷신이 없으면 평소를 고른다`() = runTest(testDispatcher) {
        repository.collection = collectionOf(collected = (1..24).toSet())
        val viewModel = enter()

        assertEquals(CutsceneBundle.EVERYDAY, viewModel.state.selectedBundle)
    }

    @Test
    fun `새 컷신이 한 묶음에만 있으면 그 묶음을 고른다`() = runTest(testDispatcher) {
        repository.collection = collectionOf(collected = (1..24).toSet(), newIds = setOf(14)).metAt(14 to 9)
        val viewModel = enter()

        assertEquals(CutsceneBundle.MORNING, viewModel.state.selectedBundle)
    }

    @Test
    fun `새 컷신이 두 묶음에 있으면 가장 최근에 만난 컷신의 묶음을 고르고 같은 때면 앞 묶음이다`() = runTest(testDispatcher) {
        repository.collection = collectionOf(collected = (1..24).toSet(), newIds = setOf(4, 14)).metAt(4 to 8, 14 to 9)
        assertEquals(CutsceneBundle.MORNING, enter().state.selectedBundle)

        repository.collection = collectionOf(collected = (1..24).toSet(), newIds = setOf(4, 14)).metAt(4 to 10, 14 to 9)
        assertEquals(CutsceneBundle.EVERYDAY, enter().state.selectedBundle)

        repository.collection = collectionOf(collected = (1..24).toSet(), newIds = setOf(4, 14)).metAt(4 to 9, 14 to 9)
        assertEquals(CutsceneBundle.EVERYDAY, enter().state.selectedBundle)
    }

    @Test
    fun `묶음을 정해서 들어오면 새 컷신이 다른 묶음에 있어도 그 묶음이다`() = runTest(testDispatcher) {
        repository.collection = collectionOf(collected = (1..24).toSet(), newIds = setOf(14)).metAt(14 to 9)
        val viewModel = enter(initialBundle = CutsceneBundle.EVERYDAY)

        assertEquals(CutsceneBundle.EVERYDAY, viewModel.state.selectedBundle)
    }

    @Test
    fun `칩을 고른 뒤 새로 고침이 끝나도 고른 묶음을 지킨다`() = runTest(testDispatcher) {
        repository.collection = collectionOf(collected = (1..24).toSet(), newIds = setOf(14)).metAt(14 to 9)
        repository.loadGate = CompletableDeferred()
        val viewModel = enter()

        viewModel.onIntent(CollectionIntent.SelectBundle(CutsceneBundle.EVERYDAY))
        repository.loadGate!!.complete(Unit)
        advanceUntilIdle()
        assertEquals(CutsceneBundle.EVERYDAY, viewModel.state.selectedBundle)

        viewModel.onIntent(CollectionIntent.ScreenResumed())
        advanceUntilIdle()
        assertEquals(CutsceneBundle.EVERYDAY, viewModel.state.selectedBundle)
    }

    @Test
    fun `다시 보기에서 돌아오면 새 컷신이 다른 묶음에 생겨도 보던 묶음을 지킨다`() = runTest(testDispatcher) {
        repository.collection = collectionOf(collected = (1..24).toSet(), newIds = setOf(14)).metAt(14 to 9)
        val viewModel = enter()
        assertEquals(CutsceneBundle.MORNING, viewModel.state.selectedBundle)

        viewModel.onIntent(CollectionIntent.ClickReplay(13))
        viewModel.onIntent(CollectionIntent.ScreenLeft)
        repository.collection = collectionOf(collected = (1..24).toSet(), newIds = setOf(4, 14)).metAt(4 to 12, 14 to 9)
        viewModel.onIntent(CollectionIntent.ScreenResumed())
        advanceUntilIdle()

        assertEquals(CutsceneBundle.MORNING, viewModel.state.selectedBundle)
    }

    @Test
    fun `떠났다가 다시 들어오면 그사이 생긴 새 컷신의 묶음을 고른다`() = runTest(testDispatcher) {
        repository.collection = collectionOf(collected = (1..24).toSet(), newIds = setOf(14)).metAt(14 to 9)
        val viewModel = enter()
        assertEquals(CutsceneBundle.MORNING, viewModel.state.selectedBundle)

        // 하단 탭으로 홈에 갔다가, 다른 묶음에서 새 컷신을 얻고, 하단 탭으로 다시 들어온다.
        viewModel.onIntent(CollectionIntent.ScreenLeft)
        repository.collection = collectionOf(collected = (1..24).toSet(), newIds = setOf(4, 14)).metAt(4 to 12, 14 to 9)
        viewModel.onIntent(CollectionIntent.ScreenResumed())
        advanceUntilIdle()

        assertEquals(CutsceneBundle.EVERYDAY, viewModel.state.selectedBundle)
    }

    @Test
    fun `떠났다가 다시 들어왔는데 새 컷신이 없으면 보던 묶음 대신 평소를 고른다`() = runTest(testDispatcher) {
        repository.collection = collectionOf(collected = (1..24).toSet())
        val viewModel = enter()
        viewModel.onIntent(CollectionIntent.SelectBundle(CutsceneBundle.MORNING))

        viewModel.onIntent(CollectionIntent.ScreenLeft)
        viewModel.onIntent(CollectionIntent.ScreenResumed())
        advanceUntilIdle()

        assertEquals(CutsceneBundle.EVERYDAY, viewModel.state.selectedBundle)
    }

    @Test
    fun `떠날 때 미리 고르므로 돌아온 뒤 조회를 기다리는 동안에도 평소가 보인다`() = runTest(testDispatcher) {
        repository.collection = collectionOf(collected = (1..24).toSet())
        val viewModel = enter()
        viewModel.onIntent(CollectionIntent.SelectBundle(CutsceneBundle.MORNING))

        viewModel.onIntent(CollectionIntent.ScreenLeft)
        repository.loadGate = CompletableDeferred()
        viewModel.onIntent(CollectionIntent.ScreenResumed())
        runCurrent()

        assertEquals(CutsceneBundle.EVERYDAY, viewModel.state.selectedBundle)
    }

    @Test
    fun `떠날 때 읽어 둔 도감에 새 컷신이 있으면 그 묶음을 미리 고른다`() = runTest(testDispatcher) {
        repository.collection = collectionOf(collected = (1..24).toSet(), newIds = setOf(14)).metAt(14 to 9)
        val viewModel = enter()
        viewModel.onIntent(CollectionIntent.SelectBundle(CutsceneBundle.RARE))

        viewModel.onIntent(CollectionIntent.ScreenLeft)

        assertEquals(CutsceneBundle.MORNING, viewModel.state.selectedBundle)
    }

    @Test
    fun `앱만 오가면 그사이 새 컷신이 생겨도 고른 칩을 지킨다`() = runTest(testDispatcher) {
        repository.collection = collectionOf(collected = (1..24).toSet(), newIds = setOf(14)).metAt(14 to 9)
        val viewModel = enter()
        viewModel.onIntent(CollectionIntent.SelectBundle(CutsceneBundle.RARE))

        repository.collection = collectionOf(collected = (1..24).toSet(), newIds = setOf(4, 14)).metAt(4 to 12, 14 to 9)
        viewModel.onIntent(CollectionIntent.ScreenResumed())
        advanceUntilIdle()

        assertEquals(CutsceneBundle.RARE, viewModel.state.selectedBundle)
    }

    @Test
    fun `링크 묶음은 한 번만 쓰고 다른 화면에서 돌아오면 새 컷신의 묶음을 고른다`() = runTest(testDispatcher) {
        repository.collection = collectionOf(collected = (1..24).toSet(), newIds = setOf(14)).metAt(14 to 9)
        val viewModel = enter(initialBundle = CutsceneBundle.RARE)
        assertEquals(CutsceneBundle.RARE, viewModel.state.selectedBundle)

        // 카메라 버튼으로 다른 화면에 갔다가 뒤로 온다. 엔트리에는 옛 링크 인자가 그대로 있다.
        viewModel.onIntent(CollectionIntent.ScreenLeft)
        viewModel.onIntent(CollectionIntent.ScreenResumed(CutsceneBundle.RARE))
        advanceUntilIdle()

        assertEquals(CutsceneBundle.MORNING, viewModel.state.selectedBundle)
    }

    @Test
    fun `다시 들어와 조회를 기다리는 동안 카드를 열면 응답이 와도 묶음을 바꾸지 않는다`() = runTest(testDispatcher) {
        repository.collection = collectionOf(collected = (1..24).toSet())
        val viewModel = enter()
        viewModel.onIntent(CollectionIntent.ScreenLeft)
        repository.collection = collectionOf(collected = (1..24).toSet(), newIds = setOf(14)).metAt(14 to 9)
        repository.loadGate = CompletableDeferred()
        viewModel.onIntent(CollectionIntent.ScreenResumed())
        runCurrent()

        viewModel.onIntent(CollectionIntent.ClickCutscene(2))
        repository.loadGate?.complete(Unit)
        advanceUntilIdle()

        assertEquals(CutsceneBundle.EVERYDAY, viewModel.state.selectedBundle)
    }

    @Test
    fun `다시 들어와 조회를 기다리는 동안 모은 수를 누르면 응답이 와도 묶음을 바꾸지 않는다`() = runTest(testDispatcher) {
        repository.collection = collectionOf(collected = (1..24).toSet())
        val viewModel = enter()
        viewModel.onIntent(CollectionIntent.ScreenLeft)
        repository.collection = collectionOf(collected = (1..24).toSet(), newIds = setOf(14)).metAt(14 to 9)
        repository.loadGate = CompletableDeferred()
        viewModel.onIntent(CollectionIntent.ScreenResumed())
        runCurrent()

        viewModel.onIntent(CollectionIntent.ClickCountPill)
        repository.loadGate?.complete(Unit)
        advanceUntilIdle()

        assertEquals(CutsceneBundle.EVERYDAY, viewModel.state.selectedBundle)
    }

    @Test
    fun `다시 들어와 조회를 기다리는 동안 받기를 누르면 응답이 와도 묶음을 바꾸지 않는다`() = runTest(testDispatcher) {
        repository.collection = collectionOf(collected = (1..24).toSet())
        val viewModel = enter()
        viewModel.onIntent(CollectionIntent.ScreenLeft)
        repository.collection = collectionOf(collected = (1..24).toSet(), newIds = setOf(14)).metAt(14 to 9)
        repository.loadGate = CompletableDeferred()
        viewModel.onIntent(CollectionIntent.ScreenResumed())
        runCurrent()

        viewModel.onIntent(CollectionIntent.ClickClaim(CutsceneBundle.EVERYDAY))
        repository.loadGate?.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf(CutsceneBundle.EVERYDAY), repository.claimed)
        assertEquals(CutsceneBundle.EVERYDAY, viewModel.state.selectedBundle)
    }

    @Test
    fun `읽어 둔 도감이 있을 때 조회가 실패하면 다음 조회가 성공해도 묶음을 바꾸지 않는다`() = runTest(testDispatcher) {
        repository.collection = collectionOf(collected = (1..24).toSet())
        val viewModel = enter()
        viewModel.onIntent(CollectionIntent.ScreenLeft)
        repository.loadError = IOException()
        viewModel.onIntent(CollectionIntent.ScreenResumed())
        advanceUntilIdle()

        repository.loadError = null
        repository.collection = collectionOf(collected = (1..24).toSet(), newIds = setOf(14)).metAt(14 to 9)
        viewModel.onIntent(CollectionIntent.ScreenResumed())
        advanceUntilIdle()

        assertEquals(CutsceneBundle.EVERYDAY, viewModel.state.selectedBundle)
    }

    @Test
    fun `모은 현황 시트에서 받기가 실패하면 안내가 가려지지 않게 시트를 닫는다`() = runTest(testDispatcher) {
        repository.collection = collectionOf()
        repository.claimError = IOException()
        val viewModel = enter()
        viewModel.onIntent(CollectionIntent.ClickCountPill)

        viewModel.onIntent(CollectionIntent.ClickClaim(CutsceneBundle.EVERYDAY))
        advanceUntilIdle()

        assertNull(viewModel.state.sheet)
        assertEquals(CutsceneBundleRewardStatus.CLAIMABLE, viewModel.state.progressOf(CutsceneBundle.EVERYDAY).rewardStatus)
    }

    /** [at]의 컷신 id마다 2026-12-25 그 시(서울)에 처음 만났다고 넣는다. */
    private fun CutsceneCollectionVO.metAt(vararg at: Pair<Int, Int>): CutsceneCollectionVO {
        val hours = at.toMap()
        return copy(
            cutscenes = cutscenes.map { slot ->
                hours[slot.cutsceneId]?.let { slot.copy(firstMetAt = ZonedDateTime.of(2026, 12, 25, it, 0, 0, 0, ZoneId.of("Asia/Seoul"))) } ?: slot
            },
        )
    }

    private fun TestScope.enter(initialBundle: CutsceneBundle? = null): CollectionViewModel {
        val viewModel = CollectionViewModel(
            getCollection = GetCutsceneCollectionUseCase(repository, FakeResourceHelper(), messageHelper, navigationHelper, FakeTTIHelper()),
            markViewed = MarkCutsceneViewedUseCase(repository, FakeResourceHelper(), messageHelper, navigationHelper, FakeTTIHelper()),
            claimReward = ClaimCutsceneBundleRewardUseCase(repository, FakeResourceHelper(), messageHelper, navigationHelper, FakeTTIHelper()),
            navigationHelper = navigationHelper,
            analyticsHelper = analyticsHelper,
        )
        viewModel.onIntent(CollectionIntent.ScreenResumed(initialBundle))
        advanceUntilIdle()
        return viewModel
    }

    private val CollectionViewModel.state get() = uiState.value

    private fun httpException(code: Int, errorCode: String) = HttpResponseException(
        status = HttpResponseStatus.create(code),
        rawCode = code,
        errorRequestUrl = "https://test/api/v1/cutscene-collection",
        msg = "Http Request Failed ($code)",
        cause = Throwable(errorCode),
    )
}
