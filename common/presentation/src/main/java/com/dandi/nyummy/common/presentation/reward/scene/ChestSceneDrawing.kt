package com.dandi.nyummy.common.presentation.reward.scene

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import com.dandi.nyummy.common.presentation.designsystem.token.NyummyRewardScenePalette as Palette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** 닫힌 상자 그림. [bottom]은 그림에서 상자 바닥, [seam]은 뚜껑과 몸통 틈이 있는 높이(0..1)다. */
class ClosedChest(val image: ImageBitmap, val bottom: Float, val seam: Float)

/**
 * 상자 장면의 그림. 상자 그림 열 장은 같은 512×512 칸에 맞춰 그려져 있어 같은 자리에 겹치면 맞아떨어진다.
 *
 * @property hinge 그림에서 뚜껑 경첩이 있는 높이(0..1)
 */
class ChestImages(
    val closed: ClosedChest,
    val bodyFront: ImageBitmap,
    val cavityBack: ImageBitmap,
    val cavityMask: ImageBitmap,
    val lidAjar: ImageBitmap,
    val lidMid: ImageBitmap,
    val lidMidMask: ImageBitmap,
    val lidWide: ImageBitmap,
    val lidWideMask: ImageBitmap,
    val coinsBed: ImageBitmap,
    val coin: ImageBitmap,
    val hinge: Float,
) {
    val bottom: Float get() = closed.bottom
}

/**
 * [time]초의 상자 장면(글자와 버튼 빼고)을 그린다. 뒤에서부터 무대, 바닥, 새어 나오는 빛, 상자 안쪽, 코인 더미, 뚜껑,
 * 빛 알갱이, 상자 안의 코인, 상자 앞면, 밖으로 나온 코인 순서다. [images]를 아직 못 읽었으면 무대만 그린다.
 *
 * @param closed 열리기 전 상자의 자세. 답을 기다리는 장면은 시간표 대신 숨 쉬는 자세를 준다
 * @param rewards 코인 대신 상자에서 솟는 물건. 상자 앞면을 그리기 앞뒤로 한 번씩 부른다. `inside`면 아직 상자 안에 있는 것만 그린다
 */
fun DrawScope.chestScene(
    motion: ChestSceneMotion,
    images: ChestImages?,
    metrics: SceneMetrics,
    time: Float,
    closed: ClosedPose = motion.closedAt(time),
    rewards: (DrawScope.(mouthY: Float, inside: Boolean) -> Unit)? = null,
) {
    val place = motion.placeAt(time)
    val floorY = place.floorY + metrics.slack
    val gold = motion.goldWash?.at(time) ?: 0f
    val dim = motion.stageDim.at(time)
    stageBackground(metrics.left, metrics.width, metrics.height, CenterX, floorY - 112f, dim, gold, middleStop = 0.6f)

    val pivotY = floorY - motion.cameraHeight
    val zoom = motion.zoom.at(time)
    val shake = motion.shake?.at(time) ?: Offset.Zero
    withTransform({
        translate(shake.x, shake.y)
        scale(zoom, zoom, Offset(CenterX, pivotY))
    }) {
        floorPool(CenterX, floorY + 8f, 278f, 84f, dim, gold)
        if (images != null) chestAndRewards(motion, images, metrics, place.size, floorY, time, closed, rewards)
    }

    val amount = motion.amountGlow?.at(time) ?: motion.amount.run { Out.transform(progress(time, start, start + 0.1f)) }
    if (amount > 0f) {
        glow(
            CenterX, motion.amountTop + 42f, 155f, 62f,
            0f to Palette.LightGold.copy(alpha = amount * motion.light.amount),
            1f to Palette.LightDeepGold.copy(alpha = 0f),
        )
    }
}

