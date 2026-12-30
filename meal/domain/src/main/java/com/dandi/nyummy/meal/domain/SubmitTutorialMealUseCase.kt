package com.dandi.nyummy.meal.domain

import com.dandi.nyummy.common.domain.base.BaseUseCase
import com.dandi.nyummy.common.domain.error.CommonErrorPolicy
import com.dandi.nyummy.common.domain.error.runSuspendCatching
import com.dandi.nyummy.common.domain.helper.MessageHelper
import com.dandi.nyummy.common.domain.helper.NavigationHelper
import com.dandi.nyummy.common.domain.helper.ResourceHelper
import com.dandi.nyummy.common.domain.helper.StringResource
import com.dandi.nyummy.common.domain.helper.TutorialHelper
import com.dandi.nyummy.common.domain.session.SessionExpiryHandler
import com.dandi.nyummy.meal.entity.CreatedMealVO
import com.dandi.nyummy.meal.entity.RewardBoxGrade
import com.dandi.nyummy.tti.TTIHelper
import javax.inject.Inject
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** 튜토리얼 식사 기록 결과. */
sealed interface TutorialMealResult {
    /** 기록이 접수됐다. 평소처럼 [meal]로 연출을 이어 간다. */
    data class Accepted(val meal: CreatedMealVO) : TutorialMealResult

    /** 이미 튜토리얼 식사를 했다(다른 기기에서 먼저 마침). 연출 없이 돌아간다. */
    data object AlreadyCompleted : TutorialMealResult
}

/**
 * 첫 식사 튜토리얼의 식사를 기록한다. 냐미가 준비한 예시 사진을 화면에만 보여 주고 사진은 올리지 않는다.
 * 건너뛰기를 확정할 때도 같은 요청으로 튜토리얼을 마쳤다고 서버에 남긴다([skip], 첫 보상 상자도 받는다).
 *
 * 응답 본문이 없어서 연출에 쓸 상자 등급은 서버 명세대로 골드로 둔다.
 * 접수되면 식사 튜토리얼을 마치고 뒤 단계(우편함, 마이룸, 냐미 건강 이야기)를 시작한다. 이미 했다고 하면 식사 튜토리얼만 마친다.
 *
 * [invoke]의 그 밖의 실패는 사유와 상관없이 "잠시 후 다시"로 안내하고 [Result.failure]를 돌려준다(로그인 만료만 공통 처리).
 * 튜토리얼 카드가 스낵바를 가리므로 안내는 코치마크보다 위 창에 뜨는 다이얼로그로 한다. 다음 홈 응답이 다시 튜토리얼을 띄운다.
 */
class SubmitTutorialMealUseCase @Inject constructor(
    private val repository: MealRecordRepository,
    private val tutorialHelper: TutorialHelper,
    resourceHelper: ResourceHelper,
    messageHelper: MessageHelper,
    navigationHelper: NavigationHelper,
    ttiHelper: TTIHelper,
    sessionExpiryHandler: SessionExpiryHandler? = null,
) : BaseUseCase(resourceHelper, messageHelper, navigationHelper, ttiHelper, sessionExpiryHandler) {

    /** 다시 보내는 간격을 재는 시계. 테스트에서만 바꾼다. */
    internal var timeSource: TimeSource = TimeSource.Monotonic

    private var isSendingSkip = false
    private var lastSkipSentAt: TimeMark? = null
    private var resendCount = 0

    /** "냥이에게 주기". 예시 사진으로 튜토리얼 식사를 기록한다. */
    suspend operator fun invoke(): Result<TutorialMealResult> =
        send(startAfterMeal = true, onFailure = ::showRetryNotice)

    /**
     * 건너뛰기를 확정했다. 건너뛴 표시를 먼저 남기고 보낸다. 서버에 남으면 표시를 지우고, 실패하면 안내 없이 표시만 남아
     * 식사 기록이 튜토리얼에 막히지 않는다. 보내기 전에 남겨서, 응답 전에 앱이 꺼지거나 로그인이 만료돼도 어긋나지 않는다
     * (만료되면 [SessionExpiryHandler]가 표시를 지운다).
     */
    suspend fun skip(): Result<TutorialMealResult> {
        runSuspendCatching { tutorialHelper.setMealTutorialSkipped(true) }
        return sendSkip()
    }

    /**
     * [skip]에서 서버에 남기지 못한 것을 조용히 다시 보낸다. 서버에 남았으면(이미 마쳤다는 409 포함) true.
     * 앞 요청이 아직 처리 중이라는 409(`api.common.requestConflict`)는 마쳤는지 알 수 없으므로 실패로 보고 표시를 둔다.
     * 홈 응답마다 불러도 되게, 마지막으로 보낸 지 [RESEND_INTERVAL]이 지났을 때만 보내고 이 인스턴스(홈 화면)에서 [MAX_RESENDS]번까지만 보낸다.
     */
    suspend fun resendSkipped(): Boolean {
        val isTooSoon = lastSkipSentAt?.let { it.elapsedNow() < RESEND_INTERVAL } == true
        if (isSendingSkip || isTooSoon || resendCount >= MAX_RESENDS) return false
        resendCount++
        return sendSkip().isSuccess
    }

    private suspend fun sendSkip(): Result<TutorialMealResult> {
        isSendingSkip = true
        lastSkipSentAt = timeSource.markNow()
        return try {
            send(startAfterMeal = false, onFailure = {})
        } finally {
            isSendingSkip = false
        }
    }

    private suspend fun send(startAfterMeal: Boolean, onFailure: () -> Unit): Result<TutorialMealResult> = request(
        MealErrorType.entries,
        // 로그인 만료만 공통 안내를 하고, 404와 5xx도 "잠시 후 다시"로 안내한다.
        commonErrors = CommonErrorPolicy.SESSION_ONLY,
        onBusinessError = { type, cause ->
            if (type == MealErrorType.TUTORIAL_ALREADY_COMPLETED) {
                finishMealTutorial(startAfterMeal = false)
                Result.success(TutorialMealResult.AlreadyCompleted)
            } else {
                onFailure()
                Result.failure(cause)
            }
        },
        onUnknownError = { onFailure() },
    ) {
        repository.createTutorialMeal()
        finishMealTutorial(startAfterMeal = startAfterMeal)
        TutorialMealResult.Accepted(TutorialMeal)
    }

    /**
     * 식사 튜토리얼을 마쳤다고 남긴다. 서버는 이미 기록했으므로 기기에 남기지 못해도(어떤 예외든) 실패로 보지 않는다
     * (다음 홈 응답이 다시 맞춘다).
     */
    private suspend fun finishMealTutorial(startAfterMeal: Boolean) {
        runSuspendCatching {
            tutorialHelper.setMealTutorialRequired(false)
            tutorialHelper.setMealTutorialSkipped(false)
            if (startAfterMeal) tutorialHelper.startAfterMeal()
        }
    }

    private fun showRetryNotice() {
        messageHelper.showOneButtonDialog(descText = resourceHelper.getString(StringResource.MEAL_TUTORIAL_RETRY))
    }

    private companion object {
        /** 튜토리얼 식사 연출 값. 응답 본문이 없고 상자는 늘 골드다. */
        val TutorialMeal = CreatedMealVO(rewardBoxGrade = RewardBoxGrade.GOLD)

        /** 건너뛴 튜토리얼 식사를 다시 보내는 가장 짧은 간격과 홈 화면 하나에서 다시 보내는 최대 횟수. */
        val RESEND_INTERVAL = 1.minutes
        const val MAX_RESENDS = 5
    }
}
