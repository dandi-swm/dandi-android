package com.dandi.nyummy.mailbox.presentation.opening

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.toBitmap
import com.dandi.nyummy.common.presentation.designsystem.token.NyummyRewardScenePalette as Palette
import com.dandi.nyummy.common.presentation.reward.scene.CenterX
import com.dandi.nyummy.common.presentation.reward.scene.ClosedChest
import com.dandi.nyummy.common.presentation.reward.scene.ExpoOut
import com.dandi.nyummy.common.presentation.reward.scene.Out
import com.dandi.nyummy.common.presentation.reward.scene.SceneClock
import com.dandi.nyummy.common.presentation.reward.scene.glow
import com.dandi.nyummy.common.presentation.reward.scene.lerp
import com.dandi.nyummy.common.presentation.reward.scene.progress
import com.dandi.nyummy.common.presentation.reward.scene.sprite
import com.dandi.nyummy.mailbox.presentation.list.BoxRewardUiModel
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** 한 칸에 놓는 것. 칸보다 많으면 마지막 칸은 [More]다. */
internal sealed interface SlotContent {
    data object Coin : SlotContent
    class Item(val image: ItemImage) : SlotContent
    data object More : SlotContent
}

/**
 * 서버에서 받는 아이템 그림. 받기 전에는 대체 그림을 놓는다([drawSlot]).
 *
 * @property shown 대체 그림에서 받은 그림으로 바뀐 정도(0..1)
 */
@Stable
internal class ItemImage(val url: String) {
    var bitmap by mutableStateOf<ImageBitmap?>(null)
    var shown by mutableFloatStateOf(0f)
}

/** [images]를 한꺼번에 받는다. 모두 끝나거나 [MaxImageWaitMillis]가 지나면 true다. 그 뒤에도 받기는 이어 간다. */
@Composable
internal fun rememberImagesReady(images: List<ItemImage>, sizePx: Int): Boolean {
    val context = LocalContext.current
    var isReady by remember(images) { mutableStateOf(images.isEmpty()) }
    LaunchedEffect(images) {
        val loads = images.map { image ->
            launch { image.bitmap = loadItem(context, image.url, sizePx) }
        }
        launch {
            loads.forEach { it.join() }
            isReady = true
        }
        delay(MaxImageWaitMillis)
        isReady = true
    }
    return isReady
}

/** 그림이 늦게 오면 물건이 자리에 앉은 뒤에 부드럽게 바꿔 끼운다. 날아가는 도중에는 바꾸지 않는다. */
@Composable
internal fun SwapLateImage(image: ItemImage, clock: SceneClock, launchAt: Float, landing: Float) {
    LaunchedEffect(image, clock, landing) {
        snapshotFlow { image.bitmap }.filterNotNull().first()
        if (clock.isReleased && clock.time >= launchAt) {
            snapshotFlow { clock.isFinished || clock.time >= landing }.first { it }
            Animatable(0f).animateTo(1f, tween(SwapMillis)) { image.shown = value }
        }
        image.shown = 1f
    }
}

private suspend fun loadItem(context: Context, url: String, sizePx: Int): ImageBitmap? {
    if (url.isEmpty()) return null
    val request = ImageRequest.Builder(context).data(url).size(sizePx).build()
    val result = SingletonImageLoader.get(context).execute(request) as? SuccessResult ?: return null
    return result.image.toBitmap().apply { prepareToDraw() }.asImageBitmap()
}

/** 어느 순간의 물건 하나. [rise]는 솟은 정도(0..1)다. */
internal class SlotPose(val x: Float, val y: Float, val scale: Float, val rotation: Float, val glow: Float, val rise: Float)

/** [time]초의 [slot]. 아직 솟지 않았으면 null이다. [mouthY]는 상자 입구 높이고, 상자가 없으면 null이다. */
internal fun RewardFlight.poseOf(slot: RewardSlot, time: Float, mouthY: Float?): SlotPose? {
    val start = launch + slot.delay
    if (time < start) return null
    val landing = landingOf(slot)
    val u = progress(time, start, landing)
    val eased = Out.transform(u)
    val side = slot.x - CenterX
    return SlotPose(
        x = CenterX + side * lerp(spread, 1f, ExpoOut.transform(u)),
        y = lerp((mouthY ?: slot.y) + rise, slot.y, eased) - sin(u * PI.toFloat()) * lift,
        scale = if (u < 0.72f) lerp(startScale, 1.08f, Out.transform(u / 0.72f)) else lerp(1.08f, 1f, Out.transform((u - 0.72f) / 0.28f)),
        rotation = (if (side < 0f) -tilt else if (side > 0f) tilt else centerTilt) * (1f - eased),
        glow = if (u < 0.7f) airGlow else lerp(landGlow, restGlow, progress(time, landing, landing + 0.35f)),
        rise = u,
    )
}

