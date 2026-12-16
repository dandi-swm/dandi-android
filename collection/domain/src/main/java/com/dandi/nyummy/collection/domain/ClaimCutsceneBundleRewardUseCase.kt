package com.dandi.nyummy.collection.domain

import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.collection.entity.CutsceneBundleRewardVO
import com.dandi.nyummy.common.domain.base.BaseUseCase
import com.dandi.nyummy.common.domain.helper.MessageHelper
import com.dandi.nyummy.common.domain.helper.NavigationHelper
import com.dandi.nyummy.common.domain.helper.ResourceHelper
import com.dandi.nyummy.common.domain.session.SessionExpiryHandler
import com.dandi.nyummy.tti.TTIHelper
import javax.inject.Inject

/**
 * 묶음 보상을 받는다. 이미 받았으면 서버가 처음과 같은 값을 주므로 성공이다.
 * 다 모으지 않았다는 응답(화면이 낡음)과 그 밖의 실패는 잠시 후 다시 해 달라고 안내하고 실패를 돌려준다. 화면은 버튼을 켠 채로 둔다.
 */
class ClaimCutsceneBundleRewardUseCase @Inject constructor(
    private val repository: CutsceneCollectionRepository,
    resourceHelper: ResourceHelper,
    messageHelper: MessageHelper,
    navigationHelper: NavigationHelper,
    ttiHelper: TTIHelper,
    sessionExpiryHandler: SessionExpiryHandler? = null,
) : BaseUseCase(resourceHelper, messageHelper, navigationHelper, ttiHelper, sessionExpiryHandler) {

    suspend operator fun invoke(bundle: CutsceneBundle): Result<CutsceneBundleRewardVO> = request(
        CutsceneCollectionErrorType.entries,
        onBusinessError = { _, cause ->
            showTemporaryErrorDialog()
            Result.failure(cause)
        },
        onUnknownError = { showTemporaryErrorDialog() },
    ) { repository.claimBundleReward(bundle) }
}
