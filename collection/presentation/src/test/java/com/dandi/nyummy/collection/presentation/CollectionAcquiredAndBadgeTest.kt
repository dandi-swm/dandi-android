package com.dandi.nyummy.collection.presentation

import com.dandi.nyummy.collection.domain.ClearCutsceneCollectionUseCase
import com.dandi.nyummy.collection.domain.CollectionPage
import com.dandi.nyummy.collection.domain.NotifyCutsceneAcquiredUseCase
import com.dandi.nyummy.collection.domain.ObserveCutsceneCollectionNewUseCase
import com.dandi.nyummy.collection.domain.RefreshCutsceneCollectionNewUseCase
import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.collection.presentation.acquired.CollectionAcquiredViewModel
import com.dandi.nyummy.home.domain.HomePage
import org.junit.Assert.assertEquals
import org.junit.Test

class CollectionAcquiredAndBadgeTest {

    private val repository = FakeCollectionRepository()
    private val navigationHelper = RecordingNavigationHelper()

    @Test
    fun `획득 화면이 다시 만들어져도 같은 컷신은 한 번만 알린다`() {
        val viewModel = CollectionAcquiredViewModel(NotifyCutsceneAcquiredUseCase(repository), navigationHelper)

        viewModel.onShown(45)
        viewModel.onShown(45)

        assertEquals(listOf(45), repository.acquired)
    }

    @Test
    fun `확인은 홈으로 가고 완성 선물 보기는 그 묶음 도감으로 간다`() {
        val viewModel = CollectionAcquiredViewModel(NotifyCutsceneAcquiredUseCase(repository), navigationHelper)

        viewModel.confirm(returnsToPrevious = false)
        viewModel.openBundle(CutsceneBundle.RARE)

        assertEquals(listOf("back", "to:${HomePage.toRoute().path}", "back", "to:${CollectionPage.PATH}"), navigationHelper.calls)
        assertEquals(CutsceneBundle.RARE.id, navigationHelper.pages.last().toRoute().args[CollectionPage.ARG_BUNDLE])
    }

    @Test
    fun `기록 탭에서 왔으면 확인은 뒤로 가기처럼 앞 화면으로만 돌아간다`() {
        val viewModel = CollectionAcquiredViewModel(NotifyCutsceneAcquiredUseCase(repository), navigationHelper)

        viewModel.confirm(returnsToPrevious = true)

        assertEquals(listOf("back"), navigationHelper.calls)
    }

    @Test
    fun `로그인 화면으로 돌아가면 저장소를 비운다`() {
        val badge = CollectionBadgeViewModel(
            observeNew = ObserveCutsceneCollectionNewUseCase(repository),
            refreshNew = RefreshCutsceneCollectionNewUseCase(repository),
            clearCollection = ClearCutsceneCollectionUseCase(repository),
        )

        badge.clear()

        assertEquals(1, repository.clearCount)
    }
}
