package com.dandi.nyummy.collection.presentation.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.collection.entity.CutsceneBundleProgressVO
import com.dandi.nyummy.collection.entity.CutsceneBundleRewardStatus
import com.dandi.nyummy.collection.presentation.R
import com.dandi.nyummy.collection.presentation.model.chipRes
import com.dandi.nyummy.collection.entity.CutsceneVO
import com.dandi.nyummy.collection.presentation.model.cutsceneName
import com.dandi.nyummy.collection.presentation.model.lockedCaptionRes
import com.dandi.nyummy.collection.presentation.model.nameRes
import com.dandi.nyummy.common.presentation.R as CommonR
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyButton
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyButtonSize
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyChip
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyLinearProgress
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyLinearProgressSize
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyText
import com.dandi.nyummy.common.presentation.designsystem.foundation.nyummyClickable
import com.dandi.nyummy.common.presentation.designsystem.theme.NyummyTheme
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** 기존 빨간 점(9, content/danger, bg/surface 테두리 1). 우편함 버튼·하단 탭과 같다. */
@Composable
internal fun CollectionUnreadDot(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(UnreadDotSize)
            .background(NyummyTheme.colors.bg.surface, CircleShape)
            .padding(1.dp)
            .background(NyummyTheme.colors.content.danger, CircleShape),
    )
}

/** 머리 줄. 왼쪽 제목, 오른쪽 모은 수 알약(누르면 모은 현황 시트). */
@Composable
internal fun CollectionHeader(
    collectedCount: Int,
    totalCount: Int,
    onCountClick: () -> Unit,
    modifier: Modifier = Modifier,
    showCount: Boolean = true,
) {
    val description = stringResource(R.string.collection_count_description, collectedCount, totalCount)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(HeaderHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NyummyText(
            text = stringResource(R.string.collection_title),
            style = NyummyTheme.typography.displayL,
            color = NyummyTheme.colors.content.primary,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        // 도감을 읽기 전에는 "0 / 0" 알약을 그리지 않는다(눌러도 빈 현황 시트가 열린다).
        if (!showCount) return@Row
        val shape = RoundedCornerShape(NyummyTheme.radius.full)
        Row(
            modifier = Modifier
                .semantics(mergeDescendants = true) { contentDescription = description }
                .nyummyClickable(onClick = onCountClick, singleClick = true)
                .height(HeaderHeight)
                .background(NyummyTheme.colors.bg.surface, shape)
                .border(CountPillBorder, NyummyTheme.colors.border.default, shape)
                .padding(horizontal = CountPillPadding),
            horizontalArrangement = Arrangement.spacedBy(NyummyTheme.spacing.s6),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(CommonR.drawable.nyummy_nav_collection),
                contentDescription = null,
                tint = NyummyTheme.colors.content.brand,
                modifier = Modifier.size(NyummyTheme.size.iconS),
            )
            NyummyText(
                text = stringResource(R.string.collection_count, collectedCount, totalCount),
                style = NyummyTheme.typography.numberL,
                color = NyummyTheme.colors.content.primary,
                maxLines = 1,
            )
            Icon(
                painter = painterResource(CommonR.drawable.nyummy_ic_chevron_right),
                contentDescription = null,
                tint = NyummyTheme.colors.content.primary,
                modifier = Modifier.size(ChevronSize),
            )
        }
    }
}

/**
 * 묶음 칩 줄. 가로로 넘기고, 새 컷신이 있는 묶음 칩 오른쪽 위에 빨간 점을 단다.
 * 점이 칩 위로 3 나가므로 줄 위에 여백을 두어 잘리지 않게 한다.
 */
@Composable
internal fun CollectionBundleChips(
    selected: CutsceneBundle,
    bundles: List<CutsceneBundleProgressVO>,
    onSelect: (CutsceneBundle) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(top = ChipRowTopPadding, start = NyummyTheme.spacing.gutter, end = NyummyTheme.spacing.gutter),
        horizontalArrangement = Arrangement.spacedBy(NyummyTheme.spacing.s8),
    ) {
        bundles.forEach { progress ->
            Box {
                // 고른 칩이 줄 밖에 있으면(링크, 모은 현황, 처음 고른 묶음) 보이는 곳으로 옮긴다.
                val requester = remember { BringIntoViewRequester() }
                val isSelected = progress.bundle == selected
                LaunchedEffect(isSelected) { if (isSelected) requester.bringIntoView() }
                NyummyChip(
                    text = stringResource(progress.bundle.chipRes),
                    selected = isSelected,
                    onClick = { onSelect(progress.bundle) },
                    modifier = Modifier.bringIntoViewRequester(requester),
                )
                if (progress.hasNew) {
                    CollectionUnreadDot(
                        Modifier
                            .align(Alignment.TopEnd)
                            .offset(y = -DotOverflow),
                    )
                }
            }
        }
    }
}

