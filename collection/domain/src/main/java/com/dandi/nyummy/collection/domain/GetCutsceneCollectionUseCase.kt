package com.dandi.nyummy.collection.domain

import com.dandi.nyummy.collection.entity.CutsceneCollectionVO
import com.dandi.nyummy.common.domain.base.BaseUseCase
import com.dandi.nyummy.common.domain.helper.MessageHelper
import com.dandi.nyummy.common.domain.helper.NavigationHelper
import com.dandi.nyummy.common.domain.helper.ResourceHelper
import com.dandi.nyummy.common.domain.session.SessionExpiryHandler
import com.dandi.nyummy.tti.TTIHelper
import javax.inject.Inject

/** 도감을 읽는다. 실패는 공통 오류만 안내하고 돌려준다. */
class GetCutsceneCollectionUseCase @Inject constructor(
    private val repository: CutsceneCollectionRepository,
    resourceHelper: ResourceHelper,
    messageHelper: MessageHelper,
    navigationHelper: NavigationHelper,
    ttiHelper: TTIHelper,
    sessionExpiryHandler: SessionExpiryHandler? = null,
) : BaseUseCase(resourceHelper, messageHelper, navigationHelper, ttiHelper, sessionExpiryHandler) {

    suspend operator fun invoke(): Result<CutsceneCollectionVO> =
        request(CutsceneCollectionErrorType.entries) { repository.getCollection() }

    /** 서버에 묻지 않고, 읽어 둔 도감에 이번 로그인에서 바뀐 것을 덧씌운다. */
    fun withLocalChanges(collection: CutsceneCollectionVO): CutsceneCollectionVO = repository.withLocalChanges(collection)
}
