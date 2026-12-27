package com.dandi.nyummy.mailbox.presentation.opening

import androidx.compose.ui.unit.dp
import com.dandi.nyummy.common.presentation.reward.scene.SceneMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RewardLayoutTest {

    private val standard = SceneMetrics(390.dp, 844.dp)

    @Test
    fun `몇 개를 받아도 칸이 개수만큼 있고 옆 칸과 이름이 겹치지 않는다`() {
        val screens = listOf(standard, SceneMetrics(360.dp, 640.dp), SceneMetrics(412.dp, 915.dp))
        for (metrics in screens) for (hasChest in listOf(true, false)) for (count in 1..9) {
            val layout = rewardLayout(count, hasChest, metrics)
            val name = "${metrics.width}x${metrics.height} 상자 $hasChest $count 개"
            assertEquals(name, count, layout.slots.size)
            layout.slots.zipWithNext().filter { (a, b) -> a.y == b.y }.forEach { (a, b) ->
                assertTrue(name, a.x + a.labelWidth / 2 <= b.x - b.labelWidth / 2)
            }
        }
    }

    @Test
    fun `낮은 화면에서 버튼이 올라가면 상자도 올리되 이름을 덮지 않는다`() {
        val metrics = SceneMetrics(360.dp, 640.dp)
        val base = rewardLayout(9, hasChest = true, metrics)
        val raised = rewardLayout(9, hasChest = true, metrics, compactRaise = 36f)

        assertEquals(36f, (base.chest.floorY - raised.chest.floorY) * metrics.scale, 0.1f)
        val lidTop = rewardLayout(9, hasChest = true, metrics, compactRaise = 500f).chest.let { it.floorY - it.size * 0.72f }
        val lastLabel = raised.slots.last()
        assertTrue(lidTop > lastLabel.labelY + lastLabel.labelSize * 1.24f * 2)
    }
}