/**
 * 묶음 진척도 행. 이름과 모은 수, 진행 막대, 보상 줄, 오른쪽 받기 버튼(모으는 중·완성·받음 3상태).
 *
 * @param compact 모은 현황 시트의 행(안쪽 여백 10, 세로 간격 6). 새 컷신이 있으면 이름 뒤에 빨간 점을 단다.
 * @param claiming 이 묶음 보상을 받는 중. 받기 버튼을 다시 누를 수 없다.
 */
@Composable
internal fun CollectionBundleRow(
    progress: CutsceneBundleProgressVO,
    claiming: Boolean,
    onClaim: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val colors = NyummyTheme.colors
    val shape = RoundedCornerShape(NyummyTheme.radius.m)
    val claimed = progress.rewardStatus == CutsceneBundleRewardStatus.CLAIMED
    val claimable = progress.rewardStatus == CutsceneBundleRewardStatus.CLAIMABLE
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.bg.surface, shape)
            .border(NyummyTheme.borderWidth.hairline, colors.border.default, shape)
            .padding(horizontal = NyummyTheme.spacing.s16, vertical = if (compact) NyummyTheme.spacing.s10 else RowVerticalPadding),
        horizontalArrangement = Arrangement.spacedBy(NyummyTheme.spacing.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(if (compact) NyummyTheme.spacing.s6 else NyummyTheme.spacing.s8),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // 이름이 길면 이름만 줄이고 모은 수는 온전히 보인다.
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    NyummyText(
                        text = stringResource(progress.bundle.nameRes),
                        style = NyummyTheme.typography.labelM,
                        color = colors.content.primary,
                        maxLines = 1,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (compact && progress.hasNew) {
                        Spacer(Modifier.width(NyummyTheme.spacing.s6))
                        CollectionUnreadDot()
                    }
                }
                Spacer(Modifier.width(NyummyTheme.spacing.s8))
                NyummyText(
                    text = stringResource(R.string.collection_count, progress.collectedCount, progress.totalCount),
                    style = NyummyTheme.typography.numberXs,
                    color = if (progress.collectedCount == 0) colors.content.quiet else colors.content.brand,
                    maxLines = 1,
                )
            }
            NyummyLinearProgress(
                progress = if (progress.totalCount > 0) progress.collectedCount.toFloat() / progress.totalCount else 0f,
                size = NyummyLinearProgressSize.S,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(CommonR.drawable.nyummy_asset_coin),
                    contentDescription = null,
                    modifier = Modifier
                        .size(CoinSize)
                        .alpha(if (claimed) ClaimedCoinAlpha else 1f),
                )
                Spacer(Modifier.width(NyummyTheme.spacing.s4))
                NyummyText(
                    text = stringResource(
                        when {
                            claimed -> R.string.collection_reward_done
                            claimable -> R.string.collection_reward_ready
                            else -> R.string.collection_reward_goal
                        },
                        progress.rewardCoinQuantity,
                    ),
                    style = NyummyTheme.typography.bodyS,
                    color = if (claimed) colors.content.quiet else colors.content.secondary,
                    maxLines = 1,
                )
            }
        }
        if (claimed) {
            Box(Modifier.height(ClaimButtonHeight), contentAlignment = Alignment.Center) {
                NyummyText(
                    text = stringResource(R.string.collection_reward_claimed),
                    style = NyummyTheme.typography.labelS,
                    color = colors.content.quiet,
                    maxLines = 1,
                )
            }
        } else {
            NyummyButton(
                text = stringResource(R.string.collection_reward_claim),
                onClick = onClaim,
                size = NyummyButtonSize.S,
                enabled = claimable && !claiming,
            )
        }
    }
}

/**
 * 컷신 카드. 2:3 그림 아래에 글 두 줄.
 * 모은 카드는 컷신 그림, 이름, 처음 만난 날이고 NEW면 왼쪽 위에 NEW 알약을 단다.
 * 못 모은 카드는 밑그림과 ???, 묶음별 안내이고 희귀는 크림 바탕에 오른쪽 위 별을 단다.
 */
