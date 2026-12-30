package com.dandi.nyummy.collection.presentation.acquired

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.core.view.HapticFeedbackConstantsCompat as Haptic
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.collection.presentation.R
import com.dandi.nyummy.collection.presentation.component.LocalCutsceneSpecs
import com.dandi.nyummy.collection.presentation.model.cutsceneTitleRes
import com.dandi.nyummy.collection.presentation.model.nameRes
import com.dandi.nyummy.collection.presentation.scene.CardArt
import com.dandi.nyummy.collection.presentation.scene.CardHeight
import com.dandi.nyummy.collection.presentation.scene.CardSceneMotion
import com.dandi.nyummy.collection.presentation.scene.CardWidth
import com.dandi.nyummy.collection.presentation.scene.cardScene
import com.dandi.nyummy.common.presentation.cutscene.CutsceneImageRequest
import com.dandi.nyummy.common.presentation.cutscene.CutsceneSpec
import com.dandi.nyummy.common.presentation.cutscene.rememberCutsceneImages
import com.dandi.nyummy.common.presentation.designsystem.theme.NyummyTheme
import com.dandi.nyummy.common.presentation.designsystem.token.NyummyRewardScenePalette as Palette
import com.dandi.nyummy.common.presentation.reward.scene.SceneHaptic
import com.dandi.nyummy.common.presentation.reward.scene.SceneMetrics
import com.dandi.nyummy.common.presentation.reward.scene.SceneSlot
import com.dandi.nyummy.common.presentation.reward.scene.SceneStage
import com.dandi.nyummy.common.presentation.reward.scene.SceneText
import com.dandi.nyummy.common.presentation.reward.scene.SceneWidth
import com.dandi.nyummy.common.presentation.reward.scene.rememberSceneClock
import com.dandi.nyummy.common.presentation.reward.scene.reveal
import com.dandi.nyummy.common.presentation.reward.scene.textStyle

/**
 * 새 컷신 획득. 식사 기록 직후, 기록 탭 고르기, 식사 상세에서 컷신을 받아 처음 얻었을 때만 뜬다.
 * 앱이 아는 묶음이 다 찼으면 버튼이 "완성 선물 보기"(도감에서 그 묶음 칩을 고른다), 아니면 "확인"(홈, 기록 탭에서 왔으면 기록 탭)이다.
 * 버튼 글자와 동작은 같은 조건 하나로 정한다. 여기서 보상을 주지는 않는다.
 */
@Composable
fun CollectionAcquiredPage(
    cutsceneId: Int,
    bundle: CutsceneBundle?,
    bundleCollectedCount: Int,
    bundleTotalCount: Int,
    isBundleCompleted: Boolean,
    returnsToPrevious: Boolean = false,
    viewModel: CollectionAcquiredViewModel = hiltViewModel(),
) {
    LaunchedEffect(cutsceneId) { viewModel.onShown(cutsceneId) }
    val rewardBundle = bundle?.takeIf { isBundleCompleted }
    val spec = LocalCutsceneSpecs.current(cutsceneId)
    // 큰 그림이라 도감 격자가 쓰는 메모리 캐시에 넣지 않는다.
    val image = spec?.let { rememberCutsceneImages(listOf(cardImageRequest(it)))[0] }
    val art = remember(image) { image?.let { CardArt(it, spec.finale.focus) } }
    val clock = rememberSceneClock(CardSceneMotion.EndSec, ready = spec == null || art != null, haptics = CardHaptics)
    val name = stringResource(cutsceneTitleRes(cutsceneId))
    val bundleName = bundle?.let { stringResource(it.nameRes) }
    SceneStage(
        clock = clock,
        cta = CardSceneMotion.Cta,
        description = if (bundleName != null) {
            stringResource(R.string.collection_acquire_progress_description, name, bundleName, bundleCollectedCount, bundleTotalCount)
        } else {
            stringResource(R.string.collection_acquire_description, name)
        },
        buttonText = stringResource(if (rewardBundle != null) R.string.collection_acquire_reward else R.string.collection_confirm),
        onButtonClick = { if (rewardBundle != null) viewModel.openBundle(rewardBundle) else viewModel.confirm(returnsToPrevious) },
        draw = { metrics, time -> cardScene(art, metrics, time) },
    ) { metrics ->
        val display = NyummyTheme.typography.displayL
        SceneSlot(metrics, top = TitleTop + metrics.slack / 2, height = TitleHeight, margin = TextMargin) {
            SceneText(
                text = stringResource(R.string.collection_acquire_title),
                style = metrics.textStyle(display, size = 30f, lineHeight = 1.18f, letterSpacing = -0.3f),
                color = Palette.Cream,
                modifier = Modifier.reveal(clock, CardSceneMotion.Headline, metrics.dp(12f)),
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = metrics.dp(NameTop + metrics.slack / 2))
                .width(metrics.dp(SceneWidth - TextMargin * 2)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(metrics.dp(ProgressGap)),
        ) {
            SceneText(
                text = name,
                style = metrics.textStyle(display, size = 24f, lineHeight = 1.2f, letterSpacing = -0.2f),
                color = Palette.Cream,
                modifier = Modifier.reveal(clock, CardSceneMotion.Name, metrics.dp(10f)),
            )
            // 앱이 모르는 묶음이면 묶음 진행을 보이지 않는다.
            if (bundleName != null) {
                SceneText(
                    text = stringResource(R.string.collection_acquire_progress, bundleName, bundleCollectedCount, bundleTotalCount),
                    style = metrics.textStyle(NyummyTheme.typography.labelM, size = 14.5f, lineHeight = 1.25f, letterSpacing = -0.1f, shadow = null),
                    color = Palette.SubCream,
                    modifier = Modifier.reveal(clock, CardSceneMotion.Progress, metrics.dp(8f)),
                )
            }
        }
    }
}

/** 카드 그림을 화면에 그릴 크기로 읽는다. 카드는 뒤집힐 때 조금 커지므로 [CardPeakScale]만큼 넉넉히 읽는다. */
@Composable
private fun cardImageRequest(spec: CutsceneSpec): CutsceneImageRequest {
    val window = LocalWindowInfo.current.containerSize
    return remember(spec, window) {
        val scale = SceneMetrics.scaleOf(window.width.toFloat(), window.height.toFloat()) * CardPeakScale
        CutsceneImageRequest(spec.finale.image, Size(CardWidth * scale, CardHeight * scale))
    }
}

private const val CardPeakScale = 1.12f
private const val TitleTop = 112f
private const val TitleHeight = 35.4f
private const val NameTop = 608f
private const val ProgressGap = 7.2f
private const val TextMargin = 24f

// 착지, 떨림, 앞면이 보이는 순간, 제목이 나타나는 때.
private val CardHaptics = listOf(
    SceneHaptic(0.18f, Haptic.CONTEXT_CLICK),
    SceneHaptic(0.44f, Haptic.CLOCK_TICK),
    SceneHaptic(0.74f, Haptic.CONTEXT_CLICK),
    SceneHaptic(1.11f, Haptic.LONG_PRESS),
    SceneHaptic(1.34f, Haptic.CONFIRM),
)
