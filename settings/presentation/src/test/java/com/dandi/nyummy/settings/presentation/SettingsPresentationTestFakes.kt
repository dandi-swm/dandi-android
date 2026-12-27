package com.dandi.nyummy.settings.presentation

import com.dandi.nyummy.auth.domain.AuthRepository
import com.dandi.nyummy.auth.entity.AuthTokenVO
import com.dandi.nyummy.auth.entity.EmailChallengeVO
import com.dandi.nyummy.auth.entity.EmailVerificationPurpose
import com.dandi.nyummy.auth.entity.EmailVerifiedVO
import com.dandi.nyummy.auth.entity.Gender
import com.dandi.nyummy.auth.entity.SocialCredentialVO
import com.dandi.nyummy.auth.entity.SocialLoginVO
import com.dandi.nyummy.common.domain.helper.CompanionMemoryHelper
import com.dandi.nyummy.common.domain.helper.MessageHelper
import com.dandi.nyummy.common.domain.helper.NavigationHelper
import com.dandi.nyummy.common.domain.helper.PushTokenHelper
import com.dandi.nyummy.common.domain.helper.ResourceHelper
import com.dandi.nyummy.common.domain.helper.StringResource
import com.dandi.nyummy.common.domain.helper.TutorialHelper
import com.dandi.nyummy.common.domain.message.IconType
import com.dandi.nyummy.common.domain.message.MessageEffect
import com.dandi.nyummy.common.domain.navigation.NavRoute
import com.dandi.nyummy.common.domain.navigation.NavSignal
import com.dandi.nyummy.common.domain.navigation.Page
import com.dandi.nyummy.common.entity.meal.MealTimesVO
import com.dandi.nyummy.common.entity.tutorial.TutorialStep
import com.dandi.nyummy.settings.domain.SettingsRepository
import com.dandi.nyummy.settings.entity.MyProfileChange
import com.dandi.nyummy.settings.entity.MyProfileVO
import com.dandi.nyummy.settings.entity.NotificationSettingsChange
import com.dandi.nyummy.settings.entity.NotificationSettingsVO
import com.dandi.nyummy.tti.TTIHelper
import com.dandi.nyummy.tti.TTIMetaData
import com.dandi.nyummy.tti.TTIPage
import com.dandi.nyummy.tti.TimelineCategory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf

/** 식사 시각 읽기를 요청마다 따로 정할 수 있는 가짜 저장소. 정해 둔 응답이 없으면 [mealTimes]를 바로 준다. */
internal class FakeSettingsRepository : SettingsRepository {
    var mealTimes: MealTimesVO = MealTimesVO.default
    var getMealTimesError: Exception? = null
    var getMealTimesCount = 0
    val mealTimesResponses = ArrayDeque<suspend () -> MealTimesVO>()

    var saveMealTimesError: Exception? = null
    val savedMealTimes = mutableListOf<MealTimesVO>()
    /** 보내기 시작한 알림 저장 요청. [savedNotifications]는 응답까지 끝난 요청만 담는다. */
    val requestedNotifications = mutableListOf<NotificationSettingsChange>()
    val savedNotifications = mutableListOf<NotificationSettingsChange>()
    var notificationSettings: NotificationSettingsVO = NotificationSettingsVO.default
    var getNotificationSettingsError: Exception? = null

    /** 알림 저장마다 따로 정할 수 있는 응답. 비어 있으면 바로 성공한다. */
    val notificationUpdateResponses = ArrayDeque<suspend (NotificationSettingsChange) -> Unit>()


    override suspend fun getNotificationSettings(): NotificationSettingsVO {
        getNotificationSettingsError?.let { throw it }
        return notificationSettings
    }

    override suspend fun updateNotificationSettings(change: NotificationSettingsChange) {
        requestedNotifications += change
        notificationUpdateResponses.removeFirstOrNull()?.invoke(change)
        savedNotifications += change
    }

    override suspend fun getMealTimes(): MealTimesVO {
        getMealTimesCount++
        mealTimesResponses.removeFirstOrNull()?.let { return it() }
        getMealTimesError?.let { throw it }
        return mealTimes
    }

    override suspend fun saveMealTimes(mealTimes: MealTimesVO) {
        saveMealTimesError?.let { throw it }
        savedMealTimes += mealTimes
    }

    /** 내 프로필 중 식사 시각을 뺀 값. 식사 시각은 [mealTimes]와 그 응답을 쓴다. */
    var profile: MyProfileVO = MyProfileVO(nickname = "진우")
    val profileChanges = mutableListOf<MyProfileChange>()

    /** 프로필 저장마다 따로 정할 수 있는 응답. 비어 있으면 바로 성공한다. */
    val profileUpdateResponses = ArrayDeque<suspend (MyProfileChange) -> Unit>()

    /** 식사 시각과 집사 이름은 같은 내 프로필 API에서 온다. 설정 화면의 식사 시각 시나리오가 그대로 돌도록 식사 시각 응답을 함께 쓴다. */
    override suspend fun getMyProfile(): MyProfileVO = profile.copy(mealTimes = getMealTimes())

    override suspend fun updateMyProfile(change: MyProfileChange) {
        profileUpdateResponses.removeFirstOrNull()?.invoke(change)
        profileChanges += change
    }

    var withdrawCount = 0

    /** 탈퇴 요청의 응답. null 이면 바로 성공한다. */
    var withdrawResponse: (suspend () -> Unit)? = null