private fun DrawScope.chestAndRewards(
    motion: ChestSceneMotion,
    images: ChestImages,
    metrics: SceneMetrics,
    size: Float,
    floorY: Float,
    time: Float,
    closed: ClosedPose,
    rewards: (DrawScope.(mouthY: Float, inside: Boolean) -> Unit)?,
) {
    val opened = time >= motion.burst
    val body = if (opened) motion.closedAt(time) else closed
    val drop = body.drop
    val pose = ChestPose(floorY + drop, body.rotation, body.scaleX, body.scaleY)
    val inner = motion.innerGlow.at(time)
    val seam = body.seam

    val near = (1f + drop / 320f).coerceIn(0f, 1f)
    floorShadow(
        CenterX, floorY + 4f, size * 0.78f * lerp(1.22f, 1f, near) * pose.scaleX * 0.62f, 24f * lerp(1.18f, 1f, near) * 0.85f,
        lerp(0.12f, 0.5f, near * near),
    )
    val floorGold = if (opened) inner * motion.light.floorOpened else seam * motion.light.floorClosed
    glow(
        CenterX, floorY + 8f, size * motion.light.floorWidth, motion.light.floorHeight,
        0f to Palette.LightYellow.lit(floorGold * 0.48f),
        0.45f to Palette.LightDeepGold.lit(floorGold * 0.2f),
        1f to Palette.LightDeepGold.copy(alpha = 0f),
    )

    if (!opened) {
        closedChest(images.closed, size, pose, seam)
        return
    }
    val mouthY = pose.bottomY - size * 0.34f
    mouthLight(motion, mouthY, motion.coneGlow.at(time))
    openChest(motion, images, pose, inner, time)
    lightMotes(time - motion.ajarEnd, CenterX, mouthY - 16f, motion.light.motes, motes = motion.motes)

    // 막 솟은 코인은 상자 앞면 뒤에, 그 뒤로는 모두 앞에 그린다. 작은(먼) 코인부터 그린다.
    val coins = motion.coins.sortedBy { it.size }.mapNotNull { motion.coinPose(it, time, mouthY, metrics.walletY) }
    val (inside, outside) = coins.partition { time < motion.burst + 0.17f && it.y > mouthY - 18f }
    inside.forEach { coin(images.coin, it) }
    rewards?.invoke(this, mouthY, true)
    withChest(pose) {
        val top = -size * images.bottom
        sprite(images.bodyFront, -size / 2, top, size, size)
        glow(
            0f, top + size * 0.64f, size * 0.35f, size * 0.065f,
            0f to Palette.LightCream.lit(inner * 0.3f),
            1f to Palette.LightDeepGold.copy(alpha = 0f),
        )
    }
    outside.forEach { coin(images.coin, it) }
    rewards?.invoke(this, mouthY, false)
}

/** 상자의 자세. 바닥 가운데([x], [bottomY])를 붙들고 기울고 눌린다. */
class ChestPose(val bottomY: Float, val rotation: Float, val scaleX: Float = 1f, val scaleY: Float = 1f, val x: Float = CenterX)

private inline fun DrawScope.withChest(pose: ChestPose, draw: DrawScope.() -> Unit) {
    withTransform({
        translate(pose.x, pose.bottomY)
        rotate(pose.rotation, Offset.Zero)
        scale(pose.scaleX, pose.scaleY, Offset.Zero)
    }) { draw() }
}

/** 닫힌 상자. [seam]이 클수록 뚜껑 틈으로 빛이 새어 나온다. */
fun DrawScope.closedChest(chest: ClosedChest, size: Float, pose: ChestPose, seam: Float, alpha: Float = 1f) = withChest(pose) {
    val top = -size * chest.bottom
    sprite(chest.image, -size / 2, top, size, size, alpha)
    if (seam <= 0f) return@withChest
    val y = top + size * chest.seam
    for (side in Sides) {
        glow(
            side * size * 0.245f, y, size * 0.2f, size * 0.072f,
            0f to Palette.LightCream.lit(seam * 0.96f),
            0.32f to Palette.LightSeam.lit(seam * 0.8f),
            0.68f to Palette.LightAmber.lit(seam * 0.3f),
            1f to Palette.LightAmber.copy(alpha = 0f),
            blendMode = BlendMode.SrcOver,
        )
    }
    for (side in Sides) {
        seamLine(Palette.LightSeam.lit(seam * 0.96f), side, size * 0.38f, size * 0.115f, y, max(3.6f, size * 0.025f * seam))
    }
    for (side in Sides) {
        seamLine(Palette.LightWhite.lit(seam * 0.98f), side, size * 0.37f, size * 0.12f, y, max(1.8f, size * 0.011f * seam))
    }
}

private fun DrawScope.seamLine(color: Color, side: Float, outer: Float, inner: Float, y: Float, width: Float) =
    drawLine(color, Offset(side * outer, y - 1f), Offset(side * inner, y + 2f), width, StrokeCap.Round)