@Composable
internal fun CutsceneCard(
    cutscene: CutsceneVO,
    rare: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = NyummyTheme.colors
    val locked = !cutscene.isCollected
    Column(
        modifier = modifier.nyummyClickable(onClick = onClick, singleClick = true),
        verticalArrangement = Arrangement.spacedBy(NyummyTheme.spacing.s8),
    ) {
        val shape = RoundedCornerShape(NyummyTheme.radius.s)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(CardRatio)
                .clip(shape)
                .background(
                    when {
                        !locked -> colors.bg.surfaceSunken
                        rare -> colors.bg.promoSubtle
                        else -> colors.bg.actionTonal
                    },
                )
                .border(NyummyTheme.borderWidth.hairline, if (locked) LockedRimColor() else colors.border.subtle, shape),
        ) {
            CutsceneArt(cutsceneId = cutscene.cutsceneId, locked = locked, modifier = Modifier.fillMaxSize())
            if (cutscene.isNew) {
                NewTag(Modifier.padding(NyummyTheme.spacing.s8))
            }
            if (locked && rare) {
                RareStar(
                    size = CardStarSize,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = NyummyTheme.spacing.s8, end = NyummyTheme.spacing.s8),
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(NyummyTheme.spacing.s2)) {
            NyummyText(
                text = if (locked) stringResource(R.string.collection_locked_name) else cutsceneName(cutscene),
                style = NyummyTheme.typography.labelM,
                color = if (locked) colors.content.secondary else colors.content.primary,
                maxLines = 1,
            )
            NyummyText(
                text = if (locked) stringResource(cutscene.bundle.lockedCaptionRes) else shortDate(cutscene.firstMetAt),
                style = NyummyTheme.typography.bodyS,
                color = colors.content.tertiary,
                maxLines = 1,
            )
        }
    }
}

/** NEW 알약(`Tag` Style=Brand와 같은 값). */
@Composable
internal fun NewTag(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .background(NyummyTheme.colors.bg.brandSubtle, RoundedCornerShape(NyummyTheme.radius.xs))
            .padding(horizontal = NyummyTheme.spacing.s6, vertical = NewTagVerticalPadding),
    ) {
        NyummyText(
            text = stringResource(R.string.collection_new),
            style = NyummyTheme.typography.labelS,
            color = NyummyTheme.colors.content.brand,
            maxLines = 1,
        )
    }
}

/** 희귀 별(data/coin). */
@Composable
internal fun RareStar(size: Dp, modifier: Modifier = Modifier) {
    Icon(
        painter = painterResource(CommonR.drawable.nyummy_ic_star_filled),
        contentDescription = stringResource(R.string.collection_rare_description),
        tint = NyummyTheme.colors.data.coin,
        modifier = modifier.size(size),
    )
}

/** 못 모은 그림의 안쪽 테두리(검정 5%). */
@Composable
internal fun LockedRimColor() = NyummyTheme.colors.content.primary.copy(alpha = LockedRimAlpha)

/** 카드의 처음 만난 날("12월 3일", 기기 언어 형식, 연도 없음). */
@Composable
internal fun shortDate(date: ZonedDateTime?): String {
    date ?: return ""
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "MMMd")
    return date.format(DateTimeFormatter.ofPattern(pattern, locale))
}

/** 상세의 처음 만난 날("2026년 12월 3일", 기기 언어 형식). */
@Composable
internal fun longDate(date: ZonedDateTime?): String {
    date ?: return ""
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    return date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale))
}

/** 카드 그림 비율(가로 2 : 세로 3). */
internal const val CardRatio = 2f / 3f

private val HeaderHeight = 40.dp
private val CountPillBorder = 2.dp
private val CountPillPadding = 14.dp
private val ChevronSize = 14.dp
private val ChipRowTopPadding = 6.dp
private val DotOverflow = 3.dp
private val RowVerticalPadding = 14.dp
private val CoinSize = 14.dp
private const val ClaimedCoinAlpha = 0.5f
private val ClaimButtonHeight = 32.dp
private val CardStarSize = 13.dp
private val NewTagVerticalPadding = 3.dp
private const val LockedRimAlpha = 0.05f
private val UnreadDotSize = 9.dp
