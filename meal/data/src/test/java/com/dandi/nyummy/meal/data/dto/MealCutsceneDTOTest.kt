package com.dandi.nyummy.meal.data.dto

import com.dandi.nyummy.meal.entity.MealCutsceneResultVO
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 컷신 받기 응답 본문(컷신 객체 그 자체)을 읽는다. */
class MealCutsceneDTOTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `숫자 컷신 id를 읽는다`() {
        val dto = json.decodeFromString<MealCutsceneDTO>("""{"cutsceneId":12}""")

        assertEquals(MealCutsceneResultVO(cutsceneId = 12), dto.toVO())
    }

    @Test
    fun `도감 필드까지 읽고 빠진 값은 기본값을 쓴다`() {
        val dto = json.decodeFromString<MealCutsceneDTO>("""{"cutsceneId":13,"bundleId":"MORNING","isFirst":true}""")

        assertEquals(MealCutsceneResultVO(cutsceneId = 13, bundleId = "MORNING", isFirst = true), dto.toVO())
    }

    @Test
    fun `숫자가 아니거나 없거나 0이면 쓸 수 없다`() {
        assertNull(json.decodeFromString<MealCutsceneDTO>("""{}""").toVO())
        assertNull(json.decodeFromString<MealCutsceneDTO>("""{"cutsceneId":"FOOD_CRITIC"}""").toVO())
        assertNull(json.decodeFromString<MealCutsceneDTO>("""{"cutsceneId":null}""").toVO())
        assertNull(json.decodeFromString<MealCutsceneDTO>("""{"cutsceneId":0}""").toVO())
    }

    @Test
    fun `음식 목록 보내기 응답은 컷신 없이 읽는다`() {
        val dto = json.decodeFromString<MealFoodsStatusDTO>("""{"id":1,"status":"WAITING","cutscene":{"cutsceneId":12}}""")

        assertEquals(1L, dto.id)
    }
}
