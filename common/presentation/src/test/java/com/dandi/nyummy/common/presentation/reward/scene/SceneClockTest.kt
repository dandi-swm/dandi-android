package com.dandi.nyummy.common.presentation.reward.scene

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.snapshots.Snapshot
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

    // 답을 기다리는 장면. 0.5초에 멈추고, 답이 늦으면 0.7초부터 이어 가 2초에 끝난다.
    private val waiting = SceneClock(endSec = 0.5f, finished = false, holdAt = 0.5f)
    private val answer = SceneOpening(endSec = 2f, joinUntil = 0.4f, resume = 0.7f)

    private fun TestScope.playWaiting() = launchOnFrames { waiting.play { from, to -> passed += from to to } }.also { frameAt(0f) }

    @Test
    fun `답이 빨리 오면 멈추지 않고 그대로 이어 간다`() = runTest {
        playWaiting()
        frameAt(0.3f)
        waiting.open(answer)
        frameAt(0.35f)
        frameAt(0.6f)
        assertEquals(0.6f, waiting.time, 0.001f)
        assertEquals(0f, waiting.held, 0f)
        frameAt(2.1f)
        assertTrue(waiting.isFinished)
    }

    @Test
    fun `답이 없으면 멈춰 있고 넘길 수도 없다가 답이 오면 정해 둔 시각부터 이어 간다`() = runTest {
        val job = playWaiting()
        frameAt(3.5f)
        waiting.skip()
        frameAt(4.5f)
        assertEquals(0.5f, waiting.time, 0f)
        assertEquals(4f, waiting.held, 0.001f)
        assertFalse(waiting.isFinished)

        waiting.open(answer)
        frameAt(5f)
        assertEquals(0.7f, waiting.time, 0.001f)
        frameAt(5.2f)
        assertEquals(0.9f, waiting.time, 0.001f)
        job.cancel()
    }

    @Test
    fun `멈춘 직후 답이 와도 정해 둔 시각보다 앞당기지 않는다`() = runTest {
        val job = playWaiting()
        frameAt(0.45f)
        waiting.open(answer)
        frameAt(0.55f)
        assertEquals("아직 멈춰 있다", 0.5f, waiting.time, 0f)
        frameAt(0.72f)
        assertEquals(0.7f, waiting.time, 0.001f)
        assertTrue(waiting.isReleased)
        job.cancel()
    }

    @Test
    fun `기다리다 다시 만들어진 장면은 처음 자세로 돌아가지 않고 이어서 기다린다`() = runTest {
        val resumed = SceneClock(endSec = 0.5f, finished = false, holdAt = 0.5f, resumed = true)
        val job = launchOnFrames { resumed.play { _, _ -> } }
        frameAt(0f)
        frameAt(0.01f)
        assertEquals(0.5f, resumed.time, 0f)
        assertTrue(resumed.held > 0f)
        job.cancel()
    }

    @Test
    fun `움직임 줄이기는 멈춘 자세로 기다리다 답이 오면 마지막 모습으로 바뀐다`() = runTest {
        val clock = SceneClock(endSec = 0.5f, finished = false, reducedMotion = true, holdAt = 0.5f)
        launchOnFrames { clock.appear() }
        frameAt(0f)
        frameAt(0.3f)
        frameAt(5f)
        assertEquals(0.5f, clock.time, 0f)
        assertEquals("숨 쉬지 않는다", 0f, clock.held, 0f)
        assertFalse(clock.isFinished)

        clock.open(answer)
        Snapshot.sendApplyNotifications()
        runCurrent()
        frameAt(6f)
        frameAt(6.3f)
        assertTrue(clock.isFinished)
        assertEquals(2f, clock.time, 0f)
    }
}
