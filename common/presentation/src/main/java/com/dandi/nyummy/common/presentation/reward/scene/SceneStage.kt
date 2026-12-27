package com.dandi.nyummy.collection.presentation.scene

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyButton
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyText
import com.dandi.nyummy.common.presentation.designsystem.foundation.AccentGlyphCoverage
import com.dandi.nyummy.common.presentation.designsystem.theme.NyummyTheme
import com.dandi.nyummy.common.presentation.designsystem.token.NyummyRewardScenePalette as Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.min

/**
 * 390×844 기준 화면을 기기 화면에 맞추는 값. 너비와 높이 가운데 빠듯한 쪽에 맞춰 장면 전체를 같은 비율로 줄이거나 키우고
 * 가로로는 가운데에 둔다. 세로로 남는 길이는 [slack]이다.
 *
 * @property scale 기준 화면 1pt가 몇 dp인지
 * @property left 기기 화면 왼쪽 끝의 기준 좌표. 화면이 기준보다 넓적하면 0보다 작다
 * @property walletY 보유 코인의 높이. 상태 바가 기준보다 두꺼운 기기에서는 그만큼 내려간다
 */
@Immutable
internal class SceneMetrics(screenWidth: Dp, screenHeight: Dp, statusBar: Dp) {
    val scale: Float = scaleOf(screenWidth.value, screenHeight.value)
    val width: Float = screenWidth.value / scale
    val height: Float = screenHeight.value / scale
    val left: Float = (SceneWidth - width) / 2
    val slack: Float = height - SceneHeight
    val walletY: Float = WalletTop + (statusBar.value / scale - SceneStatusBar).coerceAtLeast(0f)

    fun dp(pt: Float): Dp = (pt * scale).dp

    /** 기준 좌표로 그린다. */
    inline fun draw(scope: DrawScope, block: DrawScope.() -> Unit) = with(scope) {
        val unit = scale * density
        withTransform({
            scale(unit, unit, Offset.Zero)
            translate(-left, 0f)
        }) { block() }
    }

    companion object {
        fun scaleOf(screenWidth: Float, screenHeight: Float): Float = min(screenWidth / SceneWidth, screenHeight / SceneHeight)
    }
}

/**
 * 묶음 보상과 새 컷신 장면의 틀. [draw]가 [clock]의 시각에 맞춰 그림을, [texts]가 그 위의 글자를 그리고, 아래에 버튼이 나타난다.
 * 재생 중에는 화면 어디를 눌러도 마지막 모습으로 넘어가기만 하고, 버튼은 장면이 끝나고 0.4초 뒤부터 눌린다.
 * 화면 낭독기는 글자를 하나씩 읽지 않고 장면이 끝났을 때 [description]을 한 번 읽는다.
 */
@Composable
internal fun SceneStage(
    clock: SceneClock,
    cta: Reveal,
    description: String,
    buttonText: String,
    onButtonClick: () -> Unit,
    draw: DrawScope.(metrics: SceneMetrics, time: Float) -> Unit,
    texts: @Composable BoxScope.(SceneMetrics) -> Unit,
) {
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    BoxWithConstraints(Modifier.fillMaxSize().background(Palette.StageEdge)) {
        val metrics = SceneMetrics(maxWidth, maxHeight, statusBar)
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = clock.appearance }) {
            Box(
                Modifier.fillMaxSize().clearAndSetSemantics {
                    liveRegion = LiveRegionMode.Polite
                    if (clock.isFinished) contentDescription = description
                },
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    metrics.draw(this) {
                        draw(metrics, clock.time)
                        if (clock.settled > 0f) {
                            val screen = Rect(metrics.left, 0f, metrics.left + metrics.width, metrics.height)
                            layer(screen, alpha = clock.settled) { draw(metrics, clock.endSec) }
                        }
                    }
                }
                val density = LocalDensity.current
                CompositionLocalProvider(
                    // 장면의 글자는 이미 크고 자리가 정해져 있어, 기기 글자를 아주 크게 해도 그림을 덮지 않을 만큼만 키운다.
                    LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(MaxFontScale)),
                ) { texts(metrics) }
            }
            NyummyButton(
                text = buttonText,
                onClick = onButtonClick,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = NyummyTheme.spacing.gutter)
                    .padding(bottom = maxOf(ButtonBottom, navigationBar + NyummyTheme.spacing.s16))
                    .reveal(clock, cta, metrics.dp(12f))
                    .then(if (clock.isFinished) Modifier else Modifier.clearAndSetSemantics { })
                    .fillMaxWidth(),
            )
        }
        // 버튼을 누를 수 있을 때까지 버튼까지 덮어, 넘기려고 누른 것이 버튼 누름이 되지 않게 한다.
        if (!clock.isButtonReady) {
            Box(Modifier.fillMaxSize().pointerInput(clock) { detectTapGestures { clock.skip() } })
        }
    }
}

