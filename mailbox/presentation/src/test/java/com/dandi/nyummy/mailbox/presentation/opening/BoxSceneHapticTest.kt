package com.dandi.nyummy.mailbox.presentation.opening

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.unit.dp
import com.dandi.nyummy.common.presentation.reward.scene.SceneClock
import com.dandi.nyummy.common.presentation.reward.scene.SceneMetrics
import com.dandi.nyummy.mailbox.presentation.list.BoxRewardUiModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BoxSceneHapticTest {

    private val item = BoxRewardUiModel.Item(imageUrl = "", name = "담요", quantity = 1)

    @Test
    fun `답이 언제 와도 상자가 내려앉을 때 한 번만 울린다`() = runTest {
        // 물건이 없으면 코인만 받은 장면이다.
        for (isClaimAll in listOf(true, false)) for (rewards in listOf(emptyList(), listOf(item))) {
            val scene = BoxScene.of(hasChest = true, isClaimAll, rewards, SceneMetrics(390.dp, 844.dp), compactRaise = 0f)
            for (answerAt in listOf(0.05f, 0.16f, 0.2f, 0.5f, 3f)) {
                val times = playedHaptics(WaitScene.of(hasChest = true, isClaimAll), scene, answerAt)
                assertEquals("모두 받기 $isClaimAll, 물건 ${rewards.size}개, 답 $answerAt 초", scene.haptics.map { it.time }, times)
            }
        }
    }

    /** [answerAt]초에 답이 오는 장면을 끝까지 틀어 울린 진동의 시각을 모은다. */
    private fun TestScope.playedHaptics(wait: WaitScene, scene: BoxScene, answerAt: Float): List<Float> {
        val frames = BroadcastFrameClock()
        val clock = SceneClock(wait.holdAt, finished = false, holdAt = wait.holdAt)
        var haptics = wait.hapticsWith(scene = null)
        val played = mutableListOf<Float>()
        val job = launch(UnconfinedTestDispatcher(testScheduler) + frames) {
            clock.play { from, to -> played += haptics.map { it.time }.filter { it > from && it <= to } }
        }
        var frame = 0
        while (!clock.isFinished && frame < 600) {
            val seconds = frame++ / 60f
            if (seconds >= answerAt) {
                haptics = wait.hapticsWith(scene)
                clock.open(scene.opening)
            }
            frames.sendFrame((seconds * 1_000_000_000L).toLong())
        }
        job.cancel()
        return played
    }
}
