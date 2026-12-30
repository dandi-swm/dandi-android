package com.dandi.nyummy.collection.presentation.component

import android.text.format.DateFormat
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.collection.entity.CutsceneBundleProgressVO
import com.dandi.nyummy.collection.entity.CutsceneBundleRewardStatus
import com.dandi.nyummy.collection.entity.CutsceneVO
import com.dandi.nyummy.collection.presentation.R
import com.dandi.nyummy.collection.presentation.model.chipRes
import com.dandi.nyummy.collection.presentation.model.cutsceneName
import com.dandi.nyummy.collection.presentation.model.lockedCaptionRes
import com.dandi.nyummy.collection.presentation.model.nameRes
import com.dandi.nyummy.common.presentation.R as CommonR
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyBadge
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyBadgeTone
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
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList

/** 기존 빨간 점(9, content/danger, bg/surface 테두리 hairline). 우편함 줄과 같은 크기다(공통 치수는 common 안에서만 쓴다). */
@Composable
internal fun CollectionUnreadDot(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(UnreadDotSize)
            .background(NyummyTheme.colors.bg.surface, CircleShape)
            .padding(NyummyTheme.borderWidth.hairline)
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
            .heightIn(min = HeaderHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NyummyText(
            text = stringResource(R.string.collection_title),
            // 글자를 크게 키운 기기에서는 줄을 내려 잘리지 않게 하고(최대 세 줄), 낱말 가운데서 끊지 않는다.
            style = NyummyTheme.typography.displayL.copy(lineBreak = PhraseLineBreak),
            color = NyummyTheme.colors.content.primary,
            maxLines = 3,
            modifier = Modifier.weight(1f),
        )
        // 도감을 읽기 전에는 "0 / 0" 알약을 그리지 않는다(눌러도 빈 현황 시트가 열린다).
        if (!showCount) return@Row
        val shape = RoundedCornerShape(NyummyTheme.radius.full)
        Row(
            modifier = Modifier
                .semantics(mergeDescendants = true) { contentDescription = description }
                .nyummyClickable(onClick = onCountClick, singleClick = true)
                .heightIn(min = HeaderHeight)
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
    bundles: ImmutableList<CutsceneBundleProgressVO>,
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
                val newStory = stringResource(CommonR.string.nyummy_new_story)
                NyummyChip(
                    text = stringResource(progress.bundle.chipRes),
                    selected = isSelected,
                    onClick = { onSelect(progress.bundle) },
                    // 빨간 점이 있으면 화면 읽기가 "새 이야기"를 읽는다.
                    modifier = Modifier
                        .bringIntoViewRequester(requester)
                        .semantics { if (progress.hasNew) stateDescription = newStory },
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
 * @param claimLocked 어느 묶음이든 보상을 받는 중. 다른 묶음의 받기 버튼도 꺼진 모양으로 둔다.
 */
@Composable
internal fun CollectionBundleRow(
    progress: CutsceneBundleProgressVO,
    claiming: Boolean,
    onClaim: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    claimLocked: Boolean = claiming,
) {
    val colors = NyummyTheme.colors
    val shape = RoundedCornerShape(NyummyTheme.radius.m)
    val claimed = progress.rewardStatus == CutsceneBundleRewardStatus.CLAIMED
    val claimable = progress.rewardStatus == CutsceneBundleRewardStatus.CLAIMABLE
    // 글자를 크게 키운 기기에서는 받기 버튼을 아래 줄로 내려 이름과 보상 줄이 넓게 쓰게 한다(보통 글자는 한 줄 그대로).
    val stacked = LocalDensity.current.fontScale >= StackedFontScale
    val outer = modifier
        .fillMaxWidth()
        .background(colors.bg.surface, shape)
        .border(NyummyTheme.borderWidth.hairline, colors.border.default, shape)
        .padding(horizontal = NyummyTheme.spacing.s16, vertical = if (compact) NyummyTheme.spacing.s10 else RowVerticalPadding)
    val info: @Composable (Modifier) -> Unit = { infoModifier ->
        Column(
            modifier = infoModifier,
            verticalArrangement = Arrangement.spacedBy(if (compact) NyummyTheme.spacing.s6 else NyummyTheme.spacing.s8),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // 이름이 길면 이름만 줄바꿈하고 모은 수는 온전히 보인다. 빨간 점은 이름 첫 줄 옆에 붙인다.
                Box(Modifier.weight(1f)) {
                    val showsDot = compact && progress.hasNew
                    val dotGap = NyummyTheme.spacing.s6
                    // 이름이 두 줄이 되면 글 상자가 줄 너비를 다 채우므로, 첫 줄 글이 끝나는 자리를 재서 점을 붙인다.
                    var firstLineEnd by remember { mutableIntStateOf(0) }
                    NyummyText(
                        text = stringResource(progress.bundle.nameRes),
                        style = NyummyTheme.typography.labelM.copy(lineBreak = PhraseLineBreak),
                        color = colors.content.primary,
                        // 줄 수를 막지 않는다. 큰 글자에서도 이름이 "Every…"처럼 잘리지 않게 한다.
                        modifier = if (showsDot) Modifier.padding(end = dotGap + UnreadDotSize) else Modifier,
                        onTextLayout = { firstLineEnd = it.getLineRight(0).roundToInt() },
                    )
                    if (showsDot) {
                        // 이름 첫 줄의 가운데 높이에 맞춘다(한 줄이면 전과 같은 자리다).
                        val firstLineHeight = with(LocalDensity.current) { NyummyTheme.typography.labelM.lineHeight.toDp() }
                        val gapPx = with(LocalDensity.current) { dotGap.roundToPx() }
                        Box(
                            modifier = Modifier
                                .offset { IntOffset(firstLineEnd + gapPx, 0) }
                                .height(firstLineHeight),
                            contentAlignment = Alignment.Center,
                        ) { CollectionUnreadDot() }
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
                    style = NyummyTheme.typography.bodyS.copy(lineBreak = PhraseLineBreak),
                    color = if (claimed) colors.content.quiet else colors.content.secondary,
                    // 큰 글자의 일본어는 세 줄이 넘을 수 있어 줄 수를 막지 않는다(코인 수가 잘리지 않게).
                )
            }
        }
    }
    val action: @Composable () -> Unit = {
        if (claimed) {
            Box(Modifier.heightIn(min = ClaimButtonHeight), contentAlignment = Alignment.Center) {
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
                enabled = claimable && !claiming && !claimLocked,
            )
        }
    }
    if (stacked) {
        Column(modifier = outer, verticalArrangement = Arrangement.spacedBy(NyummyTheme.spacing.s12)) {
            info(Modifier.fillMaxWidth())
            Box(Modifier.align(Alignment.End)) { action() }
        }
    } else {
        Row(
            modifier = outer,
            horizontalArrangement = Arrangement.spacedBy(NyummyTheme.spacing.s12),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            info(Modifier.weight(1f))
            action()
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
    val lockedTitle = stringResource(R.string.collection_locked_title)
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
                minFontScale = CardNameMinFontScale,
                // 화면 읽기가 "물음표 물음표 물음표"로 읽지 않게 못 모은 카드는 "아직 못 만났어요"로 읽힌다.
                modifier = if (locked) Modifier.clearAndSetSemantics { contentDescription = lockedTitle } else Modifier,
            )
            NyummyText(
                text = if (locked) stringResource(cutscene.bundle.lockedCaptionRes) else shortDate(cutscene.firstMetAt),
                style = NyummyTheme.typography.bodyS,
                color = colors.content.tertiary,
                maxLines = 1,
                minFontScale = CardNameMinFontScale,
            )
        }
    }
}

/** NEW 알약. 공통 상태 배지의 Success 톤(brandSubtle 바탕, brand 글자)이다. */
@Composable
internal fun NewTag(modifier: Modifier = Modifier) {
    NyummyBadge(text = stringResource(R.string.collection_new), modifier = modifier, tone = NyummyBadgeTone.Success)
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
    val locale = LocalConfiguration.current.locales[0]
    val pattern = DateFormat.getBestDateTimePattern(locale, "MMMd")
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

/** 좁은 화면에서 긴 이름이 카드 폭을 넘으면 원래 크기의 80%까지 줄여 다 보이게 한다. */
internal const val CardNameMinFontScale = 0.8f
private const val LockedRimAlpha = 0.05f
private val UnreadDotSize = 9.dp

/** 이 배율부터 묶음 행의 받기 버튼을 아래 줄로 내린다. 기기 글자 크기 최대(200%)와 그 앞 단계에서 이름이 잘렸다. */
private const val StackedFontScale = 1.5f

private val PhraseLineBreak = LineBreak.Paragraph.copy(wordBreak = LineBreak.WordBreak.Phrase)
