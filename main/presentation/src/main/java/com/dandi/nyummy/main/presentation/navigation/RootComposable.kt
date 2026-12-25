package com.dandi.nyummy.main.presentation.navigation

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.core.view.WindowCompat
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import com.dandi.nyummy.common.domain.message.MessageEffect
import com.dandi.nyummy.common.domain.message.canShowDialogOver
import com.dandi.nyummy.common.domain.navigation.Page
import com.dandi.nyummy.common.presentation.R as CommonR
import com.dandi.nyummy.common.presentation.coachmark.CoachMarkHost
import com.dandi.nyummy.common.presentation.coachmark.CoachMarkLayer
import com.dandi.nyummy.common.presentation.coachmark.LocalCoachMarkHost
import com.dandi.nyummy.common.presentation.coachmark.MainCoachMarkKeys
import com.dandi.nyummy.common.presentation.coachmark.coachMarkTarget
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyBottomNav
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyDialog
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyDialogType
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyBottomNavItem
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyMainTabs
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyMyRoomMainTabs
import com.dandi.nyummy.room.domain.MyRoomPage
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyMealRecordAction
import com.dandi.nyummy.common.presentation.designsystem.component.NyummySnackbarHost
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyToastHost
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyToastHostState
import com.dandi.nyummy.common.presentation.designsystem.theme.NyummyTheme
import com.dandi.nyummy.common.presentation.helper.BottomBarVisibility
import com.dandi.nyummy.common.presentation.helper.LocalBottomBarVisibility
import com.dandi.nyummy.common.presentation.helper.LocalMessageHelper
import com.dandi.nyummy.common.presentation.helper.LocalNavigationHelper
import com.dandi.nyummy.history.domain.HistoryPage
import com.dandi.nyummy.home.domain.HomePage
import com.dandi.nyummy.meal.domain.MealRecordPage
import com.dandi.nyummy.collection.domain.CollectionPage
import com.dandi.nyummy.collection.presentation.CollectionBadgeViewModel
import com.dandi.nyummy.collection.presentation.component.LocalCutsceneSpecs
import com.dandi.nyummy.meal.presentation.component.ceremony.mealCutsceneSpecOf
import kotlinx.collections.immutable.persistentSetOf
import com.dandi.nyummy.shop.domain.ShopPage
import kotlinx.coroutines.flow.Flow

/**
 * 앱 뼈대(Scaffold, 하단 탭, 공통 다이얼로그와 스낵바, 화면 전환).
 *
 * @param onScreenShown 맨 위 화면의 경로가 바뀔 때마다 그 경로로 부른다. 사용 분석의 화면 조회 기록에 쓴다.
 */
