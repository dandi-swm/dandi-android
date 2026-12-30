package com.dandi.nyummy.main.presentation.collection

import com.dandi.nyummy.meal.presentation.component.ceremony.mealCutsceneSpecOf
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** 도감이 앱 셸을 거쳐 숫자 id로 식사 컷신 그림을 찾는다. 처음 59편은 모두 찾고, 모르는 id는 자리만 보이도록 null이다. */
class CutsceneSpecLookupTest {

    @Test
    fun `처음 59편은 모두 그림을 찾는다`() {
        (1..59).forEach { assertNotNull("id $it", mealCutsceneSpecOf(it)) }
    }

    @Test
    fun `모르는 id는 그림이 없다`() {
        assertNull(mealCutsceneSpecOf(0))
        assertNull(mealCutsceneSpecOf(60))
    }
}
