package com.dandi.nyummy.collection.presentation.acquired

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.collection.presentation.R
import com.dandi.nyummy.collection.presentation.component.CollectionRewardStage
import com.dandi.nyummy.collection.presentation.component.CutsceneArt
import com.dandi.nyummy.collection.presentation.model.cutsceneTitleRes
import com.dandi.nyummy.collection.presentation.model.nameRes
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyText
import com.dandi.nyummy.common.presentation.designsystem.theme.NyummyTheme

/**
 * 새 컷신 획득(06). 식사 연출의 완료를 누른 뒤 이번 컷신을 처음 얻었을 때만 뜬다.
 * 앱이 아는 묶음이 다 찼으면 버튼이 "완성 선물 보기"(도감에서 그 묶음 칩을 고른다), 아니면 "확인"(홈)이다.
 * 버튼 글자와 동작은 같은 조건 하나로 정한다. 여기서 보상을 주지는 않는다.
 */
@Composable
fun CollectionAcquiredPage(
    cutsceneId: Int,
    bundle: CutsceneBundle?,
    bundleCollectedCount: Int,
    bundleTotalCount: Int,
    isBundleCompleted: Boolean,
    viewModel: CollectionAcquiredViewModel = hiltViewModel(),
) {
    LaunchedEffect(cutsceneId) { viewModel.onShown(cutsceneId) }
    val rewardBundle = bundle?.takeIf { isBundleCompleted }
    CollectionRewardStage(
        title = stringResource(R.string.collection_acquire_title),
        pill = bundle?.let {
            stringResource(R.string.collection_acquire_progress, stringResource(it.nameRes), bundleCollectedCount, bundleTotalCount)
        }.orEmpty(),
        buttonText = stringResource(if (rewardBundle != null) R.string.collection_acquire_reward else R.string.collection_confirm),
        onButtonClick = { if (rewardBundle != null) viewModel.openBundle(rewardBundle) else viewModel.closeToHome() },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(NyummyTheme.spacing.s12),
        ) {
            val shape = RoundedCornerShape(NyummyTheme.radius.m)
            Box(
                Modifier
                    .size(ArtWidth, ArtHeight)
                    .clip(shape)
                    .border(ArtBorder, NyummyTheme.colors.bg.surface, shape),
            ) {
                CutsceneArt(cutsceneId = cutsceneId, locked = false, modifier = Modifier.fillMaxSize())
            }
            NyummyText(
                text = stringResource(cutsceneTitleRes(cutsceneId)),
                style = NyummyTheme.typography.titleS,
                color = NyummyTheme.colors.bg.surface,
                maxLines = 1,
            )
        }
    }
}

private val ArtWidth = 220.dp
private val ArtHeight = 330.dp
private val ArtBorder = 4.dp
