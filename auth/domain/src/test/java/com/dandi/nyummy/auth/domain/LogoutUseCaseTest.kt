package com.dandi.nyummy.auth.domain

import com.dandi.nyummy.common.domain.helper.CompanionMemoryHelper
import com.dandi.nyummy.common.domain.helper.PushTokenHelper
import com.dandi.nyummy.common.domain.helper.TutorialHelper
import com.dandi.nyummy.common.entity.tutorial.TutorialStep
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class LogoutUseCaseTest {

    private val calls = mutableListOf<String>()

    /** 냐미 기억 지우기의 기기 저장소 쓰기 실패를 흉내 낸다. */
    private var companionClearError: Exception? = null
    private val navigationHelper = RecordingNavigationHelper()

    private val repository = FakeAuthRepository()
    private val useCase = LogoutUseCase(
        repository = repository,
        pushTokenHelper = object : PushTokenHelper {
            override fun register(token: String?) = Unit
            override suspend fun deleteToken() {
                calls += "pushToken"
            }
        },
        companionMemory = object : CompanionMemoryHelper {
            override suspend fun lastSeenAtMillis(): Long? = null
            override suspend fun setLastSeenAtMillis(millis: Long) = Unit
            override suspend fun lastCatWeight(): String? = null
            override suspend fun setLastCatWeight(weight: String) = Unit
            override fun catName(): Flow<String?> = flowOf(null)
            override suspend fun setCatName(name: String) = Unit
            override suspend fun clear() {
                calls += "companion"
                companionClearError?.let { throw it }
            }
        },
        tutorialHelper = object : TutorialHelper {
            override suspend fun pendingSteps(): Set<TutorialStep> = emptySet()
            override suspend fun startAfterMeal() = Unit
            override suspend fun complete(step: TutorialStep) = Unit
            override suspend fun skipToHealthStory() = Unit
            override suspend fun finish() = Unit
            override suspend fun clear() {
                calls += "tutorial"
            }
            override suspend fun isMealTutorialRequired(): Boolean = false
            override suspend fun setMealTutorialRequired(required: Boolean) = Unit
            override suspend fun isMealTutorialSkipped(): Boolean = false
            override suspend fun setMealTutorialSkipped(skipped: Boolean) = Unit
        },
        widgetHelper = RecordingWidgetHelper(onCall = { calls += "widget:${navigationHelper.initialCount}" }),
        navigationHelper = navigationHelper,
    )

    @Test
    fun `로그아웃하면 튜토리얼 진행 상태와 위젯 기록까지 지운 뒤 첫 화면으로 간다`() = runBlocking {
        useCase()

        // widget:0 — 위젯 기록을 지울 때는 아직 첫 화면으로 가지 않았다.
        assertEquals(listOf("pushToken", "companion", "tutorial", "widget:0"), calls)
        assertEquals(1, navigationHelper.initialCount)
    }

    @Test
    fun `서버 로그아웃이 예상 못 한 예외로 실패해도 이 기기를 정리하고 첫 화면으로 간다`() = runBlocking {
        repository.logoutError = IllegalStateException("Successful response with null body")

        useCase()

        assertEquals(listOf("pushToken", "companion", "tutorial", "widget:0"), calls)
        assertEquals(1, navigationHelper.initialCount)
    }

    @Test
    fun `정리 하나가 기기 저장소 오류로 실패해도 앱이 꺼지지 않고 나머지 정리와 첫 화면 이동을 한다`() = runBlocking {
        companionClearError = java.io.IOException("disk full")

        useCase()

        assertEquals(listOf("pushToken", "companion", "tutorial", "widget:0"), calls)
        assertEquals(1, navigationHelper.initialCount)
    }

    @Test
    fun `서버 로그아웃이 401 이어도 로그인 만료 안내 없이 정리하고 첫 화면으로 간다`() = runBlocking {
        repository.logoutError = httpException(401)

        useCase()

        assertEquals(1, navigationHelper.initialCount)
    }
}
