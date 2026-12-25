package com.dandi.nyummy.main.presentation.navigation

import com.dandi.nyummy.collection.domain.CollectionAcquiredPage
import com.dandi.nyummy.collection.domain.CollectionPage
import com.dandi.nyummy.collection.domain.CollectionReplayPage
import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.collection.presentation.CollectionPage as CollectionScreenPage
import com.dandi.nyummy.collection.presentation.acquired.CollectionAcquiredPage as CollectionAcquiredScreenPage
import com.dandi.nyummy.collection.presentation.replay.CollectionReplayPage as CollectionReplayScreenPage
import com.dandi.nyummy.auth.domain.EmailLoginPage
import com.dandi.nyummy.auth.domain.LoginPage
import com.dandi.nyummy.auth.domain.PasswordResetPage
import com.dandi.nyummy.auth.domain.SignUpPage
import com.dandi.nyummy.auth.domain.SocialSignUpPage
import com.dandi.nyummy.auth.presentation.EmailLoginPage
import com.dandi.nyummy.auth.presentation.LoginPage
import com.dandi.nyummy.auth.presentation.PasswordResetPage
import com.dandi.nyummy.auth.presentation.SignUpPage
import com.dandi.nyummy.common.presentation.helper.LocalNavigationHelper
import com.dandi.nyummy.history.domain.HistoryPage
import com.dandi.nyummy.history.domain.MealDetailPage as MealDetailRoute
import com.dandi.nyummy.history.presentation.HistoryPage
import com.dandi.nyummy.history.presentation.detail.MealDetailPage
import com.dandi.nyummy.home.domain.HomePage
import com.dandi.nyummy.home.domain.HomePreparePage
import com.dandi.nyummy.home.presentation.HomePage
import com.dandi.nyummy.home.presentation.prepare.HomePreparePage
import com.dandi.nyummy.intro.domain.IntroPage
import com.dandi.nyummy.intro.presentation.IntroPage
import com.dandi.nyummy.legal.domain.LegalPage as LegalRoute
import com.dandi.nyummy.legal.entity.LegalDocument
import com.dandi.nyummy.legal.presentation.LegalPage
import com.dandi.nyummy.mailbox.domain.MailboxPage
import com.dandi.nyummy.mailbox.presentation.list.MailboxPage
import com.dandi.nyummy.main.domain.deeplink.LinkAlias
import com.dandi.nyummy.main.domain.deeplink.RoutePattern
import com.dandi.nyummy.meal.domain.MealFoodPickPage as MealFoodPickRoute
import com.dandi.nyummy.meal.domain.MealRecordPage
import com.dandi.nyummy.meal.presentation.MealRecordPage
import com.dandi.nyummy.meal.presentation.foodpick.MealFoodPickPage
import com.dandi.nyummy.onboarding.domain.OnboardingPage
import com.dandi.nyummy.onboarding.presentation.OnboardingPage
import com.dandi.nyummy.room.domain.MyRoomPage
import com.dandi.nyummy.room.presentation.MyRoomPage
import com.dandi.nyummy.room.presentation.tryon.RoomTryOnPage
import com.dandi.nyummy.settings.domain.InquiryDetailPage as InquiryDetailRoute
import com.dandi.nyummy.settings.domain.InquiryListPage as InquiryListRoute
import com.dandi.nyummy.settings.domain.InquiryWritePage
import com.dandi.nyummy.settings.domain.MealTimeSettingPage
import com.dandi.nyummy.settings.domain.MyProfilePage as MyProfileRoute
import com.dandi.nyummy.settings.domain.SettingsPage
import com.dandi.nyummy.settings.presentation.inquiry.detail.InquiryDetailPage
import com.dandi.nyummy.settings.presentation.inquiry.list.InquiryListPage
import com.dandi.nyummy.settings.presentation.inquiry.write.InquiryWritePage
import com.dandi.nyummy.settings.presentation.main.SettingsPage
import com.dandi.nyummy.settings.presentation.mealtime.MealTimeSettingPage
import com.dandi.nyummy.settings.presentation.profile.MyProfilePage
import com.dandi.nyummy.shop.domain.ShopCartPage
import com.dandi.nyummy.shop.domain.ShopCoinChargePage
import com.dandi.nyummy.shop.domain.ShopCoinHistoryPage
import com.dandi.nyummy.shop.domain.ShopPage
import com.dandi.nyummy.shop.domain.ShopPromotionPage
import com.dandi.nyummy.shop.presentation.ShopPage
import com.dandi.nyummy.shop.presentation.coin.ShopCoinChargePage as ShopCoinChargeScreenPage
import com.dandi.nyummy.shop.presentation.coin.ShopCoinHistoryPage as ShopCoinHistoryScreenPage
import com.dandi.nyummy.shop.presentation.cart.ShopCartPage as ShopCartScreenPage
import com.dandi.nyummy.shop.presentation.promotion.ShopPromotionPage as ShopPromotionScreenPage