    override suspend fun withdraw() {
        withdrawCount++
        withdrawResponse?.invoke()
    }
}

/** 리소스 id로 띄운 문구는 `res:<id>`로 기록한다. */
internal fun resText(messageRes: Int): String = "res:$messageRes"

internal class RecordingMessageHelper : MessageHelper {
    data class SnackBarCall(val messageText: String, val onClickCTA: (() -> Unit)?)

    val snackBars = mutableListOf<SnackBarCall>()

    override val effect: Flow<MessageEffect> = emptyFlow()
    override fun showToast(toastMsg: String) = Unit
    override fun showToast(messageRes: Int) = Unit
    override fun showSnackBar(
        iconType: IconType,
        messageText: String,
        callToActionText: String?,
        onClickCTA: (() -> Unit)?,
    ) {
        snackBars += SnackBarCall(messageText, onClickCTA)
    }

    override fun showSnackBar(
        iconType: IconType,
        messageRes: Int,
        callToActionText: String?,
        onClickCTA: (() -> Unit)?,
    ) {
        snackBars += SnackBarCall(resText(messageRes), onClickCTA)
    }

    /** 띄운 한 버튼 창의 버튼 동작. */
    val oneButtonDialogClicks = mutableListOf<(() -> Unit)?>()

    override fun showOneButtonDialog(
        titleText: String?,
        descText: String,
        cantIgnore: Boolean,
        buttonText: String,
        onClickButton: (() -> Unit)?,
    ) {
        oneButtonDialogClicks += onClickButton
    }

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

internal class RecordingNavigationHelper : NavigationHelper {
    val pages = mutableListOf<Page>()
    var backCount = 0

    override val navigationFlow: Flow<NavSignal> = emptyFlow()
    override fun navigateByRoute(route: NavRoute) = Unit
    override fun navigateTo(page: Page) {
        pages += page
    }

    override fun navigateToAppLink(link: String, asRoot: Boolean) = Unit
    override fun navigateToAppLinkAfterEntry(link: String, waitForTabRoot: Boolean) = Unit
    override fun navigateToBack() {
        backCount++
    }

    override fun navigateToAsRoot(page: Page) = Unit
    var initialCount = 0

    override fun navigateToInitial() {
        initialCount++
    }

    override fun navigateToExternalLink(url: String) = Unit
}

internal object FakeResourceHelper : ResourceHelper {
    override fun getString(resource: StringResource): String = resource.name
}

internal object FakeTTIHelper : TTIHelper {
    override fun startTTITracking(page: TTIPage) = Unit
    override fun startTTITimeline(category: TimelineCategory) = Unit
    override fun endTTITimeline(category: TimelineCategory) = Unit
    override fun endTTITracking() = Unit
    override fun shotTTILogging() = Unit
    override fun addTTIMetaData(metadata: TTIMetaData, value: Any?) = Unit
}

/** 설정 화면이 로그아웃 UseCase를 만들 때만 쓴다. 이 테스트들은 로그아웃을 부르지 않는다. */
internal object FakeAuthRepository : AuthRepository {
    override suspend fun setOnboardingIncomplete(incomplete: Boolean) = Unit
    override suspend fun socialLogin(credential: SocialCredentialVO): SocialLoginVO = error("not used")
    override suspend fun login(email: String, password: String): AuthTokenVO = error("not used")
    override suspend fun signUp(
        verifiedToken: String,
        password: String?,
        confirmPassword: String?,
        nickname: String,
        gender: Gender?,
        birth: String?,
        height: Int?,
        weight: Int?,
    ) = Unit

    override suspend fun requestEmailVerification(email: String, purpose: EmailVerificationPurpose): EmailChallengeVO =
        error("not used")

    override suspend fun confirmEmailVerification(authCode: String, emailChallengeToken: String): EmailVerifiedVO =
        error("not used")

    override suspend fun resetPassword(verifiedToken: String) = Unit

    override suspend fun logout() = Unit
}

internal object FakePushTokenHelper : PushTokenHelper {
    override fun register(token: String?) = Unit
    override suspend fun deleteToken() = Unit
}

/** 냐미가 기기에 남기는 기억. 설정 테스트에서는 탈퇴 때 지우는지만 쓰고 값은 두지 않는다. */
internal object FakeCompanionMemoryHelper : CompanionMemoryHelper {
    override suspend fun lastSeenAtMillis(): Long? = null
    override suspend fun setLastSeenAtMillis(millis: Long) = Unit
    override suspend fun lastCatWeight(): String? = null
    override suspend fun setLastCatWeight(weight: String) = Unit
    override fun catName(): Flow<String?> = flowOf(null)
    override suspend fun setCatName(name: String) = Unit
    override suspend fun clear() = Unit
}

internal object FakeTutorialHelper : TutorialHelper {
    override suspend fun pendingSteps(): Set<TutorialStep> = emptySet()
    override suspend fun startAfterMeal() = Unit
    override suspend fun complete(step: TutorialStep) = Unit
    override suspend fun skipToHealthStory() = Unit
    override suspend fun finish() = Unit
    override suspend fun clear() = Unit
    override suspend fun isMealTutorialRequired(): Boolean = false
    override suspend fun setMealTutorialRequired(required: Boolean) = Unit
    override suspend fun isMealTutorialSkipped(): Boolean = false
    override suspend fun setMealTutorialSkipped(skipped: Boolean) = Unit
}
