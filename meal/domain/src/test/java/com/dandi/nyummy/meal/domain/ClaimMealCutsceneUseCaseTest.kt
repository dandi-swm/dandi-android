package com.dandi.nyummy.meal.domain

import com.dandi.nyummy.common.domain.error.HttpResponseException
import com.dandi.nyummy.common.domain.error.HttpResponseStatus
import com.dandi.nyummy.common.domain.helper.StringResource
import com.dandi.nyummy.meal.entity.FoundFoodVO
import com.dandi.nyummy.meal.entity.MealCutsceneResultVO
import com.dandi.nyummy.meal.entity.MealFoodConfirmVO
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException

@OptIn(ExperimentalCoroutinesApi::class)
class ClaimMealCutsceneUseCaseTest {

    private val messageHelper = SubmitMealUseCaseTest.RecordingMessageHelper()
    private val repository = ClaimingRepository()
    private val claim = ClaimMealCutsceneUseCase(
        repository, SubmitMealUseCaseTest.FakeResourceHelper(), messageHelper,
        SubmitMealUseCaseTest.FakeNavigationHelper(), SubmitMealUseCaseTest.FakeTTIHelper(),
    )

    // ---- 기록 직후와 기록 탭 ----

    @Test
    fun `받으면 서버가 준 컷신을 돌려주고 안내하지 않는다`() = runTest {
        assertEquals(MealCutsceneClaim.Claimed(MealCutsceneResultVO(cutsceneId = 12)), claim.afterRecord(7L))
        assertEquals(listOf(7L), repository.calls)
        assertTrue(messageHelper.snackBars.isEmpty())
    }

    @Test
    fun `연결 오류가 오면 한 번 더 보내고 그 결과를 돌려준다`() = runTest {
        repository.errors += IOException()

        assertEquals(MealCutsceneClaim.Claimed(MealCutsceneResultVO(cutsceneId = 12)), claim.afterRecord(7L))
        assertEquals(listOf(7L, 7L), repository.calls)
    }

    @Test
    fun `두 번 다 연결 오류면 실패고 안내하지 않으며 세 번째는 보내지 않는다`() = runTest {
        repository.errors += listOf(IOException(), IOException(), IOException())

        assertEquals(MealCutsceneClaim.Failed, claim.afterRecord(7L))
        assertEquals(2, repository.calls.size)
        assertTrue(messageHelper.snackBars.isEmpty())
        assertTrue(messageHelper.dialogs.isEmpty())
    }

    @Test
    fun `연결 오류가 아닌 실패는 다시 보내지 않는다`() = runTest {
        repository.errors += httpException(500, "api.common.internalServerError")

        assertEquals(MealCutsceneClaim.Failed, claim.afterRecord(7L))
        assertEquals(1, repository.calls.size)
        assertTrue(messageHelper.dialogs.isEmpty())
    }

    @Test
    fun `받을 수 없는 식사면 그렇게 돌려준다`() = runTest {
        repository.errors += httpException(409, "api.cutscene.notClaimable")

        assertEquals(MealCutsceneClaim.NotClaimable, claim.afterRecord(7L))
        assertTrue(messageHelper.snackBars.isEmpty())
    }

    @Test
    fun `다시 보내는 것까지 모두 합쳐 5초가 지나면 시간 초과다`() = runTest {
        // 첫 요청이 4초 걸려 연결 오류로 끝나고, 다시 보낸 요청은 응답이 없다.
        repository.delays += 4_000L
        repository.errors += IOException()
        repository.gate = CompletableDeferred()

        assertEquals(MealCutsceneClaim.TimedOut, claim.afterRecord(7L))
        assertEquals(5_000L, currentTime)
        assertEquals(2, repository.calls.size)
    }

    // ---- 식사 상세 ----

    @Test
    fun `상세에서는 한 번만 보내고 실패하면 이야기를 불러오지 못했다고 안내한다`() = runTest {
        repository.errors += IOException()

        assertEquals(MealCutsceneClaim.Failed, claim.fromDetail(7L))
        assertEquals(1, repository.calls.size)
        assertEquals(listOf(StringResource.CUTSCENE_CLAIM_FAILED.name), messageHelper.snackBars.map { it.messageText })
    }