/**
 * 앱의 모든 페이지 메타데이터 + 렌더러 모음.
 * 새 화면 추가 시 본 리스트에 한 줄을 더한다.
 */
val appRoutes: List<AppRoute> = listOf(
    AppRoute(
        path = IntroPage.PATH,
        isBottomTab = false,
        isEntryFlow = true,
        drawsBehindSystemBars = true,
        render = { IntroPage() },
    ),
    AppRoute(
        path = OnboardingPage.PATH,
        isBottomTab = false,
        isEntryFlow = true,
        drawsBehindSystemBars = true,
        usesLightSystemBarIcons = true,
        render = { OnboardingPage() },
    ),
    AppRoute(
        path = LoginPage.PATH,
        isBottomTab = false,
        isEntryFlow = true,
        drawsBehindSystemBars = true,
        render = { LoginPage() },
    ),
    AppRoute(
        path = EmailLoginPage.PATH,
        isBottomTab = false,
        isEntryFlow = true,
        drawsBehindSystemBars = true,
        syntheticStack = { args ->
            listOf(
                GenericNavKey(LoginPage.PATH),
                GenericNavKey(EmailLoginPage.PATH, args),
            )
        },
        render = { EmailLoginPage() },
    ),
    AppRoute(
        path = SignUpPage.PATH,
        isBottomTab = false,
        isEntryFlow = true,
        drawsBehindSystemBars = true,
        syntheticStack = { args ->
            listOf(
                GenericNavKey(LoginPage.PATH),
                GenericNavKey(EmailLoginPage.PATH),
                GenericNavKey(SignUpPage.PATH, args),
            )
        },
        render = { SignUpPage() },
    ),
    AppRoute(
        path = PasswordResetPage.PATH,
        isBottomTab = false,
        isEntryFlow = true,
        drawsBehindSystemBars = true,
        syntheticStack = { args ->
            listOf(
                GenericNavKey(LoginPage.PATH),
                GenericNavKey(EmailLoginPage.PATH),
                GenericNavKey(PasswordResetPage.PATH, args),
            )
        },
        render = { PasswordResetPage() },
    ),
    AppRoute(
        // 소셜 로그인 신규 회원의 프로필 입력. 가입 토큰은 메모리 세션으로만 전달되므로
        // 외부 링크로 직접 열면 안내 후 로그인 화면으로 돌아간다.
        path = SocialSignUpPage.PATH,
        isBottomTab = false,
        isEntryFlow = true,
        drawsBehindSystemBars = true,
        syntheticStack = { args ->
            listOf(
                GenericNavKey(LoginPage.PATH),
                GenericNavKey(SocialSignUpPage.PATH, args),
            )
        },
        render = { SignUpPage(isSocialSignUp = true) },
    ),
    AppRoute(
        path = HomePage.PATH,
        isBottomTab = true,
        // 방이 상태 표시줄과 하단 내비 뒤까지 화면 전체를 채운다.
        drawsBehindSystemBars = true,
        drawsBehindBottomBar = true,
        render = {
            HomePage()
        },
    ),
    AppRoute(
        // 로그인 직후 냐미 방 준비(로그인, 온보딩 완료 뒤). 냐미 애니메이션을 받은 뒤 스스로 홈을 루트로 연다.
        // 링크로 열 화면이 아니라서, 앱을 켜는 링크(콜드 스타트)는 이 화면을 건너뛰고 홈을 바로 깐다.
        path = HomePreparePage.PATH,
        isBottomTab = false,
        isEntryFlow = true,
        drawsBehindSystemBars = true,
        syntheticStack = { listOf(GenericNavKey(HomePage.PATH)) },
        render = { HomePreparePage() },
    ),
    AppRoute(
        path = MealRecordPage.PATH,
        isBottomTab = false,
        // 식사 기록 연출은 홈처럼 방이 시스템 바 뒤까지 화면 전체를 채운다. 촬영과 확인 단계는 화면이 시스템 바를 피한다.
        drawsBehindSystemBars = true,
        syntheticStack = { args ->
            listOf(
                GenericNavKey(HomePage.PATH),
                GenericNavKey(MealRecordPage.PATH, args),
            )
        },
        render = { MealRecordPage() },
    ),
    AppRoute(
        // 이미 기록한 식사에서 찾은 음식 고르기. 기록 화면의 확인 대기 식사에서 들어오고, 뒤로 가면 기록 화면이다.
        path = MealFoodPickRoute.PATH,
        // 화면이 시스템 바와 키보드를 직접 피한다.
        drawsBehindSystemBars = true,
        syntheticStack = { args ->
            listOf(
                GenericNavKey(HomePage.PATH),
                GenericNavKey(HistoryPage.PATH),
                GenericNavKey(MealFoodPickRoute.PATH, args),
            )
        },
        render = { args ->
            MealFoodPickPage(mealId = args[MealFoodPickRoute.ARG_MEAL_ID]?.toLongOrNull() ?: 0L)
        },
    ),
    AppRoute(
        // 냐미 이야기 도감(하단 탭 컬렉션). 새 컷신 획득의 "완성 선물 보기"는 묶음 인자로 그 칩을 골라 연다.
        path = CollectionPage.PATH,
        needsCutsceneCollection = true,
        isBottomTab = true,
        // 도감이 상태 표시줄과 하단 탭 높이를 직접 띄운다. 다시 보기에서 돌아오는 동안 여백이 바뀌어 스크롤이 밀리지 않게 한다.
        drawsBehindBottomBar = true,
        render = { args -> CollectionScreenPage(initialBundle = CutsceneBundle.fromId(args[CollectionPage.ARG_BUNDLE])) },
    ),
    AppRoute(
        // 모은 컷신 다시 보기. 하단 탭 없이 화면 가득 재생하고, 닫으면 도감으로 돌아간다.
        path = CollectionReplayPage.PATH,
        needsCutsceneCollection = true,
        drawsBehindSystemBars = true,
        syntheticStack = { args ->
            listOf(
                GenericNavKey(HomePage.PATH),
                GenericNavKey(CollectionPage.PATH),
                GenericNavKey(CollectionReplayPage.PATH, args),
            )
        },
        render = { args ->
            CollectionReplayScreenPage(
                cutsceneId = args[CollectionReplayPage.ARG_CUTSCENE_ID]?.toIntOrNull() ?: 0,
                closesAtEnd = args[CollectionReplayPage.ARG_CLOSES_AT_END].toBoolean(),
            )
        },
    ),
    AppRoute(
        // 새 컷신 획득. 식사 연출을 마친 뒤 처음 얻은 컷신이면 식사 기록 화면 대신 뜬다. 짙은 무대라 시스템 바 글자를 밝게 한다.
        path = CollectionAcquiredPage.PATH,
        needsCutsceneCollection = true,
        drawsBehindSystemBars = true,
        usesLightSystemBarIcons = true,
        syntheticStack = { args ->
            listOf(
                GenericNavKey(HomePage.PATH),
                GenericNavKey(CollectionAcquiredPage.PATH, args),
            )
        },
        render = { args ->
            CollectionAcquiredScreenPage(
                cutsceneId = args[CollectionAcquiredPage.ARG_CUTSCENE_ID]?.toIntOrNull() ?: 0,
                bundle = CutsceneBundle.fromId(args[CollectionAcquiredPage.ARG_BUNDLE]),
                bundleCollectedCount = args[CollectionAcquiredPage.ARG_BUNDLE_COLLECTED]?.toIntOrNull() ?: 0,
                bundleTotalCount = args[CollectionAcquiredPage.ARG_BUNDLE_TOTAL]?.toIntOrNull() ?: 0,
                isBundleCompleted = args[CollectionAcquiredPage.ARG_COMPLETED].toBoolean(),
                returnsToPrevious = args[CollectionAcquiredPage.ARG_RETURNS_TO_PREVIOUS].toBoolean(),
            )
        },
    ),
    AppRoute(
        path = HistoryPage.PATH,
        isBottomTab = true,
        render = { HistoryPage() },
    ),
    AppRoute(
        path = MealDetailRoute.PATH,
        // 식사 사진이 상태 표시줄 뒤까지 깔린다. 뒤로 버튼과 상단 바는 화면이 직접 시스템 바를 피한다.
        drawsBehindSystemBars = true,
        syntheticStack = { args ->
            listOf(
                GenericNavKey(HomePage.PATH),
                GenericNavKey(HistoryPage.PATH),
                GenericNavKey(MealDetailRoute.PATH, args),
            )
        },
        render = { args ->
            MealDetailPage(
                mealId = args[MealDetailRoute.ARG_MEAL_ID]?.toLongOrNull() ?: 0L,
                analysisVersion = MealDetailRoute.versionOf(args[MealDetailRoute.ARG_VERSION]),
            )
        },
    ),
    AppRoute(
        // 상점 탭. 기능이 꺼져 있으면 하단 내비에 탭이 없고, 링크로 들어오면 내비 없이 이 화면만 보인다.
        path = ShopPage.PATH,
        isBottomTab = true,
        render = { args -> ShopPage(tab = args[ShopPage.ARG_TAB], sort = args[ShopPage.ARG_SORT]) },
    ),
    AppRoute(
        // 프로모션 상품 모음. 추천 탭 배너나 링크로 들어오며, 링크로 바로 열면 뒤로 가기가 상점 탭이다.
        path = ShopPromotionPage.PATH,
        syntheticStack = { args ->
            listOf(
                GenericNavKey(ShopPage.PATH),
                GenericNavKey(ShopPromotionPage.PATH, args),
            )
        },
        render = { args ->
            ShopPromotionScreenPage(promotionId = args[ShopPromotionPage.ARG_PROMOTION_ID]?.toLongOrNull() ?: 0L)
        },
    ),
    AppRoute(
        // 장바구니. 구매 확인·완료도 이 화면 안에서 보인다.
        path = ShopCartPage.PATH,
        syntheticStack = { args ->
            listOf(
                GenericNavKey(ShopPage.PATH),
                GenericNavKey(ShopCartPage.PATH, args),
            )
        },
        // 놓아보기가 마이룸처럼 시스템 바 뒤까지 덮으므로 장바구니도 시스템 바 뒤까지 그리고 인셋을 스스로 처리한다.
        drawsBehindSystemBars = true,
        // 놓아보기는 장바구니 화면의 상태다. 장바구니와 마이룸 화면은 서로 모르고, 여기서 마이룸의 놓아보기를 꽂는다.
        render = {
            ShopCartScreenPage(
                tryOnContent = { items, footer, onClose -> RoomTryOnPage(items = items, footer = footer, onClose = onClose) },
            )
        },
    ),
    AppRoute(
        // 코인 내역. 상점 코인 칩과 홈 지갑 버튼이 연다.
        path = ShopCoinHistoryPage.PATH,
        syntheticStack = { args ->
            listOf(
                GenericNavKey(ShopPage.PATH),
                GenericNavKey(ShopCoinHistoryPage.PATH, args),
            )
        },
        render = { ShopCoinHistoryScreenPage() },
    ),
    AppRoute(
        // 코인 충전(코인 충전 이벤트, 가짜 결제 A/B 테스트). 홈 이벤트 공지 버튼이나 링크로 들어오며,
        // 링크로 바로 열면 뒤로 가기가 홈이다. 이벤트가 없으면 끝났다는 안내만 보인다.
        path = ShopCoinChargePage.PATH,
        syntheticStack = { args ->
            listOf(
                GenericNavKey(HomePage.PATH),
                GenericNavKey(ShopCoinChargePage.PATH, args),
            )
        },
        render = { args -> ShopCoinChargeScreenPage(source = args[ShopCoinChargePage.ARG_SOURCE]) },
    ),
    AppRoute(
        path = MailboxPage.PATH,
        syntheticStack = { args ->
            listOf(
                GenericNavKey(HomePage.PATH),
                GenericNavKey(MailboxPage.PATH, args),
            )
        },
        render = { MailboxPage() },
    ),
    AppRoute(
        // 설정의 문의하기에서 들어오는 내가 보낸 문의 목록.
        path = InquiryListRoute.PATH,
        syntheticStack = { args ->
            listOf(
                GenericNavKey(HomePage.PATH),
                GenericNavKey(SettingsPage.PATH),
                GenericNavKey(InquiryListRoute.PATH, args),
            )
        },
        render = { InquiryListPage() },
    ),
    AppRoute(
        // 경로는 서버 푸시 링크와 맞춰 둔 우편함 아래 그대로이고, 뒤로 가면 설정의 문의 목록으로 간다.
        path = InquiryWritePage.PATH,
        syntheticStack = { args ->
            listOf(
                GenericNavKey(HomePage.PATH),
                GenericNavKey(SettingsPage.PATH),
                GenericNavKey(InquiryListRoute.PATH),
                GenericNavKey(InquiryWritePage.PATH, args),
            )
        },
        render = { InquiryWritePage() },
    ),
    AppRoute(
        // 답장 알림 링크로 바로 들어와도 뒤로 가면 설정의 문의 목록으로 간다.
        path = InquiryDetailRoute.PATH,
        syntheticStack = { args ->
            listOf(
                GenericNavKey(HomePage.PATH),
                GenericNavKey(SettingsPage.PATH),
                GenericNavKey(InquiryListRoute.PATH),
                GenericNavKey(InquiryDetailRoute.PATH, args),
            )
        },
        render = { args ->
            InquiryDetailPage(inquiryId = args[InquiryDetailRoute.ARG_INQUIRY_ID]?.toLongOrNull() ?: 0L)
        },
    ),
    AppRoute(
        path = MyRoomPage.PATH,
        // 방이 상태 표시줄 뒤까지 화면 전체를 채운다(홈과 같다).
        drawsBehindSystemBars = true,
        syntheticStack = { args ->
            listOf(
                GenericNavKey(HomePage.PATH),
                GenericNavKey(MyRoomPage.PATH, args),
            )
        },
        render = { MyRoomPage() },
    ),
    AppRoute(
        path = SettingsPage.PATH,
        syntheticStack = { args ->
            listOf(
                GenericNavKey(HomePage.PATH),
                GenericNavKey(SettingsPage.PATH, args),
            )
        },
        render = { SettingsPage() },
    ),
    AppRoute(
        path = MealTimeSettingPage.PATH,
        syntheticStack = { args ->
            listOf(
                GenericNavKey(HomePage.PATH),
                GenericNavKey(SettingsPage.PATH),
                GenericNavKey(MealTimeSettingPage.PATH, args),
            )
        },
        render = { MealTimeSettingPage() },
    ),
    AppRoute(
        path = MyProfileRoute.PATH,
        syntheticStack = { args ->
            listOf(
                GenericNavKey(HomePage.PATH),
                GenericNavKey(SettingsPage.PATH),
                GenericNavKey(MyProfileRoute.PATH, args),
            )
        },
        render = { MyProfilePage() },
    ),
    AppRoute(
        // 로그인 화면과 설정에서 연다. 로그인하지 않아도 열린다.
        path = LegalRoute.TERMS_PATH,
        render = { LegalPage(document = LegalDocument.TERMS) },
    ),
    AppRoute(
        path = LegalRoute.PRIVACY_PATH,
        render = { LegalPage(document = LegalDocument.PRIVACY) },
    ),
)

