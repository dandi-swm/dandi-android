package com.dandi.nyummy.settings.domain

import com.dandi.nyummy.common.domain.helper.StringResource
import com.dandi.nyummy.common.domain.helper.CompanionMemoryHelper
import com.dandi.nyummy.common.domain.helper.PushTokenHelper
import com.dandi.nyummy.common.domain.helper.TutorialHelper
import com.dandi.nyummy.common.domain.message.IconType
import com.dandi.nyummy.common.entity.tutorial.TutorialStep
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WithdrawUseCaseTest {

    private val repository = FakeSettingsRepository()
    private val messageHelper = RecordingMessageHelper()
    private val navigationHelper = RecordingNavigationHelper()

    /** 푸시 토큰을 지운 시점에 첫 화면으로 몇 번 갔는지 기록한다. 지우기가 이동보다 먼저인지 보려는 것이다. */
    private val pushTokenHelper = object : PushTokenHelper {
        val initialCountsAtDelete = mutableListOf<Int>()
        override fun register(token: String?) = Unit
        override suspend fun deleteToken() {
            initialCountsAtDelete += navigationHelper.initialCount
        }
    }

    private val companionMemory = RecordingCompanionMemory()

    private class RecordingCompanionMemory : CompanionMemoryHelper {
        var clearCount = 0
        /** 기기 저장소 쓰기 실패를 흉내 낸다. */
        var clearError: Exception? = null
        override suspend fun lastSeenAtMillis(): Long? = null
        override suspend fun setLastSeenAtMillis(millis: Long) = Unit
        override suspend fun lastCatWeight(): String? = null
        override suspend fun setLastCatWeight(weight: String) = Unit
        override fun catName(): Flow<String?> = flowOf(null)
        override suspend fun setCatName(name: String) = Unit
        override suspend fun clear() {
            clearCount++
            clearError?.let { throw it }
        }
    }

    private val tutorialHelper = RecordingTutorialHelper()

    private class RecordingTutorialHelper : TutorialHelper {
        var clearCount = 0
        override suspend fun pendingSteps(): Set<TutorialStep> = emptySet()
        override suspend fun startAfterMeal() = Unit
        override suspend fun complete(step: TutorialStep) = Unit
        override suspend fun skipToHealthStory() = Unit
        override suspend fun finish() = Unit
        override suspend fun clear() {
            clearCount++
        }
        override suspend fun isMealTutorialRequired(): Boolean = false
        override suspend fun setMealTutorialRequired(required: Boolean) = Unit
        override suspend fun isMealTutorialSkipped(): Boolean = false
        override suspend fun setMealTutorialSkipped(skipped: Boolean) = Unit
    }

    /** 위젯 기록을 지운 시점에 첫 화면으로 몇 번 갔는지 기록한다. */
    private val initialCountsAtWidgetClear = mutableListOf<Int>()
    private val widgetHelper = RecordingWidgetHelper(onCall = { initialCountsAtWidgetClear += navigationHelper.initialCount })

    private val useCase = WithdrawUseCase(
        repository = repository,
        pushTokenHelper = pushTokenHelper,
        companionMemory = companionMemory,
        tutorialHelper = tutorialHelper,
        widgetHelper = widgetHelper,
        resourceHelper = FakeResourceHelper,
        messageHelper = messageHelper,
        navigationHelper = navigationHelper,
        ttiHelper = FakeTTIHelper,
    )

    @Test
    fun `탈퇴하면 푸시 토큰을 지운 뒤 인사하고 첫 화면으로 간다`() = runBlocking {
        val result = useCase()

        assertTrue(result.isSuccess)
        assertEquals(1, repository.withdrawCount)
        assertEquals(1, companionMemory.clearCount)
        assertEquals(1, tutorialHelper.clearCount)
        assertEquals(listOf(0), pushTokenHelper.initialCountsAtDelete)
        assertEquals(listOf<WidgetCall>(WidgetCall.Clear), widgetHelper.calls)
        assertEquals(listOf(0), initialCountsAtWidgetClear)
        assertEquals(1, navigationHelper.initialCount)
        val snackBar = messageHelper.snackBars.single()
        assertEquals(IconType.SUCCESS, snackBar.iconType)
        assertEquals(StringResource.SETTINGS_WITHDRAWN.name, snackBar.messageText)
    }

    @Test
    fun `탈퇴 뒤 정리 하나가 기기 저장소 오류로 실패해도 나머지 정리와 인사와 첫 화면 이동을 한다`() = runBlocking {
        companionMemory.clearError = IOException("disk full")

        val result = useCase()

        assertTrue(result.isSuccess)
        assertEquals(1, tutorialHelper.clearCount)
        assertEquals(listOf<WidgetCall>(WidgetCall.Clear), widgetHelper.calls)
        assertEquals(StringResource.SETTINGS_WITHDRAWN.name, messageHelper.snackBars.single().messageText)
        assertEquals(1, navigationHelper.initialCount)
    }

    @Test
    fun `네트워크 오류면 회원은 그대로라 토큰을 두고 머무르며 실패를 알린다`() = runBlocking {
        repository.withdrawError = IOException("offline")

        val result = useCase()

        assertTrue(result.isFailure)
        assertTrue(pushTokenHelper.initialCountsAtDelete.isEmpty())
        assertTrue(widgetHelper.calls.isEmpty())
        assertEquals(0, navigationHelper.initialCount)
        val snackBar = messageHelper.snackBars.single()
        assertEquals(IconType.ERROR, snackBar.iconType)
        assertEquals(StringResource.SETTINGS_WITHDRAW_FAILED.name, snackBar.messageText)
    }

    @Test
    fun `회원 정보가 없다는 응답이면 그 안내를 띄운다`() = runBlocking {
        repository.withdrawError = httpException(404, "api.user.notFound")

        val result = useCase()

        assertTrue(result.isFailure)
        assertEquals(SettingsErrorType.USER_NOT_FOUND.errorMsg.name, messageHelper.snackBars.single().messageText)
        assertTrue(pushTokenHelper.initialCountsAtDelete.isEmpty())
    }

    @Test
    fun `로그인이 만료됐으면 탈퇴 실패 대신 세션 만료 다이얼로그를 띄운다`() = runBlocking {
        repository.withdrawError = httpException(401, "api.auth.tokenExpired")

        val result = useCase()

        assertTrue(result.isFailure)
        assertTrue(messageHelper.snackBars.isEmpty())
        messageHelper.dialogs.single().onClickButton?.invoke()
        assertEquals(1, navigationHelper.initialCount)
        assertTrue(pushTokenHelper.initialCountsAtDelete.isEmpty())
    }

    @Test(expected = CancellationException::class)
    fun `취소는 삼키지 않고 그대로 던진다`(): Unit = runBlocking {
        repository.withdrawError = CancellationException("left")
        useCase()
    }
}
