package com.dandi.nyummy.main.presentation

import androidx.navigation3.runtime.NavKey
import com.dandi.nyummy.intro.domain.IntroPage
import com.dandi.nyummy.main.presentation.navigation.GenericNavKey
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.metrics.performance.JankStats
import com.dandi.nyummy.common.domain.analytics.AnalyticsHelper
import com.dandi.nyummy.common.domain.helper.CompanionMemoryHelper
import com.dandi.nyummy.common.domain.helper.MessageHelper
import com.dandi.nyummy.common.domain.helper.NavigationHelper
import com.dandi.nyummy.common.domain.helper.PushTokenHelper
import com.dandi.nyummy.common.presentation.cat.LocalCatName
import com.dandi.nyummy.common.presentation.designsystem.theme.NyummyTheme
import com.dandi.nyummy.common.presentation.helper.LocalMessageHelper
import com.dandi.nyummy.common.presentation.helper.LocalNavigationHelper
import com.dandi.nyummy.common.presentation.jank.JankReporter
import com.dandi.nyummy.common.presentation.jank.LocalJankReporter
import com.dandi.nyummy.main.presentation.deeplink.appLinkUri
import com.dandi.nyummy.main.presentation.deeplink.isLaunchedFromHistory
import com.dandi.nyummy.main.presentation.deeplink.pushNotificationId
import com.dandi.nyummy.main.presentation.deeplink.resolveStartStack
import com.dandi.nyummy.main.presentation.deeplink.shouldOpenStoreOnStart
import com.dandi.nyummy.main.presentation.deeplink.withNotificationId
import com.dandi.nyummy.main.presentation.navigation.AppFeatures
import com.dandi.nyummy.main.presentation.navigation.RootComposable
import com.dandi.nyummy.common.domain.remoteconfig.CutsceneCollectionFeature
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var navigationHelper: NavigationHelper

    @Inject
    lateinit var messageHelper: MessageHelper

    @Inject
    lateinit var jankReporter: JankReporter

    @Inject
    lateinit var analyticsHelper: AnalyticsHelper

    @Inject
    lateinit var companionMemory: CompanionMemoryHelper

    @Inject
    lateinit var pushTokenHelper: PushTokenHelper

    @Inject
    lateinit var cutsceneCollectionFeature: CutsceneCollectionFeature

    private var jankStats: JankStats? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 로그인한 상태면 화면을 열 때마다 푸시 토큰을 서버에 보낸다. 서버는 사용자당 토큰 하나라 마지막에 연 기기가 푸시를 받는다.
        // Application.onCreate가 아니라 여기서 보내는 이유: 푸시가 오면 FCM이 화면 없이 프로세스를 시작해 Application.onCreate가 돌고,
        // 거기서 보내면 푸시 배치 때마다 받은 기기 전부가 토큰 등록과 토큰 재발급을 부른다.
        pushTokenHelper.register()

        // 라우트 표와 하단 탭은 정한 뒤의 도감 스위치를 읽는다. 정하기 전(인트로가 받는 동안)에는 꺼짐으로 본다.
        // 람다가 Activity를 붙잡지 않게 스위치만 담는다.
        val collectionFeature = cutsceneCollectionFeature
        AppFeatures.cutsceneCollection = { collectionFeature.isEnabledIfDecided }

        // App Link 진입 시 링크(Intent.data, 또는 OS가 띄운 푸시 알림의 extras)에서 시작 백스택을 구성한다.
        val startLink = intent?.appLinkUri()
        // 도감 스위치. 처음 보일 화면이 인트로면 인트로가 원격 구성을 받은 뒤 정한다(인트로에는 하단 탭이 없다).
        // 링크, 푸시로 다른 화면부터 열거나 시스템이 종료한 앱이 되살아나면 시작 화면을 고르기 전에 받아 둔 값으로 정한다.
        // 설정 변경(다크 모드, 글자 크기 등)으로 다시 만들어진 화면은 같은 프로세스라 되살아난 것으로 보지 않는다.
        val restoredAfterProcessDeath = savedInstanceState != null && !hasCreatedInProcess
        hasCreatedInProcess = true
        // 아직 정하지 않아 도감 경로가 빠진 표로 고르면 도감 링크가 인트로로 보여 늦게 정하게 된다. 모든 경로로 본다.
        val firstScreenIsIntro = AppFeatures.withEveryFeature {
            resolveStartStack(startLink, intent?.pushNotificationId())
        }.isIntroOnly()
        if (decidesFeaturesOnCreate(restoredAfterProcessDeath, firstScreenIsIntro)) {
            cutsceneCollectionFeature.decide()
        }
        val startStack = resolveStartStack(startLink, intent?.pushNotificationId())

        // 앱 업데이트 링크(푸시, 외부 앱 링크)로 켜졌으면 Play 스토어를 연다. 앱 링크 처리 한 길(handleAppLink)로 넘기고,
        // 백스택은 인트로 그대로라 스토어에서 돌아오면 평소 흐름이 이어진다. 화면 재생성이나 최근 앱에서 다시 연 경우는 다시 열지 않는다.
        val startLinkText = startLink?.toString()
        if (startLinkText != null &&
            shouldOpenStoreOnStart(startLinkText, savedInstanceState != null, intent.isLaunchedFromHistory())
        ) {
            navigationHelper.navigateToAppLink(startLinkText)
        }

        // JankStats 는 DecorView 가 생성된 이후에만 만들 수 있다. setContent 가 DecorView 를
        // 보장하므로 lifecycle observer 안에서 lazy 하게 생성하고, tracking on/off 와 백그라운드
        // flush 도 함께 처리한다. listener 는 main thread 에서 호출됨이 보장된다.
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onResume(owner: LifecycleOwner) {
                if (jankStats == null) {
                    jankStats = JankStats.createAndTrack(window) { frameData ->
                        jankReporter.onFrame(frameData)
                    }
                }
                jankStats?.isTrackingEnabled = true
            }

            override fun onPause(owner: LifecycleOwner) {
                jankStats?.isTrackingEnabled = false
            }

            override fun onStop(owner: LifecycleOwner) {
                // 앱이 백그라운드로 진입할 때 누적된 통계를 손실 없이 flush.
                jankReporter.onAppBackground()
            }
        })

        enableEdgeToEdge()
        setContent {
            // 사용자가 지어 준 고양이 이름. 화면 문구의 냐미 자리에 들어가고, 바뀌면(로그인, 고양이 조회) 바로 다시 그린다.
            val catName by remember { companionMemory.catName() }.collectAsState(initial = null)
            CompositionLocalProvider(
                LocalNavigationHelper provides navigationHelper,
                LocalMessageHelper provides messageHelper,
                LocalJankReporter provides jankReporter,
                LocalCatName provides catName,
            ) {
                // 새 디자인 시스템 값(색, 글자, 간격 등)은 여기서 한 번만 공급하고, 화면은 NyummyTheme.colors처럼 읽기만 한다.
                NyummyTheme {
                    RootComposable(
                        startStack = startStack,
                        onScreenShown = analyticsHelper::logScreenView,
                    )
                }
            }
        }
    }

    /**
     * launchMode 가 singleTop / singleTask 인 경우, 앱 실행 중 들어오는 새 앱 링크(푸시 포함)를 처리한다.
     * 링크를 그대로 NavigationHelper 의 앱 링크 플로우로 넘기고, 해석과 이동은 호스트가 맡는다
     * ([com.dandi.nyummy.main.presentation.navigation.handleAppLink]). 앱 안 링크와 같은 길이다.
     * 웜 스타트는 콜드 스타트의 synthetic 스택과 달리 기존 스택을 보존하고 대상만 최전면으로 올린다.
     * 앱 업데이트 링크도 같은 길로 넘기면 호스트가 백스택은 그대로 두고 Play 스토어만 연다. 새 intent 마다 한 번만 불린다.
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)

        val uri = intent.appLinkUri() ?: return
        // 인트로가 받는 동안 링크나 위젯이 들어와도 링크로 시작한 실행과 같이 여기서 정한다. 이미 정했으면 그대로다.
        cutsceneCollectionFeature.decide()
        navigationHelper.navigateToAppLink(uri.withNotificationId(intent.pushNotificationId()).toString())
    }
}

/** 이 프로세스에서 화면을 만든 적이 있는지. 설정 변경으로 다시 만든 화면과 종료 뒤 되살아난 화면을 가른다. */
@Volatile
private var hasCreatedInProcess = false

/**
 * 화면이 뜰 때 기능 스위치를 정할지. 처음 보일 화면이 인트로면 인트로가 원격 구성을 받은 뒤로 미룬다.
 * 종료 뒤 되살아난 화면은 저장된 화면을 그대로 보이므로 바로 정한다.
 */
internal fun decidesFeaturesOnCreate(restoredAfterProcessDeath: Boolean, firstScreenIsIntro: Boolean): Boolean =
    restoredAfterProcessDeath || !firstScreenIsIntro

/** 시작 백스택이 인트로 하나뿐인지. 앱 업데이트 링크와 모르는 링크도 인트로부터 시작한다. */
internal fun List<NavKey>.isIntroOnly(): Boolean = size == 1 && (single() as? GenericNavKey)?.path == IntroPage.PATH