@Composable
fun RootComposable(
    modifier: Modifier = Modifier,
    startStack: List<NavKey>,
    onScreenShown: (path: String) -> Unit = {},
) {
    val snackBarHostState = remember { SnackbarHostState() }
    val toastHostState = remember { NyummyToastHostState() }
    var oneButtonDialogEffect by remember {
        mutableStateOf<MessageEffect.ShowOneButtonDialog?>(null)
    }
    var twoButtonDialogEffect by remember {
        mutableStateOf<MessageEffect.ShowTwoButtonDialog?>(null)
    }

    val backStack = rememberNavBackStack(*startStack.toTypedArray())
    // 되살린 백스택에 지금 라우트 표에 없는 화면(켰다가 끈 도감)이 있으면 빼고, 비면 홈을 둔다. 처음 그릴 때 한 번만 본다.
    remember(backStack) { backStack.keepRegisteredRoutes() }
    val navigationHelper = LocalNavigationHelper.current
    val currentKey = backStack.lastOrNull() as? GenericNavKey
    val currentRoute = currentKey?.let { appRouteByPath[it.path] }
    SystemBarIconsEffect(lightIcons = currentRoute?.usesLightSystemBarIcons == true)
    val currentTabIndex = mainTabIndexOf(currentKey?.path)
    // 하단 탭 컬렉션의 빨간 점. 로그인 뒤 홈에 들어올 때마다 도감을 조용히 다시 읽어 맞추고,
    // 로그아웃, 탈퇴, 세션 만료로 로그인 화면에 오면 앞 계정의 점과 기억한 열람, 받기를 비운다.
    val collectionBadge: CollectionBadgeViewModel = hiltViewModel()
    val hasNewCutscene by collectionBadge.hasNew.collectAsStateWithLifecycle()
    LaunchedEffect(currentKey?.path) {
        when (collectionBadgeActionOn(currentKey?.path, AppFeatures.cutsceneCollectionEnabled)) {
            CollectionBadgeAction.Refresh -> collectionBadge.refresh()
            CollectionBadgeAction.Clear -> collectionBadge.clear()
            null -> Unit
        }
    }
    val latestOnScreenShown by rememberUpdatedState(onScreenShown)
    // 경로는 라우트 패턴이라 식사 id 같은 값이 들어가지 않는다.
    LaunchedEffect(currentKey?.path) {
        currentKey?.path?.let(latestOnScreenShown)
    }

    val messageHelper = LocalMessageHelper.current

    // 로그인 만료처럼 고정한 다이얼로그가 떠 있으면 다른 다이얼로그는 버린다. 덮으면 그 확인 버튼의 동작이 사라진다.
    val onShowOneButtonDialog = remember<(MessageEffect.ShowOneButtonDialog) -> Unit> {
        { incoming ->
            if (canShowDialogOver(oneButtonDialogEffect, incoming)) {
                oneButtonDialogEffect = incoming
                // 고정 다이얼로그 위에 다른 다이얼로그가 남아 가리지 않게 한다.
                if (incoming.pinned) twoButtonDialogEffect = null
            }
        }
    }
    val onShowTwoButtonDialog = remember<(MessageEffect.ShowTwoButtonDialog) -> Unit> {
        { incoming -> if (canShowDialogOver(oneButtonDialogEffect, incoming)) twoButtonDialogEffect = incoming }
    }
    MessageEffect(
        messageEffectFlow = messageHelper.effect,
        snackBarHostState = snackBarHostState,
        toastHostState = toastHostState,
        onShowOneButtonDialog = onShowOneButtonDialog,
        onShowTwoButtonDialog = onShowTwoButtonDialog,
    )

    // 서버와 UseCase가 띄우는 공통 다이얼로그. 제목이 없으면 본문을 제목 자리에 둔다.
    oneButtonDialogEffect?.let { dialog ->
        val close = { oneButtonDialogEffect = null }
        NyummyDialog(
            title = dialog.titleText ?: dialog.descText,
            body = dialog.titleText?.let { dialog.descText },
            confirmText = dialog.buttonText,
            onConfirm = {
                dialog.onClickButton?.invoke()
                close()
            },
            onDismissRequest = close,
            type = NyummyDialogType.Alert,
            dismissible = !dialog.cantIgnore,
        )
    }

    twoButtonDialogEffect?.let { dialog ->
        val close = { twoButtonDialogEffect = null }
        NyummyDialog(
            title = dialog.titleText ?: dialog.descText,
            body = dialog.titleText?.let { dialog.descText },
            confirmText = dialog.rightButtonText,
            onConfirm = {
                dialog.onClickRightButton?.invoke()
                close()
            },
            dismissText = dialog.leftButtonText,
            onDismissClick = {
                dialog.onClickLeftButton?.invoke()
                close()
            },
            onDismissRequest = close,
            dismissible = !dialog.cantIgnore,
        )
    }

    // 첫 사용자 튜토리얼 코치마크. 화면과 바텀 네비가 대상을 등록하고, 맨 위 층에서 그린다.
    val coachMarkHost = remember { CoachMarkHost() }
    val onSelectTab: (Int) -> Unit = { index -> navigationHelper.navigateTo(mainTabPages[index]) }
    val onMealRecordClick = { navigationHelper.navigateTo(MealRecordPage) }

    val drawsBehindSystemBars = currentRoute?.drawsBehindSystemBars == true
    // 홈 눈 버튼처럼 화면이 잠시 하단 내비를 숨길 수 있다.
    val bottomBarVisibility = remember { BottomBarVisibility() }
    val showsBottomBar = currentRoute?.isBottomTab == true && currentTabIndex >= 0 && !bottomBarVisibility.isHidden
    CompositionLocalProvider(LocalCoachMarkHost provides coachMarkHost) {
        Box(modifier = modifier.fillMaxSize()) {
            Scaffold(
                modifier = Modifier
                    .fillMaxSize()
                    // 화면을 덮는 코치마크가 떠 있는 동안 아래 화면은 화면 읽기에서 뺀다.
                    .then(if (coachMarkHost.mark?.blocksTouches == true) Modifier.clearAndSetSemantics {} else Modifier),
                containerColor = NyummyTheme.colors.bg.canvas,
                snackbarHost = {
                    // Scaffold는 스낵바를 하단 탭 위나 contentWindowInsets의 하단 인셋만큼 올린다. 하단 탭이 있으면 탭바 위 12에 둔다.
                    // 전체 화면 라우트는 인셋을 0으로 두고 하단 탭도 없어, 직접 올리지 않으면 스낵바가
                    // 시스템 내비게이션 바(3버튼) 뒤에 깔린다.
                    // 토스트도 같은 자리에 띄운다.
                    Box(
                        modifier = when {
                            showsBottomBar -> Modifier.padding(bottom = NyummyTheme.spacing.s12)
                            drawsBehindSystemBars -> Modifier.navigationBarsPadding()
                            else -> Modifier
                        },
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        NyummySnackbarHost(hostState = snackBarHostState)
                        NyummyToastHost(hostState = toastHostState)
                    }
                },
                // 전체 화면 라우트는 시스템 바 뒤까지 그리고 인셋을 스스로 처리한다. 나머지는 Scaffold가 민다.
                contentWindowInsets = if (drawsBehindSystemBars) {
                    WindowInsets(0, 0, 0, 0)
                } else {
                    ScaffoldDefaults.contentWindowInsets
                },
                bottomBar = {
                    if (showsBottomBar) {
                        // 내비가 시스템 내비게이션 바 영역까지 흰 바탕을 이어 그린다.
                        NyummyBottomNav(
                            items = mainTabs.items,
                            selectedIndex = currentTabIndex,
                            onSelect = onSelectTab,
                            centerAction = NyummyMealRecordAction,
                            centerActionIndex = MealRecordActionIndex,
                            onCenterActionClick = onMealRecordClick,
                            dotIndices = if (hasNewCutscene) mainTabs.dotIndices else persistentSetOf(),
                            // 도감 스위치가 꺼져 마이룸이 탭에 있으면 튜토리얼이 그 탭을 가리킨다(켜졌으면 홈의 마이룸 버튼).
                            tabModifier = { index ->
                                if (mainTabPages[index] == MyRoomPage) {
                                    Modifier.coachMarkTarget(MainCoachMarkKeys.MyRoomTab) { onSelectTab(index) }
                                } else {
                                    Modifier
                                }
                            },
                            dotStateDescription = stringResource(CommonR.string.nyummy_new_story),
                            centerActionModifier = Modifier.coachMarkTarget(MainCoachMarkKeys.MealRecord, onMealRecordClick),
                        )
                    }
                }
            ) { innerPadding ->
                // 도감은 컷신 그림과 재생 정의를 식사 모듈에서 빌려 쓴다. 두 모듈은 서로 모르고 여기서 잇는다.
                CompositionLocalProvider(
                    LocalBottomBarVisibility provides bottomBarVisibility,
                    LocalCutsceneSpecs provides ::mealCutsceneSpecOf,
                ) {
                    AppNavHost(
                        backStack = backStack,
                        modifier = if (currentRoute?.drawsBehindBottomBar == true) Modifier else Modifier.padding(innerPadding),
                    )
                }
            }
            CoachMarkLayer(host = coachMarkHost)
        }
    }
}

