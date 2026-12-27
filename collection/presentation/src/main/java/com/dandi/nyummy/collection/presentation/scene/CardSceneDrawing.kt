package com.dandi.nyummy.collection.presentation.scene

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.dandi.nyummy.collection.presentation.component.coverCrop
import com.dandi.nyummy.common.presentation.designsystem.token.NyummyRewardScenePalette as Palette
import com.dandi.nyummy.common.presentation.reward.scene.CenterX
import com.dandi.nyummy.common.presentation.reward.scene.SceneMetrics
import com.dandi.nyummy.common.presentation.reward.scene.floorPool
import com.dandi.nyummy.common.presentation.reward.scene.floorShadow
import com.dandi.nyummy.common.presentation.reward.scene.glow
import com.dandi.nyummy.common.presentation.reward.scene.lerp
import com.dandi.nyummy.common.presentation.reward.scene.lightMotes
import com.dandi.nyummy.common.presentation.reward.scene.lit
import com.dandi.nyummy.common.presentation.reward.scene.stageBackground
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** 카드 앞면 그림. [focus]는 카드에 맞춰 자를 때 가운데 둘 자리(0..1)다. */
internal class CardArt(val image: ImageBitmap, val focus: Offset)

/** [time]초의 카드 장면(글자와 버튼 빼고)을 그린다. 뒤에서부터 무대, 바닥, 빛 알갱이, 카드 순서다. */
internal fun DrawScope.cardScene(art: CardArt?, metrics: SceneMetrics, time: Float) {
    val dim = CardSceneMotion.StageDim.at(time)
    val centerY = CardCenterY + metrics.slack / 2
    val floorY = centerY + CardFloor
    stageBackground(metrics.left, metrics.width, metrics.height, CenterX, centerY, dim)

    val zoom = CardSceneMotion.Zoom.at(time)
    withTransform({ scale(zoom, zoom, Offset(CenterX, centerY)) }) {
        floorPool(CenterX, floorY + 6f, 250f, 68f, dim)

        val offsetY = CardSceneMotion.OffsetY.at(time)
        val scaleX = CardSceneMotion.ScaleX.at(time)
        val flip = CardSceneMotion.Flip.at(time) * PI.toFloat() / 180f
        val near = (1f - max(0f, -offsetY) / 320f).coerceIn(0f, 1f)
        floorShadow(
            CenterX, floorY + 2f, CardWidth * 0.65f * lerp(1.18f, 1f, near) * max(0.22f, abs(cos(flip))) * scaleX, 18f,
            lerp(0.12f, 0.46f, near * near),
        )
        lightMotes(time - CardSceneMotion.Motes, CenterX, centerY + 30f, maxAlpha = 0.74f, count = 10)
        withTransform({
            translate(CenterX, centerY + offsetY)
            rotate(CardSceneMotion.Rotation.at(time), Offset.Zero)
            scale(scaleX, CardSceneMotion.ScaleY.at(time), Offset.Zero)
        }) {
            card(art, flip, CardSceneMotion.EdgeGlow.at(time), CardSceneMotion.Sheen.at(time))
        }
    }
}

/** 두께가 있는 카드. [flip]이 90도를 넘으면 앞면이 보인다. [sheen]이 0과 1 사이면 앞면을 빛이 쓸고 지나간다. */
private fun DrawScope.card(art: CardArt?, flip: Float, edgeGlow: Float, sheen: Float) {
    val showsFront = cos(flip) < 0f
    val face = max(0.035f, abs(cos(flip)))
    val thickness = abs(sin(flip)) * 9.5f
    glow(
        0f, 0f, CardWidth * 0.88f, CardHeight * 0.72f,
        0f to Palette.LightYellow.lit(edgeGlow * 0.78f),
        0.52f to Palette.LightDeepGold.lit(edgeGlow * 0.36f),
        1f to Palette.LightDeepGold.copy(alpha = 0f),
    )
    val outline = roundRect(inset = 0f, radius = CardRadius)
    withTransform({
        translate(0f, 10f)
        scale(face, 1f, Offset.Zero)
    }) { drawPath(outline, Palette.TextShadow, alpha = 0.36f) }
    if (thickness > 0.8f) {
        withTransform({
            translate(-thickness, 0f)
            scale(face, 1f, Offset.Zero)
        }) { drawPath(outline, vertical(listOf(Palette.CardEdgeTop, Palette.CardEdgeMiddle, Palette.CardEdgeBottom))) }
    }
    withTransform({ scale(face, 1f, Offset.Zero) }) {
        clipPath(outline) {
            if (showsFront) cardFront(art) else cardBack()
            if (sheen > 0f && sheen < 1f) cardSheen(sheen)
        }
        val frame = when {
            showsFront -> Palette.CardFrame
            edgeGlow > 0.1f -> Palette.Amount
            else -> Palette.CardFrameBack.copy(alpha = 0.72f)
        }
        drawPath(roundRect(inset = 1.2f, radius = CardRadius), frame, style = Stroke(if (showsFront) 3.2f else 2.8f))
    }
}

