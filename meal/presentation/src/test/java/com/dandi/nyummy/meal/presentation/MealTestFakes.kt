package com.dandi.nyummy.meal.presentation

import com.dandi.nyummy.common.domain.analytics.AnalyticsEvent
import com.dandi.nyummy.common.domain.analytics.AnalyticsHelper
import com.dandi.nyummy.meal.entity.MealCutsceneResultVO
import com.dandi.nyummy.common.domain.helper.MessageHelper
import com.dandi.nyummy.common.domain.helper.NavigationHelper
import com.dandi.nyummy.common.domain.helper.ResourceHelper
import com.dandi.nyummy.common.domain.helper.StringResource
import com.dandi.nyummy.common.domain.message.IconType
import com.dandi.nyummy.common.domain.message.MessageEffect
import com.dandi.nyummy.common.domain.navigation.NavRoute
import com.dandi.nyummy.common.domain.navigation.NavSignal
import com.dandi.nyummy.common.domain.navigation.Page
import com.dandi.nyummy.common.domain.remoteconfig.CutsceneCollectionFeature
import com.dandi.nyummy.common.domain.remoteconfig.RemoteConfigHelper
import com.dandi.nyummy.common.domain.remoteconfig.RemoteConfigKey
import com.dandi.nyummy.meal.domain.MealFoodRepository
import com.dandi.nyummy.meal.entity.FoundFoodVO
import com.dandi.nyummy.meal.entity.MealFoodConfirmVO
import com.dandi.nyummy.tti.TTIHelper
import com.dandi.nyummy.tti.TTIMetaData
import com.dandi.nyummy.tti.TTIPage
import com.dandi.nyummy.tti.TimelineCategory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/** 식사 기록 화면 테스트들이 같이 쓰는 가짜 구현. */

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

internal class FakeResourceHelper : ResourceHelper {
    override fun getString(resource: StringResource): String = resource.name
}

/** 리소스로 띄운 스낵바만 모아 둔다. */
internal class RecordingMessageHelper : MessageHelper {
    val snackBarRes = mutableListOf<Int>()

    /** 글로 띄운 스낵바. */
    val snackBars = mutableListOf<String>()

    override val effect: Flow<MessageEffect> = emptyFlow()
    override fun showToast(toastMsg: String) = Unit
    override fun showToast(messageRes: Int) = Unit
    override fun showSnackBar(
        iconType: IconType,
        messageText: String,
        callToActionText: String?,
        onClickCTA: (() -> Unit)?,
    ) {
        snackBars += messageText
    }

    override fun showSnackBar(
        iconType: IconType,
        messageRes: Int,
        callToActionText: String?,
        onClickCTA: (() -> Unit)?,
    ) {
        snackBarRes += messageRes
    }

    override fun showOneButtonDialog(
        titleText: String?,
        descText: String,
        cantIgnore: Boolean,
        buttonText: String,
        onClickButton: (() -> Unit)?,
    ) = Unit

    override fun showTwoButtonDialog(
        titleText: String?,
        descText: String,
        cantIgnore: Boolean,
        leftButtonText: String,
        onClickLeftButton: (() -> Unit)?,
        rightButtonText: String,
        onClickRightButton: (() -> Unit)?,
    ) = Unit
}

internal class FakeTTIHelper : TTIHelper {
    override fun startTTITracking(page: TTIPage) = Unit
    override fun startTTITimeline(category: TimelineCategory) = Unit
    override fun endTTITimeline(category: TimelineCategory) = Unit
    override fun endTTITracking() = Unit
    override fun shotTTILogging() = Unit
    override fun addTTIMetaData(metadata: TTIMetaData, value: Any?) = Unit
}

/** 찾은 음식 확인 API를 흉내 낸다. 무엇을 보냈고 취소했는지 모아 둔다. */
internal class FakeMealFoodRepository : MealFoodRepository {
    var confirm = MealFoodConfirmVO()
    var loadError: Exception? = null
    var submitError: Exception? = null
    var cancelError: Exception? = null

    /** 값이 있으면 이 값이 채워질 때까지 보내기 응답을 미룬다. */
    var submitGate: CompletableDeferred<Unit>? = null
    var loadCount = 0
    val submitted = mutableListOf<Pair<Long, List<FoundFoodVO>>>()
    val canceled = mutableListOf<Long>()

    override suspend fun getFoundFoods(mealId: Long): MealFoodConfirmVO {
        loadCount++
        loadError?.let { throw it }
        return confirm
    }

    override suspend fun submitFoods(mealId: Long, foods: List<FoundFoodVO>) {
        submitGate?.await()
        submitError?.let { throw it }
        submitted += mealId to foods
    }

    /** 받기가 줄 컷신. 기본은 1번이고, null이면 숫자가 아닌 id가 온 것이다. */
    var claimCutscene: MealCutsceneResultVO? = MealCutsceneResultVO(cutsceneId = 1)

    /** 받기가 던질 오류. 차례대로 하나씩 꺼내 던지고, 비면 [claimCutscene]을 준다. */
    val claimErrors = ArrayDeque<Exception>()

    /** 받기 응답을 붙잡아 두는 문. 시간 초과를 볼 때 쓴다. */
    var claimGate: CompletableDeferred<Unit>? = null

    /** 받기를 부른 식사 id. */
    val claimed = mutableListOf<Long>()

    override suspend fun claimCutscene(mealId: Long): MealCutsceneResultVO? {
        claimed += mealId
        claimGate?.await()
        claimErrors.removeFirstOrNull()?.let { throw it }
        return claimCutscene
    }

    override suspend fun cancelMeal(mealId: Long) {
        cancelError?.let { throw it }
        canceled += mealId
    }
}

/** 도감 스위치를 [enabled]로 고정한 [CutsceneCollectionFeature]. */
internal fun cutsceneCollectionFeatureOf(enabled: Boolean): CutsceneCollectionFeature =
    CutsceneCollectionFeature(
        object : RemoteConfigHelper {
            override suspend fun sync() = Unit

            @Suppress("UNCHECKED_CAST")
            override fun <T> get(key: RemoteConfigKey<T>): T =
                if (key == RemoteConfigKey.CutsceneCollectionEnabled) enabled as T else key.defaultValue
        },
    )

/** 남긴 분석 기록을 모아 둔다. */
internal class RecordingAnalyticsHelper : AnalyticsHelper {
    val events = mutableListOf<AnalyticsEvent>()

    override fun logScreenView(screenName: String) = Unit

    override fun logEvent(event: AnalyticsEvent) {
        events += event
    }
}
