package com.dandi.nyummy.meal.domain

import com.dandi.nyummy.common.domain.error.HttpResponseException
import com.dandi.nyummy.common.domain.error.HttpResponseStatus
import com.dandi.nyummy.common.domain.helper.TutorialHelper
import com.dandi.nyummy.common.entity.tutorial.TutorialStep
import com.dandi.nyummy.meal.entity.CreatedMealVO
import com.dandi.nyummy.meal.entity.MealImageUploadVO
import com.dandi.nyummy.meal.entity.MealPhotoSource
import com.dandi.nyummy.meal.entity.RewardBoxGrade
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.LocalDateTime
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

class SubmitTutorialMealUseCaseTest {

    private val messageHelper = SubmitMealUseCaseTest.RecordingMessageHelper()
    private val tutorialHelper = RecordingTutorialHelper()

    private val clock = TestTimeSource()

    private fun useCase(error: Exception? = null, repository: FakeRepository = FakeRepository(error)) = SubmitTutorialMealUseCase(
        repository = repository,
        tutorialHelper = tutorialHelper,
        resourceHelper = SubmitMealUseCaseTest.FakeResourceHelper(),
        messageHelper = messageHelper,
        navigationHelper = SubmitMealUseCaseTest.FakeNavigationHelper(),
        ttiHelper = SubmitMealUseCaseTest.FakeTTIHelper(),
    ).apply { timeSource = clock }

    @Test
    fun `접수되면 골드 상자로 연출하고 식사 튜토리얼을 마친 뒤 뒤 단계를 시작한다`() = runBlocking {
        val result = useCase()().getOrThrow()

        assertEquals(TutorialMealResult.Accepted(CreatedMealVO(rewardBoxGrade = RewardBoxGrade.GOLD)), result)
        assertFalse(tutorialHelper.mealRequired)
        assertTrue(tutorialHelper.started)
        assertTrue(messageHelper.dialogs.isEmpty())
    }

    @Test
    fun `이미 했다고 하면 안내 없이 식사 튜토리얼만 마친다`() = runBlocking {
        val result = useCase(httpException(409, MealErrorType.TUTORIAL_ALREADY_COMPLETED.type))().getOrThrow()

        assertEquals(TutorialMealResult.AlreadyCompleted, result)
        assertFalse(tutorialHelper.mealRequired)
        assertFalse(tutorialHelper.started)
        assertTrue(messageHelper.dialogs.isEmpty())
    }

    @Test
    fun `서버 오류면 다시 시도 안내를 다이얼로그로 띄우고 실패를 돌려준다`() = runBlocking {
        val result = useCase(httpException(500))()

        assertTrue(result.isFailure)
        assertEquals(1, messageHelper.dialogs.size)
        assertTrue(tutorialHelper.mealRequired)
        assertFalse(tutorialHelper.started)
    }

    @Test
    fun `네트워크 오류면 다시 시도 안내를 다이얼로그로 띄우고 실패를 돌려준다`() = runBlocking {
        val result = useCase(IOException("network"))()

        assertTrue(result.isFailure)
        assertEquals(1, messageHelper.dialogs.size)
        assertTrue(messageHelper.snackBars.isEmpty())
    }

    @Test
    fun `서버가 기록한 뒤 기기 저장이 예상 못 한 예외로 실패해도 성공으로 진행한다`() = runBlocking {
        tutorialHelper.storageError = IllegalStateException("datastore corrupted")

        val result = useCase()()

        assertTrue(result.isSuccess)
        assertTrue(messageHelper.dialogs.isEmpty())
    }

    @Test
    fun `이미 했다는 응답을 처리하다 기기 저장이 실패해도 앱을 종료시키지 않는다`() = runBlocking {
        tutorialHelper.storageError = IllegalStateException("datastore corrupted")

        val result = useCase(httpException(409, MealErrorType.TUTORIAL_ALREADY_COMPLETED.type))()

        assertEquals(TutorialMealResult.AlreadyCompleted, result.getOrThrow())
    }

    @Test
    fun `로그인 만료만 공통 안내를 하고 다시 시도 안내는 띄우지 않는다`() = runBlocking {
        val navigationHelper = SubmitMealUseCaseTest.FakeNavigationHelper()
        val useCase = SubmitTutorialMealUseCase(
            repository = FakeRepository(httpException(401)),
            tutorialHelper = tutorialHelper,
            resourceHelper = SubmitMealUseCaseTest.FakeResourceHelper(),
            messageHelper = messageHelper,
            navigationHelper = navigationHelper,
            ttiHelper = SubmitMealUseCaseTest.FakeTTIHelper(),
        )

        val result = useCase()

        assertTrue(result.isFailure)
        assertEquals("SESSION_EXPIRED_MESSAGE", messageHelper.dialogs.single())
    }

    @Test
    fun `건너뛰기가 성공하면 건너뛴 표시를 남기지 않고 뒤 단계도 시작하지 않는다`() = runBlocking {
        assertTrue(useCase().skip().isSuccess)

        assertFalse(tutorialHelper.mealSkipped)
        assertFalse(tutorialHelper.mealRequired)
        assertFalse(tutorialHelper.started)
    }

