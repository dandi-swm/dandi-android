package com.dandi.nyummy.main.presentation.navigation

import androidx.navigation3.runtime.NavKey
import com.dandi.nyummy.auth.domain.LoginPage
import com.dandi.nyummy.home.domain.HomePage

/**
 * 백스택에서 지금 라우트 표에 없는 화면을 뺀다. 다 빠지면 [fallback] 하나만 둔다.
 *
 * 도감 스위치를 켰다가 끈 날, 도감을 보던 중 시스템이 종료한 앱이 되살아나면 저장된 도감 경로가 라우트 표에 없다.
 * 그대로 두면 하단 탭도 없는 빈 화면이 된다. 도감이 기록 탭이나 홈 위에 있었으면 아래 화면만 남는다.
 * 빠진 것이 있고 남은 맨 아래가 탭 화면([isTabRoot])이 아니면 [fallback]을 맨 아래에 넣는다.
 * 예: 도감 위에서 연 식사 기록만 남으면 닫을 곳이 없으니 홈 위에 둔다.
 */
internal fun dropUnregisteredRoutes(
    stack: List<NavKey>,
    isRegistered: (path: String) -> Boolean,
    isTabRoot: (path: String) -> Boolean,
    fallback: NavKey = GenericNavKey(HomePage.PATH),
): List<NavKey> {
    val kept = stack.filter { key -> key !is GenericNavKey || isRegistered(key.path) }
    if (kept.size == stack.size) return kept
    val bottom = kept.firstOrNull() ?: return listOf(fallback)
    return if (bottom is GenericNavKey && isTabRoot(bottom.path)) kept else listOf(fallback) + kept
}

/** [dropUnregisteredRoutes]를 백스택에 그대로 적용한다. 바뀔 것이 없으면 건드리지 않는다. */
internal fun MutableList<NavKey>.keepRegisteredRoutes(
    isRegistered: (path: String) -> Boolean = { it in appRouteByPath },
    isTabRoot: (path: String) -> Boolean = { appRouteByPath[it]?.isBottomTab == true },
) {
    val kept = dropUnregisteredRoutes(this, isRegistered, isTabRoot)
    if (kept == this) return
    clear()
    addAll(kept)
}

/** 화면이 바뀔 때 하단 탭 빨간 점에 할 일. */
internal enum class CollectionBadgeAction { Refresh, Clear }

/**
 * 로그인 뒤 홈에 들어올 때마다 도감을 다시 읽어 점을 맞추고, 로그인 화면에 오면 앞 계정의 점을 비운다.
 * 도감 스위치가 꺼졌으면 도감 API를 부르지 않는다(비우기는 서버를 부르지 않아 그대로 한다).
 */
internal fun collectionBadgeActionOn(path: String?, collectionEnabled: Boolean): CollectionBadgeAction? = when (path) {
    HomePage.PATH -> if (collectionEnabled) CollectionBadgeAction.Refresh else null
    LoginPage.PATH -> CollectionBadgeAction.Clear
    else -> null
}
