package com.dandi.nyummy.meal.presentation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 서버 컷신 테이블과 맞춘 숫자 id. 한 번 정한 id는 바꾸지 않으므로 몇 편은 값까지 못 박아 둔다. */
class MealCutsceneIdTest {

    @Test
    fun `처음 59편은 1부터 59까지 빠짐없이 한 번씩 쓴다`() {
        assertEquals((1..59).toList(), MealCutscene.entries.map { it.id }.sorted())
    }

    @Test
    fun `id는 선언 순서가 아니라 묶음 순서다`() {
        assertEquals(1, MealCutscene.Tiyot.id)
        assertEquals(11, MealCutscene.SpicyFire.id)
        assertEquals(12, MealCutscene.EndlessNoodle.id)
        assertEquals(13, MealCutscene.MorningWakeUp.id)
        assertEquals(45, MealCutscene.ConvenienceStore.id)
        assertEquals(51, MealCutscene.CosmicTaste.id)
        assertEquals(56, MealCutscene.PuddingDetective.id)
        assertEquals(59, MealCutscene.WeekendBrunch.id)
    }

    @Test
    fun `id로 다시 찾을 수 있고 모르는 id는 null이다`() {
        MealCutscene.entries.forEach { assertEquals(it, MealCutscene.fromId(it.id)) }
        assertNull(MealCutscene.fromId(0))
        assertNull(MealCutscene.fromId(60))
    }
}
