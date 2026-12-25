package com.dandi.nyummy.collection.presentation.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.dandi.nyummy.common.presentation.cutscene.CutsceneImageRequest
import com.dandi.nyummy.common.presentation.cutscene.CutsceneSpec
import com.dandi.nyummy.common.presentation.cutscene.rememberCutsceneThumbnail
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 컷신 id로 컷신 정의를 찾는다. 컷신 그림과 내용은 식사 모듈에 있어, 도감과 식사 모듈을 함께 아는 앱 셸(main)이 넣는다.
 * 넣지 않으면(미리보기) 그림 없이 바탕만 그린다.
 */
val LocalCutsceneSpecs = staticCompositionLocalOf<(Int) -> CutsceneSpec?> { { null } }

/**
 * 컷신 카드 그림. 컷신 마지막 그림을 냐미 얼굴([CutsceneFinale.focus])이 보이게 잘라 채운다.
 * [locked]면 Figma 밑그림처럼 흑백·밝게·대비를 올린 그림을 27%로 바탕 위에 곱하기로 얹는다(스펙 3.2).
 * 그림을 읽는 동안이나 정의가 없으면 바탕만 보인다. 한 번 읽은 그림은 메모리 캐시에 두어 다시 볼 때 바로 그린다. 바탕과 모서리는 부르는 쪽이 그린다.
 */
@Composable
internal fun CutsceneArt(
    cutsceneId: Int,
    locked: Boolean,
    modifier: Modifier = Modifier,
) {
    val spec = LocalCutsceneSpecs.current(cutsceneId) ?: return
    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val size = with(density) { Size(maxWidth.toPx(), maxHeight.toPx()) }
        if (size.width <= 0f || size.height <= 0f) return@BoxWithConstraints
        val request = remember(spec, size) { CutsceneImageRequest(spec.finale.image, size) }
        val image = rememberCutsceneThumbnail(request) ?: return@BoxWithConstraints
        val focus = spec.finale.focus
        Canvas(Modifier.fillMaxSize()) {
            val (srcOffset, srcSize) = coverCrop(image, this.size, focus.x, focus.y)
            drawImage(
                image = image,
                srcOffset = srcOffset,
                srcSize = srcSize,
                dstSize = IntSize(this.size.width.roundToInt(), this.size.height.roundToInt()),
                alpha = if (locked) LockedAlpha else 1f,
                colorFilter = if (locked) LockedFilter else null,
                blendMode = if (locked) BlendMode.Multiply else BlendMode.SrcOver,
            )
        }
    }
}

/** [dst]를 빈틈없이 덮게 그림에서 잘라 낼 칸. [fx],[fy](0..1) 자리가 가능한 한 가운데 오게 한다. */
private fun coverCrop(image: ImageBitmap, dst: Size, fx: Float, fy: Float): Pair<IntOffset, IntSize> {
    val scale = max(dst.width / image.width, dst.height / image.height)
    val w = (dst.width / scale).coerceAtMost(image.width.toFloat())
    val h = (dst.height / scale).coerceAtMost(image.height.toFloat())
    val x = (image.width * fx - w / 2f).coerceIn(0f, image.width - w)
    val y = (image.height * fy - h / 2f).coerceIn(0f, image.height - h)
    return IntOffset(x.roundToInt(), y.roundToInt()) to IntSize(w.roundToInt(), h.roundToInt())
}

/** 밑그림 불투명도 27%. */
private const val LockedAlpha = 0.27f

/**
 * 흑백(채도 -100%) → 노출 +25% → 대비 +20%. 0..1 값 v에 대해 ((v × 1.25) − 0.5) × 1.2 + 0.5 = 1.5v − 0.1 이다.
 * 흑백은 사람 눈 밝기 비율(0.2126, 0.7152, 0.0722)로 섞는다.
 */
private val LockedFilter: ColorFilter = run {
    val gain = 1.25f * 1.2f
    val offset = (0.5f - 0.5f * 1.2f) * 255f
    val r = 0.2126f * gain
    val g = 0.7152f * gain
    val b = 0.0722f * gain
    ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                r, g, b, 0f, offset,
                r, g, b, 0f, offset,
                r, g, b, 0f, offset,
                0f, 0f, 0f, 1f, 0f,
            ),
        ),
    )
}
