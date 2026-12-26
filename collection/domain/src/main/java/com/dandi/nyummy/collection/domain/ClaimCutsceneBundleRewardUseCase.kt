package com.dandi.nyummy.collection.domain

import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.collection.entity.CutsceneBundleRewardVO
import com.dandi.nyummy.common.domain.base.BaseUseCase
import com.dandi.nyummy.common.domain.error.CommonErrorPolicy
import com.dandi.nyummy.common.domain.helper.MessageHelper
import com.dandi.nyummy.common.domain.helper.NavigationHelper
import com.dandi.nyummy.common.domain.helper.ResourceHelper
import com.dandi.nyummy.common.domain.message.IconType
import com.dandi.nyummy.common.domain.helper.StringResource
import com.dandi.nyummy.common.domain.session.SessionExpiryHandler
import com.dandi.nyummy.tti.TTIHelper
import javax.inject.Inject

/**
 * 묶음 보상을 받는다. 이미 받았으면 서버가 처음과 같은 값을 주므로 성공이다.
 * 다 모으지 않았다는 응답(화면이 낡음)과 그 밖의 실패는 잠시 후 다시 해 달라고 안내하고 실패를 돌려준다. 화면은 버튼을 켠 채로 둔다.
 * 응답 전에 연결이 끊기면 앱의 다른 화면처럼 네트워크 연결을 확인해 달라고 안내한다.
 * [canNotify]가 false면(도감을 떠났다) 로그인 만료 말고는 안내하지 않는다.
 */
class ClaimCutsceneBundleRewardUseCase @Inject constructor(
    private val repository: CutsceneCollectionRepository,
    resourceHelper: ResourceHelper,
    messageHelper: MessageHelper,
    navigationHelper: NavigationHelper,
    ttiHelper: TTIHelper,
    sessionExpiryHandler: SessionExpiryHandler? = null,
) : BaseUseCase(resourceHelper, messageHelper, navigationHelper, ttiHelper, sessionExpiryHandler) {

    suspend operator fun invoke(
        bundle: CutsceneBundle,
        canNotify: () -> Boolean = { true },
    ): Result<CutsceneBundleRewardVO> = request(
        CutsceneCollectionErrorType.entries,
        // 404와 5xx도 지금 띄워도 되는지 보고 안내하려고 공통 안내는 로그인 만료만 맡긴다.
        commonErrors = CommonErrorPolicy.SESSION_ONLY,
        onBusinessError = { _, cause ->
            if (canNotify()) showTemporaryErrorDialog()
            Result.failure(cause)
        },
        onNetworkError = {
            if (canNotify()) {
                messageHelper.showSnackBar(iconType = IconType.ERROR, messageText = resourceHelper.getString(StringResource.NETWORK_ERROR))
            }
        },
        onUnknownError = { if (canNotify()) showTemporaryErrorDialog() },
    ) { repository.claimBundleReward(bundle) }
}
