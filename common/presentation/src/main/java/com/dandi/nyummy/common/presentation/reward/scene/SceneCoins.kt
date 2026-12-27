package com.dandi.nyummy.common.presentation.reward.scene

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import com.dandi.nyummy.common.presentation.designsystem.token.NyummyRewardScenePalette as Palette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** 어느 순간의 코인 하나. [rotation]과 [flip]은 라디안이고, [flip]은 세로축으로 뒤집힌 각도다. */
internal class CoinPose(
    val x: Float,
    val y: Float,
    val size: Float,
    val rotation: Float,
    val flip: Float,
    val stretchX: Float = 1f,
    val stretchY: Float = 1f,
    val alpha: Float = 1f,
)

private fun ChestSceneMotion.landingOf(coin: SceneCoin): Float =
    launch + coin.launchOffset + flight + coin.streamOrder * streamStagger

/** 코인이 보유 코인에 닿는 시각. */
private fun ChestSceneMotion.arrivalOf(coin: SceneCoin): Float = landingOf(coin) + stream

/** [time]초의 [coin]. 아직 솟지 않았거나 이미 보유 코인에 닿았으면 null이다. */
internal fun ChestSceneMotion.coinPose(coin: SceneCoin, time: Float, mouthY: Float, walletY: Float): CoinPose? {
    val start = launch + coin.launchOffset
    val landing = landingOf(coin)
    return when {
        time < start -> null
        time < landing -> flying(coin, progress(time, start, landing), mouthY + 42f)
        time < arrivalOf(coin) -> {
            val u = In.transform(progress(time, landing, landing + stream))
            if (coinTarget == null) coin.streaming(u, walletY) else coin.merging(u, coinTarget, coinFallSpin)
        }
        else -> null
    }
}

/** 상자에서 솟아 꼭대기를 지나 떨어지기 시작할 때까지. */
private fun ChestSceneMotion.flying(coin: SceneCoin, u: Float, startY: Float): CoinPose = with(coin) {
    val rise = (u / coinPeak).coerceAtMost(1f)
    val fall = progress(u, coinPeak, 1f)
    val speed = (1f - rise) * (1f - rise)
    CoinPose(
        x = lerp(CenterX + startDx, apexX, Out.transform((u / 0.72f).coerceAtMost(1f))) + driftX * fall,
        y = apexY + (startY - apexY) * speed + fallDy * fall * fall,
        size = lerp(min(40f, size * 0.52f), size, ExpoOut.transform(rise)),
        rotation = lerp(rotation * 1.65f, rotation, rise) + 0.14f * fall * coinFallSpin,
        flip = (flips * Out.transform((u / coinSpinEnd).coerceAtMost(1f)) + 0.22f * fall * coinFallSpin) * FullTurn,
        stretchX = 1f - 0.06f * speed,
        stretchY = 1f + 0.15f * speed,
    )
}

/** 떨어지던 자리에서 왼쪽 위 보유 코인으로 휘어 들어간다. */
private fun SceneCoin.streaming(u: Float, walletY: Float) = CoinPose(
    x = bezier(apexX + driftX, 55f, 31f, WalletX, u),
    y = bezier(apexY + fallDy, 286f, 114f, walletY, u),
    size = lerp(size, 20f, u),
    rotation = rotation + 0.14f + u * 2.4f,
    flip = (flips + 0.22f + u * 1.45f) * FullTurn,
    alpha = 1f - progress(u, 0.88f, 1f),
)

/** 떨어지던 자리에서 받은 수가 나타날 [target]으로 모여 사라진다. */
private fun SceneCoin.merging(u: Float, target: Offset, fallSpin: Float) = CoinPose(
    x = lerp(apexX + driftX, target.x, u),
    y = lerp(apexY + fallDy, target.y, u),
    size = lerp(size, 20f, u),
    rotation = rotation + 0.14f * fallSpin + u * 2f,
    flip = (flips + 0.22f * fallSpin + u * 1.1f) * FullTurn,
    alpha = 1f - progress(u, 0.58f, 1f),
)

