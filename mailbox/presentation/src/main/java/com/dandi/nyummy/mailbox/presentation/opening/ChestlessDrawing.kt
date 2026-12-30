package com.dandi.nyummy.mailbox.presentation.opening

import androidx.compose.ui.graphics.drawscope.DrawScope
import com.dandi.nyummy.common.presentation.designsystem.token.NyummyRewardScenePalette as Palette
import com.dandi.nyummy.common.presentation.reward.scene.CenterX
import com.dandi.nyummy.common.presentation.reward.scene.Key
import com.dandi.nyummy.common.presentation.reward.scene.MailboxMotes
import com.dandi.nyummy.common.presentation.reward.scene.Out
import com.dandi.nyummy.common.presentation.reward.scene.SceneMetrics
import com.dandi.nyummy.common.presentation.reward.scene.glow
import com.dandi.nyummy.common.presentation.reward.scene.lerp
import com.dandi.nyummy.common.presentation.reward.scene.lightMotes
import com.dandi.nyummy.common.presentation.reward.scene.progress
import com.dandi.nyummy.common.presentation.reward.scene.stageBackground
import com.dandi.nyummy.common.presentation.reward.scene.track
import kotlin.math.PI
import kotlin.math.sin

/** 상자가 없는 무대. */
internal fun DrawScope.chestlessStage(metrics: SceneMetrics) {
    stageBackground(metrics.left, metrics.width, metrics.height, CenterX, LightY + metrics.slack / 2, dim = 1f)
}

/** 답을 기다리는 동안 가운데에서 숨 쉬는 빛과 천천히 떠오르는 알갱이 넷. [time]은 장면이 시작된 뒤, [strength]는 빛이 꺼져 가는 정도다. */
internal fun DrawScope.waitingLight(metrics: SceneMetrics, time: Float, strength: Float = 1f) {
    val visible = Out.transform(progress(time, 0f, FadeInSec)) * strength
    if (visible <= 0f) return
    val waited = (time - FadeInSec).coerceAtLeast(0f)
    val breath = breathing(waited, WaitPeriod)
    val y = LightY + metrics.slack / 2
    val outer = lerp(126f, 162f, breath)
    val outerAlpha = lerp(0.16f, 0.34f, breath) * visible
    glow(
        CenterX, y, outer, outer,
        0f to Palette.LightYellow.copy(alpha = outerAlpha),
        0.48f to Palette.LightDeepGold.copy(alpha = outerAlpha * 0.42f),
        1f to Palette.LightDeepGold.copy(alpha = 0f),
    )
    core(y, lerp(34f, 52f, breath), lerp(0.22f, 0.48f, breath) * visible)
    WaitMotes.forEachIndexed { index, mote ->
        val u = ((waited + index * 0.55f) % MotePeriod) / MotePeriod
        val turn = u * PI.toFloat()
        val alpha = sin(turn) * 0.38f * visible
        glow(
            CenterX + mote.x + sin(turn * 2 + index) * 5f, y + 18f - u * 58f, mote.radius * 2.2f, mote.radius * 2.2f,
            0f to Palette.LightWhite.copy(alpha = alpha),
            0.5f to Palette.LightGold.copy(alpha = alpha * 0.45f),
            1f to Palette.LightDeepGold.copy(alpha = 0f),
        )
    }
}

/** 답이 온 뒤 물건 뒤에서 번지는 빛과 알갱이. 기다리던 빛([hasWaited])이 있으면 그 밝기에서 이어진다. */
internal fun DrawScope.answerLight(metrics: SceneMetrics, time: Float, hasWaited: Boolean) {
    val since = time - ChestlessAnswer
    if (since < 0f) return
    val shift = metrics.slack / 2
    val bloom = (if (hasWaited) BloomAfterWait else Bloom).at(since)
    glow(
        CenterX, 386f + shift, 175f, 175f,
        0f to Palette.LightYellow.copy(alpha = bloom * 0.42f),
        0.52f to Palette.LightDeepGold.copy(alpha = bloom * 0.16f),
        1f to Palette.LightDeepGold.copy(alpha = 0f),
    )
    val fade = Out.transform(progress(since, 0f, 0.2f))
    if (hasWaited && fade < 1f) core(LightY + shift, lerp(48f, 86f, fade), (1f - fade) * 0.42f)
    lightMotes(since - 0.08f, CenterX, 420f + shift, maxAlpha = 0.72f, count = 8, motes = MailboxMotes)
}

private fun DrawScope.core(y: Float, radius: Float, alpha: Float) = glow(
    CenterX, y, radius, radius,
    0f to Palette.LightCream.copy(alpha = alpha),
    0.55f to Palette.LightYellow.copy(alpha = alpha * 0.36f),
    1f to Palette.LightDeepGold.copy(alpha = 0f),
)

private class WaitMote(val x: Float, val radius: Float)

private val WaitMotes = listOf(WaitMote(-36f, 2.2f), WaitMote(26f, 3f), WaitMote(-12f, 2.4f), WaitMote(42f, 2.8f))
private val Bloom = track(Key(0f, 0f, Out), Key(0.18f, 0.85f, Out), Key(0.7f, 0.32f))
private val BloomAfterWait = track(Key(0f, 0.45f, Out), Key(0.18f, 0.85f, Out), Key(0.7f, 0.32f))
private const val LightY = 396f
private const val FadeInSec = 0.16f
private const val WaitPeriod = 1.4f
private const val MotePeriod = 2.2f
