package com.dandi.nyummy.meal.domain

import com.dandi.nyummy.common.domain.error.HttpErrorType
import com.dandi.nyummy.common.domain.helper.StringResource

/**
 * 식사 기록(사진 업로드, 식사 생성) API 도메인 에러.
 *
 * `type` 은 서버 공통 에러 바디의 `code` 값과 일치해야 매칭된다.
 * 서버 `message` 는 디버그용이라 화면에는 [errorMsg] 만 보여 준다.
 * 서버의 MealErrorCode, S3ErrorCode가 바뀌면 여기도 같이 고친다. 기록하지 못한 경우는 모두 에러 코드로 오므로
 * 서버가 코드를 새로 알려 주면 항목을 더하고, 여기 없는 코드는 UseCase 의 기본 안내로 처리된다.
 */
enum class MealErrorType(
    override val type: String,
    override val errorMsg: StringResource,
    override val isHandledOnDomain: Boolean = true,
) : HttpErrorType {
    STALE_IMAGE(
        type = "api.meal.staleImage",
        errorMsg = StringResource.MEAL_STALE_IMAGE,
    ),
    DUPLICATE_IMAGE_KEY(
        type = "api.meal.duplicateImageKey",
        errorMsg = StringResource.MEAL_DUPLICATE_IMAGE,
    ),
    /**
     * 오늘 기록할 수 있는 횟수를 다 썼다(409). 지우거나 분석에 실패한 기록도 횟수에 들어간다.
     * 사진 업로드 주소 발급과 식사 생성 두 단계에서 온다. 다시 시도해도 내일까지는 성공하지 않는다.
     */
    DAILY_COUNT_EXCEEDED(
        type = "api.meal.dailyCountExceeded",
        errorMsg = StringResource.MEAL_DAILY_LIMIT,
    ),
    UNSUPPORTED_CONTENT_TYPE(
        type = "api.s3.unsupportedContentType",
        errorMsg = StringResource.MEAL_UNSUPPORTED_TYPE,
    ),
    FILE_SIZE_EXCEEDED(
        type = "api.s3.fileSizeExceeded",
        errorMsg = StringResource.MEAL_FILE_TOO_LARGE,
    ),
    /**
     * 음식 목록을 고칠 수 없는 식사다(409). 사용자가 고르는 사이 5분이 지나 서버가 영양 계산을 시작한 경우다.
     * 안내만 하고 고르기 화면을 닫는다.
     */
    MEAL_FOODS_NOT_UPDATABLE(
        type = "api.meal.mealFoodsNotUpdatable",
        errorMsg = StringResource.MEAL_FOODS_ALREADY_ANALYZING,
    ),

    /** 식사가 없다(404). 다른 기기에서 지운 경우다. */
    MEAL_NOT_FOUND(
        type = "api.meal.notFound",
        errorMsg = StringResource.MEAL_FOODS_MEAL_GONE,
    ),

    /** 튜토리얼 식사를 이미 했다(409). 다른 기기에서 먼저 마친 경우라 안내하지 않고 마친 것으로 본다. */
    TUTORIAL_ALREADY_COMPLETED(
        type = "api.meal.tutorialAlreadyCompleted",
        errorMsg = StringResource.MEAL_TUTORIAL_DONE,
    ),

    /** 컷신을 받을 수 없는 식사다(409). 그 사이 영양 계산이 실패했거나 받을 수 없는 식사다. 재생하지 않는다. */
    CUTSCENE_NOT_CLAIMABLE(
        type = "api.cutscene.notClaimable",
        errorMsg = StringResource.CUTSCENE_CLAIM_FAILED,
    ),
}
