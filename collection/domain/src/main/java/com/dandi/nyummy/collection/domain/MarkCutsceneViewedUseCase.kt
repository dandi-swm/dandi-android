package com.dandi.nyummy.collection.domain

import com.dandi.nyummy.common.domain.base.BaseUseCase
import com.dandi.nyummy.common.domain.error.CommonErrorPolicy
import com.dandi.nyummy.common.domain.helper.MessageHelper
import com.dandi.nyummy.common.domain.helper.NavigationHelper
import com.dandi.nyummy.common.domain.helper.ResourceHelper
import com.dandi.nyummy.common.domain.session.SessionExpiryHandler
import com.dandi.nyummy.tti.TTIHelper
import javax.inject.Inject

/**
 * 컷신 상세를 열었다고 서버에 남긴다. 화면은 응답을 기다리지 않고 NEW를 먼저 지우므로,
 * 실패해도 안내하지 않는다(다음 조회가 다시 맞춘다). 로그인 만료만 공통 처리로 넘긴다.
 */
class MarkCutsceneViewedUseCase @Inject constructor(
    private val repository: CutsceneCollectionRepository,
    resourceHelper: ResourceHelper,
    messageHelper: MessageHelper,
    navigationHelper: NavigationHelper,
    ttiHelper: TTIHelper,
    sessionExpiryHandler: SessionExpiryHandler? = null,
) : BaseUseCase(resourceHelper, messageHelper, navigationHelper, ttiHelper, sessionExpiryHandler) {

    suspend operator fun invoke(cutsceneId: Int): Result<Unit> = request(
        CutsceneCollectionErrorType.entries,
        commonErrors = CommonErrorPolicy.SESSION_ONLY,
        onBusinessError = { _, _ -> Result.success(Unit) },
    ) { repository.markViewed(cutsceneId) }
}
