package com.dandi.nyummy.collection.presentation.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dandi.nyummy.collection.entity.CutsceneVO
import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.collection.entity.CutsceneBundleProgressVO
import com.dandi.nyummy.collection.presentation.R
import com.dandi.nyummy.collection.presentation.model.cutsceneName
import com.dandi.nyummy.collection.presentation.model.lockedHintRes
import com.dandi.nyummy.collection.presentation.model.nameRes
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyBottomSheet
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyButton
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyButtonStyle
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyLinearProgress
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyText
import com.dandi.nyummy.common.presentation.designsystem.foundation.nyummyClickable
import com.dandi.nyummy.common.presentation.designsystem.theme.NyummyTheme

/** 모은 컷신 상세 시트. 그림 받침 위 큰 컷신 그림, 이름과 묶음, 처음 만난 날, 다시 보기. */
@Composable
internal fun CollectedCutsceneSheet(
    cutscene: CutsceneVO,
    onReplay: () -> Unit,
    onDismiss: () -> Unit,
) {
    NyummyBottomSheet(onDismissRequest = onDismiss) {
        ArtStage(background = NyummyTheme.colors.bg.surfaceSunken) {
            Box(
                Modifier
                    .size(DetailArtWidth, DetailArtHeight)
                    .clip(RoundedCornerShape(NyummyTheme.radius.s))
                    .background(NyummyTheme.colors.bg.surfaceSunken),
            ) {
                CutsceneArt(cutsceneId = cutscene.cutsceneId, locked = false, modifier = Modifier.fillMaxSize())
            }
        }
        TitleBlock(
            title = cutsceneName(cutscene),
            bundle = cutscene.bundle,
        )
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            NyummyText(
                text = stringResource(R.string.collection_detail_first_met),
                style = NyummyTheme.typography.bodyM,
                color = NyummyTheme.colors.content.secondary,
                modifier = Modifier.weight(1f),
            )
            NyummyText(
                text = longDate(cutscene.firstMetAt),
                style = NyummyTheme.typography.labelM,
                color = NyummyTheme.colors.content.primary,
            )
        }
        NyummyButton(
            text = stringResource(R.string.collection_detail_replay),
            onClick = onReplay,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * 못 모은 컷신 상세 시트. 큰 밑그림, "아직 못 만났어요", 묶음별 안내, 확인. 이름과 실제 그림은 보여 주지 않는다.
 *
 * @param description 서버가 준 안내 글. 비었으면 앱의 묶음별 문자열을 쓴다.
 */
@Composable
internal fun LockedCutsceneSheet(
    cutsceneId: Int,
    bundle: CutsceneBundle,
    rare: Boolean,
    description: String,
    onDismiss: () -> Unit,
) {
    NyummyBottomSheet(onDismissRequest = onDismiss) {
        ArtStage(background = NyummyTheme.colors.bg.surfaceSubtle) {
            val shape = RoundedCornerShape(NyummyTheme.radius.ml)
            Box(
                Modifier
                    .size(DetailArtWidth, DetailArtHeight)
                    .clip(shape)
                    .background(if (rare) NyummyTheme.colors.bg.promoSubtle else NyummyTheme.colors.bg.actionTonal)
                    .border(NyummyTheme.borderWidth.hairline, LockedRimColor(), shape),
            ) {
                CutsceneArt(cutsceneId = cutsceneId, locked = true, modifier = Modifier.fillMaxSize())
                if (rare) {
                    RareStar(
                        size = DetailStarSize,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = DetailStarInset, end = DetailStarInset),
                    )
                }
            }
        }
        TitleBlock(title = stringResource(R.string.collection_locked_title), bundle = bundle)
        NyummyText(
            text = description.ifBlank { stringResource(bundle.lockedHintRes) },
            style = NyummyTheme.typography.bodyM,
            color = NyummyTheme.colors.content.secondary,
        )
        NyummyButton(
            text = stringResource(R.string.collection_confirm),
            onClick = onDismiss,
            style = NyummyButtonStyle.Neutral,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** 모은 현황 시트. 합계와 막대, 묶음 7개 행(받기 버튼 포함). 행을 누르면 그 묶음으로 간다. */
@Composable
internal fun CollectionOverviewSheet(
    collectedCount: Int,
    totalCount: Int,
    bundles: List<CutsceneBundleProgressVO>,
    claimingBundle: CutsceneBundle?,
    onBundleClick: (CutsceneBundle) -> Unit,
    onClaim: (CutsceneBundle) -> Unit,
    onDismiss: () -> Unit,
) {
    NyummyBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(NyummyTheme.spacing.s8),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NyummyText(
                    text = stringResource(R.string.collection_sheet_title),
                    style = NyummyTheme.typography.titleM,
                    color = NyummyTheme.colors.content.primary,
                    modifier = Modifier.weight(1f),
                )
                NyummyText(
                    text = stringResource(R.string.collection_count, collectedCount, totalCount),
                    style = NyummyTheme.typography.numberS,
                    color = if (collectedCount == 0) NyummyTheme.colors.content.quiet else NyummyTheme.colors.content.brand,
                )
            }
            Spacer(Modifier.height(NyummyTheme.spacing.s2))
            NyummyLinearProgress(
                progress = if (totalCount > 0) collectedCount.toFloat() / totalCount else 0f,
                size = OverviewBarSize,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(NyummyTheme.spacing.s4))
            bundles.forEach { progress ->
                CollectionBundleRow(
                    progress = progress,
                    claiming = claimingBundle == progress.bundle,
                    onClaim = { onClaim(progress.bundle) },
                    compact = true,
                    modifier = Modifier.nyummyClickable(onClick = { onBundleClick(progress.bundle) }, singleClick = true),
                )
            }
        }
    }
}

@Composable
private fun ArtStage(background: androidx.compose.ui.graphics.Color, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(ArtStageHeight)
            .background(background, RoundedCornerShape(NyummyTheme.radius.m)),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun TitleBlock(title: String, bundle: CutsceneBundle) {
    Column(verticalArrangement = Arrangement.spacedBy(NyummyTheme.spacing.s2)) {
        NyummyText(text = title, style = NyummyTheme.typography.titleM, color = NyummyTheme.colors.content.primary)
        NyummyText(
            text = stringResource(bundle.nameRes),
            style = NyummyTheme.typography.bodyS,
            color = NyummyTheme.colors.content.tertiary,
        )
    }
}

private val ArtStageHeight = 302.dp
private val DetailArtWidth = 180.dp
private val DetailArtHeight = 270.dp
private val DetailStarSize = 22.dp
private val DetailStarInset = 13.dp
private val OverviewBarSize = com.dandi.nyummy.common.presentation.designsystem.component.NyummyLinearProgressSize.S