/** 상자 입구에서 위로 번지는 빛. */
private fun DrawScope.mouthLight(motion: ChestSceneMotion, mouthY: Float, strength: Float) {
    glow(
        CenterX, mouthY - 125f, motion.chestSize * motion.light.coneWidth, motion.light.coneHeight,
        0f to Palette.LightYellow.lit(strength * 0.38f),
        0.45f to Palette.LightDeepGold.lit(strength * 0.16f),
        1f to Palette.LightDeepGold.copy(alpha = 0f),
    )
    if (!motion.light.mouthFlash) return
    glow(
        CenterX, mouthY - 40f, motion.chestSize * 0.7f, 128f,
        0f to Palette.LightWhite.lit(strength * 0.66f),
        0.5f to Palette.LightGold.lit(strength * 0.26f),
        1f to Palette.LightDeepGold.copy(alpha = 0f),
    )
}

/** 열린 상자의 안쪽 벽, 코인 더미, 뚜껑. 뚜껑은 경첩을 붙들고 늘었다 줄어 몸통에서 떨어지지 않는다. */
private fun DrawScope.openChest(motion: ChestSceneMotion, images: ChestImages, pose: ChestPose, inner: Float, time: Float) = withChest(pose) {
    val size = motion.chestSize
    val left = -size / 2
    val top = -size * images.bottom
    sprite(images.cavityBack, left, top, size, size)
    maskedGlow(images.cavityMask, left, top, size, inner, focusY = 316f)

    val bed = motion.coinsBed.at(time)
    if (bed > 0f) {
        layer(Rect(left, top, left + size, top + size), alpha = bed) {
            sprite(images.coinsBed, left, top, size, size)
        }
        glow(
            0f, top + size * 0.6f, size * 0.3f, size * 0.13f,
            0f to Palette.LightCream.lit(inner * 0.42f * bed),
            0.55f to Palette.LightGold.lit(inner * 0.18f * bed),
            1f to Palette.LightDeepGold.copy(alpha = 0f),
        )
    }

    val stretch = when {
        time < motion.ajarEnd -> motion.lidAjar
        time < motion.midEnd -> motion.lidMid
        else -> motion.lidWide
    }.at(time)
    withTransform({ scale(1f, stretch, Offset(0f, top + size * images.hinge)) }) {
        when {
            time < motion.ajarEnd -> sprite(images.lidAjar, left, top, size, size)
            time < motion.midEnd -> {
                sprite(images.lidMid, left, top, size, size)
                maskedGlow(images.lidMidMask, left, top, size, inner * 0.85f, focusY = 290f)
            }
            else -> {
                sprite(images.lidWide, left, top, size, size)
                maskedGlow(images.lidWideMask, left, top, size, inner * 0.9f, focusY = 265f)
            }
        }
    }
}

/** [mask] 모양 안에만 번지는 금빛. [focusY]는 512×512 그림에서 가장 밝은 높이다. */
private fun DrawScope.maskedGlow(mask: ImageBitmap, left: Float, top: Float, size: Float, strength: Float, focusY: Float) {
    val unit = size / mask.height
    layer(Rect(left, top, left + size, top + size)) {
        sprite(mask, left, top, size, size)
        drawRect(
            brush = Brush.radialGradient(
                0.06f to Palette.LightWhite.lit(strength * 1.08f),
                0.4f to Palette.LightGold.lit(strength * 0.92f),
                0.78f to Palette.LightAmber.lit(strength * 0.68f),
                1f to Palette.LightBrown.lit(strength * 0.32f),
                center = Offset(left + size / 2, top + (focusY - 16f) * unit),
                radius = 225f * unit,
            ),
            topLeft = Offset(left, top),
            size = Size(size, size),
            blendMode = BlendMode.SrcIn,
        )
    }
}

fun CameraShake.at(time: Float): Offset {
    val u = (time - start) / duration
    if (u < 0f || u >= 1f) return Offset.Zero
    val fade = (1f - u) * (1f - u)
    val angle = u * PI.toFloat()
    return Offset(sin(angle * freqX) * ampX * fade, cos(angle * freqY) * ampY * fade)
}

private val Sides = floatArrayOf(-1f, 1f)
