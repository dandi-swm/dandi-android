package com.dandi.nyummy.collection.presentation.scene

import androidx.compose.ui.unit.dp
import com.dandi.nyummy.collection.presentation.component.walletStart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SceneMotionTest {

    private val chests = listOf(BundleChestMotion, RareChestMotion)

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
    fun `모든 코인은 장면이 끝나기 전에 보유 코인에 닿고 숫자는 시작값에서 마지막 값까지 오른다`() {
        chests.forEach { motion ->
            assertEquals(1_250L, motion.balanceAt(motion.burst, from = 1_250L, to = 1_550L))
            assertEquals(1_550L, motion.balanceAt(motion.endSec, from = 1_250L, to = 1_550L))
            motion.coins.forEach { assertNull(motion.coinPose(it, motion.endSec, MouthY, WalletY)) }
            assertEquals("끝에서는 보유 코인이 커져 있지 않다", 1f, motion.walletScaleAt(motion.endSec), Delta)
            val counts = (0..300).map { motion.balanceAt(it * motion.endSec / 300, from = 0L, to = 1_000L) }
            assertEquals("숫자가 줄어들지 않는다", counts.sorted(), counts)
        }
    }

    @Test
    fun `코인은 솟다가 빨려 가는 자세로 바뀔 때 튀지 않고 보유 코인 자리에서 끝난다`() {
        chests.forEach { motion ->
            motion.coins.forEach { coin ->
                val start = motion.launch + coin.launchOffset
                val landing = start + motion.flight + coin.streamOrder * motion.streamStagger
                assertNull(motion.coinPose(coin, start - 0.001f, MouthY, WalletY))
                val before = checkNotNull(motion.coinPose(coin, landing - 0.0001f, MouthY, WalletY))
                val after = checkNotNull(motion.coinPose(coin, landing + 0.0001f, MouthY, WalletY))
                assertEquals(before.x, after.x, 0.5f)
                assertEquals(before.y, after.y, 0.5f)
                assertEquals(before.size, after.size, 0.5f)
                assertEquals(before.rotation, after.rotation, 0.05f)
                assertEquals(before.flip, after.flip, 0.05f)
                val last = checkNotNull(motion.coinPose(coin, landing + motion.stream - 0.0001f, MouthY, WalletY))
                // 끝으로 갈수록 가장 빠른 곡선이라 닿기 직전에도 몇 pt 떨어져 있다. 이때는 이미 거의 투명하다.
                assertEquals(WalletX, last.x, 6f)
                assertEquals(WalletY, last.y, 6f)
                assertTrue(last.alpha < 0.3f)
            }
        }
    }

    @Test
    fun `코인을 이미 써서 보유 코인이 받은 수보다 적으면 숫자를 올리지 않는다`() {
        assertEquals(1_250L, walletStart(balance = 1_550L, coins = 300))
        assertEquals(0L, walletStart(balance = 300L, coins = 300))
        assertEquals(50L, walletStart(balance = 50L, coins = 300))
        assertEquals(0L, walletStart(balance = 0L, coins = 1_000))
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

    @Test
    fun `상자는 열리기 전에 틈으로만 빛나고 모든 값이 끝 시각 전에 자리를 잡는다`() {
        chests.forEach { motion ->
            assertEquals(0f, motion.seamGlow.at(0f), Delta)
            assertNotNull(motion.coinPose(motion.coins.first(), motion.launch + 0.01f, MouthY, WalletY))
            assertEquals(1f, motion.cta.at(motion.endSec), Delta)
            assertEquals(1f, motion.zoom.at(motion.endSec), Delta)
            assertEquals(0f, motion.dropY.at(motion.endSec), Delta)
            assertEquals(0f, motion.goldWash?.at(motion.endSec) ?: 0f, Delta)
        }
    }

    private companion object {
        const val Delta = 0.0005f
        const val MouthY = 557f
        const val WalletY = 60f
    }
}
