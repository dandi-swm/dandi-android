package com.dandi.nyummy.common.presentation.reward.scene

import androidx.compose.runtime.BroadcastFrameClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SceneClockTest {

    private val frames = BroadcastFrameClock()
    private val clock = SceneClock(endSec = 2f, finished = false)
    private val passed = mutableListOf<Pair<Float, Float>>()

    private fun TestScope.launchOnFrames(block: suspend CoroutineScope.() -> Unit): Job =
        launch(UnconfinedTestDispatcher(testScheduler) + frames, block = block)

    private fun frameAt(seconds: Float) = frames.sendFrame((seconds * 1_000_000_000L).toLong())

    private fun TestScope.play() = launchOnFrames { clock.play { from, to -> passed += from to to } }.also { frameAt(0f) }

    @Test
    fun `프레임 시각을 따라 끝까지 가면 끝난다`() = runTest {
        val job = play()
        frameAt(0.5f)
        assertEquals(0.5f, clock.time, 0.001f)
        assertFalse(clock.isFinished)

        frameAt(5f)
        assertTrue(clock.isFinished)
        assertEquals(2f, clock.time, 0f)
        assertEquals("지나온 구간이 끊기지 않는다", listOf(0f to 0.5f, 0.5f to 2f), passed)
        advanceTimeBy(500)
        assertTrue(job.isCompleted)
    }

    @Test
    fun `건너뛴 뒤 마지막 모습이 되고도 0점4초 동안은 버튼을 누를 수 없다`() = runTest {
        play()
        frameAt(1f)
        clock.skip()
        frameAt(1.02f)
        frameAt(1.03f)
        frameAt(1.3f)
        assertTrue(clock.isFinished)
        assertFalse(clock.isButtonReady)

        advanceTimeBy(399)
        runCurrent()
        assertFalse(clock.isButtonReady)
        advanceTimeBy(2)
        runCurrent()
        assertTrue(clock.isButtonReady)
    }

    @Test
    fun `누르면 보던 값에서 마지막 값으로 옮겨 간 뒤 끝나고 더는 진동 구간이 지나지 않는다`() = runTest {
        play()
        frameAt(1f)
        clock.skip()
        frameAt(1.02f)
        val count = passed.size
        assertFalse("옮겨 가는 동안은 아직 끝나지 않아 버튼이 눌리지 않는다", clock.isFinished)
        assertEquals("보던 값에서 시작한다", 1f, clock.value { it }, 0.001f)

        frameAt(1.03f)
        frameAt(1.06f)
        assertTrue(clock.value { it } in 1f..2f)
        frameAt(1.3f)
        assertTrue(clock.isFinished)
        assertEquals(2f, clock.value { it }, 0f)
        assertEquals(count, passed.size)
    }

    @Test
    fun `막 시작했을 때 누른 것은 넘긴다`() = runTest {
        val job = play()
        frameAt(0.1f)
        clock.skip()
        frameAt(0.2f)
        assertEquals(0.2f, clock.time, 0.001f)
        job.cancel()
    }

    @Test
    fun `재생 중 화면을 떠나면 바로 마지막 모습이 되고 다시 틀지 않는다`() = runTest {
        play()
        frameAt(0.5f)
        clock.finish()
        frameAt(0.6f)
        assertTrue(clock.isFinished)
        assertEquals(2f, clock.time, 0f)
        assertEquals(1, passed.size)

        play()
        frameAt(0.7f)
        assertEquals(2f, clock.time, 0f)
        assertEquals(1, passed.size)
    }

    @Test
    fun `움직임 줄이기는 마지막 모습만 서서히 보인다`() = runTest {
        val clock = SceneClock(endSec = 2f, finished = false, reducedMotion = true)
        assertTrue(clock.isWaiting)
        assertEquals("그림을 읽는 동안에도 첫 자세가 보이지 않는다", 0f, clock.appearance, 0f)
        launchOnFrames { clock.appear() }
        assertEquals(0f, clock.appearance, 0f)
        assertEquals(2f, clock.time, 0f)
        frameAt(0f)
        frameAt(0.1f)
        assertTrue(clock.appearance > 0f && clock.appearance < 1f)
        frameAt(0.3f)
        assertTrue(clock.isFinished)
        assertEquals(1f, clock.appearance, 0f)
    }

    @Test
    fun `되살아난 장면은 처음부터 끝나 있다`() {
        val restored = SceneClock(endSec = 2f, finished = true, reducedMotion = true)
        assertTrue(restored.isFinished)
        assertTrue(restored.isButtonReady)
        assertEquals(1f, restored.appearance, 0f)
        assertEquals(2f, restored.time, 0f)
    }
}
