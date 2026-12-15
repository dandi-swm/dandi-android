package com.dandi.nyummy.meal.domain

import com.dandi.nyummy.meal.entity.MealCutsceneResultVO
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

/** 튜토리얼 식사 기록 결과. */
sealed interface TutorialMealResult {
    /** 기록이 접수됐다. 평소처럼 [meal]로 연출을 이어 간다. [cutscene]은 서버가 고른 컷신이다(옛 서버는 null). */
    data class Accepted(val meal: CreatedMealVO, val cutscene: MealCutsceneResultVO? = null) : TutorialMealResult

    /** 이미 튜토리얼 식사를 했다(다른 기기에서 먼저 마침). 연출 없이 돌아간다. */
    data object AlreadyCompleted : TutorialMealResult
}

/**
 * 첫 식사 튜토리얼의 식사를 기록한다. 냐미가 준비한 예시 사진을 화면에만 보여 주고 사진은 올리지 않는다.
 * 건너뛰기를 확정할 때도 이것으로 튜토리얼을 마쳤다고 서버에 남긴다(첫 보상 상자도 받는다).
 *
 * 응답 본문이 없어서 연출에 쓸 상자 등급은 서버 명세대로 골드로 둔다.
 * 접수되면 식사 튜토리얼을 마치고 뒤 단계(우편함, 마이룸, 냐미 건강 이야기)를 시작한다. 이미 했다고 하면 식사 튜토리얼만 마친다.
 *
 * 그 밖의 실패는 사유와 상관없이 "잠시 후 다시"로 안내하고 [Result.failure]를 돌려준다(로그인 만료만 공통 처리).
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

    suspend operator fun invoke(): Result<TutorialMealResult> = request(
        MealErrorType.entries,
        // 로그인 만료만 공통 안내를 하고, 404와 5xx도 "잠시 후 다시"로 안내한다.
        commonErrors = CommonErrorPolicy.SESSION_ONLY,
        onBusinessError = { type, cause ->
            if (type == MealErrorType.TUTORIAL_ALREADY_COMPLETED) {
                finishMealTutorial(startAfterMeal = false)
                Result.success(TutorialMealResult.AlreadyCompleted)
            } else {
                showRetryNotice()
                Result.failure(cause)
            }
        },
        onUnknownError = { showRetryNotice() },
    ) {
        val cutscene = repository.createTutorialMeal()
        finishMealTutorial(startAfterMeal = true)
        TutorialMealResult.Accepted(TutorialMeal, cutscene)
    }

    /**
     * 식사 튜토리얼을 마쳤다고 남긴다. 서버는 이미 기록했으므로 기기에 남기지 못해도(어떤 예외든) 실패로 보지 않는다
     * (다음 홈 응답이 다시 맞춘다).
     */
    private suspend fun finishMealTutorial(startAfterMeal: Boolean) {
        runSuspendCatching {
            tutorialHelper.setMealTutorialRequired(false)
            if (startAfterMeal) tutorialHelper.startAfterMeal()
        }
    }

    private fun showRetryNotice() {
        messageHelper.showOneButtonDialog(descText = resourceHelper.getString(StringResource.MEAL_TUTORIAL_RETRY))
    }

    private companion object {
        /** 튜토리얼 식사 연출 값. 응답 본문이 없고 상자는 늘 골드다. */
        val TutorialMeal = CreatedMealVO(rewardBoxGrade = RewardBoxGrade.GOLD)
    }
}
