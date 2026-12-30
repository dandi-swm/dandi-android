package com.dandi.nyummy.collection.presentation.replay

import com.dandi.nyummy.collection.presentation.RecordingNavigationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** 다시 보기 화면 닫기: 겹친 닫기는 한 번만, 닫았는데 남아 있으면 다시 닫을 수 있다. */
@OptIn(ExperimentalCoroutinesApi::class)
class CollectionReplayViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val navigationHelper = RecordingNavigationHelper()

    @Before
    fun setUp() = Dispatchers.setMain(testDispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `바로 두 번 닫으면 한 번만 뒤로 간다`() = runTest(testDispatcher) {
        val viewModel = CollectionReplayViewModel(navigationHelper)

        viewModel.close()
        runCurrent()
        advanceTimeBy(100)
        viewModel.close()

        assertEquals(listOf("back"), navigationHelper.calls)
    }

    @Test
    fun `닫았는데 화면이 남아 있으면 잠깐 뒤 다시 닫을 수 있다`() = runTest(testDispatcher) {
        val viewModel = CollectionReplayViewModel(navigationHelper)

        viewModel.close()
        advanceUntilIdle()
        viewModel.close()

        assertEquals(listOf("back", "back"), navigationHelper.calls)
    }
}
