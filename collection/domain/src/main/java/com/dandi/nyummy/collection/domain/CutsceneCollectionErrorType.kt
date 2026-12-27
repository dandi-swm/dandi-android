package com.dandi.nyummy.collection.domain

import com.dandi.nyummy.common.domain.error.HttpErrorType
import com.dandi.nyummy.common.domain.helper.StringResource

/** 도감 API 도메인 에러. `type`은 서버 에러 바디의 `code`와 철자까지 같아야 한다. */
enum class CutsceneCollectionErrorType(
    override val type: String,
    override val errorMsg: StringResource? = null,
    override val isHandledOnDomain: Boolean = true,
) : HttpErrorType {
    /** 없는 컷신 id(404). */
    CUTSCENE_NOT_FOUND("api.cutscene.notFound"),

    /** 아직 얻지 않은 컷신(404). */
    CUTSCENE_NOT_COLLECTED("api.cutscene.notCollected"),

    /** 없는 묶음 id(404). */
    BUNDLE_NOT_FOUND("api.cutscene.bundleNotFound"),

    /** 그 묶음을 다 모으지 않았다(409). 화면이 낡았다. */
    BUNDLE_NOT_COMPLETED("api.cutscene.bundleNotCompleted"),
}