/**
 * 하단 탭 구성. [items]와 [pages]는 같은 순서다.
 *
 * @property dotIndices 새 컷신이 있을 때 빨간 점을 다는 탭
 */
internal data class MainTabSet(
    val items: ImmutableList<NyummyBottomNavItem>,
    val pages: List<Page>,
) {
    val dotIndices: ImmutableSet<Int> = pages.indexOf(CollectionPage).takeIf { it >= 0 }?.let { persistentSetOf(it) } ?: persistentSetOf()
}

/** 도감 스위치가 켜졌을 때의 탭(홈, 컬렉션, 기록, 상점). 마이룸은 탭에서 빠지고 홈 화면의 마이룸 버튼으로 간다. */
internal val CollectionMainTabs = MainTabSet(NyummyMainTabs, listOf(HomePage, CollectionPage, HistoryPage, ShopPage))

/** 도감 스위치가 꺼졌을 때의 탭(홈, 마이룸, 기록, 상점). 지금 출시된 앱과 같다. */
internal val MyRoomMainTabs = MainTabSet(NyummyMyRoomMainTabs, listOf(HomePage, MyRoomPage, HistoryPage, ShopPage))

/** 지금 하단 탭. 정한 도감 스위치([AppFeatures])로 고르고, 정한 뒤에는 앱이 살아 있는 동안 바뀌지 않는다. 하단 탭은 인트로 뒤에만 보인다. */
internal val mainTabs: MainTabSet
    get() = if (AppFeatures.cutsceneCollectionEnabled) CollectionMainTabs else MyRoomMainTabs

