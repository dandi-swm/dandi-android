package com.dandi.nyummy.main.presentation.navigation

import androidx.navigation3.runtime.NavKey
import com.dandi.nyummy.auth.domain.LoginPage
import com.dandi.nyummy.collection.domain.CollectionAcquiredPage
import com.dandi.nyummy.collection.domain.CollectionPage
import com.dandi.nyummy.collection.domain.CollectionReplayPage
import com.dandi.nyummy.history.domain.HistoryPage
import com.dandi.nyummy.home.domain.HomePage
import com.dandi.nyummy.meal.domain.MealRecordPage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RestoredBackStackTest {

    @After
    fun tearDown() {
        AppFeatures.cutsceneCollection = { false }
    }

    private fun key(path: String) = GenericNavKey(path)

    /** 꺼진 앱의 라우트 표로 되살린 백스택을 거른다. */
    private fun restoreWhenOff(vararg paths: String): List<NavKey> {
        AppFeatures.cutsceneCollection = { false }
        val stack: MutableList<NavKey> = paths.map(::key).toMutableList()
        stack.keepRegisteredRoutes()
        return stack
    }

    @Test
    fun `도감 탭만 있던 백스택은 홈이 된다`() {
        assertEquals(listOf(key(HomePage.PATH)), restoreWhenOff(CollectionPage.PATH))
    }

    @Test
    fun `다시 보기와 획득 화면도 빠지고 아래 화면만 남는다`() {
        assertEquals(listOf(key(HomePage.PATH)), restoreWhenOff(HomePage.PATH, CollectionReplayPage.PATH))
        assertEquals(listOf(key(HomePage.PATH)), restoreWhenOff(CollectionAcquiredPage.PATH))
    }

    @Test
    fun `도감에 들렀다가 간 기록 탭은 기록 탭만 남는다`() {
        assertEquals(listOf(key(HistoryPage.PATH)), restoreWhenOff(CollectionPage.PATH, HistoryPage.PATH))
    }

    @Test
    fun `도감 위에서 연 식사 기록만 남으면 홈을 맨 아래에 넣는다`() {
        assertEquals(
            listOf(key(HomePage.PATH), key(MealRecordPage.PATH)),
            restoreWhenOff(CollectionPage.PATH, MealRecordPage.PATH),
        )
    }

    @Test
    fun `처음 화면을 미리 볼 때만 모든 기능을 켜고 원래 길로 되돌린다`() {
        AppFeatures.cutsceneCollection = { false }
        val inside = AppFeatures.withEveryFeature { AppFeatures.cutsceneCollectionEnabled }

        assertEquals(true, inside)
        assertEquals(false, AppFeatures.cutsceneCollectionEnabled)
    }

    @Test
    fun `식사 연출 중이던 백스택은 그대로다`() {
        assertEquals(
            listOf(key(HomePage.PATH), key(MealRecordPage.PATH)),
            restoreWhenOff(HomePage.PATH, MealRecordPage.PATH),
        )
    }

    @Test
    fun `켜진 앱은 도감 화면을 남긴다`() {
        AppFeatures.cutsceneCollection = { true }
        val stack: MutableList<NavKey> = mutableListOf(key(HomePage.PATH), key(CollectionPage.PATH))
        stack.keepRegisteredRoutes()

        assertEquals(listOf(key(HomePage.PATH), key(CollectionPage.PATH)), stack)
    }

    @Test
    fun `꺼진 앱은 홈에 와도 빨간 점을 위해 도감을 읽지 않는다`() {
        assertNull(collectionBadgeActionOn(HomePage.PATH, collectionEnabled = false))
        assertEquals(CollectionBadgeAction.Refresh, collectionBadgeActionOn(HomePage.PATH, collectionEnabled = true))
    }

    @Test
    fun `로그인 화면에 오면 스위치와 상관없이 점을 비운다`() {
        assertEquals(CollectionBadgeAction.Clear, collectionBadgeActionOn(LoginPage.PATH, collectionEnabled = false))
        assertEquals(CollectionBadgeAction.Clear, collectionBadgeActionOn(LoginPage.PATH, collectionEnabled = true))
        assertNull(collectionBadgeActionOn(HistoryPage.PATH, collectionEnabled = true))
    }
}