/** 막 솟아 아직 상자 안에 있는지. 상자 앞면 뒤에 그린다. */
internal fun SlotPose.isInside(mouthY: Float): Boolean = rise < 0.24f && y > mouthY - 18f

/** 물건 하나와 뒤의 옅은 빛. "+N" 칸은 빛만 그리고 글자는 화면이 따로 얹는다. */
internal fun DrawScope.drawSlot(content: SlotContent, size: Float, pose: SlotPose, alpha: Float, coin: ImageBitmap?, standIn: ClosedChest?) {
    withTransform({
        translate(pose.x, pose.y)
        rotate(pose.rotation * 180f / PI.toFloat(), Offset.Zero)
        scale(pose.scale, pose.scale, Offset.Zero)
    }) {
        glow(
            0f, 0f, size * 0.72f, size * 0.72f,
            0f to Palette.LightYellow.copy(alpha = pose.glow * 0.38f * alpha),
            0.55f to Palette.LightDeepGold.copy(alpha = pose.glow * 0.14f * alpha),
            1f to Palette.LightDeepGold.copy(alpha = 0f),
        )
        when (content) {
            SlotContent.Coin -> coin?.let { fitted(it, size, alpha) }
            is SlotContent.Item -> {
                val shown = content.image.shown
                if (shown < 1f) standIn?.let { standIn(it, size, alpha * (1f - shown)) }
                content.image.bitmap?.takeIf { shown > 0f }?.let { item(it, size, alpha * shown) }
            }
            SlotContent.More -> Unit
        }
    }
}

/** 그림을 받지 못한 칸에 놓는 대체 그림. 닫힌 상자를 작게 놓는다. 바꾸려면 여기만 고친다. */
private fun DrawScope.standIn(chest: ClosedChest, size: Float, alpha: Float) {
    val side = size * StandInScale
    sprite(chest.image, -side / 2, -side * StandInCenter, side, side, alpha)
}

private fun DrawScope.item(image: ImageBitmap, size: Float, alpha: Float) {
    if (image.width < image.height * RoomMaxAspect) roomCard(image, size, alpha) else fitted(image, size, alpha)
}

private fun DrawScope.fitted(image: ImageBitmap, size: Float, alpha: Float) {
    val scale = min(size / image.width, size / image.height)
    val width = image.width * scale
    val height = image.height * scale
    sprite(image, -width / 2, -height / 2, width, height, alpha)
}

/** 세로로 긴 방 배경은 가운데를 잘라 크림 테두리 카드에 담는다. 그대로 줄이면 너무 가늘다. */
private fun DrawScope.roomCard(image: ImageBitmap, size: Float, alpha: Float) {
    val width = size * 0.76f
    val card = RoundRect(Rect(-width / 2, -size / 2, width / 2, size / 2), CornerRadius(CardCorner))
    drawRoundRect(
        Palette.TextShadow.copy(alpha = 0.38f * alpha), Offset(card.left, card.top + 4f), Size(width, size), CornerRadius(CardCorner),
    )
    clipPath(Path().apply { addRoundRect(card) }) {
        val scale = max(width / image.width, size / image.height)
        sprite(image, -image.width * scale / 2, -image.height * scale / 2, image.width * scale, image.height * scale, alpha)
    }
    drawRoundRect(
        Palette.RoomCardRim.copy(alpha = alpha), Offset(card.left + CardRim / 2, card.top + CardRim / 2),
        Size(width - CardRim, size - CardRim), CornerRadius(CardCorner), style = Stroke(CardRim),
    )
}

/** 받을 물건을 칸에 나눈다. 칸보다 많으면 마지막 칸을 나머지 수로 쓴다. */
internal fun slotContents(rewards: List<BoxRewardUiModel>): List<SlotContent> {
    val shown = if (rewards.size > MaxSlots) rewards.take(MaxSlots - 1) else rewards
    val contents = shown.map { if (it is BoxRewardUiModel.Item) SlotContent.Item(ItemImage(it.imageUrl)) else SlotContent.Coin }
    return if (rewards.size > MaxSlots) contents + SlotContent.More else contents
}

/** 답이 온 뒤 그림을 기다려 상자를 닫아 두는 가장 긴 시간. */
private const val MaxImageWaitMillis = 1_000L
private const val SwapMillis = 200

/** 가로가 세로의 이 비율보다 좁으면 방 배경이다. 응답에 종류가 없어 그림 모양으로 가른다(배경은 9:16, 가구는 0.75 이상). */
private const val RoomMaxAspect = 0.66f
private const val StandInScale = 0.8f
private const val StandInCenter = 0.635f
private const val CardCorner = 10f
private const val CardRim = 2.4f
