package com.dandi.nyummy.meal.presentation.component.ceremony

import androidx.activity.compose.LocalActivity
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.dandi.nyummy.common.presentation.designsystem.theme.NyummyTheme
import com.dandi.nyummy.common.presentation.designsystem.token.NyummyRewardScenePalette as Palette
import com.dandi.nyummy.common.presentation.reward.scene.BackOut
import com.dandi.nyummy.common.presentation.reward.scene.CenterX
import com.dandi.nyummy.common.presentation.reward.scene.ChestGrade
import com.dandi.nyummy.common.presentation.reward.scene.ChestPose
import com.dandi.nyummy.common.presentation.reward.scene.ClosedChest
import com.dandi.nyummy.common.presentation.reward.scene.InOut
import com.dandi.nyummy.common.presentation.reward.scene.Key
import com.dandi.nyummy.common.presentation.reward.scene.MailboxMotes
import com.dandi.nyummy.common.presentation.reward.scene.Out
import com.dandi.nyummy.common.presentation.reward.scene.Reveal
import com.dandi.nyummy.common.presentation.reward.scene.SceneClock
import com.dandi.nyummy.common.presentation.reward.scene.SceneFontScale
import com.dandi.nyummy.common.presentation.reward.scene.SceneMetrics
import com.dandi.nyummy.common.presentation.reward.scene.SceneShadow
import com.dandi.nyummy.common.presentation.reward.scene.SceneSlot
import com.dandi.nyummy.common.presentation.reward.scene.SceneText
import com.dandi.nyummy.common.presentation.reward.scene.at
import com.dandi.nyummy.common.presentation.reward.scene.closedChest
import com.dandi.nyummy.common.presentation.reward.scene.glow
import com.dandi.nyummy.common.presentation.reward.scene.lerp
import com.dandi.nyummy.common.presentation.reward.scene.lightMotes
import com.dandi.nyummy.common.presentation.reward.scene.floorShadow
import com.dandi.nyummy.common.presentation.reward.scene.rememberSceneClock
import com.dandi.nyummy.common.presentation.reward.scene.stageBackground
import com.dandi.nyummy.common.presentation.reward.scene.textStyle
import com.dandi.nyummy.common.presentation.reward.scene.track
import com.dandi.nyummy.meal.entity.RewardBoxGrade
import com.dandi.nyummy.meal.presentation.R
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/** 식사 기록 뒤 상자 장면의 상태. 뒤의 마무리 화면과 우편 아이콘도 [isDelivered]와 [clock]에 맞춰 바뀐다. */
@Stable
internal class MailboxSceneState(val grade: ChestGrade, val motion: MailboxSceneMotion, val clock: SceneClock) {
    /** 상자가 우편함에 닿았는지. */
    val isDelivered: Boolean by derivedStateOf { clock.time >= motion.flight.end }

    /** 어두운 무대가 화면을 반 넘게 덮었는지. */
    val isStageDark: Boolean by derivedStateOf { !clock.isWaiting && motion.stageAlphaAt(clock.time) > 0.5f }

    /** 무대가 조금이라도 보이는지. 그동안은 아래 마무리 화면을 누르거나 읽지 못하게 한다. */
    val isStageShown: Boolean by derivedStateOf { !clock.isWaiting && motion.stageAlphaAt(clock.time) > 0f }

    /** 지금 상자의 등급. */
    val shownGrade: ChestGrade by derivedStateOf { motion.gradeAt(clock.time) }

    /** 우편 아이콘이 상자를 삼키기 시작한 뒤 지난 시간(초). 시작하기 전과 삼키지 않는 움직임 줄이기에서는 0보다 작다. */
    val gulpSec: Float get() = if (motion.mailGulps) clock.time - (motion.flight.end - GulpLeadSec) else -1f
}

/** [chests]를 다 읽으면 재생한다. 장면이 끝나고 잠깐 머문 뒤 [onFinished]를 부른다. */
@Composable
internal fun rememberMailboxScene(
    grade: ChestGrade,
    chests: Map<ChestGrade, ClosedChest>?,
    reducedMotion: Boolean,
    onFinished: () -> Unit,
): MailboxSceneState {
    val motion = remember(grade, reducedMotion) { if (reducedMotion) grade.stillMailboxMotion() else grade.mailboxMotion }
    // 움직임 줄이기에서도 멈춘 상자를 잠깐 보인 뒤 우편함에 든 모습으로 넘어가야 해서, 움직이지 않는 값으로 똑같이 재생한다.
    val clock = rememberSceneClock(motion.endSec, ready = chests != null, haptics = motion.haptics, reducedMotion = false)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val latestOnFinished by rememberUpdatedState(onFinished)
    LaunchedEffect(clock) {
        snapshotFlow { clock.isFinished }.first { it }
        // 앱이 뒤로 가서 끝났으면 돌아온 뒤에 우편함에 든 모습을 보인다.
        lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) }
        delay(motion.holdMillis)
        latestOnFinished()
    }
    return remember(clock, motion) { MailboxSceneState(grade, motion, clock) }
}

