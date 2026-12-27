package com.dandi.nyummy.mailbox.presentation.opening

import androidx.compose.runtime.Immutable
import androidx.core.view.HapticFeedbackConstantsCompat as Haptic
import com.dandi.nyummy.common.presentation.reward.scene.ChestSceneMotion
import com.dandi.nyummy.common.presentation.reward.scene.ClosedPose
import com.dandi.nyummy.common.presentation.reward.scene.In
import com.dandi.nyummy.common.presentation.reward.scene.InOut
import com.dandi.nyummy.common.presentation.reward.scene.Key
import com.dandi.nyummy.common.presentation.reward.scene.Out
import com.dandi.nyummy.common.presentation.reward.scene.Reveal
import com.dandi.nyummy.common.presentation.reward.scene.SceneHaptic
import com.dandi.nyummy.common.presentation.reward.scene.SceneMetrics
import com.dandi.nyummy.common.presentation.reward.scene.SceneOpening
import com.dandi.nyummy.common.presentation.reward.scene.lerp
import com.dandi.nyummy.common.presentation.reward.scene.progress
import com.dandi.nyummy.common.presentation.reward.scene.track
import com.dandi.nyummy.mailbox.presentation.list.BoxRewardUiModel
import kotlin.math.PI
import kotlin.math.cos

/**
 * 답을 기다리는 장면. 무엇이 나올지 몰라 [motion]의 앞부분만 쓴다.
 *
 * @property motion 상자가 없으면 null이고 가운데 빛만 숨 쉰다
 * @property holdAt 이때까지 답이 없으면 멈춰 숨 쉰다
 * @property haptics 상자가 내려앉을 때의 진동. 답은 대개 그 뒤에 온다
 */
@Immutable
internal class WaitScene(val motion: ChestSceneMotion?, val holdAt: Float, val haptics: List<SceneHaptic> = emptyList()) {
    /** 지금 울릴 진동. 답이 와 [scene]이 정해지면 그 장면의 것이다. 이미 지난 시각의 진동은 시계가 다시 울리지 않는다. */
    fun hapticsWith(scene: BoxScene?): List<SceneHaptic> = scene?.haptics ?: haptics

    companion object {
        fun of(hasChest: Boolean, isClaimAll: Boolean): WaitScene = when {
            !hasChest -> WaitScene(null, ChestlessAnswer)
            isClaimAll -> WaitScene(claimAllMotion(WaitPlace), holdAt = 0.58f, haptics = listOf(ItemLanding))
            else -> WaitScene(CoinBoxMotion, holdAt = 0.46f, haptics = listOf(CoinLanding))
        }
    }
}

/**
 * 답이 온 뒤의 장면.
 *
 * @property motion 상자가 없으면 null
 * @property layout 물건 자리. 코인만 받아 받은 수를 크게 보이는 장면이면 null
 */
@Immutable
internal class BoxScene(
    val motion: ChestSceneMotion?,
    val layout: RewardLayout?,
    val flight: RewardFlight,
    val headlineTop: Float,
    val headline: Reveal,
    val cta: Reveal,
    val opening: SceneOpening,
    val haptics: List<SceneHaptic>,
) {
    companion object {
        fun of(hasChest: Boolean, isClaimAll: Boolean, rewards: List<BoxRewardUiModel>, metrics: SceneMetrics, compactRaise: Float): BoxScene {
            val wait = WaitScene.of(hasChest, isClaimAll)
            if (hasChest && rewards.none { it is BoxRewardUiModel.Item }) {
                return chestScene(CoinBoxMotion, null, RewardFlight.ItemBox, CoinHeadlineTop, wait, isClaimAll, CoinHaptics)
            }
            val layout = rewardLayout(rewards.size.coerceIn(1, MaxSlots), hasChest, metrics, compactRaise)
            return when {
                !hasChest -> chestlessScene(layout)
                isClaimAll -> chestScene(claimAllMotion(layout.chest), layout, RewardFlight.ClaimAll, layout.headlineTop, wait, false, ClaimAllHaptics)
                else -> chestScene(itemBoxMotion(layout.chest), layout, RewardFlight.ItemBox, layout.headlineTop, wait, true, ItemHaptics)
            }
        }

        /** [isSwitched]면 기다리던 장면과 시간표가 다르다. 첫 흔들림([ShakeStart]) 전까지는 두 시간표가 같아 이어 갈 수 있다. */
        private fun chestScene(
            motion: ChestSceneMotion,
            layout: RewardLayout?,
            flight: RewardFlight,
            headlineTop: Float,
            wait: WaitScene,
            isSwitched: Boolean,
            haptics: List<SceneHaptic>,
        ) = BoxScene(
            motion, layout, flight, headlineTop, motion.headline, motion.cta,
            SceneOpening(motion.endSec, joinUntil = if (isSwitched) ShakeStart else wait.holdAt, resume = motion.burst - ChestSceneMotion.ApproachSec),
            haptics,
        )

        private fun chestlessScene(layout: RewardLayout): BoxScene {
            val labels = layout.labelsStart
            val cta = if (layout.slots.size == 1) labels + 0.32f else labels + 0.36f
            return BoxScene(
                motion = null,
                layout = layout,
                flight = RewardFlight.Chestless,
                headlineTop = layout.headlineTop,
                headline = Reveal(labels, labels + 0.18f),
                cta = Reveal(cta, cta + 0.2f),
                opening = SceneOpening(cta + 0.5f, joinUntil = ChestlessAnswer, resume = ChestlessAnswer),
                haptics = listOf(SceneHaptic(labels, Haptic.CLOCK_TICK)),
            )
        }
    }
}

