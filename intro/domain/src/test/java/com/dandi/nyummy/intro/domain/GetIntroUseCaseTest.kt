package com.dandi.nyummy.intro.domain

import com.dandi.nyummy.auth.domain.LoginPage
import com.dandi.nyummy.cat.domain.CatRepository
import com.dandi.nyummy.cat.domain.PrefetchCatAnimationsUseCase
import com.dandi.nyummy.cat.entity.CatAnimationSetVO
import com.dandi.nyummy.common.domain.analytics.AnalyticsEvent
import com.dandi.nyummy.common.domain.analytics.AnalyticsHelper
import com.dandi.nyummy.common.domain.helper.AppPermission
import com.dandi.nyummy.common.domain.helper.DeviceHelper
import com.dandi.nyummy.common.domain.helper.ImagePrefetchHelper
import com.dandi.nyummy.common.domain.helper.MessageHelper
import com.dandi.nyummy.common.domain.helper.NavigationHelper
import com.dandi.nyummy.common.domain.helper.PermissionHelper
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
import com.dandi.nyummy.common.entity.remoteconfig.VersionCheckVO
import com.dandi.nyummy.home.domain.HomePage
import com.dandi.nyummy.home.domain.HomeRepository
import com.dandi.nyummy.home.domain.PrefetchHomeNoticesUseCase
import com.dandi.nyummy.home.domain.PrefetchHomeSummaryUseCase
import com.dandi.nyummy.home.entity.HomeNoticeVO
import com.dandi.nyummy.home.entity.HomeSummaryVO
import com.dandi.nyummy.onboarding.domain.OnboardingPage
import com.dandi.nyummy.shop.domain.CoinChargeRepository
import com.dandi.nyummy.shop.domain.CoinChargeTracker
import com.dandi.nyummy.shop.domain.GetCoinChargeNoticeUseCase
import com.dandi.nyummy.shop.domain.GetCoinChargeOfferUseCase
import com.dandi.nyummy.shop.domain.PrefetchCoinChargeNoticeUseCase
import com.dandi.nyummy.shop.entity.CoinChargeEventVO
import com.dandi.nyummy.shop.entity.CoinChargeGrantVO
import com.dandi.nyummy.tti.TTIHelper
import com.dandi.nyummy.tti.TTIMetaData
import com.dandi.nyummy.tti.TTIPage
import com.dandi.nyummy.tti.TimelineCategory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GetIntroUseCaseTest {

    private val navigationHelper = RecordingNavigationHelper()
    private val messageHelper = RecordingMessageHelper()
    private val ttiHelper = RecordingTTIHelper()
    private val catRepository = FakeCatRepository()
    private val homeRepository = FakeHomeRepository()
    private val imagePrefetch = RecordingImagePrefetchHelper()

    @Test
    fun `버전 통과 후 리프레시 토큰이 있으면 홈을 루트로 이동한다`() = runBlocking {
        val version = versionCheck(minimumVersionCode = 3)
        val useCase = buildUseCase(
            repository = FakeIntroRepository(hasRefreshToken = true),
            remoteConfigHelper = FakeRemoteConfigHelper(version),
            deviceHelper = FakeDeviceHelper(appVersionCode = 5),
        )

        val result = useCase()

        assertEquals(listOf<Page>(HomePage), navigationHelper.rootPages)
        assertTrue(messageHelper.oneButtonDialogs.isEmpty())
        assertEquals(Result.success(version), result)
    }

    @Test
    fun `리프레시 토큰이 있고 온보딩 미완료면 온보딩을 루트로 복원한다`() = runBlocking {
        val version = versionCheck(minimumVersionCode = 3)
        val useCase = buildUseCase(
            repository = FakeIntroRepository(hasRefreshToken = true, onboardingIncomplete = true),
            remoteConfigHelper = FakeRemoteConfigHelper(version),
            deviceHelper = FakeDeviceHelper(appVersionCode = 5),
        )

        val result = useCase()

        assertEquals(listOf<Page>(OnboardingPage), navigationHelper.rootPages)
        assertEquals(Result.success(version), result)
    }

    @Test
    fun `버전 통과 후 리프레시 토큰이 없으면 로그인을 루트로 이동한다`() = runBlocking {
        val version = versionCheck(minimumVersionCode = 3)
        val useCase = buildUseCase(
            repository = FakeIntroRepository(hasRefreshToken = false),
            remoteConfigHelper = FakeRemoteConfigHelper(version),
            deviceHelper = FakeDeviceHelper(appVersionCode = 5),
        )

        val result = useCase()

        assertEquals(listOf<Page>(LoginPage), navigationHelper.rootPages)
        assertEquals(Result.success(version), result)
    }

    @Test
    fun `리프레시 토큰이 없으면 온보딩 플래그와 관계없이 로그인으로 이동한다`() = runBlocking {
        val useCase = buildUseCase(
            repository = FakeIntroRepository(hasRefreshToken = false, onboardingIncomplete = true),
            remoteConfigHelper = FakeRemoteConfigHelper(versionCheck(minimumVersionCode = 3)),
            deviceHelper = FakeDeviceHelper(appVersionCode = 5),
        )

        useCase()

        assertEquals(listOf<Page>(LoginPage), navigationHelper.rootPages)
    }

    @Test
    fun `최소 버전 미만이면 닫을 수 없는 다이얼로그를 띄우고 이동하지 않으며 버튼 클릭 시 스토어 링크를 연다`() =
        runBlocking {
            val version = versionCheck(
                minimumVersionCode = 3,
                latestVersionUpdateLink = "https://play.google.com/store/apps/details?id=com.dandi.nyummy",
            )
            val useCase = buildUseCase(
                repository = FakeIntroRepository(hasRefreshToken = true),
                remoteConfigHelper = FakeRemoteConfigHelper(version),
                deviceHelper = FakeDeviceHelper(appVersionCode = 1),
            )

            val result = useCase()

            val dialog = messageHelper.oneButtonDialogs.single()
            assertTrue(dialog.cantIgnore)
            assertTrue(navigationHelper.rootPages.isEmpty())
            dialog.onClickButton?.invoke()
            assertEquals(listOf(version.latestVersionUpdateLink), navigationHelper.openedUrls)
            assertEquals(Result.success(version), result)
        }

    @Test
    fun `앱 버전 코드가 최소 버전 코드와 같으면 강제 업데이트를 걸지 않는다`() = runBlocking {
        val version = versionCheck(minimumVersionCode = 4)
        val useCase = buildUseCase(
            repository = FakeIntroRepository(hasRefreshToken = false),
            remoteConfigHelper = FakeRemoteConfigHelper(version),
            deviceHelper = FakeDeviceHelper(appVersionCode = 4),
        )

        useCase()

        assertTrue(messageHelper.oneButtonDialogs.isEmpty())
        assertEquals(listOf<Page>(LoginPage), navigationHelper.rootPages)
    }

    @Test
    fun `원격 구성 값을 받지 못해 기본값이면 강제 업데이트를 걸지 않는다`() = runBlocking {
        // 기본값(최소 versionCode 0)으로 만든 버전 확인 값
        val version = object : RemoteConfigHelper {
            override suspend fun sync() = Unit
            override fun <T> get(key: RemoteConfigKey<T>): T = key.defaultValue
        }.getVersionCheck()
        val useCase = buildUseCase(
            repository = FakeIntroRepository(hasRefreshToken = false),
            remoteConfigHelper = FakeRemoteConfigHelper(version),
            deviceHelper = FakeDeviceHelper(appVersionCode = 1),
        )

        useCase()

        assertTrue(messageHelper.oneButtonDialogs.isEmpty())
        assertEquals(listOf<Page>(LoginPage), navigationHelper.rootPages)
    }

    @Test
    fun `최소 버전 코드가 0이면 강제 업데이트를 걸지 않는다`() = runBlocking {
        val version = versionCheck(minimumVersionCode = 0)
        val useCase = buildUseCase(
            repository = FakeIntroRepository(hasRefreshToken = false),
            remoteConfigHelper = FakeRemoteConfigHelper(version),
            deviceHelper = FakeDeviceHelper(appVersionCode = 0),
        )

        useCase()

        assertTrue(messageHelper.oneButtonDialogs.isEmpty())
        assertEquals(listOf<Page>(LoginPage), navigationHelper.rootPages)
    }

    @Test
    fun `시작 흐름이 실패하면 닫을 수 없는 재시도 다이얼로그를 띄우고 버튼 클릭 시 onRetry 를 호출한다`() = runBlocking {
        var retryCount = 0
        val useCase = buildUseCase(
            repository = FakeIntroRepository(hasRefreshToken = false),
            remoteConfigHelper = ThrowingRemoteConfigHelper(),
            deviceHelper = FakeDeviceHelper(appVersionCode = 5),
        )

        val result = useCase(onRetry = { retryCount++ })

        assertTrue(result.isFailure)
        assertTrue(navigationHelper.rootPages.isEmpty())
        val dialog = messageHelper.oneButtonDialogs.single()
        assertTrue(dialog.cantIgnore)
        dialog.onClickButton?.invoke()
        assertEquals(1, retryCount)
    }

    @Test
    fun `권한 안내 미노출이고 미허용 권한이 있으면 게이트를 거친 뒤 노출 완료를 기록하고 이동한다`() = runBlocking {
        val repository = FakeIntroRepository(hasRefreshToken = false, permissionNoticeShown = false)
        var gateCount = 0
        val useCase = buildUseCase(
            repository = repository,
            remoteConfigHelper = FakeRemoteConfigHelper(versionCheck(minimumVersionCode = 3)),
            deviceHelper = FakeDeviceHelper(appVersionCode = 5),
            permissionHelper = FakePermissionHelper(granted = false),
        )

        useCase(requestPermissions = { _ -> gateCount++ })

        assertEquals(1, gateCount)
        assertEquals(1, repository.markPermissionNoticeShownCount)
        assertEquals(listOf<Page>(LoginPage), navigationHelper.rootPages)
    }

    @Test
    fun `시작 권한이 모두 미허용이어도 시스템 팝업으로는 알림만 묻는다`() = runBlocking {
        var requested: List<AppPermission>? = null
        val useCase = buildUseCase(
            repository = FakeIntroRepository(hasRefreshToken = false, permissionNoticeShown = false),
            remoteConfigHelper = FakeRemoteConfigHelper(versionCheck(minimumVersionCode = 3)),
            deviceHelper = FakeDeviceHelper(appVersionCode = 5),
            permissionHelper = FakePermissionHelper(granted = false),
        )

        useCase(requestPermissions = { requested = it })

        assertEquals(listOf(AppPermission.NOTIFICATION), requested)
    }

    @Test
    fun `알림이 허용돼 있고 카메라만 미허용이면 안내는 거치고 팝업으로 물을 권한은 없다`() = runBlocking {
        var requested: List<AppPermission>? = null
        val repository = FakeIntroRepository(hasRefreshToken = false, permissionNoticeShown = false)
        val useCase = buildUseCase(
            repository = repository,
            remoteConfigHelper = FakeRemoteConfigHelper(versionCheck(minimumVersionCode = 3)),
            deviceHelper = FakeDeviceHelper(appVersionCode = 5),
            permissionHelper = object : PermissionHelper {
                override fun isGranted(permission: AppPermission): Boolean = permission == AppPermission.NOTIFICATION
            },
        )

        useCase(requestPermissions = { requested = it })

        assertEquals(emptyList<AppPermission>(), requested)
        assertEquals(1, repository.markPermissionNoticeShownCount)
    }

    @Test
    fun `권한 안내를 이미 노출했으면 게이트를 건너뛴다`() = runBlocking {
        val repository = FakeIntroRepository(hasRefreshToken = false, permissionNoticeShown = true)
        var gateCount = 0
        val useCase = buildUseCase(
            repository = repository,
            remoteConfigHelper = FakeRemoteConfigHelper(versionCheck(minimumVersionCode = 3)),
            deviceHelper = FakeDeviceHelper(appVersionCode = 5),
            permissionHelper = FakePermissionHelper(granted = false),
        )

        useCase(requestPermissions = { _ -> gateCount++ })

        assertEquals(0, gateCount)
        assertEquals(0, repository.markPermissionNoticeShownCount)
        assertEquals(listOf<Page>(LoginPage), navigationHelper.rootPages)
    }

    @Test
    fun `시작 권한이 전부 허용돼 있으면 게이트를 건너뛴다`() = runBlocking {
        val repository = FakeIntroRepository(hasRefreshToken = false, permissionNoticeShown = false)
        var gateCount = 0
        val useCase = buildUseCase(
            repository = repository,
            remoteConfigHelper = FakeRemoteConfigHelper(versionCheck(minimumVersionCode = 3)),
            deviceHelper = FakeDeviceHelper(appVersionCode = 5),
            permissionHelper = FakePermissionHelper(granted = true),
        )

        useCase(requestPermissions = { _ -> gateCount++ })

        assertEquals(0, gateCount)
        assertEquals(0, repository.markPermissionNoticeShownCount)
        assertEquals(listOf<Page>(LoginPage), navigationHelper.rootPages)
    }

    @Test
    fun `이동 직전에 onBeforeNavigate 를 한 번 호출한다`() = runBlocking {
        var beforeNavigateCount = 0
        val useCase = buildUseCase(
            repository = FakeIntroRepository(hasRefreshToken = false),
            remoteConfigHelper = FakeRemoteConfigHelper(versionCheck(minimumVersionCode = 3)),
            deviceHelper = FakeDeviceHelper(appVersionCode = 5),
        )

        useCase(onBeforeNavigate = { beforeNavigateCount++ })

        assertEquals(1, beforeNavigateCount)
        assertEquals(listOf<Page>(LoginPage), navigationHelper.rootPages)
    }

    @Test
    fun `강제 업데이트 대상이면 onBeforeNavigate 를 호출하지 않는다`() = runBlocking {
        var beforeNavigateCount = 0
        val useCase = buildUseCase(
            repository = FakeIntroRepository(hasRefreshToken = false),
            remoteConfigHelper = FakeRemoteConfigHelper(versionCheck(minimumVersionCode = 3)),
            deviceHelper = FakeDeviceHelper(appVersionCode = 1),
        )

        useCase(onBeforeNavigate = { beforeNavigateCount++ })

        assertEquals(0, beforeNavigateCount)
        assertTrue(navigationHelper.rootPages.isEmpty())
    }

    @Test
    fun `권한 게이트는 버전 체크보다 먼저 실행되고 강제 업데이트여도 이동은 하지 않는다`() = runBlocking {
        val repository = FakeIntroRepository(hasRefreshToken = false, permissionNoticeShown = false)
        var gateCount = 0
        val useCase = buildUseCase(
            repository = repository,
            remoteConfigHelper = FakeRemoteConfigHelper(versionCheck(minimumVersionCode = 3)),
            deviceHelper = FakeDeviceHelper(appVersionCode = 1),
            permissionHelper = FakePermissionHelper(granted = false),
        )

        useCase(requestPermissions = { _ -> gateCount++ })

        assertEquals(1, gateCount)
        assertTrue(messageHelper.oneButtonDialogs.single().cantIgnore)
        assertTrue(navigationHelper.rootPages.isEmpty())
    }

    @Test
    fun `버전 확인이 끝나면 API 구간을 닫고 바로 TTI 끝을 찍는다`() = runBlocking {
        val useCase = buildUseCase(
            repository = FakeIntroRepository(hasRefreshToken = true),
            remoteConfigHelper = FakeRemoteConfigHelper(versionCheck(minimumVersionCode = 3)),
            deviceHelper = FakeDeviceHelper(appVersionCode = 5),
        )

        useCase()

        assertEquals(
            listOf("start:api_response_time", "end:api_response_time", "endTracking"),
            ttiHelper.calls,
        )
    }

    @Test
    fun `강제 업데이트여도 버전 확인 직후 TTI 끝을 찍는다`() = runBlocking {
        val useCase = buildUseCase(
            repository = FakeIntroRepository(hasRefreshToken = true),
            remoteConfigHelper = FakeRemoteConfigHelper(versionCheck(minimumVersionCode = 10)),
            deviceHelper = FakeDeviceHelper(appVersionCode = 5),
        )

        useCase()

        assertEquals("endTracking", ttiHelper.calls.last())
    }

    @Test
    fun `버전 확인이 실패하면 API 구간을 닫지 않고 재시도 대기를 표시한다`() = runBlocking {
        val useCase = buildUseCase(
            repository = FakeIntroRepository(hasRefreshToken = true),
            remoteConfigHelper = ThrowingRemoteConfigHelper(),
            deviceHelper = FakeDeviceHelper(appVersionCode = 5),
        )

        useCase()

        assertEquals(listOf("start:api_response_time"), ttiHelper.calls)
        assertEquals(true, ttiHelper.metadata[TTIMetaData.USER_WAIT_INCLUDED])
    }

    @Test
    fun `재시도로 성공하면 그때 API 구간을 닫고 TTI 끝을 찍는다`() = runBlocking {
        val remoteConfig = FailOnceRemoteConfigHelper(versionCheck(minimumVersionCode = 3))
        val useCase = buildUseCase(
            repository = FakeIntroRepository(hasRefreshToken = true),
            remoteConfigHelper = remoteConfig,
            deviceHelper = FakeDeviceHelper(appVersionCode = 5),
        )

        useCase()
        useCase()

        // 두 번째 시작은 TTIInfo 가 무시하므로 API 구간은 첫 요청부터 재시도 성공까지가 된다.
        assertEquals(
            listOf("start:api_response_time", "start:api_response_time", "end:api_response_time", "endTracking"),
            ttiHelper.calls,
        )
    }

    @Test
    fun `권한 안내를 거치면 사용자 대기 포함으로 표시한다`() = runBlocking {
        val useCase = buildUseCase(
            repository = FakeIntroRepository(hasRefreshToken = false, permissionNoticeShown = false),
            remoteConfigHelper = FakeRemoteConfigHelper(versionCheck(minimumVersionCode = 3)),
            deviceHelper = FakeDeviceHelper(appVersionCode = 5),
            permissionHelper = FakePermissionHelper(granted = false),
        )

        useCase()

        assertEquals(true, ttiHelper.metadata[TTIMetaData.USER_WAIT_INCLUDED])
    }

    @Test
    fun `권한 안내를 건너뛰면 사용자 대기 표시를 남기지 않는다`() = runBlocking {
        val useCase = buildUseCase(
            repository = FakeIntroRepository(hasRefreshToken = false),
            remoteConfigHelper = FakeRemoteConfigHelper(versionCheck(minimumVersionCode = 3)),
            deviceHelper = FakeDeviceHelper(appVersionCode = 5),
        )

        useCase()

        assertTrue(ttiHelper.metadata.isEmpty())
    }

    @Test
    fun `홈으로 가면 홈 요약과 냐미를 미리 받고, 냐미를 다 받은 뒤에 이동한다`() = runTest {
        val prefetchDone = CompletableDeferred<Unit>()
        catRepository.gate = prefetchDone
        val useCase = buildUseCase(
            repository = FakeIntroRepository(hasRefreshToken = true),
            remoteConfigHelper = FakeRemoteConfigHelper(versionCheck(minimumVersionCode = 3)),
            deviceHelper = FakeDeviceHelper(appVersionCode = 5),
        )

        val job = launch { useCase() }
        runCurrent()
        assertEquals(1, homeRepository.prefetchCount)
        assertEquals(1, catRepository.prefetchCount)
        assertTrue(navigationHelper.rootPages.isEmpty())

        prefetchDone.complete(Unit)
        job.join()
        assertEquals(listOf<Page>(HomePage), navigationHelper.rootPages)
    }

    @Test
    fun `온보딩이나 로그인으로 가면 홈 요약과 냐미를 미리 받지 않는다`() = runBlocking {
        val remoteConfigHelper = FakeRemoteConfigHelper(versionCheck(minimumVersionCode = 3))
        val deviceHelper = FakeDeviceHelper(appVersionCode = 5)

        buildUseCase(FakeIntroRepository(hasRefreshToken = true, onboardingIncomplete = true), remoteConfigHelper, deviceHelper)()
        buildUseCase(FakeIntroRepository(hasRefreshToken = false), remoteConfigHelper, deviceHelper)()

        assertEquals(0, homeRepository.prefetchCount)
        assertEquals(0, catRepository.prefetchCount)
        assertEquals(listOf<Page>(OnboardingPage, LoginPage), navigationHelper.rootPages)
    }

    @Test
    fun `냐미 미리 받기가 상한을 넘기면 더 기다리지 않고 홈으로 이동한다`() = runTest {
        // 끝나지 않는 미리 받기
        catRepository.gate = CompletableDeferred()
        val useCase = buildUseCase(
            repository = FakeIntroRepository(hasRefreshToken = true),
            remoteConfigHelper = FakeRemoteConfigHelper(versionCheck(minimumVersionCode = 3)),
            deviceHelper = FakeDeviceHelper(appVersionCode = 5),
        )

        val job = launch { useCase() }
        advanceTimeBy(GetIntroUseCase.CAT_PREFETCH_TIMEOUT_MS - 1)
        assertTrue(navigationHelper.rootPages.isEmpty())

        advanceTimeBy(2)
        job.join()
        assertEquals(listOf<Page>(HomePage), navigationHelper.rootPages)
    }

    @Test
    fun `홈으로 가면 띄울 공지의 사진을 미리 받고, 다 받은 뒤에 이동한다`() = runTest {
        homeRepository.noticeList = listOf(
            HomeNoticeVO(id = "a", title = "새단장", imageUrl = "https://cdn.example/a.webp"),
            HomeNoticeVO(id = "b", title = "사진 없음"),
            HomeNoticeVO(id = "c", title = "아직 안 됨", imageUrl = "https://cdn.example/c.webp", minVersionCode = 99),
        )
        val prefetchDone = CompletableDeferred<Unit>()
        imagePrefetch.gate = prefetchDone
        val useCase = buildUseCase(
            repository = FakeIntroRepository(hasRefreshToken = true),
            remoteConfigHelper = FakeRemoteConfigHelper(versionCheck(minimumVersionCode = 3)),
            deviceHelper = FakeDeviceHelper(appVersionCode = 5),
        )

        val job = launch { useCase() }
        runCurrent()
        assertEquals(listOf("https://cdn.example/a.webp"), imagePrefetch.imageUrls)
        assertTrue(navigationHelper.rootPages.isEmpty())

        prefetchDone.complete(Unit)
        job.join()
        assertEquals(listOf<Page>(HomePage), navigationHelper.rootPages)
    }

    @Test
    fun `온보딩이나 로그인으로 가면 공지 사진을 미리 받지 않는다`() = runBlocking {
        homeRepository.noticeList = listOf(HomeNoticeVO(id = "a", title = "새단장", imageUrl = "https://cdn.example/a.webp"))
        val remoteConfigHelper = FakeRemoteConfigHelper(versionCheck(minimumVersionCode = 3))
        val deviceHelper = FakeDeviceHelper(appVersionCode = 5)

        buildUseCase(FakeIntroRepository(hasRefreshToken = true, onboardingIncomplete = true), remoteConfigHelper, deviceHelper)()
        buildUseCase(FakeIntroRepository(hasRefreshToken = false), remoteConfigHelper, deviceHelper)()

        assertTrue(imagePrefetch.imageUrls.isEmpty())
    }

    @Test
    fun `공지 사진 받기가 상한을 넘기면 더 기다리지 않고 홈으로 이동한다`() = runTest {
        homeRepository.noticeList = listOf(HomeNoticeVO(id = "a", title = "새단장", imageUrl = "https://cdn.example/a.webp"))
        imagePrefetch.gate = CompletableDeferred()
        val useCase = buildUseCase(
            repository = FakeIntroRepository(hasRefreshToken = true),
            remoteConfigHelper = FakeRemoteConfigHelper(versionCheck(minimumVersionCode = 3)),
            deviceHelper = FakeDeviceHelper(appVersionCode = 5),
        )

        val job = launch { useCase() }
        advanceTimeBy(GetIntroUseCase.CAT_PREFETCH_TIMEOUT_MS - 1)
        assertTrue(navigationHelper.rootPages.isEmpty())

        advanceTimeBy(2)
        job.join()
        assertEquals(listOf<Page>(HomePage), navigationHelper.rootPages)
    }

    @Test
    fun `인트로는 원격 구성을 받은 뒤 도감 스위치를 정하고 다음 화면을 연다`() = runBlocking {
        val remoteConfig = SyncedFlagRemoteConfigHelper(versionCheck(minimumVersionCode = 3), fetched = true)
        val feature = CutsceneCollectionFeature(remoteConfig)
        val useCase = buildUseCase(
            repository = FakeIntroRepository(hasRefreshToken = true),
            remoteConfigHelper = remoteConfig,
            deviceHelper = FakeDeviceHelper(appVersionCode = 5),
            cutsceneCollectionFeature = feature,
        )
        // 인트로가 그려지는 동안 라우트 표가 읽어도 정해지지 않는다.
        assertFalse(feature.isEnabledIfDecided)

        useCase()

        assertTrue(remoteConfig.flagReadAfterSync)
        assertTrue(feature.isEnabledIfDecided)
        assertEquals(listOf<Page>(HomePage), navigationHelper.rootPages)
    }

    @Test
    fun `원격 구성을 받지 못하면 앞서 받아 둔 값으로 정한다`() = runBlocking {
        // 받기에 실패해 받아 둔 값(꺼짐)만 있다.
        val remoteConfig = SyncedFlagRemoteConfigHelper(versionCheck(minimumVersionCode = 3), fetched = false)
        val feature = CutsceneCollectionFeature(remoteConfig)
        val useCase = buildUseCase(
            repository = FakeIntroRepository(hasRefreshToken = true),
            remoteConfigHelper = remoteConfig,
            deviceHelper = FakeDeviceHelper(appVersionCode = 5),
            cutsceneCollectionFeature = feature,
        )

        useCase()

        assertFalse(feature.isEnabledIfDecided)
        assertEquals(listOf<Page>(HomePage), navigationHelper.rootPages)
    }

    @Test
    fun `링크나 되살리기로 이미 정했으면 인트로가 받은 값으로 바꾸지 않는다`() = runBlocking {
        val remoteConfig = SyncedFlagRemoteConfigHelper(versionCheck(minimumVersionCode = 3), fetched = true)
        val feature = CutsceneCollectionFeature(remoteConfig)
        // 화면이 뜰 때 받기 전 값(꺼짐)으로 정했다.
        feature.decide()
        val useCase = buildUseCase(
            repository = FakeIntroRepository(hasRefreshToken = true),
            remoteConfigHelper = remoteConfig,
            deviceHelper = FakeDeviceHelper(appVersionCode = 5),
            cutsceneCollectionFeature = feature,
        )

        useCase()

        assertFalse(feature.isEnabled)
    }

    private fun versionCheck(
        minimumVersionCode: Long,
        latestVersionUpdateLink: String = "",
    ): VersionCheckVO = VersionCheckVO(
        minimumVersion = "",
        minimumVersionCode = minimumVersionCode,
        latestVersionUpdateLink = latestVersionUpdateLink,
        minimumVersionReleaseNote = "",
    )

    private fun buildUseCase(
        repository: IntroRepository,
        remoteConfigHelper: RemoteConfigHelper,
        deviceHelper: DeviceHelper,
        permissionHelper: PermissionHelper = FakePermissionHelper(granted = true),
        cutsceneCollectionFeature: CutsceneCollectionFeature? = null,
    ): GetIntroUseCase = GetIntroUseCase(
        repository = repository,
        remoteConfigHelper = remoteConfigHelper,
        deviceHelper = deviceHelper,
        permissionHelper = permissionHelper,
        prefetchHomeSummary = PrefetchHomeSummaryUseCase(repository = homeRepository),
        prefetchCatAnimations = PrefetchCatAnimationsUseCase(repository = catRepository),
        prefetchHomeNotices = PrefetchHomeNoticesUseCase(
            repository = homeRepository,
            deviceHelper = deviceHelper,
            imagePrefetchHelper = imagePrefetch,
        ),
        prefetchCoinChargeNotice = noCoinChargeNoticePrefetch(imagePrefetch),
        resourceHelper = FakeResourceHelper(),
        messageHelper = messageHelper,
        navigationHelper = navigationHelper,
        ttiHelper = ttiHelper,
        cutsceneCollectionFeature = cutsceneCollectionFeature,
    )

    /**
     * 도감 스위치가 콘솔에서 켜진 원격 구성. [fetched]면 sync() 뒤에 켜짐을 돌려주고, 아니면 받기에 실패해 늘 꺼짐(받아 둔 값)이다.
     */
    private class SyncedFlagRemoteConfigHelper(
        private val version: VersionCheckVO,
        private val fetched: Boolean,
    ) : RemoteConfigHelper {
        private var synced = false
        var flagReadAfterSync = false
            private set

        override suspend fun sync() {
            synced = fetched
        }

        @Suppress("UNCHECKED_CAST")
        override fun <T> get(key: RemoteConfigKey<T>): T {
            if (key != RemoteConfigKey.CutsceneCollectionEnabled) return key.defaultValue
            flagReadAfterSync = synced
            return synced as T
        }

        override fun getVersionCheck(): VersionCheckVO = version
    }

    private class FakeIntroRepository(
        private val hasRefreshToken: Boolean,
        private var permissionNoticeShown: Boolean = true,
        private val onboardingIncomplete: Boolean = false,
    ) : IntroRepository {
        var markPermissionNoticeShownCount = 0
            private set

        override suspend fun hasRefreshToken(): Boolean = hasRefreshToken
        override suspend fun isOnboardingIncomplete(): Boolean = onboardingIncomplete
        override suspend fun hasShownPermissionNotice(): Boolean = permissionNoticeShown
        override suspend fun markPermissionNoticeShown() {
            permissionNoticeShown = true
            markPermissionNoticeShownCount++
        }
    }

    /** 냐미 미리 받기 호출을 센다. [gate]를 주면 그것이 열릴 때까지 끝나지 않는다. */
    private class FakeCatRepository : CatRepository {
        var prefetchCount = 0
            private set
        var gate: CompletableDeferred<Unit>? = null

        override suspend fun getAnimations(): CatAnimationSetVO = error("인트로는 조회하지 않는다")

        override suspend fun refreshWeight(): Boolean {
            prefetchCount++
            gate?.await()
            return false
        }

        override suspend fun rename(name: String) = Unit
    }

    /** 홈 요약 미리 받기 호출을 센다. */
    private class FakeHomeRepository : HomeRepository {
        var prefetchCount = 0
            private set

        override suspend fun getHomeSummary(): HomeSummaryVO = error("인트로는 조회하지 않는다")

        override fun prefetchHomeSummary() {
            prefetchCount++
        }

        var noticeList: List<HomeNoticeVO> = emptyList()

        override fun getNotices(): List<HomeNoticeVO> = noticeList
        override suspend fun getHiddenNoticeKeys(): Set<String> = emptySet()
        override suspend fun hideNotices(keys: Set<String>) = Unit
        override fun isNoticeHandled(): Boolean = false
        override fun markNoticeHandled() = Unit
    }

    /** 미리 받은 그림 주소를 남긴다. [gate]를 주면 그것이 열릴 때까지 끝나지 않는다. */
    private class RecordingImagePrefetchHelper : ImagePrefetchHelper {
        val imageUrls = mutableListOf<String>()
        var gate: CompletableDeferred<Unit>? = null

        override suspend fun prefetchSpriteSheets(urls: List<String>) = Unit
        override suspend fun prefetchImages(urls: List<String>) {
            imageUrls += urls
            gate?.await()
        }
    }

    private class FakePermissionHelper(
        private val granted: Boolean,
    ) : PermissionHelper {
        override fun isGranted(permission: AppPermission): Boolean = granted
    }

    private class FakeRemoteConfigHelper(
        private val version: VersionCheckVO,
    ) : RemoteConfigHelper {
        override suspend fun sync() = Unit
        override fun <T> get(key: RemoteConfigKey<T>): T = key.defaultValue
        override fun getVersionCheck(): VersionCheckVO = version
    }

    private class FailOnceRemoteConfigHelper(
        private val version: VersionCheckVO,
    ) : RemoteConfigHelper {
        private var failed = false
        override suspend fun sync() = Unit
        override fun <T> get(key: RemoteConfigKey<T>): T = key.defaultValue
        override fun getVersionCheck(): VersionCheckVO {
            if (!failed) {
                failed = true
                throw IllegalStateException("remote config failed")
            }
            return version
        }
    }

    private class ThrowingRemoteConfigHelper : RemoteConfigHelper {
        override suspend fun sync() = Unit
        override fun <T> get(key: RemoteConfigKey<T>): T = key.defaultValue
        override fun getVersionCheck(): VersionCheckVO =
            throw IllegalStateException("remote config failed")
    }

    private class FakeDeviceHelper(
        override val appVersionCode: Long,
        override val appVersionName: String = "",
    ) : DeviceHelper

    private class RecordingNavigationHelper : NavigationHelper {
        val rootPages = mutableListOf<Page>()
        val openedUrls = mutableListOf<String>()
        var backCount = 0
        var initialCount = 0

        override val navigationFlow: Flow<NavSignal> = emptyFlow()
        override fun navigateByRoute(route: NavRoute) = Unit
        override fun navigateTo(page: Page) = Unit
        override fun navigateToAppLink(link: String, asRoot: Boolean) = Unit
        override fun navigateToAppLinkAfterEntry(link: String, waitForTabRoot: Boolean) = Unit
        override fun navigateToBack() {
            backCount++
        }

        override fun navigateToAsRoot(page: Page) {
            rootPages += page
        }

        override fun navigateToInitial() {
            initialCount++
        }

        override fun navigateToExternalLink(url: String) {
            openedUrls += url
        }
    }

    private class FakeResourceHelper : ResourceHelper {
        override fun getString(resource: StringResource): String = resource.name
    }

    private class RecordingMessageHelper : MessageHelper {
        data class OneButtonDialogCall(
            val titleText: String?,
            val descText: String,
            val cantIgnore: Boolean,
            val buttonText: String,
            val onClickButton: (() -> Unit)?,
        )

        val oneButtonDialogs = mutableListOf<OneButtonDialogCall>()

        override val effect: Flow<MessageEffect> = emptyFlow()
        override fun showToast(toastMsg: String) = Unit
        override fun showToast(messageRes: Int) = Unit
        override fun showSnackBar(
            iconType: IconType,
            messageText: String,
            callToActionText: String?,
            onClickCTA: (() -> Unit)?,
        ) = Unit

        override fun showSnackBar(
            iconType: IconType,
            messageRes: Int,
            callToActionText: String?,
            onClickCTA: (() -> Unit)?,
        ) = Unit

        override fun showOneButtonDialog(
            titleText: String?,
            descText: String,
            cantIgnore: Boolean,
            buttonText: String,
            onClickButton: (() -> Unit)?,
        ) {
            oneButtonDialogs += OneButtonDialogCall(titleText, descText, cantIgnore, buttonText, onClickButton)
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

    /** UseCase 가 찍은 TTI 마크를 순서대로 기록한다. */
    private class RecordingTTIHelper : TTIHelper {
        val calls = mutableListOf<String>()
        val metadata = mutableMapOf<TTIMetaData, Any?>()

        override fun startTTITracking(page: TTIPage) {
            calls += "startTracking"
        }
        override fun startTTITimeline(category: TimelineCategory) {
            calls += "start:${category.categoryName}"
        }
        override fun endTTITimeline(category: TimelineCategory) {
            calls += "end:${category.categoryName}"
        }
        override fun endTTITracking() {
            calls += "endTracking"
        }
        override fun shotTTILogging() {
            calls += "shot"
        }
        override fun addTTIMetaData(metadata: TTIMetaData, value: Any?) {
            this.metadata[metadata] = value
        }
    }
}

/** 코인 충전 이벤트가 없는 원격 구성. 공지 사진을 받지 않는다. */
private fun noCoinChargeNoticePrefetch(imagePrefetchHelper: ImagePrefetchHelper) = PrefetchCoinChargeNoticeUseCase(
    getNotice = GetCoinChargeNoticeUseCase(
        GetCoinChargeOfferUseCase(
            repository = object : CoinChargeRepository {
                override fun getEvent(): CoinChargeEventVO? = null
                override suspend fun isClaimed(eventId: String): Boolean = false
                override suspend fun markClaimed(eventId: String) = Unit
                override suspend fun claim(event: CoinChargeEventVO, coinPackageId: Long): CoinChargeGrantVO = error("지급하지 않는다")
            },
            tracker = CoinChargeTracker(
                object : AnalyticsHelper {
                    override fun logScreenView(screenName: String) = Unit
                    override fun logEvent(event: AnalyticsEvent) = Unit
                },
            ),
        ),
    ),
    imagePrefetchHelper = imagePrefetchHelper,
)
