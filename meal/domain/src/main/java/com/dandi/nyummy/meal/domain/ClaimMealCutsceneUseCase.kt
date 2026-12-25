package com.dandi.nyummy.meal.domain

import com.dandi.nyummy.common.domain.base.BaseUseCase
import com.dandi.nyummy.common.domain.error.CommonErrorPolicy
import com.dandi.nyummy.common.domain.helper.MessageHelper
import com.dandi.nyummy.common.domain.helper.NavigationHelper
import com.dandi.nyummy.common.domain.helper.ResourceHelper
import com.dandi.nyummy.common.domain.helper.StringResource
import com.dandi.nyummy.common.domain.message.IconType
import com.dandi.nyummy.common.domain.session.SessionExpiryHandler
import com.dandi.nyummy.meal.entity.MealCutsceneResultVO
import com.dandi.nyummy.tti.TTIHelper
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.net.SocketTimeoutException
import javax.inject.Inject

/** 컷신 받기의 끝. 분석 이벤트 `cutscene_claim`의 `result`와 1:1이다. */
sealed interface MealCutsceneClaim {
    /** 받았다. [cutscene]은 서버가 준 컷신이다. 번호가 없거나 숫자가 아닌 200은 [Failed]로 본다. */
    data class Claimed(val cutscene: MealCutsceneResultVO) : MealCutsceneClaim

    /** 받을 수 없는 식사다(`api.cutscene.notClaimable`). */
    data object NotClaimable : MealCutsceneClaim

    /** 기다릴 수 있는 시간을 넘겼다(기록 뒤 5초, 또는 요청 자체의 시간 초과). 서버가 저장했는지 모른다. */
    data object TimedOut : MealCutsceneClaim

    /** 그 밖의 실패(연결 오류, 행 잠금 충돌, 서버 오류). 서버가 저장했는지 모를 수 있다. */
    data object Failed : MealCutsceneClaim

    /** 분석 이벤트 `cutscene_claim`의 `result` 값. */
    val analyticsResult: String
        get() = when (this) {
            is Claimed -> "success"
            NotClaimable -> "not_claimable"
            TimedOut -> "timeout"
            Failed -> "failed"
        }
}

/**
 * 식사의 컷신을 받는다(`POST /api/v2/meals/{mealId}/cutscene`). 서버는 이때만 컷신을 뽑고, 다시 부르면 처음 받은 컷신을 준다.
 *
 * - [afterRecord]: 음식 목록을 보낸 직후(기록 직후 고르기, 기록 탭 고르기). 다시 보내는 것까지 모두 합쳐 [AFTER_RECORD_BUDGET_MILLIS]만
 *   기다리고, 그 안에 연결 오류가 오면 한 번 더 보낸다. 어떤 실패든 안내하지 않는다(식사 기록은 이미 끝났고, 식사 상세에 받기 버튼이 남는다).
 * - [fromDetail]: 식사 상세의 받기 버튼. 한 번만 보내고, 받을 수 없는 식사가 아닌 실패는 "이야기를 불러오지 못했어요"로 안내한다.
 *   번호 없는 200도 이 실패로 안내한다. 지워진 식사(404)만은 식사 상세가 원래 쓰던 "지워진 식사 기록이에요"로 안내한다.
 *
 * 두 곳 모두 로그인 만료만 공통 안내를 한다.
 */
class ClaimMealCutsceneUseCase @Inject constructor(
    private val repository: MealFoodRepository,
    resourceHelper: ResourceHelper,
    messageHelper: MessageHelper,
    navigationHelper: NavigationHelper,
    ttiHelper: TTIHelper,
    sessionExpiryHandler: SessionExpiryHandler? = null,
) : BaseUseCase(resourceHelper, messageHelper, navigationHelper, ttiHelper, sessionExpiryHandler) {

    suspend fun afterRecord(mealId: Long): MealCutsceneClaim = withTimeoutOrNull(AFTER_RECORD_BUDGET_MILLIS) {
        val first = attempt(mealId, notify = false)
        if (first.isConnectionError) attempt(mealId, notify = false).claim else first.claim
    } ?: MealCutsceneClaim.TimedOut

    suspend fun fromDetail(mealId: Long): MealCutsceneClaim {
        val attempt = attempt(mealId, notify = true)
        // 요청은 성공했지만 번호가 없어 받지 못한 경우다. 오류 처리를 거치지 않으므로 여기서 안내한다.
        if (attempt.isEmptyAnswer) showFailed()
        return attempt.claim
    }

    private suspend fun attempt(mealId: Long, notify: Boolean): Attempt {
        val result = request(
            MealErrorType.entries,
            commonErrors = CommonErrorPolicy.SESSION_ONLY,
            onBusinessError = { type, cause ->
                when {
                    type == MealErrorType.CUTSCENE_NOT_CLAIMABLE -> Result.success(MealCutsceneClaim.NotClaimable)
                    else -> {
                        // 지워진 식사는 식사 상세가 원래 하던 안내("지워진 식사 기록이에요")를 쓴다.
                        if (notify) if (type == MealErrorType.MEAL_NOT_FOUND) showMessage(type) else showFailed()
                        Result.failure(cause)
                    }
                }
            },
            onNetworkError = { if (notify) showFailed() },
            onUnknownError = { if (notify) showFailed() },
        ) { repository.claimCutscene(mealId)?.let { MealCutsceneClaim.Claimed(it) } ?: MealCutsceneClaim.Failed }
        val error = result.exceptionOrNull()
        return Attempt(
            claim = result.getOrElse { if (error is SocketTimeoutException) MealCutsceneClaim.TimedOut else MealCutsceneClaim.Failed },
            isConnectionError = error is IOException,
            isEmptyAnswer = result.getOrNull() == MealCutsceneClaim.Failed,
        )
    }

    private fun showMessage(type: MealErrorType) {
        messageHelper.showSnackBar(iconType = IconType.ERROR, messageText = resourceHelper.getString(type.errorMsg))
    }

    private fun showFailed() {
        messageHelper.showSnackBar(iconType = IconType.ERROR, messageText = resourceHelper.getString(StringResource.CUTSCENE_CLAIM_FAILED))
    }

    /** @property isEmptyAnswer 요청은 성공했지만 번호가 없는 200이었다. */
    private class Attempt(val claim: MealCutsceneClaim, val isConnectionError: Boolean, val isEmptyAnswer: Boolean)

    companion object {
        /** 음식 목록을 보낸 뒤 컷신을 기다리는 시간. 다시 보내는 것까지 모두 합친 값이다. */
        const val AFTER_RECORD_BUDGET_MILLIS = 5_000L
    }
}