/** 도감 스위치가 꺼졌을 때의 라우트 표. 도감 경로가 없다. */
private val appRoutesWithoutCollection: List<AppRoute> = appRoutes.filterNot { it.needsCutsceneCollection }

private val allRouteByPath: Map<String, AppRoute> = appRoutes.associateBy { it.path }
private val routeByPathWithoutCollection: Map<String, AppRoute> = appRoutesWithoutCollection.associateBy { it.path }

/** 경로로 라우트를 찾는 표. 도감 스위치([AppFeatures.cutsceneCollectionEnabled])가 꺼졌으면 도감 경로가 빠진다. */
val appRouteByPath: Map<String, AppRoute>
    get() = if (AppFeatures.cutsceneCollectionEnabled) allRouteByPath else routeByPathWithoutCollection

/**
 * 앱 라우트와 경로가 다른 외부 링크(서버 푸시 등)를 앱 라우트로 바꾸는 별칭 목록.
 *
 * 외부에서 주는 딥링크 경로가 실제로 타켓팅 되어야하는 우리 앱에서의 관심사로 설계된 링크와 다르다면, 이 별칭을 등록한다.
 */
val appLinkAliases: List<LinkAlias> = listOf(
    // 분석 결과 푸시의 식사 상세 링크(서버 app-link meal-detail-url) → 그 식사 상세(뒤로 가면 기록 탭)
    LinkAlias("/meals/{${MealDetailRoute.ARG_MEAL_ID}}", targetPath = MealDetailRoute.PATH),
    // 문의 답장 푸시의 문의 링크 → 그 문의 상세(뒤로 가면 설정의 문의 목록)
    LinkAlias("/inquiries/{${InquiryDetailRoute.ARG_INQUIRY_ID}}", targetPath = InquiryDetailRoute.PATH),
    // 상점 서버 링크 `/shop/interior?sort=POPULAR`·`/shop/background` → 상점 탭(탭·정렬은 인자로).
    // `/shop/cart`·`/shop/coins`는 리터럴 라우트라 이 별칭보다 먼저 매칭된다.
    LinkAlias("/shop/{${ShopPage.ARG_TAB}}", targetPath = ShopPage.PATH),
)

/**
 * 동적 구간(`{param}`)을 가진 계층형 라우트의 (패턴, 라우트) 목록.
 *
 * 정적 path 는 [appRouteByPath] 가 O(1) 로 처리하므로, 여기에는 다중 세그먼트 템플릿
 * (예: "/articleList/articlePage/{articleId}")만 보관한다. deep-link URI 해석 시
 * exact 매칭이 실패한 경우에만 이 목록을 순차 매칭한다.
 */
val appRoutePatterns: List<Pair<RoutePattern, AppRoute>>
    get() = if (AppFeatures.cutsceneCollectionEnabled) allRoutePatterns else routePatternsWithoutCollection

private fun List<AppRoute>.patterns(): List<Pair<RoutePattern, AppRoute>> =
    map { route -> RoutePattern(route.path) to route }.filter { (pattern, _) -> pattern.hasParams }

private val allRoutePatterns = appRoutes.patterns()
private val routePatternsWithoutCollection = appRoutesWithoutCollection.patterns()
