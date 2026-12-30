package com.dandi.nyummy.mailbox.presentation.opening

import org.junit.Assert.assertEquals
import org.junit.Test

class ItemLabelTest {

    /** 글자 수가 [max]까지만 들어가는 칸에 이름과 수량을 적는다. */
    private fun fit(name: String, max: Int) = fitItemLabel(name, label = { "$it 12個" }) { it.length <= max }

    @Test
    fun `다 들어가면 이름을 줄이지 않는다`() {
        assertEquals("クロワッサン 12個", fit("クロワッサン", max = 10))
    }

    @Test
    fun `넘치면 이름만 줄이고 수량은 남긴다`() {
        assertEquals("クロワッ… 12個", fit("クロワッサンのクッションベッド", max = 9))
    }

    @Test
    fun `줄인 이름 끝의 빈칸은 뺀다`() {
        assertEquals("Cat… 12個", fit("Cat Wheel", max = 9))
    }

    @Test
    fun `이름이 들어갈 자리가 없어도 수량은 남긴다`() {
        assertEquals("… 12個", fit("クッション", max = 1))
    }
}
