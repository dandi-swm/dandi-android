package com.dandi.nyummy.mailbox.presentation.opening

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dandi.nyummy.common.presentation.R as CommonR
import com.dandi.nyummy.common.presentation.designsystem.theme.NyummyTheme
import com.dandi.nyummy.common.presentation.designsystem.token.NyummyRewardScenePalette as Palette
import com.dandi.nyummy.common.presentation.reward.RewardStageWindowEffect
import com.dandi.nyummy.common.presentation.reward.rememberReducedMotion
import com.dandi.nyummy.common.presentation.reward.scene.BackOut
import com.dandi.nyummy.common.presentation.reward.scene.CenterX
import com.dandi.nyummy.common.presentation.reward.scene.ChestGrade
import com.dandi.nyummy.common.presentation.reward.scene.ChestImages
import com.dandi.nyummy.common.presentation.reward.scene.ClosedPose
import com.dandi.nyummy.common.presentation.reward.scene.Out
import com.dandi.nyummy.common.presentation.reward.scene.Reveal
import com.dandi.nyummy.common.presentation.reward.scene.SceneClock
import com.dandi.nyummy.common.presentation.reward.scene.SceneMetrics
import com.dandi.nyummy.common.presentation.reward.scene.SceneShadow
import com.dandi.nyummy.common.presentation.reward.scene.SceneSlot
import com.dandi.nyummy.common.presentation.reward.scene.SceneStage
import com.dandi.nyummy.common.presentation.reward.scene.SceneText
import com.dandi.nyummy.common.presentation.reward.scene.SceneWidth
import com.dandi.nyummy.common.presentation.reward.scene.chestScene
import com.dandi.nyummy.common.presentation.reward.scene.lerp
import com.dandi.nyummy.common.presentation.reward.scene.progress
import com.dandi.nyummy.common.presentation.reward.scene.rememberChestImages
import com.dandi.nyummy.common.presentation.reward.scene.rememberClosedChests
import com.dandi.nyummy.common.presentation.reward.scene.rememberSceneClock
import com.dandi.nyummy.common.presentation.reward.scene.rememberSceneImages
import com.dandi.nyummy.common.presentation.reward.scene.reveal
import com.dandi.nyummy.common.presentation.reward.scene.sceneButtonBottom
import com.dandi.nyummy.common.presentation.reward.scene.textStyle
import com.dandi.nyummy.mailbox.presentation.R
import com.dandi.nyummy.mailbox.presentation.list.BoxOpeningFailure
import com.dandi.nyummy.mailbox.presentation.list.BoxRewardUiModel
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.ceil
import kotlinx.collections.immutable.ImmutableList

/**
 * 우편을 하나씩 또는 모두 받을 때 화면 전체를 덮는 장면. 닫힌 상자가 떨어져 서버 답을 기다리다가,
 * 답이 오면 열리며 받은 것이 솟는다. 받지 못하면 상자는 닫힌 채로 두고 그렇다고 적는다.
 *
 * 뒤로 가기는 재생 중이면 마지막 모습으로 넘기고, 끝났거나 받지 못했으면 닫는다. 답을 기다리는 동안에는 막는다.
 *
 * @param chest 열 상자의 등급. 상자 없이 물건만 받으면 null
 * @param mailTitle 제목 위에 작게 적는 상자 우편의 제목. 상자가 없거나 모두 받기면 빈 값이다
 * @param title 받았을 때의 제목
 * @param rewards 받은 것. 답이 오기 전에는 null이다
 * @param failure 받지 못한 까닭. 받지 못한 것이 아니면 null이다
 */
