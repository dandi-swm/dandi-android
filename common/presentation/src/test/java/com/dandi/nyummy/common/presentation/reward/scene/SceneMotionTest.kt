package com.dandi.nyummy.common.presentation.reward.scene

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SceneMotionTest {

    @Test
    fun `트랙은 첫 키 앞과 마지막 키 뒤에서 그 키의 값에 머문다`() {
        val track = track(Key(1f, 10f), Key(2f, 20f, Out), Key(3f, 0f))

        assertEquals(10f, track.at(0f), Delta)
        assertEquals(15f, track.at(1.5f), Delta)
        assertEquals(20f, track.at(2f), Delta)
        assertTrue("Out 곡선은 앞에서 빨리 간다", track.at(2.5f) < 5f)
        assertEquals(0f, track.at(9f), Delta)
    }

    @Test
    fun `기준 화면에서는 그대로, 다른 화면에서는 빠듯한 쪽에 맞춰 장면 전체를 줄이거나 키운다`() {
        val base = SceneMetrics(390.dp, 844.dp, statusBar = 24.dp)
        assertEquals(1f, base.scale, Delta)
        assertEquals(0f, base.left, Delta)
        assertEquals(0f, base.slack, Delta)
        assertEquals(60f, base.walletY, Delta)

        val short = SceneMetrics(360.dp, 640.dp, statusBar = 24.dp)
        assertEquals(640f / 844f, short.scale, Delta)
        assertEquals("세로로 넘치지 않는다", 0f, short.slack, 0.01f)
        assertTrue("가로 가운데에 둔다", short.left < 0f)

        val tall = SceneMetrics(360.dp, 800.dp, statusBar = 52.dp)
        assertEquals(360f / 390f, tall.scale, Delta)
        assertTrue(tall.slack > 0f)
        assertTrue("두꺼운 상태 바를 피한다", tall.walletY > 60f)
    }

    private companion object {
        const val Delta = 0.0005f
    }
}
