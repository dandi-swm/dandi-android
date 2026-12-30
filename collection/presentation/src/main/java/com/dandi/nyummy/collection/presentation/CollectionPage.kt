package com.dandi.nyummy.collection.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.collection.entity.CutsceneBundleProgressVO
import com.dandi.nyummy.collection.entity.CutsceneBundleRewardStatus
import com.dandi.nyummy.collection.entity.CutsceneCollectionVO
import com.dandi.nyummy.collection.entity.CutsceneVO
import com.dandi.nyummy.collection.presentation.R
import com.dandi.nyummy.collection.presentation.component.CollectedCutsceneSheet
import com.dandi.nyummy.collection.presentation.component.CollectionBundleChips
import com.dandi.nyummy.collection.presentation.component.CollectionBundleRow
import com.dandi.nyummy.collection.presentation.component.CollectionClaimedStage
import com.dandi.nyummy.collection.presentation.component.CollectionHeader
import com.dandi.nyummy.collection.presentation.component.CollectionOverviewSheet
import com.dandi.nyummy.collection.presentation.component.CutsceneCard
import com.dandi.nyummy.collection.presentation.component.LockedCutsceneSheet
import com.dandi.nyummy.common.presentation.designsystem.component.NyummySpinner
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyStateAction
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyStateSurface
import com.dandi.nyummy.common.presentation.designsystem.theme.NyummyTheme

/**
 * 냐미 이야기 도감(하단 탭 컬렉션). 머리 줄, 묶음 칩 줄, 묶음 진척도 행은 고정이고 컷신 격자만 세로로 넘긴다.
 * 화면이 보일 때마다 서버에서 다시 읽는다(식사 뒤, 다시 보기에서 돌아온 뒤).
 *
 * @param initialBundle 링크로 고를 묶음(새 컷신 획득의 "완성 선물 보기"). 들어올 때만 고른다.
 */
@Composable
fun CollectionPage(
    initialBundle: CutsceneBundle? = null,
    viewModel: CollectionViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    // 탭을 옮기거나 뒤로 가면 화면이 구성에서 빠진다. 회전으로 다시 만들어질 때는 떠난 것으로 치지 않는다.
    DisposableEffect(viewModel) {
        onDispose {
            if (activity?.isChangingConfigurations != true) viewModel.onIntent(CollectionIntent.ScreenLeft)
        }
    }
    LifecycleResumeEffect(Unit) {
        viewModel.onIntent(CollectionIntent.ScreenResumed(initialBundle))
        onPauseOrDispose { }
    }
    CollectionScreen(uiState = uiState, onIntent = viewModel::onIntent)
}