/**
 * 마무리 화면을 무대로 덮고 상자를 보인 뒤, 무대가 걷히면 상자가 우편 아이콘으로 날아간다. 상자는 여기서 열지 않는다.
 * 화면 낭독기는 상자가 우편함에 닿았을 때 한 번 읽는다.
 *
 * @param mailCenter 우편 아이콘 가운데. [noteTop]은 마무리 화면 아래쪽 글상자의 윗변이다. 둘 다 이 화면 안의 px이고 재기 전에는 null이다
 */
@Composable
internal fun MailboxScene(
    state: MailboxSceneState,
    chests: Map<ChestGrade, ClosedChest>?,
    mailCenter: () -> Offset?,
    noteTop: () -> Float?,
    modifier: Modifier = Modifier,
) {
    val clock = state.clock
    if (state.isStageDark) LightSystemBarIcons()
    val description = "${stringResource(state.grade.titleRes)} ${stringResource(R.string.meal_ceremony_box_sent)}"
    BoxWithConstraints(
        modifier.fillMaxSize().clearAndSetSemantics {
            liveRegion = LiveRegionMode.Polite
            if (state.isDelivered) contentDescription = description
        },
    ) {
        val metrics = SceneMetrics(maxWidth, maxHeight)
        // 무대에 가려 보이지 않는 알림 안내가 눌리지 않게 누름을 삼킨다.
        if (state.isStageShown) Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } })
        Canvas(Modifier.fillMaxSize()) {
            // 그림을 기다리는 동안과 상자가 우편함에 든 뒤에는 마무리 화면만 보인다.
            if (clock.isWaiting || state.isDelivered) return@Canvas
            val unit = metrics.scale * density
            val mail = mailCenter()?.let { Offset(it.x / unit + metrics.left, it.y / unit) } ?: return@Canvas
            val floorY = min(metrics.height * FloorFraction, (noteTop() ?: size.height) / unit - NoteGap)
            metrics.draw(this) { mailboxScene(state.motion, chests, metrics, mail, floorY, clock.time) }
        }
        SceneFontScale { MailboxTitle(state, metrics) }
    }
}

/** 이 자리에 있는 동안 상태 바와 내비게이션 바를 어두운 바탕에 맞춘다. 무대가 걷히거나 화면을 떠나면 원래대로 되돌린다. */
@Composable
private fun LightSystemBarIcons() {
    val view = LocalView.current
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window) {
        val bars = WindowCompat.getInsetsController(window, view)
        val lightStatusBars = bars.isAppearanceLightStatusBars
        val lightNavigationBars = bars.isAppearanceLightNavigationBars
        bars.isAppearanceLightStatusBars = false
        bars.isAppearanceLightNavigationBars = false
        onDispose {
            bars.isAppearanceLightStatusBars = lightStatusBars
            bars.isAppearanceLightNavigationBars = lightNavigationBars
        }
    }
}

/** 상자 이름. 등급이 오를 때마다 새 이름이 작게 튀어 오른다. */
@Composable
private fun BoxScope.MailboxTitle(state: MailboxSceneState, metrics: SceneMetrics) {
    val motion = state.motion
    val clock = state.clock
    SceneSlot(metrics, top = TitleTop, height = TitleSize * TitleLineHeight, margin = 24f) {
        SceneText(
            text = stringResource(state.shownGrade.titleRes),
            style = metrics.textStyle(
                base = NyummyTheme.typography.displayL,
                size = TitleSize,
                lineHeight = TitleLineHeight,
                // 기준의 번짐 8pt는 안드로이드 글자 그림자 반지름으로 약 5.7이다.
                shadow = SceneShadow(Palette.TextShadow.copy(alpha = 0.48f), y = 3f, blur = 5.7f),
            ),
            color = if (state.shownGrade == ChestGrade.Gold) Palette.AmountRare else Palette.Cream,
            modifier = Modifier.graphicsLayer {
                val time = clock.time
                val start = motion.upgradeAt(time)?.at ?: motion.titleStart
                val fade = 1f - Reveal(motion.stageOut.start, motion.titleEnd).at(time)
                alpha = if (clock.isWaiting || time >= motion.titleEnd) 0f else Reveal(start, start + 0.12f).at(time) * fade
                val pop = lerp(0.78f, 1f, Reveal(start, start + 0.18f).at(time, BackOut))
                scaleX = pop
                scaleY = pop
            },
        )
    }
}

