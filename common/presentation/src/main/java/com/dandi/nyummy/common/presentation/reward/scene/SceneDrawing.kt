package com.dandi.nyummy.common.presentation.reward.scene

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import com.dandi.nyummy.common.presentation.designsystem.token.NyummyRewardScenePalette as Palette

/*
 * 상자 장면과 카드 장면이 함께 쓰는 그리기. 좌표는 모두 390×844 화면의 pt다([SceneMetrics.draw]가 화면 크기로 바꾼다).
 */

/** 가운데에서 옅어지는 타원 빛이나 그림자. [stops]의 마지막은 투명해야 가장자리가 보이지 않는다. */
fun DrawScope.glow(
    x: Float,
    y: Float,
    radiusX: Float,
    radiusY: Float,
    vararg stops: Pair<Float, Color>,
    blendMode: BlendMode = BlendMode.Screen,
) {
    withTransform({
        translate(x, y)
        scale(1f, radiusY / radiusX, Offset.Zero)
    }) {
        drawRect(
            brush = Brush.radialGradient(*stops, center = Offset.Zero, radius = radiusX),
            topLeft = Offset(-radiusX, -radiusX),
            size = Size(radiusX * 2, radiusX * 2),
            blendMode = blendMode,
        )
    }
}

/** 그림 전체를 [left], [top]에서 [width] × [height] 칸에 맞춰 그린다. */
fun DrawScope.sprite(image: ImageBitmap, left: Float, top: Float, width: Float, height: Float, alpha: Float = 1f) {
    withTransform({
        translate(left, top)
        scale(width / image.width, height / image.height, Offset.Zero)
    }) {
        drawImage(image, alpha = alpha)
    }
}

/** 무대 바탕. [gold]만큼 금빛으로 물든다. 화면 전체([width] × [height])를 채운다. */
fun DrawScope.stageBackground(
    left: Float,
    width: Float,
    height: Float,
    centerX: Float,
    centerY: Float,
    dim: Float,
    gold: Float = 0f,
    middleStop: Float = 0.5f,
    alpha: Float = 1f,
) {
    val center = mix(Palette.StageCenter.dimmed(dim), Palette.StageGoldCenter, gold)
    val edge = mix(Palette.StageEdge.dimmed(dim), Palette.StageGoldEdge, gold)
    drawRect(
        brush = Brush.radialGradient(
            StageInnerRadius / StageRadius to center,
            middleStop to mix(center, edge, 0.5f),
            1f to edge,
            center = Offset(centerX, centerY),
            radius = StageRadius,
        ),
        topLeft = Offset(left, 0f),
        size = Size(width, height),
        alpha = alpha,
    )
}

/** 바닥에 고인 빛. */
fun DrawScope.floorPool(x: Float, y: Float, radiusX: Float, radiusY: Float, dim: Float, gold: Float = 0f) {
    val strength = dim.coerceAtMost(1.1f)
    glow(
        x, y, radiusX, radiusY,
        0f to mix(Palette.PoolCenter, Palette.PoolGoldCenter, gold).copy(alpha = 0.33f * strength),
        0.45f to mix(Palette.PoolMiddle, Palette.PoolGoldMiddle, gold).copy(alpha = 0.15f * strength),
        0.78f to Palette.PoolOuter.copy(alpha = 0.04f),
        1f to Palette.PoolEdge.copy(alpha = 0f),
        blendMode = BlendMode.SrcOver,
    )
}

/** 바닥 그림자. */
fun DrawScope.floorShadow(x: Float, y: Float, radiusX: Float, radiusY: Float, alpha: Float) {
    glow(
        x, y, radiusX, radiusY,
        0f to Palette.Shadow.copy(alpha = alpha),
        0.6f to Palette.Shadow.copy(alpha = alpha * 0.7f),
        1f to Palette.Shadow.copy(alpha = 0f),
        blendMode = BlendMode.SrcOver,
    )
}

/** 빛 알갱이 하나. 상자 입구에서 [x]만큼 떨어진 곳에서 [dx], [dy]만큼 움직인다. */
class Mote(val x: Float, val dx: Float, val dy: Float, val radius: Float, val delay: Float, val duration: Float)