    @Test
    fun `건너뛰기가 실패하면 안내 없이 건너뛴 표시를 남긴다`() = runBlocking {
        listOf(IOException("network"), httpException(500), httpException(404)).forEach { error ->
            tutorialHelper.mealSkipped = false

            assertTrue(useCase(error).skip().isFailure)

            assertTrue(tutorialHelper.mealSkipped)
        }
        assertTrue(messageHelper.dialogs.isEmpty())
        assertTrue(messageHelper.snackBars.isEmpty())
    }

    @Test
    fun `건너뛴 표시는 요청을 보내기 전에 남긴다`() = runBlocking {
        var skippedAtRequest: Boolean? = null
        val repository = FakeRepository(error = null, onTutorialMeal = { skippedAtRequest = tutorialHelper.mealSkipped })

        useCase(repository = repository).skip()

        assertEquals(true, skippedAtRequest)
    }

    @Test
    fun `앞 요청이 처리 중이라는 409면 마쳤다고 보지 않고 표시를 둔다`() = runBlocking {
        val conflict = httpException(409, "api.common.requestConflict")

        assertTrue(useCase(conflict).skip().isFailure)
        assertTrue(tutorialHelper.mealSkipped)

        assertFalse(useCase(conflict).resendSkipped())
        assertTrue(tutorialHelper.mealSkipped)
        assertTrue(tutorialHelper.mealRequired)
        assertTrue(messageHelper.dialogs.isEmpty())
    }

    @Test
    fun `건너뛰기에 이미 했다고 하면 성공으로 보고 표시를 지운다`() = runBlocking {
        val result = useCase(httpException(409, MealErrorType.TUTORIAL_ALREADY_COMPLETED.type)).skip()

        assertEquals(TutorialMealResult.AlreadyCompleted, result.getOrThrow())
        assertFalse(tutorialHelper.mealSkipped)
    }

    @Test
    fun `다시 보내기는 성공하거나 이미 했다고 하면 표시를 지우고 실패하면 안내 없이 둔다`() = runBlocking {
        tutorialHelper.mealSkipped = true
        assertFalse(useCase(httpException(500)).resendSkipped())
        assertTrue(tutorialHelper.mealSkipped)

        assertTrue(useCase(httpException(409, MealErrorType.TUTORIAL_ALREADY_COMPLETED.type)).resendSkipped())
        assertFalse(tutorialHelper.mealSkipped)

        tutorialHelper.mealSkipped = true
        assertTrue(useCase().resendSkipped())
        assertFalse(tutorialHelper.mealSkipped)
        assertFalse(tutorialHelper.started)
        assertTrue(messageHelper.dialogs.isEmpty())
    }

    @Test
    fun `다시 보내기는 마지막으로 보낸 지 1분이 지나야 하고 다섯 번까지만 한다`() = runBlocking {
        val repository = FakeRepository(IOException("network"))
        val useCase = useCase(repository = repository)
        useCase.skip()

        clock += 59.seconds
        useCase.resendSkipped()
        assertEquals(1, repository.tutorialCount)

        clock += 1.seconds
        repeat(3) { useCase.resendSkipped() }
        assertEquals(2, repository.tutorialCount)

        repeat(10) {
            clock += 1.minutes
            useCase.resendSkipped()
        }
        assertEquals(1 + 5, repository.tutorialCount)
    }

    private fun httpException(code: Int, errorCode: String? = null) = HttpResponseException(
        status = HttpResponseStatus.create(code),
        rawCode = code,
        errorRequestUrl = "https://test/api/v1/meals/tutorial",
        msg = "Http Request Failed ($code)",
        cause = errorCode?.let(::Throwable),
    )

    private class FakeRepository(
        private val error: Exception?,
        private val onTutorialMeal: () -> Unit = {},
    ) : MealRecordRepository {
        override suspend fun readGalleryPhotoTakenAt(photoUri: String): LocalDateTime? = null
        override suspend fun importGalleryPhoto(photoUri: String) = photoUri
        override suspend fun prepareUploadImage(photoPath: String, source: MealPhotoSource) = Unit
        override suspend fun issueImageUploadUrl(photoPath: String) = MealImageUploadVO()
        override suspend fun uploadImage(uploadTarget: MealImageUploadVO, photoPath: String) = Unit
        override suspend fun createMeal(imageKey: String): CreatedMealVO = CreatedMealVO.empty
        var tutorialCount = 0
            private set

        override suspend fun createTutorialMeal() {
            tutorialCount++
            onTutorialMeal()
            error?.let { throw it }
        }
    }

    private class RecordingTutorialHelper : TutorialHelper {
        var mealRequired = true
        var mealSkipped = false
        var started = false

        /** 있으면 기기에 튜토리얼 상태를 남길 때 이 예외를 던진다. */
        var storageError: Exception? = null
        override suspend fun pendingSteps(): Set<TutorialStep> = emptySet()
        override suspend fun startAfterMeal() {
            started = true
        }
        override suspend fun complete(step: TutorialStep) = Unit
        override suspend fun skipToHealthStory() = Unit
        override suspend fun finish() = Unit
        override suspend fun clear() = Unit
        override suspend fun isMealTutorialRequired(): Boolean = mealRequired
        override suspend fun setMealTutorialRequired(required: Boolean) {
            storageError?.let { throw it }
            mealRequired = required
        }
        override suspend fun isMealTutorialSkipped() = mealSkipped
        override suspend fun setMealTutorialSkipped(skipped: Boolean) {
            mealSkipped = skipped
        }
    }
}
