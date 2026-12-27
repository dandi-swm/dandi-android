package com.dandi.nyummy.common.presentation.reward.scene

import com.dandi.nyummy.common.presentation.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChestGradeTest {

    @Test
    fun `실버와 골드는 상자 그림이 다르고 코인 그림은 같다`() {
        val silver = checkNotNull(ChestGrade.Silver.art).drawables
        val gold = checkNotNull(ChestGrade.Gold.art).drawables

        assertEquals(listOf(R.drawable.nyummy_chest_silver_closed, R.drawable.nyummy_chest_gold_closed), listOf(silver.first(), gold.first()))
        assertEquals(setOf(R.drawable.nyummy_chest_coins_bed, R.drawable.nyummy_chest_coin), silver.toSet() intersect gold.toSet())
        listOf(silver, gold).forEach { assertEquals("장면이 쓰는 그림 수", 11, it.toSet().size) }
    }

    @Test
    fun `브론즈는 그림이 들어올 때까지 그리지 않는다`() {
        assertNull(ChestGrade.Bronze.art)
    }
}
