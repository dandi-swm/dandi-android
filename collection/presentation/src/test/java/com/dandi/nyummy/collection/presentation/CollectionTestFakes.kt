package com.dandi.nyummy.collection.presentation

import com.dandi.nyummy.collection.domain.CutsceneCollectionRepository
import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.collection.entity.CutsceneBundleProgressVO
import com.dandi.nyummy.collection.entity.CutsceneBundleRewardStatus
import com.dandi.nyummy.collection.entity.CutsceneBundleRewardVO
import com.dandi.nyummy.collection.entity.CutsceneCollectionVO
import com.dandi.nyummy.collection.entity.CutsceneVO
import com.dandi.nyummy.common.domain.analytics.AnalyticsEvent
import com.dandi.nyummy.common.domain.analytics.AnalyticsHelper
import com.dandi.nyummy.common.domain.helper.MessageHelper
import com.dandi.nyummy.common.domain.helper.NavigationHelper
import com.dandi.nyummy.common.domain.helper.ResourceHelper
import com.dandi.nyummy.common.domain.helper.StringResource
import com.dandi.nyummy.common.domain.message.IconType
import com.dandi.nyummy.common.domain.message.MessageEffect
import com.dandi.nyummy.common.domain.navigation.NavRoute
import com.dandi.nyummy.common.domain.navigation.NavSignal
import com.dandi.nyummy.common.domain.navigation.Page
import com.dandi.nyummy.tti.TTIHelper
import com.dandi.nyummy.tti.TTIMetaData
import com.dandi.nyummy.tti.TTIPage
import com.dandi.nyummy.tti.TimelineCategory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow

/** 도감 API를 흉내 낸다. 무엇을 불렀는지 모으고, 문이 있으면 그때까지 응답을 미룬다. */
internal class FakeCollectionRepository : CutsceneCollectionRepository {
    var collection = CutsceneCollectionVO.empty
    var loadError: Exception? = null
    var claimError: Exception? = null
    var reward: CutsceneBundleRewardVO? = null
    var claimGate: CompletableDeferred<Unit>? = null
    var loadGate: CompletableDeferred<Unit>? = null

    /** 읽어 둔 도감에 덧씌울 이번 로그인의 변경. 기본은 그대로다. */
    var localChanges: (CutsceneCollectionVO) -> CutsceneCollectionVO = { it }

    var loadCount = 0
    val viewed = mutableListOf<Int>()
    val claimed = mutableListOf<CutsceneBundle>()
    val acquired = mutableListOf<Int>()
    var clearCount = 0

    override val hasNew: StateFlow<Boolean> = MutableStateFlow(false)

    override suspend fun getCollection(): CutsceneCollectionVO {
        loadCount++
        loadGate?.await()
        loadError?.let { throw it }
        return collection
    }

    override fun withLocalChanges(collection: CutsceneCollectionVO): CutsceneCollectionVO = localChanges(collection)

    override suspend fun markViewed(cutsceneId: Int) {
        viewed += cutsceneId
    }

    override suspend fun claimBundleReward(bundle: CutsceneBundle): CutsceneBundleRewardVO {
        claimed += bundle
        claimGate?.await()
        claimError?.let { throw it }
        return reward ?: CutsceneBundleRewardVO(bundle = bundle, coinQuantity = 100, balance = 500)
    }

    override fun onAcquired(cutsceneId: Int) {
        acquired += cutsceneId
    }

    override fun clear() {
        clearCount++
    }
}

