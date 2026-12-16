package com.dandi.nyummy.meal.data.dto

import com.dandi.nyummy.meal.entity.MealCutsceneResultVO
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MealCutsceneDTOTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `숫자 컷신 id를 읽는다`() {
        val dto = json.decodeFromString<MealFoodsStatusDTO>("""{"id":1,"status":"WAITING","cutscene":{"cutsceneId":12}}""")

        assertEquals(MealCutsceneResultVO(cutsceneId = 12), dto.cutscene?.toVO())
    }

    @Test
    fun `2단계 필드가 더해져도 id만 읽는다`() {
        val dto = json.decodeFromString<MealFoodsStatusDTO>("""{"cutscene":{"cutsceneId":13,"bundleId":"MORNING","isFirst":true}}""")

        assertEquals(MealCutsceneResultVO(cutsceneId = 13), dto.cutscene?.toVO())
    }

    @Test
    fun `컷신이 없거나 숫자가 아니면 응답은 읽고 컷신만 버린다`() {
        assertNull(json.decodeFromString<MealFoodsStatusDTO>("""{"id":1,"status":"WAITING"}""").cutscene?.toVO())
        assertNull(json.decodeFromString<MealFoodsStatusDTO>("""{"cutscene":{"cutsceneId":"FOOD_CRITIC"}}""").cutscene?.toVO())
        assertNull(json.decodeFromString<MealFoodsStatusDTO>("""{"cutscene":{"cutsceneId":null}}""").cutscene?.toVO())
        assertNull(json.decodeFromString<MealFoodsStatusDTO>("""{"cutscene":{"cutsceneId":0}}""").cutscene?.toVO())
    }
}