/** [reveal] 동안 [rise]만큼 아래에서 올라오며 나타난다. */
internal fun Modifier.reveal(clock: SceneClock, reveal: Reveal, rise: Dp): Modifier = graphicsLayer {
    val shown = clock.value { reveal.at(it) }
    alpha = shown
    translationY = rise.toPx() * (1f - shown)
}

/** 기준 화면의 [top]부터 [height] 안에 세로 가운데로 놓는 칸. 글자가 칸보다 길면 위아래로 똑같이 넘친다. */
@Composable
internal fun BoxScope.SceneSlot(
    metrics: SceneMetrics,
    top: Float,
    height: Float,
    margin: Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .offset(y = metrics.dp(top))
            .width(metrics.dp(SceneWidth - margin * 2))
            .height(metrics.dp(height))
            .wrapContentHeight(unbounded = true)
            .then(modifier),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/**
 * 장면 글자. 바탕이나 테두리 없이 무대에 바로 올린다.
 * 까투리에 없는 글자(일본어 등)는 앱 기본인 Pretendard Medium 대신 Bold로 그려 굵은 까투리와 무게를 맞춘다.
 */
@Composable
internal fun SceneText(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    val typography = NyummyTheme.typography
    val context = LocalContext.current
    val isFallback = remember(context, text, style.fontFamily) {
        style.fontFamily == typography.displayL.fontFamily && AccentGlyphCoverage.of(context)?.covers(text) == false
    }
    NyummyText(
        text = text,
        style = if (isFallback) style.copy(fontFamily = typography.labelM.fontFamily, fontWeight = FontWeight.Bold) else style,
        color = color,
        textAlign = TextAlign.Center,
        modifier = modifier,
    )
}

/** 토큰 글꼴 [base]를 장면이 정한 크기로 바꾼다. 줄은 낱말 가운데서 끊지 않는다. */
@Composable
internal fun SceneMetrics.textStyle(
    base: TextStyle,
    size: Float,
    lineHeight: Float,
    letterSpacing: Float = 0f,
    shadow: SceneShadow? = SoftShadow,
): TextStyle {
    val unit = scale * LocalDensity.current.density
    return base.copy(
        fontSize = (size * scale).sp,
        lineHeight = (size * lineHeight * scale).sp,
        letterSpacing = (letterSpacing * scale).sp,
        lineBreak = LineBreak.Paragraph.copy(wordBreak = LineBreak.WordBreak.Phrase),
        shadow = shadow?.let { Shadow(it.color, Offset(0f, it.y * unit), it.blur * unit) },
    )
}

@Immutable
internal class SceneShadow(val color: Color, val y: Float, val blur: Float)

/** 기준의 번짐 6pt는 안드로이드 글자 그림자 반지름으로 약 4.3이다. */
private val SoftShadow = SceneShadow(Palette.TextShadow.copy(alpha = 0.4f), y = 2f, blur = 4.3f)

/** 그림을 모두 읽으면 [ids] 순서대로 준다. 처음 그리는 순간 멈칫하지 않게 미리 화면 메모리에 올려 둔다. */
@Composable
internal fun rememberSceneImages(ids: List<Int>): List<ImageBitmap>? {
    val resources = LocalContext.current.resources
    val images by produceState<List<ImageBitmap>?>(null, ids) {
        value = withContext(Dispatchers.IO) {
            ids.map { id -> ImageBitmap.imageResource(resources, id).also { it.asAndroidBitmap().prepareToDraw() } }
        }
    }
    return images
}

internal const val CenterX = 195f
internal const val WalletX = 32f

internal const val SceneWidth = 390f
private const val SceneHeight = 844f
private const val SceneStatusBar = 36f
private const val WalletTop = 60f
private const val MaxFontScale = 1.3f
private val ButtonBottom = 52.dp