/** 물건이 상자에서 솟아 제자리에 앉는 움직임. 길이는 pt, 기울기는 라디안이다. */
@Immutable
internal class RewardFlight(
    val launch: Float,
    val duration: Float,
    val spread: Float,
    val rise: Float,
    val lift: Float,
    val tilt: Float,
    val centerTilt: Float,
    val startScale: Float,
    val airGlow: Float,
    val landGlow: Float,
    val restGlow: Float,
    val labelStagger: Float,
    val labelDuration: Float,
    val labelRise: Float,
) {
    fun landingOf(slot: RewardSlot): Float = launch + slot.delay + duration

    companion object {
        val ItemBox = RewardFlight(1.008f, 0.44f, 0.12f, 34f, 42f, 0.22f, 0.22f, 0.36f, 0.45f, 0.85f, 0.35f, 0.025f, 0.16f, 8f)
        val ClaimAll = RewardFlight(1.008f, 0.42f, 0.12f, 30f, 34f, 0.18f, 0.18f, 0.36f, 0.45f, 0.85f, 0.32f, 0.018f, 0.15f, 6f)
        val Chestless = RewardFlight(0.18f, 0.42f, 0.35f, 68f, 20f, 0.12f, -0.06f, 0.38f, 0.55f, 0.88f, 0.42f, 0.03f, 0.16f, 8f)
    }
}

/**
 * 열리기 전 상자의 자세. 멈춘 적이 없으면([held]가 0) 시간표 그대로이고, 멈춘 동안에는 숨 쉰다.
 * 답이 와서 다시 가면 열리기 [ChestSceneMotion.ApproachSec]초 전부터 짧게 한 번 흔들린다.
 */
internal fun ChestSceneMotion.closedAt(time: Float, held: Float, wait: WaitScene): ClosedPose {
    if (held == 0f || time >= burst) return closedAt(time)
    val breath = breathAt(wait, held)
    if (time <= wait.holdAt) return breath
    val since = time - (burst - ChestSceneMotion.ApproachSec)
    val blend = progress(since, 0f, 0.08f)
    val scale = ApproachScale.at(since)
    return ClosedPose(
        drop = ApproachDrop.at(since),
        rotation = ApproachRotation.at(since),
        scaleX = lerp(breath.scaleX, scale, blend),
        scaleY = lerp(breath.scaleY, 2f - scale, blend),
        seam = lerp(breath.seam, ApproachSeam.at(since), blend),
    )
}

/** 멈춘 지 [held]초의 숨쉬기. 바닥에 닿은 때([Landed])부터 센 박자이고, 멈추던 자세에서 튀지 않게 섞어 든다. */
private fun breathAt(wait: WaitScene, held: Float): ClosedPose {
    val from = wait.motion?.closedAt(wait.holdAt) ?: ClosedPose()
    val breath = breathing(wait.holdAt + held - Landed, BreathPeriod)
    val blend = (held / 0.16f).coerceAtMost(1f)
    return ClosedPose(
        scaleX = lerp(from.scaleX, lerp(1f, 0.985f, breath), blend),
        scaleY = lerp(from.scaleY, lerp(1f, 1.018f, breath), blend),
        seam = lerp(from.seam, lerp(0.14f, 0.34f, breath), blend),
    )
}

/** 0에서 1로 갔다 돌아오기를 [period]초마다 되풀이한다. */
internal fun breathing(time: Float, period: Float): Float = (1f - cos(2f * PI.toFloat() * time / period)) / 2f

private val ApproachDrop = track(Key(0f, 0f, Out), Key(0.08f, -12f, In), Key(0.16f, 0f))
private val ApproachRotation = track(
    Key(0f, 0f, InOut), Key(0.05f, -5.8f, InOut), Key(0.11f, 6f, InOut), Key(0.17f, -2.6f, Out), Key(0.23f, 0f),
)
private val ApproachScale = track(
    Key(0f, 1f, Out), Key(0.08f, 0.965f, In), Key(0.17f, 1.045f, Out), Key(0.24f, 1f, InOut), Key(0.32f, 1.042f),
)
private val ApproachSeam = track(Key(0f, 0.18f, Out), Key(0.14f, 0.78f, Out), Key(0.24f, 0.68f, InOut), Key(0.32f, 0.98f))

/** 상자가 떨어져 바닥에 자리 잡는 때. 받지 못했다는 답이 이보다 빨라도 여기까지는 떨어진 뒤 멈춘다. */
internal const val Landed = 0.22f
private const val BreathPeriod = 1.1f
private const val ShakeStart = 0.42f

/** 상자가 없는 장면에서 답이 온 것으로 치는 가장 이른 때. */
internal const val ChestlessAnswer = 0.06f

/** 칸은 세 줄까지다. 더 많으면 마지막 칸에 나머지 수를 적는다. */
internal const val MaxSlots = 9
private const val CoinHeadlineTop = 122f

// 식사 상자는 끼니마다 여는 화면이라 도감 보상보다 한 단계 가볍게 울린다.
private val CoinLanding = SceneHaptic(0.16f, Haptic.CLOCK_TICK)
private val ItemLanding = SceneHaptic(0.16f, Haptic.CONTEXT_CLICK)
private val CoinHaptics = listOf(
    CoinLanding,
    SceneHaptic(0.78f, Haptic.CONTEXT_CLICK),
    SceneHaptic(1.35f, Haptic.CLOCK_TICK),
)
private val ItemHaptics = itemHaptics(1.64f)
private val ClaimAllHaptics = itemHaptics(1.72f)

private fun itemHaptics(shown: Float) = listOf(
    ItemLanding,
    SceneHaptic(0.78f, Haptic.CONTEXT_CLICK),
    SceneHaptic(0.96f, Haptic.LONG_PRESS),
    SceneHaptic(shown, Haptic.CONFIRM),
)