private fun bezier(p0: Float, p1: Float, p2: Float, p3: Float, u: Float): Float {
    val v = 1f - u
    return v * v * v * p0 + 3f * v * v * u * p1 + 3f * v * u * u * p2 + u * u * u * p3
}

/** [time]초에 보일 보유 코인. 코인이 닿을 때마다 [from]에서 [to]로 고르게 오른다. */
fun ChestSceneMotion.balanceAt(time: Float, from: Long, to: Long): Long =
    from + (to - from) * coins.count { time >= arrivalOf(it) } / coins.size

/** 코인이 닿을 때마다 보유 코인이 잠깐 커지는 배율. 마지막 코인은 더 크게 튄다. */
fun ChestSceneMotion.walletScaleAt(time: Float): Float = 1f + coins.maxOf { coin ->
    val u = (time - arrivalOf(coin)) / 0.12f
    val pop = if (u < 0f || u >= 1f) 0f else if (u < 0.38f) u / 0.38f else 1f - (u - 0.38f) / 0.62f
    pop * if (coin.streamOrder == coins.lastIndex) 0.18f else 0.1f
}

/** 옆면 두께가 있는 코인. 얇게 돌아설수록 옆면이 드러나고 앞면에 빛이 스친다. */
internal fun DrawScope.coin(image: ImageBitmap, pose: CoinPose) {
    val r = pose.size / 2
    val face = max(0.05f, abs(cos(pose.flip)))
    val thickness = abs(sin(pose.flip)) * max(4.5f, pose.size * 0.125f)
    val side = if (cos(pose.flip) * sin(pose.flip) >= 0f) thickness else -thickness
    withTransform({
        translate(pose.x, pose.y)
        rotate(pose.rotation * 180f / PI.toFloat(), Offset.Zero)
        scale(pose.stretchX, pose.stretchY, Offset.Zero)
    }) {
        if (thickness > 0.6f) coinRim(r * 0.94f * face, r * 0.94f, side, pose)
        withTransform({
            translate(-r * face, -r)
            scale(pose.size * face / image.width, pose.size / image.height, Offset.Zero)
        }) { drawImage(image, alpha = pose.alpha) }
        if (face < 0.88f) {
            withTransform({ scale(face, 1f, Offset.Zero) }) {
                val x = lerp(-r, r, face)
                val shine = Palette.LightWhite.copy(alpha = (1f - face) * 0.42f * pose.alpha)
                drawCircle(
                    brush = Brush.linearGradient(
                        0f to shine.copy(alpha = 0f), 0.5f to shine, 1f to shine.copy(alpha = 0f),
                        start = Offset(x - r * 0.35f, -r),
                        end = Offset(x + r * 0.35f, r),
                    ),
                    radius = r * 0.91f,
                    center = Offset.Zero,
                )
            }
        }
    }
}

private fun DrawScope.coinRim(rx: Float, ry: Float, side: Float, pose: CoinPose) {
    val far = if (side > 0f) -90f else 90f
    val path = Path().apply {
        arcTo(Rect(Offset(side - rx, -ry), Size(rx * 2, ry * 2)), far, 180f, forceMoveTo = true)
        arcTo(Rect(Offset(-rx, -ry), Size(rx * 2, ry * 2)), far + 180f, -180f, forceMoveTo = false)
        close()
    }
    val brush = Brush.verticalGradient(
        0f to Palette.CoinRimDark,
        0.22f to Palette.CoinRimGold,
        0.45f to Palette.CoinRimLight,
        0.68f to Palette.CoinRimShade,
        1f to Palette.CoinRimBottom,
        startY = -pose.size / 2,
        endY = pose.size / 2,
    )
    drawPath(path, brush, alpha = pose.alpha)
    drawPath(path, Palette.CoinRimBottom, alpha = pose.alpha, style = Stroke(max(1.2f, pose.size * 0.022f)))
}

private const val FullTurn = 2f * PI.toFloat()