/** 하단 내비 탭 순서대로 이동할 화면. */
internal val mainTabPages: List<Page>
    get() = mainTabs.pages

/** 가운데 식사 기록 버튼 앞에 올 탭 수. 탭 네 개 가운데(컬렉션과 기록 사이)에 둔다. */
internal const val MealRecordActionIndex = 2

/** [path] 화면이 [mainTabPages]에서 몇 번째인지. 탭 화면이 아니면 -1이다. */
internal fun mainTabIndexOf(path: String?): Int =
    mainTabPages.indexOfFirst { it.toRoute().path == path }

@Composable
private fun MessageEffect(
    messageEffectFlow: Flow<MessageEffect>,
    snackBarHostState: SnackbarHostState,
    toastHostState: NyummyToastHostState,
    onShowOneButtonDialog: (MessageEffect.ShowOneButtonDialog) -> Unit,
    onShowTwoButtonDialog: (MessageEffect.ShowTwoButtonDialog) -> Unit,
) {
    LaunchedEffect(Unit) {
        messageEffectFlow.collect { effect ->
            when (effect) {
                is MessageEffect.ShowToastMsg -> toastHostState.show(effect.message)

                is MessageEffect.ShowSnackBarError -> {
                    // 버튼이 있으면 Material 기본값이 계속 띄워 두기라, 짧게(약 4초) 띄우도록 명시한다.
                    val result = snackBarHostState.showSnackbar(
                        message = effect.message,
                        actionLabel = effect.actionLabel,
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) effect.onAction?.invoke()
                }
                is MessageEffect.ShowOneButtonDialog -> onShowOneButtonDialog(effect)
                is MessageEffect.ShowTwoButtonDialog -> onShowTwoButtonDialog(effect)
            }
        }
    }
}

/**
 * 현재 화면에 맞춰 시스템 바 아이콘 색을 바꾼다. 앱 바탕은 밝아 기본은 어두운 아이콘이고,
 * 어두운 배경을 시스템 바 뒤까지 그리는 화면에서만 밝은 아이콘을 쓴다.
 */
@Composable
private fun SystemBarIconsEffect(lightIcons: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    val window = LocalActivity.current?.window ?: return
    SideEffect {
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !lightIcons
            isAppearanceLightNavigationBars = !lightIcons
        }
    }
}