private fun DrawScope.mailboxScene(
    motion: MailboxSceneMotion,
    chests: Map<ChestGrade, ClosedChest>?,
    metrics: SceneMetrics,
    mail: Offset,
    floorY: Float,
    time: Float,
) {
    val stage = motion.stageAlphaAt(time)
    if (stage > 0f) {
        stageBackground(
            metrics.left, metrics.width, metrics.height, CenterX, floorY - 88f,
            dim = motion.stageDim?.at(time) ?: 1f, gold = motion.goldWash?.at(time) ?: 0f, alpha = stage,
        )
    }
    val chest = chests?.get(motion.gradeAt(time)) ?: return
    if (time >= motion.flight.start) {
        flyingChest(chest, motion.flight.at(time, InOut), Offset(CenterX, floorY), mail, maxX = metrics.left + metrics.width - 48f)
        return
    }
    val shake = motion.upgradeAt(time)?.shake?.at(time) ?: Offset.Zero
    translate(shake.x, shake.y) {
        val drop = motion.dropY.at(time)
        val scaleX = motion.scaleX.at(time)
        val near = (1f + drop / 300f).coerceIn(0f, 1f)
        floorShadow(
            CenterX, floorY + 4f, ChestSize * 0.46f * lerp(1.2f, 1f, near) * scaleX, 18f,
            alpha = lerp(0.1f, 0.4f, near * near) * stage,
        )
        motion.upgradeAt(time)?.let { upgradeLight(it, floorY, time - it.at) }
        val pose = ChestPose(floorY + drop, motion.rotation.at(time), scaleX, motion.scaleYAt(time))
        closedChest(chest, ChestSize, pose, motion.seamGlow.at(time))
    }
}

/** 등급이 오르며 상자 뒤에서 번지는 빛과 떠오르는 빛 알갱이. */
private fun DrawScope.upgradeLight(upgrade: ChestUpgrade, floorY: Float, elapsed: Float) {
    if (elapsed >= upgrade.glowSec) return
    val strength = 1f - Reveal(0f, upgrade.glowSec).at(elapsed)
    val isGold = upgrade.grade == ChestGrade.Gold
    val radius = if (isGold) 195f else 165f
    if (isGold) {
        glow(
            CenterX, floorY - 105f, radius, radius,
            0f to Palette.UpgradeGoldCenter.copy(alpha = strength * 0.65f),
            0.52f to Palette.UpgradeGoldMiddle.copy(alpha = strength * 0.3f),
            1f to Palette.LightDeepGold.copy(alpha = 0f),
        )
    } else {
        glow(
            CenterX, floorY - 105f, radius, radius,
            0f to Palette.UpgradeSilverCenter.copy(alpha = strength * 0.55f),
            0.5f to Palette.UpgradeSilverMiddle.copy(alpha = strength * 0.24f),
            1f to Palette.UpgradeSilverMiddle.copy(alpha = 0f),
        )
    }
    lightMotes(elapsed, CenterX, floorY - 110f, maxAlpha = if (isGold) 0.85f else 0.7f, upgrade.motes, MailboxMotes)
}

/** [from](바닥 가운데)에서 오른쪽으로 휘어 우편 아이콘 [mail]로 가는 상자. [maxX]를 넘지 않게 휘어 화면 끝에서 잘리지 않는다. */
private fun DrawScope.flyingChest(chest: ClosedChest, progress: Float, from: Offset, mail: Offset, maxX: Float) {
    val to = mail + Offset(0f, 10f)
    val delta = to - from
    val bend1 = from + Offset(delta.x * 0.5064f, delta.y * 0.2745f)
    val bend2 = Offset(min(maxX, from.x + delta.x * 0.8013f), from.y + delta.y * 0.719f)
    val rest = 1f - progress
    val at = from * (rest * rest * rest) + bend1 * (3f * rest * rest * progress) +
        bend2 * (3f * rest * progress * progress) + to * (progress * progress * progress)
    val pose = ChestPose(at.y, rotation = sin(progress * PI.toFloat()) * 16f, x = at.x)
    val alpha = 1f - ((progress - 0.86f) / 0.14f).coerceIn(0f, 1f)
    closedChest(chest, lerp(ChestSize, 34f, progress), pose, seam = 0f, alpha = alpha)
}

/** 상자를 받은 우편 아이콘의 크기. 꿀꺽 삼키듯 커졌다 돌아온다. */
internal val MailGulp = track(Key(0f, 1f, Out), Key(0.09f, 1.24f, Out), Key(0.2f, 0.95f, Out), Key(0.3f, 1f))

/** 우편 아이콘 둘레로 퍼지는 고리의 진행 정도와 걸리는 시간. */
internal const val MailRingSec = 0.38f

/** 서버 등급에 맞는 상자. 등급이 없으면 null이고 상자 장면을 하지 않는다. */
internal val RewardBoxGrade.chestGrade: ChestGrade?
    get() = when (this) {
        RewardBoxGrade.NONE -> null
        RewardBoxGrade.BRONZE -> ChestGrade.Bronze
        RewardBoxGrade.SILVER -> ChestGrade.Silver
        RewardBoxGrade.GOLD -> ChestGrade.Gold
    }

@get:StringRes
private val ChestGrade.titleRes: Int
    get() = when (this) {
        ChestGrade.Bronze -> R.string.meal_ceremony_box_bronze
        ChestGrade.Silver -> R.string.meal_ceremony_box_silver
        ChestGrade.Gold -> R.string.meal_ceremony_box_gold
    }

/** 상자 바닥의 높이(화면 높이의 비율). 아래쪽 글상자를 가리지 않게 그 위로 [NoteGap]만큼은 띄운다. */
private const val FloorFraction = 0.661f
private const val NoteGap = 30f
private const val ChestSize = 232f
private const val TitleTop = 162f
private const val TitleSize = 30f
private const val TitleLineHeight = 1.2f
private const val GulpLeadSec = 0.02f