internal val BundleMotes = listOf(
    Mote(-58f, -28f, -162f, 3f, 0f, 0.72f),
    Mote(-32f, -14f, -206f, 4.4f, 0.02f, 0.76f),
    Mote(-12f, -20f, -144f, 2.5f, 0.05f, 0.64f),
    Mote(8f, 12f, -222f, 4.8f, 0.01f, 0.78f),
    Mote(28f, 20f, -172f, 3.4f, 0.04f, 0.7f),
    Mote(50f, 32f, -194f, 3.9f, 0.03f, 0.74f),
    Mote(64f, 20f, -136f, 2.3f, 0.07f, 0.62f),
    Mote(-46f, -34f, -128f, 2.2f, 0.08f, 0.6f),
    Mote(-4f, -8f, -182f, 3.5f, 0.06f, 0.7f),
    Mote(18f, 26f, -152f, 2.7f, 0.08f, 0.64f),
    Mote(38f, 14f, -202f, 4.2f, 0.04f, 0.74f),
    Mote(-24f, -10f, -168f, 3.1f, 0.09f, 0.64f),
)

/** 식사와 우편함의 상자에서 떠오르는 빛 알갱이. 도감 상자보다 조금 작고 낮게 뜬다. */
val MailboxMotes = listOf(
    Mote(-56f, -26f, -150f, 2.8f, 0f, 0.68f),
    Mote(-30f, -14f, -195f, 4.2f, 0.02f, 0.72f),
    Mote(-10f, -18f, -138f, 2.4f, 0.05f, 0.6f),
    Mote(10f, 12f, -210f, 4.6f, 0.01f, 0.74f),
    Mote(28f, 18f, -162f, 3.2f, 0.04f, 0.66f),
    Mote(48f, 28f, -184f, 3.6f, 0.03f, 0.7f),
    Mote(60f, 18f, -130f, 2.2f, 0.06f, 0.58f),
    Mote(-44f, -30f, -120f, 2.1f, 0.07f, 0.56f),
    Mote(-4f, -6f, -175f, 3.3f, 0.05f, 0.66f),
    Mote(20f, 22f, -145f, 2.6f, 0.07f, 0.6f),
)

/** [x], [y]에서 떠올라 사라지는 빛 알갱이. [elapsed]는 떠오르기 시작한 뒤 지난 시간이다. */
fun DrawScope.lightMotes(elapsed: Float, x: Float, y: Float, maxAlpha: Float, count: Int = Int.MAX_VALUE, motes: List<Mote> = BundleMotes) {
    for (mote in motes.take(count)) {
        val u = (elapsed - mote.delay) / mote.duration
        if (u <= 0f || u >= 1f) continue
        val moved = Out.transform(u)
        val alpha = progress(u, 0f, 0.14f) * (1f - In.transform(progress(u, 0.35f, 1f))) * maxAlpha
        glow(
            x + mote.x + mote.dx * moved, y + mote.dy * moved, mote.radius * 2.2f, mote.radius * 2.2f,
            0f to Palette.LightWhite.copy(alpha = alpha),
            0.45f to Palette.LightGold.copy(alpha = alpha * 0.52f),
            1f to Palette.LightDeepGold.copy(alpha = 0f),
        )
    }
}

/** [draw]를 따로 그린 뒤 [alpha]로 한 번에 얹는다. */
internal inline fun DrawScope.layer(bounds: Rect, alpha: Float = 1f, draw: DrawScope.() -> Unit) {
    drawIntoCanvas { it.saveLayer(bounds, Paint().apply { this.alpha = alpha }) }
    draw()
    drawIntoCanvas { it.restore() }
}

/** 빛의 세기가 1을 넘어도 되게 알파를 0..1로 자른다. */
fun Color.lit(alpha: Float): Color = copy(alpha = alpha.coerceIn(0f, 1f))

/** 두 색을 RGB 값 그대로 섞는다. Compose의 `lerp(Color)`는 다른 색 공간에서 섞어 기준 영상과 색이 달라진다. */
internal fun mix(from: Color, to: Color, amount: Float): Color = Color(
    red = lerp(from.red, to.red, amount),
    green = lerp(from.green, to.green, amount),
    blue = lerp(from.blue, to.blue, amount),
)

private fun Color.dimmed(amount: Float): Color = Color(
    red = (red * amount).coerceAtMost(1f),
    green = (green * amount).coerceAtMost(1f),
    blue = (blue * amount).coerceAtMost(1f),
)

private const val StageInnerRadius = 20f
private const val StageRadius = 590f