    @Test
    fun `상세에서 받을 수 없는 식사면 안내하지 않는다`() = runTest {
        repository.errors += httpException(409, "api.cutscene.notClaimable")

        assertEquals(MealCutsceneClaim.NotClaimable, claim.fromDetail(7L))
        assertTrue(messageHelper.snackBars.isEmpty())
    }

    @Test
    fun `상세에서 지워진 식사면 지워진 기록이라고 안내한다`() = runTest {
        repository.errors += httpException(404, "api.meal.notFound")

        assertEquals(MealCutsceneClaim.Failed, claim.fromDetail(7L))
        assertEquals(listOf(StringResource.MEAL_FOODS_MEAL_GONE.name), messageHelper.snackBars.map { it.messageText })
    }

    @Test
    fun `상세에서 로그인이 만료되면 만료 안내만 하고 이야기를 불러오지 못했다고 하지 않는다`() = runTest {
        repository.errors += httpException(401, "api.auth.tokenExpired")

        assertEquals(MealCutsceneClaim.Failed, claim.fromDetail(7L))
        assertEquals(1, messageHelper.dialogs.size)
        assertTrue(messageHelper.snackBars.isEmpty())
    }

    @Test
    fun `상세에서 요청이 시간 초과로 끝나면 시간 초과로 돌려준다`() = runTest {
        repository.errors += SocketTimeoutException()

        assertEquals(MealCutsceneClaim.TimedOut, claim.fromDetail(7L))
        assertEquals(listOf(StringResource.CUTSCENE_CLAIM_FAILED.name), messageHelper.snackBars.map { it.messageText })
    }

    @Test
    fun `번호가 없는 200은 실패로 본다`() = runTest {
        repository.answer = null

        assertEquals(MealCutsceneClaim.Failed, claim.afterRecord(7L))
        assertEquals(1, repository.calls.size)
    }

    @Test
    fun `상세에서 번호가 없는 200이 오면 이야기를 불러오지 못했다고 안내한다`() = runTest {
        repository.answer = null

        assertEquals(MealCutsceneClaim.Failed, claim.fromDetail(7L))
        assertEquals(listOf(StringResource.CUTSCENE_CLAIM_FAILED.name), messageHelper.snackBars.map { it.messageText })
    }

    @Test
    fun `기록 직후에는 번호가 없는 200이어도 안내하지 않는다`() = runTest {
        repository.answer = null

        claim.afterRecord(7L)

        assertTrue(messageHelper.snackBars.isEmpty())
    }

    @Test
    fun `분석 결과 값은 정해 둔 네 가지다`() {
        assertEquals(
            listOf("success", "not_claimable", "timeout", "failed"),
            listOf(MealCutsceneClaim.Claimed(MealCutsceneResultVO(cutsceneId = 12)), MealCutsceneClaim.NotClaimable, MealCutsceneClaim.TimedOut, MealCutsceneClaim.Failed)
                .map { it.analyticsResult },
        )
    }

    private fun httpException(code: Int, errorCode: String) = HttpResponseException(
        status = HttpResponseStatus.create(code),
        rawCode = code,
        errorRequestUrl = "https://test/api/v2/meals/7/cutscene",
        msg = "Http Request Failed ($code)",
        cause = Throwable(errorCode),
    )

    /** 받기만 하는 저장소. [errors]를 차례로 던지고, 비면 12번을 준다. */
    private class ClaimingRepository : MealFoodRepository {
        val calls = mutableListOf<Long>()
        val errors = ArrayDeque<Exception>()
        val delays = ArrayDeque<Long>()
        var gate: CompletableDeferred<Unit>? = null
        var answer: MealCutsceneResultVO? = MealCutsceneResultVO(cutsceneId = 12)

        override suspend fun claimCutscene(mealId: Long): MealCutsceneResultVO? {
            calls += mealId
            delays.removeFirstOrNull()?.let { delay(it) }
            errors.removeFirstOrNull()?.let { throw it }
            gate?.await()
            return answer
        }

        override suspend fun getFoundFoods(mealId: Long): MealFoodConfirmVO = MealFoodConfirmVO()
        override suspend fun submitFoods(mealId: Long, foods: List<FoundFoodVO>) = Unit
        override suspend fun cancelMeal(mealId: Long) = Unit
    }
}