@Composable
internal fun CollectionScreen(
    uiState: CollectionUIState,
    onIntent: (CollectionIntent) -> Unit,
) {
    val bundle = uiState.selectedBundle
    val progress = uiState.progressOf(bundle)
    // 하단 탭 뒤까지 그리고 탭 높이만큼 직접 띄운다. 앱 셸이 주는 여백은 다시 보기 같은 전체 화면에서 돌아오는 동안
    // 잠깐 달라져, 맨 아래에서 저장한 스크롤 위치가 줄어든 최대 스크롤에 맞춰 잘리기 때문이다(늘 같은 높이로 둔다).
    val bottomBarSpace = NyummyTheme.size.bottomNav + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NyummyTheme.colors.bg.canvas)
            .statusBarsPadding(),
    ) {
        Spacer(Modifier.height(NyummyTheme.spacing.s8))
        CollectionHeader(
            collectedCount = uiState.collection.collectedCount,
            totalCount = uiState.collection.totalCount,
            onCountClick = { onIntent(CollectionIntent.ClickCountPill) },
            modifier = Modifier.padding(horizontal = NyummyTheme.spacing.gutter),
            showCount = uiState.isLoaded,
        )
        if (!uiState.isLoaded) {
            CollectionLoadState(
                isFailed = uiState.isLoadFailed,
                onRetry = { onIntent(CollectionIntent.Retry) },
                modifier = Modifier.fillMaxWidth().weight(1f).padding(bottom = bottomBarSpace),
            )
            return@Column
        }
        Spacer(Modifier.height(NyummyTheme.spacing.s10))
        CollectionBundleChips(
            selected = bundle,
            bundles = uiState.bundles,
            onSelect = { onIntent(CollectionIntent.SelectBundle(it)) },
        )
        Spacer(Modifier.height(NyummyTheme.spacing.s12))
        CollectionBundleRow(
            progress = progress,
            claiming = uiState.claimingBundle == bundle,
            claimLocked = uiState.claimingBundle != null,
            onClaim = { onIntent(CollectionIntent.ClickClaim(bundle)) },
            modifier = Modifier.padding(horizontal = NyummyTheme.spacing.gutter),
        )
        // 칩을 바꾸면 그 묶음 격자를 맨 위부터 보여 준다. 다시 보기에서 돌아오면 저장해 둔 스크롤 자리로 되살린다.
        val gridState = key(bundle) { rememberLazyGridState() }
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(GridColumns),
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(
                start = NyummyTheme.spacing.gutter,
                end = NyummyTheme.spacing.gutter,
                top = NyummyTheme.spacing.s16,
                bottom = NyummyTheme.spacing.s40 + bottomBarSpace,
            ),
            horizontalArrangement = Arrangement.spacedBy(GridColumnGap),
            verticalArrangement = Arrangement.spacedBy(NyummyTheme.spacing.s20),
        ) {
            items(uiState.selectedCutscenes, key = { it.cutsceneId }) { cutscene ->
                CutsceneCard(
                    cutscene = cutscene,
                    rare = progress.isRare,
                    onClick = { onIntent(CollectionIntent.ClickCutscene(cutscene.cutsceneId)) },
                )
            }
        }
    }

    val dismiss = { onIntent(CollectionIntent.DismissSheet) }
    when (val sheet = uiState.sheet) {
        is CollectionSheet.Collected -> uiState.cutsceneOf(sheet.cutsceneId)?.let { cutscene ->
            CollectedCutsceneSheet(
                cutscene = cutscene,
                onReplay = { onIntent(CollectionIntent.ClickReplay(cutscene.cutsceneId)) },
                onDismiss = dismiss,
                // 보상을 받는 중에는 다시 보기로 가지 않는다(ViewModel 검사와 같은 조건).
                canReplay = uiState.claimingBundle == null,
            )
        }
        is CollectionSheet.Locked -> uiState.cutsceneOf(sheet.cutsceneId)?.let { cutscene ->
            LockedCutsceneSheet(
                cutsceneId = cutscene.cutsceneId,
                bundle = cutscene.bundle,
                rare = uiState.progressOf(cutscene.bundle).isRare,
                description = uiState.progressOf(cutscene.bundle).lockedDescription,
                onDismiss = dismiss,
            )
        }
        CollectionSheet.Overview -> CollectionOverviewSheet(
            collectedCount = uiState.collection.collectedCount,
            totalCount = uiState.collection.totalCount,
            bundles = uiState.collection.bundles,
            claimingBundle = uiState.claimingBundle,
            onBundleClick = { onIntent(CollectionIntent.ClickOverviewBundle(it)) },
            onClaim = { onIntent(CollectionIntent.ClickClaim(it)) },
            onDismiss = dismiss,
        )
        null -> Unit
    }
    uiState.claimedReward?.let { reward ->
        CollectionClaimedStage(
            progress = uiState.progressOf(reward.bundle),
            balance = reward.balance,
            onContinue = { onIntent(CollectionIntent.DismissClaimed) },
        )
    }
}

internal const val GridColumns = 3
internal val GridColumnGap = 13.dp

/** 첫 조회 전에는 스피너, 실패하면 다시 시도를 그린다. */
@Composable
private fun CollectionLoadState(
    isFailed: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (isFailed) {
            NyummyStateSurface.Error(
                voice = stringResource(R.string.collection_load_failed_voice),
                message = stringResource(R.string.collection_load_failed_body),
                retry = NyummyStateAction(stringResource(R.string.collection_retry), onRetry),
            )
        } else {
            NyummySpinner(contentDescription = stringResource(R.string.collection_loading))
        }
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 767)
@Composable
private fun CollectionEmptyPreview() {
    val bundles = CutsceneBundle.entries.mapIndexed { index, it ->
        CutsceneBundleProgressVO(bundle = it, displayOrder = index + 1, isRare = it == CutsceneBundle.RARE, totalCount = 8)
    }
    NyummyTheme {
        CollectionScreen(
            uiState = CollectionUIState(
                collection = CutsceneCollectionVO(totalCount = 59, bundles = bundles),
                isLoaded = true,
            ),
            onIntent = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 767)
@Composable
private fun CollectionLoadFailedPreview() {
    NyummyTheme { CollectionScreen(uiState = CollectionUIState(isLoadFailed = true), onIntent = {}) }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 767)
@Composable
private fun CollectionPartialPreview() {
    val everyday = CutsceneBundle.EVERYDAY
    val cutscenes = (1..12).map { id ->
        CutsceneVO(cutsceneId = id, bundle = everyday, displayOrder = id, isCollected = id <= 11, isNew = id in 10..11)
    }
    NyummyTheme {
        CollectionScreen(
            uiState = CollectionUIState(
                isLoaded = true,
                collection = CutsceneCollectionVO(
                    totalCount = 59,
                    collectedCount = 11,
                    hasNew = true,
                    bundles = CutsceneBundle.entries.mapIndexed { index, it ->
                        CutsceneBundleProgressVO(
                            bundle = it,
                            displayOrder = index + 1,
                            isRare = it == CutsceneBundle.RARE,
                            totalCount = if (it == everyday) 12 else 8,
                            collectedCount = if (it == everyday) 11 else 0,
                            rewardCoinQuantity = 100,
                            hasNew = it == everyday,
                        )
                    },
                    cutscenes = cutscenes,
                ),
            ),
            onIntent = {},
        )
    }
}