@Composable
internal fun RewardBoxOpeningDialog(
    chest: ChestGrade?,
    isClaimAll: Boolean,
    mailTitle: String,
    title: String,
    rewards: ImmutableList<BoxRewardUiModel>?,
    failure: BoxOpeningFailure?,
    onClose: () -> Unit,
) {
    var onBack by remember { mutableStateOf({}) }
    Dialog(
        onDismissRequest = { onBack() },
        properties = DialogProperties(dismissOnClickOutside = false, usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        // 도감 보상 받기와 같은 창 설정으로 바 뒤까지 무대를 편다.
        RewardStageWindowEffect()
        RewardBoxOpening(chest, isClaimAll, mailTitle, title, rewards, failure, onBackChange = { onBack = it }, onClose = onClose)
    }
}

@Composable
private fun RewardBoxOpening(
    grade: ChestGrade?,
    isClaimAll: Boolean,
    mailTitle: String,
    title: String,
    rewards: ImmutableList<BoxRewardUiModel>?,
    failure: BoxOpeningFailure?,
    onBackChange: (() -> Unit) -> Unit,
    onClose: () -> Unit,
) {
    val hasChest = grade != null
    val chest = grade?.let { rememberChestImages(it) }
    val metrics = rememberWindowMetrics()
    val wait = remember(hasChest, isClaimAll) { WaitScene.of(hasChest, isClaimAll) }
    val compactRaise = (sceneButtonBottom(CompactButtonBottom) - CompactButtonBottom).value
    val scene = remember(rewards, hasChest, isClaimAll, metrics, compactRaise) {
        rewards?.let { BoxScene.of(hasChest, isClaimAll, it, metrics, compactRaise) }
    }
    val contents = remember(rewards) { rewards?.let(::slotContents).orEmpty() }
    val images = remember(contents) { contents.mapNotNull { (it as? SlotContent.Item)?.image } }
    val isImagesReady = rememberImagesReady(images, metrics.itemPixels(scene?.layout))
    // 연 적이 있으면 화면이 다시 만들어져도 그림을 다시 기다리며 상자를 닫지 않는다.
    var hasOpened by rememberSaveable { mutableStateOf(false) }
    val clock = rememberSceneClock(
        endSec = scene?.opening?.endSec ?: wait.holdAt,
        ready = !hasChest || chest != null,
        haptics = wait.hapticsWith(scene),
        holdAt = wait.holdAt,
        opening = scene?.opening?.takeIf { isImagesReady || hasOpened },
    )
    if (scene != null && clock.isReleased) SideEffect { hasOpened = true }
    // 떨어지던 상자는 바닥에 닿은 뒤에 멈춘다.
    val canStop by remember(clock) { derivedStateOf { !hasChest || clock.time >= Landed } }
    if (failure != null && canStop) {
        SideEffect { onBackChange(onClose) }
        val pose = remember { wait.motion?.closedAt(clock.time, clock.held, wait) ?: ClosedPose() }
        ClaimFailedStage(failure, wait, chest, pose, stoppedAt = remember { clock.time + clock.held }, onClose = onClose)
        return
    }
    SideEffect { onBackChange { if (clock.isButtonReady) onClose() else clock.skip() } }

    val standIn = chest?.closed ?: if (hasChest) null else rememberClosedChests(StandInGrades)?.values?.first()
    val coin = rememberSceneImages(CoinImage)?.first()
    scene?.layout?.let { layout ->
        contents.forEachIndexed { index, content ->
            val slot = layout.slots[index]
            if (content is SlotContent.Item) {
                SwapLateImage(content.image, clock, scene.flight.launch + slot.delay, scene.flight.landingOf(slot))
            }
        }
    }
    SceneStage(
        clock = clock,
        cta = scene?.cta ?: Hidden,
        description = rewards?.let { rewardDescription(mailTitle, title, it) }.orEmpty(),
        buttonText = stringResource(R.string.mailbox_box_open_continue),
        onButtonClick = onClose,
        draw = { stage, time ->
            // 멈춘 자세까지는 기다리는 장면이, 그 뒤로는 답에 맞는 장면이 그린다.
            val shown = scene?.takeIf { clock.isReleased || time > wait.holdAt }
            val drawSlots = shown?.layout?.let { layout ->
                { mouthY: Float?, inside: Boolean ->
                    contents.forEachIndexed { index, content ->
                        val slot = layout.slots[index]
                        val pose = shown.flight.poseOf(slot, time, mouthY)
                        if (pose != null && inside == (mouthY != null && pose.isInside(mouthY))) {
                            val alpha = if (mouthY == null) Out.transform(progress(pose.rise, 0f, 0.25f)) else 1f
                            drawSlot(content, slot.size, pose, alpha, coin, standIn)
                        }
                    }
                }
            }
            val motion = shown?.motion ?: wait.motion
            if (motion != null) {
                chestScene(
                    motion, chest, stage, time,
                    closed = motion.closedAt(time, clock.held, wait),
                    rewards = drawSlots?.let { draw -> { mouthY, inside -> draw(mouthY, inside) } },
                )
            } else {
                chestlessStage(stage)
                if (shown == null) waitingLight(stage, time + clock.held) else answerLight(stage, time, hasWaited = clock.held > 0f)
                drawSlots?.invoke(null, false)
            }
        },
        buttonBottom = if (scene?.layout?.isCompact == true) CompactButtonBottom else 52.dp,
    ) { stage ->
        if (scene != null && rewards != null) SceneTexts(grade, mailTitle, title, scene, rewards, clock, stage)
    }
}

@Composable
private fun BoxScope.SceneTexts(
    grade: ChestGrade?,
    mailTitle: String,
    title: String,
    scene: BoxScene,
    rewards: List<BoxRewardUiModel>,
    clock: SceneClock,
    metrics: SceneMetrics,
) {
    val typography = NyummyTheme.typography
    if (mailTitle.isNotBlank()) {
        SceneSlot(metrics, top = scene.headlineTop - MailTitleRise, height = MailTitleHeight, margin = TextMargin) {
            SceneText(
                text = mailTitle,
                style = metrics.textStyle(typography.labelM, size = 14f, lineHeight = 1.2f, letterSpacing = -0.1f, shadow = null),
                color = Palette.SubCream,
                maxLines = 1,
                modifier = Modifier.graphicsLayer { alpha = 0.92f * clock.value { scene.headline.at(it) } },
            )
        }
    }
    val headlineSize = if (scene.layout?.isCompact == true) CompactHeadlineSize / metrics.scale else HeadlineSize
    SceneSlot(metrics, top = scene.headlineTop, height = headlineSize * HeadlineLineHeight, margin = TextMargin) {
        SceneText(
            text = title,
            style = metrics.textStyle(typography.displayL, headlineSize, HeadlineLineHeight, letterSpacing = -0.25f, shadow = HeadlineShadow),
            color = Palette.Cream,
            maxLines = 1,
            minFontScale = MinHeadlineScale,
            modifier = Modifier.reveal(clock, scene.headline, metrics.dp(if (scene.layout == null) 10f else 8f)),
        )
    }
    val layout = scene.layout
    if (layout == null) {
        rewards.filterIsInstance<BoxRewardUiModel.Coin>().firstOrNull()?.let { Amount(it.quantity, grade, scene, clock, metrics) }
        return
    }
    layout.slots.forEachIndexed { index, slot ->
        val isMore = rewards.size > MaxSlots && index == MaxSlots - 1
        if (isMore) MoreCount(rewards.size - index, slot, scene, clock, metrics)
        SlotLabel(if (isMore) null else rewards.getOrNull(index) ?: return@forEachIndexed, index, slot, scene, clock, metrics)
    }
}

/** 받은 코인 "+59". 작게 튀어 오르며 나타난다. */
@Composable
private fun BoxScope.Amount(quantity: Int, grade: ChestGrade?, scene: BoxScene, clock: SceneClock, metrics: SceneMetrics) {
    val motion = scene.motion ?: return
    val start = motion.amount.start
    SceneSlot(metrics, top = motion.amountTop, height = motion.amountSize, margin = 0f) {
        SceneText(
            text = stringResource(R.string.mailbox_box_reward_coin, quantity),
            style = metrics.textStyle(NyummyTheme.typography.numberXl, motion.amountSize, 1f, letterSpacing = -1.5f, shadow = AmountShadow),
            color = if (grade == ChestGrade.Gold) Palette.AmountRare else Palette.Amount,
            maxLines = 1,
            modifier = Modifier.graphicsLayer {
                alpha = clock.value { Reveal(start, start + 0.1f).at(it) }
                translationY = metrics.dp(12f).toPx() * (1f - clock.value { Reveal(start, start + 0.15f).at(it) })
                val scale = clock.value { lerp(0.58f, 1f, motion.amount.at(it, BackOut)) }
                scaleX = scale
                scaleY = scale
            },
        )
    }
}

/** 물건 아래 이름. 코인은 받은 수를 금빛으로 크게 적는다. [reward]가 null이면 "더 받았어요" 칸이다. */
@Composable
private fun BoxScope.SlotLabel(reward: BoxRewardUiModel?, index: Int, slot: RewardSlot, scene: BoxScene, clock: SceneClock, metrics: SceneMetrics) {
    val typography = NyummyTheme.typography
    val flight = scene.flight
    val start = (scene.layout ?: return).labelsStart + index * flight.labelStagger
    val isCoin = reward is BoxRewardUiModel.Coin
    val style = if (isCoin) {
        metrics.textStyle(typography.numberXl, slot.labelSize * CoinLabelScale, 1.1f, letterSpacing = -0.4f, shadow = LabelShadow)
    } else {
        // 두 줄이면 길이를 고르게 나눠 "ー"나 "ン" 하나만 다음 줄로 떨어지지 않게 한다.
        metrics.textStyle(typography.labelM, slot.labelSize, 1.24f, shadow = LabelShadow).copy(lineBreak = LabelLineBreak)
    }
    Box(
        Modifier.align(Alignment.TopCenter).offset(metrics.dp(slot.x - CenterX), metrics.dp(slot.labelY)).width(metrics.dp(slot.labelWidth)),
        contentAlignment = Alignment.TopCenter,
    ) {
        SceneText(
            text = when (reward) {
                null -> stringResource(R.string.mailbox_box_reward_more)
                is BoxRewardUiModel.Coin -> rewardLabel(reward)
                is BoxRewardUiModel.Item -> fittedItemLabel(reward, style, metrics.dp(slot.labelWidth))
            },
            style = style,
            color = if (isCoin) Palette.AmountRare else Palette.Cream,
            maxLines = if (isCoin) 1 else ItemLabelLines,
            // 큰 글자에서 긴 이름이 잘리면 기준 크기까지 줄인다.
            minFontScale = MinLabelScale,
            modifier = Modifier.reveal(clock, Reveal(start, start + flight.labelDuration), metrics.dp(flight.labelRise)),
        )
    }
}

/** 물건 이름과 수량. 글자를 가장 작게 줄여도 칸에 넘치면 이름만 줄여, 뒤에 붙은 수량이 잘리지 않게 한다. */
@Composable
private fun fittedItemLabel(item: BoxRewardUiModel.Item, style: TextStyle, width: Dp): String {
    if (item.quantity <= 1) return item.name
    val template = stringResource(R.string.mailbox_box_reward_item_count)
    val locale = LocalConfiguration.current.locales[0]
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    return remember(item, style, width, template, locale, density) {
        with(density) {
            val smallest = style.copy(fontSize = (style.fontSize.toPx() * MinLabelScale).toSp())
            val constraints = Constraints(maxWidth = width.roundToPx())
            fitItemLabel(item.name, label = { template.format(locale, it, item.quantity) }) { label ->
                !measurer.measure(label, smallest, maxLines = ItemLabelLines, constraints = constraints).hasVisualOverflow
            }
        }
    }
}

/** [name]을 넣은 [label]이 [fits]에 맞을 때까지 이름을 끝에서부터 줄이고 "…"를 붙인다. */
internal fun fitItemLabel(name: String, label: (name: String) -> String, fits: (label: String) -> Boolean): String {
    val full = label(name)
    if (fits(full)) return full
    val shortened = (name.length - 1 downTo 1).asSequence().map { label(name.take(it).trimEnd() + "…") }
    return shortened.firstOrNull(fits) ?: label("…")
}

/** 마지막 칸의 "+4". 다른 물건과 함께 솟는다. */
@Composable
private fun BoxScope.MoreCount(count: Int, slot: RewardSlot, scene: BoxScene, clock: SceneClock, metrics: SceneMetrics) {
    val mouthY = scene.motion?.let { it.floorY + metrics.slack - it.chestSize * 0.34f }
    SceneText(
        text = stringResource(R.string.mailbox_box_reward_more_count, count),
        style = metrics.textStyle(NyummyTheme.typography.numberXl, slot.size * 0.56f, 1f, shadow = HeadlineShadow),
        color = Palette.AmountRare,
        maxLines = 1,
        modifier = Modifier
            .align(Alignment.TopCenter)
            .offset(metrics.dp(slot.x - CenterX), metrics.dp(slot.y - slot.size * 0.28f))
            .graphicsLayer {
                val pose = { time: Float -> scene.flight.poseOf(slot, time, mouthY) }
                alpha = clock.value { progress(pose(it)?.rise ?: 0f, 0.12f, 0.3f) }
                val scale = clock.value { pose(it)?.scale ?: 0f }
                scaleX = scale
                scaleY = scale
                translationX = metrics.dp(1f).toPx() * clock.value { (pose(it)?.x ?: slot.x) - slot.x }
                translationY = metrics.dp(1f).toPx() * clock.value { (pose(it)?.y ?: slot.y) - slot.y }
            },
    )
}

/** 받지 못했을 때. 상자는 닫힌 채 그 자리에 서고 새던 빛만 꺼진다. 확인을 누를 때까지 닫히지 않는다. */
@Composable
private fun ClaimFailedStage(
    failure: BoxOpeningFailure,
    wait: WaitScene,
    chest: ChestImages?,
    pose: ClosedPose,
    stoppedAt: Float,
    onClose: () -> Unit,
) {
    val clock = rememberSceneClock(FailedEndSec, ready = true, haptics = emptyList(), reducedMotion = false)
    if (rememberReducedMotion()) LaunchedEffect(clock) { clock.finish() }
    val title = stringResource(if (failure == BoxOpeningFailure.AlreadyGone) R.string.mailbox_already_gone else R.string.mailbox_box_failed_title)
    val body = if (failure == BoxOpeningFailure.AlreadyGone) null else stringResource(R.string.mailbox_box_failed_body)
    SceneStage(
        clock = clock,
        cta = FailedCta,
        description = listOfNotNull(title, body).joinToString("\n"),
        buttonText = stringResource(R.string.mailbox_box_failed_confirm),
        onButtonClick = onClose,
        draw = { metrics, time ->
            val lightLeft = 1f - Out.transform(progress(time, 0f, 0.22f))
            if (wait.motion != null) {
                chestScene(wait.motion, chest, metrics, wait.holdAt, closed = pose.settled(Out.transform(progress(time, 0f, 0.18f)), lightLeft))
            } else {
                chestlessStage(metrics)
                waitingLight(metrics, stoppedAt, lightLeft)
            }
        },
        ctaRise = 8f,
    ) { metrics ->
        val top = if (wait.motion != null) FailedTop else FailedTopChestless + metrics.slack / 2
        Column(
            modifier = Modifier.align(Alignment.TopCenter).offset(y = metrics.dp(top)).width(metrics.dp(SceneWidth - 28f * 2))
                .reveal(clock, FailedMessage, metrics.dp(6f)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(metrics.dp(12f)),
        ) {
            SceneText(title, metrics.textStyle(NyummyTheme.typography.displayL, size = 26f, lineHeight = 1.3f), Palette.Cream)
            if (body != null) {
                SceneText(body, metrics.textStyle(NyummyTheme.typography.bodyM, size = 15f, lineHeight = 1.42f, shadow = null), Palette.SubCream)
            }
        }
    }
}

/** 멈춘 자세에서 바로 선 자세로 [amount]만큼 돌아온 자세. */
private fun ClosedPose.settled(amount: Float, light: Float) = ClosedPose(
    lerp(drop, 0f, amount), lerp(rotation, 0f, amount), lerp(scaleX, 1f, amount), lerp(scaleY, 1f, amount), seam * light,
)

@Composable
private fun rewardLabel(reward: BoxRewardUiModel): String = when (reward) {
    is BoxRewardUiModel.Coin -> stringResource(R.string.mailbox_box_reward_coin, reward.quantity)
    is BoxRewardUiModel.Item ->
        if (reward.quantity > 1) stringResource(R.string.mailbox_box_reward_item_count, reward.name, reward.quantity) else reward.name
}

@Composable
private fun rewardDescription(mailTitle: String, title: String, rewards: List<BoxRewardUiModel>): String {
    // 화면에는 "+59"만 적지만 읽어 줄 때는 코인이라고 말한다.
    val labels = rewards.map { reward ->
        when (reward) {
            is BoxRewardUiModel.Coin ->
                stringResource(CommonR.string.nyummy_coin_description, NumberFormat.getNumberInstance(Locale.KOREA).format(reward.quantity))
            is BoxRewardUiModel.Item -> rewardLabel(reward)
        }
    }
    return (listOf(mailTitle, title) + labels).filter { it.isNotBlank() }.joinToString("\n")
}

@Composable
private fun rememberWindowMetrics(): SceneMetrics {
    val window = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current
    return remember(window, density) { with(density) { SceneMetrics(window.width.toDp(), window.height.toDp()) } }
}

/** 아이템 그림을 읽을 크기(px). 방 배경은 잘라 채우고 솟을 때 조금 커지므로 칸보다 넉넉히 읽는다. */
@Composable
private fun SceneMetrics.itemPixels(layout: RewardLayout?): Int {
    val size = layout?.slots?.maxOf { it.size } ?: return 1
    return ceil(size * scale * LocalDensity.current.density * ItemReadScale).toInt()
}

private val CoinImage = listOf(CommonR.drawable.nyummy_chest_coin)
private val StandInGrades = listOf(ChestGrade.Bronze)
private val Hidden = Reveal(Float.MAX_VALUE / 2, Float.MAX_VALUE)
private val LabelLineBreak = LineBreak(LineBreak.Strategy.Balanced, LineBreak.Strictness.Strict, LineBreak.WordBreak.Phrase)

// 그림자 번짐은 기준 값(pt)의 0.72배가 안드로이드 글자 그림자 반지름이다.
private val HeadlineShadow = SceneShadow(Palette.TextShadow.copy(alpha = 0.42f), y = 3f, blur = 5.7f)
private val LabelShadow = SceneShadow(Palette.TextShadow.copy(alpha = 0.65f), y = 2f, blur = 3.6f)
private val AmountShadow = SceneShadow(Palette.AmountShadow.copy(alpha = 0.44f), y = 6f, blur = 0f)

private val CompactButtonBottom = 28.dp
private const val MinLabelScale = 0.77f
private const val ItemLabelLines = 2
private const val TextMargin = 24f
private const val MailTitleRise = 26f
private const val MailTitleHeight = 16.8f
private const val HeadlineSize = 28f
private const val CompactHeadlineSize = 23f
private const val HeadlineLineHeight = 1.22f
private const val MinHeadlineScale = 0.6f
private const val CoinLabelScale = 1.6f
private const val ItemReadScale = 1.5f

private const val FailedEndSec = 0.3f
private val FailedMessage = Reveal(0.02f, 0.26f)
private val FailedCta = Reveal(0.1f, 0.3f)
private const val FailedTop = 168f
private const val FailedTopChestless = 344f
