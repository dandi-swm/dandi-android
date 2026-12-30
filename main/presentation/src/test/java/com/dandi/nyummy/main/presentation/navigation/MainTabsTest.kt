package com.dandi.nyummy.main.presentation.navigation

import com.dandi.nyummy.common.presentation.R
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyMainTabs
import com.dandi.nyummy.history.domain.HistoryPage
import com.dandi.nyummy.home.domain.HomePage
import com.dandi.nyummy.meal.domain.MealRecordPage
import com.dandi.nyummy.collection.domain.CollectionAcquiredPage
import com.dandi.nyummy.collection.domain.CollectionPage
import com.dandi.nyummy.collection.domain.CollectionReplayPage
import com.dandi.nyummy.room.domain.MyRoomPage
import com.dandi.nyummy.shop.domain.ShopPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Test

class MainTabsTest {

    @Before
    fun enableCollection() {
        AppFeatures.cutsceneCollection = { true }
    }

    @After
    fun resetFeatures() {
        AppFeatures.cutsceneCollection = { false }
    }

    @Test
    fun `탭 화면은 내비 아이콘 순서와 같다`() {
        val expectedTabs = listOf(
            R.string.nyummy_nav_home to HomePage.PATH,
            R.string.nyummy_nav_collection to CollectionPage.PATH,
            R.string.nyummy_nav_record to HistoryPage.PATH,
            R.string.nyummy_nav_shop to ShopPage.PATH,
        )
        assertEquals(expectedTabs.map { it.first }, NyummyMainTabs.map { it.label })
        assertEquals(expectedTabs.map { it.second }, mainTabPages.map { it.toRoute().path })
    }

    @Test
    fun `탭 화면 경로로 몇 번째 탭인지 찾는다`() {
        assertEquals(0, mainTabIndexOf(HomePage.PATH))
        assertEquals(2, mainTabIndexOf(HistoryPage.PATH))
    }

    @Test
    fun `탭이 아닌 화면은 -1이다`() {
        assertEquals(-1, mainTabIndexOf(MealRecordPage.PATH))
        assertEquals(-1, mainTabIndexOf(null))
    }

    @Test
    fun `탭 화면은 모두 탭 루트로 등록돼 있다`() {
        mainTabPages.forEach { page ->
            val route = appRouteByPath[page.toRoute().path]
            assertTrue("${page.toRoute().path} 등록 확인", route?.isBottomTab == true)
        }
    }

    @Test
    fun `도감 스위치가 꺼졌으면 지금 출시된 앱처럼 마이룸 탭을 두고 도감 경로가 없다`() {
        AppFeatures.cutsceneCollection = { false }

        assertEquals(
            listOf(R.string.nyummy_nav_home, R.string.nyummy_nav_my_room, R.string.nyummy_nav_record, R.string.nyummy_nav_shop),
            mainTabs.items.map { it.label },
        )
        assertEquals(listOf(HomePage, MyRoomPage, HistoryPage, ShopPage), mainTabPages)
        assertTrue(mainTabs.dotIndices.isEmpty())
        assertEquals(null, appRouteByPath[CollectionPage.PATH])
        assertEquals(null, appRouteByPath[CollectionReplayPage.PATH])
        assertEquals(null, appRouteByPath[CollectionAcquiredPage.PATH])
        assertTrue(appRoutePatterns.none { (_, route) -> route.needsCutsceneCollection })
    }

    @Test
    fun `도감 스위치가 켜졌으면 도감 경로를 모두 찾는다`() {
        assertTrue(appRouteByPath[CollectionPage.PATH] != null)
        assertTrue(appRouteByPath[CollectionReplayPage.PATH] != null)
        assertTrue(appRouteByPath[CollectionAcquiredPage.PATH] != null)
        assertEquals(setOf(1), mainTabs.dotIndices)
    }
}