/** 평소 12칸(1~12)과 아침 12칸(13~24). [newIds]는 모은 NEW 칸, [collected]는 모은 칸이다. */
internal fun collectionOf(
    collected: Set<Int> = (1..12).toSet(),
    newIds: Set<Int> = emptySet(),
    everydayStatus: CutsceneBundleRewardStatus = CutsceneBundleRewardStatus.CLAIMABLE,
): CutsceneCollectionVO {
    val cutscenes = (1..24).map { id ->
        CutsceneVO(
            cutsceneId = id,
            bundle = if (id <= 12) CutsceneBundle.EVERYDAY else CutsceneBundle.MORNING,
            displayOrder = id,
            isCollected = id in collected,
            isNew = id in newIds && id in collected,
        )
    }
    return CutsceneCollectionVO(
        totalCount = cutscenes.size,
        collectedCount = cutscenes.count { it.isCollected },
        hasNew = cutscenes.any { it.isNew },
        bundles = listOf(
            CutsceneBundleProgressVO(
                bundle = CutsceneBundle.EVERYDAY,
                displayOrder = 1,
                totalCount = 12,
                collectedCount = cutscenes.count { it.bundle == CutsceneBundle.EVERYDAY && it.isCollected },
                rewardCoinQuantity = 100,
                rewardStatus = everydayStatus,
                hasNew = cutscenes.any { it.bundle == CutsceneBundle.EVERYDAY && it.isNew },
            ),
            CutsceneBundleProgressVO(
                bundle = CutsceneBundle.MORNING,
                displayOrder = 2,
                totalCount = 12,
                collectedCount = cutscenes.count { it.bundle == CutsceneBundle.MORNING && it.isCollected },
                rewardCoinQuantity = 100,
                hasNew = cutscenes.any { it.bundle == CutsceneBundle.MORNING && it.isNew },
            ),
        ),
        cutscenes = cutscenes,
    )
}

internal class RecordingNavigationHelper : NavigationHelper {
    val calls = mutableListOf<String>()
    val pages = mutableListOf<Page>()

    override val navigationFlow: Flow<NavSignal> = emptyFlow()
    override fun navigateByRoute(route: NavRoute) = Unit
    override fun navigateTo(page: Page) {
        pages += page
        calls += "to:${page.toRoute().path}"
    }
    override fun navigateToAppLink(link: String, asRoot: Boolean) = Unit
    override fun navigateToAppLinkAfterEntry(link: String, waitForTabRoot: Boolean) = Unit
    override fun navigateToBack() {
        calls += "back"
    }
    override fun navigateToAsRoot(page: Page) = Unit
    override fun navigateToInitial() = Unit
    override fun navigateToExternalLink(url: String) = Unit
}

internal class RecordingAnalyticsHelper : AnalyticsHelper {
    val events = mutableListOf<AnalyticsEvent>()
    override fun logScreenView(screenName: String) = Unit
    override fun logEvent(event: AnalyticsEvent) {
        events += event
    }
}

/** 다이얼로그를 몇 번 띄웠는지만 센다. */
internal class CountingMessageHelper : MessageHelper {
    var dialogs = 0
    var snackBars = 0
    override val effect: Flow<MessageEffect> = emptyFlow()
    override fun showToast(toastMsg: String) = Unit
    override fun showToast(messageRes: Int) = Unit
    override fun showSnackBar(iconType: IconType, messageText: String, callToActionText: String?, onClickCTA: (() -> Unit)?) {
        snackBars++
    }
    override fun showSnackBar(iconType: IconType, messageRes: Int, callToActionText: String?, onClickCTA: (() -> Unit)?) {
        snackBars++
    }
    override fun showOneButtonDialog(
        titleText: String?,
        descText: String,
        cantIgnore: Boolean,
        buttonText: String,
        onClickButton: (() -> Unit)?,
    ) {
        dialogs++
    }
    override fun showTwoButtonDialog(
        titleText: String?,
        descText: String,
        cantIgnore: Boolean,
        leftButtonText: String,
        onClickLeftButton: (() -> Unit)?,
        rightButtonText: String,
        onClickRightButton: (() -> Unit)?,
    ) {
        dialogs++
    }
}

internal class FakeResourceHelper : ResourceHelper {
    override fun getString(resource: StringResource): String = resource.name
}

internal class FakeTTIHelper : TTIHelper {
    override fun startTTITracking(page: TTIPage) = Unit
    override fun startTTITimeline(category: TimelineCategory) = Unit
    override fun endTTITimeline(category: TimelineCategory) = Unit
    override fun endTTITracking() = Unit
    override fun shotTTILogging() = Unit
    override fun addTTIMetaData(metadata: TTIMetaData, value: Any?) = Unit
}
