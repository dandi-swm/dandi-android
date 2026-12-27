package com.dandi.nyummy.common.presentation.reward.scene

import com.dandi.nyummy.common.presentation.R
import org.junit.Assert.assertEquals
import org.junit.Test

class ChestGradeTest {

    @Test
    fun `등급마다 상자 그림이 다르고 코인 그림은 같다`() {
        val drawables = ChestGrade.entries.map { it.art.drawables }

        assertEquals(
            listOf(R.drawable.nyummy_chest_bronze_closed, R.drawable.nyummy_chest_silver_closed, R.drawable.nyummy_chest_gold_closed),
            drawables.map { it.first() },
        )
        drawables.forEach { assertEquals("장면이 쓰는 그림 수", 11, it.toSet().size) }
        // 등급마다 다른 그림 9장씩과 함께 쓰는 코인 그림 2장
        assertEquals(9 * 3 + 2, drawables.flatten().toSet().size)
    }
}