private fun DrawScope.cardFront(art: CardArt?) {
    drawRect(Palette.CardPaper, Offset(-CardWidth / 2, -CardHeight / 2), Size(CardWidth, CardHeight))
    if (art == null) return
    val size = Size(CardWidth - CardPaper * 2, CardHeight - CardPaper * 2)
    val (srcOffset, srcSize) = coverCrop(art.image, size, art.focus.x, art.focus.y)
    clipPath(roundRect(inset = CardPaper, radius = CardRadius - 4f)) {
        drawImage(
            image = art.image,
            srcOffset = srcOffset,
            srcSize = srcSize,
            dstOffset = IntOffset(-size.width.toInt() / 2, -size.height.toInt() / 2),
            dstSize = IntSize(size.width.toInt(), size.height.toInt()),
        )
    }
}

/** 초록 바탕에 가는 크림 테두리와 발자국. */
private fun DrawScope.cardBack() {
    drawRect(vertical(listOf(Palette.CardBackTop, Palette.CardBackBottom)), Offset(-CardWidth / 2, -CardHeight / 2), Size(CardWidth, CardHeight))
    drawPath(roundRect(inset = 12f, radius = CardRadius - 6f), Palette.CardFrameBack, alpha = 0.36f, style = Stroke(2f))
    withTransform({
        translate(0f, 2f)
        scale(CardWidth / 225f, CardWidth / 225f, Offset.Zero)
    }) {
        pawPad(Offset(0f, 13f), 21f, 16.5f, degrees = 0f)
        pawPad(Offset(-23f, -6f), 7.5f, 10.5f, degrees = -19.5f)
        pawPad(Offset(-8f, -17f), 7.8f, 11.2f, degrees = -5.7f)
        pawPad(Offset(8f, -17f), 7.8f, 11.2f, degrees = 5.7f)
        pawPad(Offset(23f, -6f), 7.5f, 10.5f, degrees = 19.5f)
    }
}

private fun DrawScope.pawPad(center: Offset, radiusX: Float, radiusY: Float, degrees: Float) {
    withTransform({ rotate(degrees, center) }) {
        drawOval(Palette.CardPaw, Offset(center.x - radiusX, center.y - radiusY), Size(radiusX * 2, radiusY * 2))
    }
}

private fun DrawScope.cardSheen(sheen: Float) {
    val x = lerp(-CardWidth * 1.1f, CardWidth * 1.1f, sheen)
    drawRect(
        brush = Brush.linearGradient(
            0f to Palette.CardPaper.copy(alpha = 0f),
            0.5f to Palette.CardPaper.copy(alpha = 0.36f),
            1f to Palette.CardPaper.copy(alpha = 0f),
            start = Offset(x - 52f, -CardHeight / 2),
            end = Offset(x + 52f, CardHeight / 2),
        ),
        topLeft = Offset(-CardWidth / 2, -CardHeight / 2),
        size = Size(CardWidth, CardHeight),
    )
}

private fun vertical(colors: List<Color>) = Brush.verticalGradient(colors, startY = -CardHeight / 2, endY = CardHeight / 2)

private fun roundRect(inset: Float, radius: Float) = Path().apply {
    val rect = Rect(-CardWidth / 2 + inset, -CardHeight / 2 + inset, CardWidth / 2 - inset, CardHeight / 2 - inset)
    addRoundRect(RoundRect(rect, CornerRadius(radius)))
}

internal const val CardWidth = 232f
internal const val CardHeight = 348f
private const val CardCenterY = 408f

/** 카드 가운데에서 바닥까지. */
private const val CardFloor = 186f
private const val CardRadius = 20f

/** 그림 둘레에 남기는 크림 종이의 폭. */
private const val CardPaper = 6f
