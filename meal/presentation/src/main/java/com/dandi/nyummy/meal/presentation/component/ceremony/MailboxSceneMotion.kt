package com.dandi.nyummy.meal.presentation.component.ceremony

import androidx.compose.runtime.Immutable
import androidx.core.view.HapticFeedbackConstantsCompat as Haptic
import com.dandi.nyummy.common.presentation.reward.scene.CameraShake
import com.dandi.nyummy.common.presentation.reward.scene.ChestGrade
import com.dandi.nyummy.common.presentation.reward.scene.In
import com.dandi.nyummy.common.presentation.reward.scene.InOut
import com.dandi.nyummy.common.presentation.reward.scene.Key
import com.dandi.nyummy.common.presentation.reward.scene.Out
import com.dandi.nyummy.common.presentation.reward.scene.Reveal
import com.dandi.nyummy.common.presentation.reward.scene.SceneHaptic
import com.dandi.nyummy.common.presentation.reward.scene.Track
import com.dandi.nyummy.common.presentation.reward.scene.lerp
import com.dandi.nyummy.common.presentation.reward.scene.track

/** [at]초에 상자가 [grade]로 바뀐다. 뒤에서 빛이 [glowSec]초 동안 번지고 빛 알갱이 [motes]개가 뜬다. */
@Immutable
internal class ChestUpgrade(
    val at: Float,
    val grade: ChestGrade,
    val glowSec: Float,
    val motes: Int,
    val shake: CameraShake? = null,
)

/**
 * 식사 기록 뒤 상자 장면의 동작 값. 시각은 초, 길이는 390×844 화면의 pt다. iOS 앱과 같은 값이라 한쪽만 바꾸지 않는다.
 *
 * @property first 처음 나오는 등급. [upgrades]를 거쳐 마지막 등급이 된다
 * @property stageOut 무대가 걷히는 동안. 제목도 이때 흐려져 [titleEnd]에 사라진다
 * @property flight 우편함으로 날아가는 동안. 끝나는 때가 우편함에 닿는 때다
 * @property holdMillis 장면이 끝난 뒤 홈으로 가기 전에 머무는 시간
 * @property scaleY 없으면 [scaleX]가 늘어난 만큼 줄어든다
 * @property mailGulps 상자가 닿으면 우편 아이콘이 커졌다 돌아오고 둘레로 고리가 퍼지는지
 */
@Immutable
internal class MailboxSceneMotion(
    val endSec: Float,
    val holdMillis: Long,
    val stageOut: Reveal,
    val titleEnd: Float,
    val flight: Reveal,
    val dropY: Track,
    val rotation: Track,
    val scaleX: Track,
    val seamGlow: Track,
    val scaleY: Track? = null,
    val stageDim: Track? = null,
    val goldWash: Track? = null,
    val upgrades: List<ChestUpgrade> = emptyList(),
    val first: ChestGrade = ChestGrade.Bronze,
    val stageIn: Reveal = Reveal(0f, 0.14f),
    val titleStart: Float = 0.16f,
    val haptics: List<SceneHaptic> = listOf(SceneHaptic(0.16f, Haptic.CONTEXT_CLICK)) +
        upgrades.map { SceneHaptic(it.at, if (it.shake == null) Haptic.VIRTUAL_KEY else Haptic.LONG_PRESS) } +
        SceneHaptic(flight.end, Haptic.CLOCK_TICK),
    val mailGulps: Boolean = true,
) {
    fun upgradeAt(time: Float): ChestUpgrade? = upgrades.lastOrNull { time >= it.at }

    fun gradeAt(time: Float): ChestGrade = upgradeAt(time)?.grade ?: first

    fun scaleYAt(time: Float): Float = scaleY?.at(time) ?: (2f - scaleX.at(time))

    fun stageAlphaAt(time: Float): Float =
        if (time < stageOut.start) lerp(0.85f, 1f, stageIn.at(time)) else 1f - stageOut.at(time, InOut)
}

internal val ChestGrade.mailboxMotion: MailboxSceneMotion
    get() = when (this) {
        ChestGrade.Bronze -> BronzeMotion
        ChestGrade.Silver -> SilverMotion
        ChestGrade.Gold -> GoldMotion
    }

/** 움직임 줄이기. 마지막 등급의 닫힌 상자와 제목을 0.9초 보였다가 바로 우편함에 든 모습이 된다. 우편 아이콘은 커지지 않고 고리도 없다. */
internal fun ChestGrade.stillMailboxMotion(): MailboxSceneMotion {
    val zero = track(Key(0f, 0f))
    val shown = Reveal(-1f, 0f)
    val end = Reveal(0.9f, 0.9f)
    return MailboxSceneMotion(
        endSec = 0.9f, holdMillis = mailboxMotion.holdMillis, first = this,
        stageIn = shown, stageOut = end, titleStart = -1f, titleEnd = 0.9f, flight = end,
        dropY = zero, rotation = zero, scaleX = track(Key(0f, 1f)), seamGlow = zero, haptics = emptyList(),
        mailGulps = false,
    )
}

private val BronzeMotion = MailboxSceneMotion(
    endSec = 2.14f,
    holdMillis = 700L,
    stageOut = Reveal(0.86f, 1.14f),
    titleEnd = 1.08f,
    flight = Reveal(1.18f, 1.7f),
    dropY = track(
        Key(0f, -240f, In), Key(0.16f, 0f), Key(0.34f, 0f, Out), Key(0.42f, -10f, In), Key(0.5f, 0f),
    ),
    rotation = track(
        Key(0.33f, 0f, InOut), Key(0.38f, -4.5f, InOut), Key(0.44f, 4.6f, InOut), Key(0.5f, 0f),
    ),
    scaleX = track(Key(0f, 0.94f, In), Key(0.15f, 0.93f, Out), Key(0.18f, 1.07f, Out), Key(0.22f, 1f)),
    seamGlow = track(Key(0.26f, 0f, Out), Key(0.48f, 0.36f, Out), Key(0.82f, 0f)),
)

private val ToSilver = ChestUpgrade(at = 0.78f, grade = ChestGrade.Silver, glowSec = 0.46f, motes = 8)

private val SilverMotion = MailboxSceneMotion(
    endSec = 2.64f,
    holdMillis = 700L,
    stageOut = Reveal(1.34f, 1.64f),
    titleEnd = 1.58f,
    flight = Reveal(1.68f, 2.2f),
    upgrades = listOf(ToSilver),
    dropY = track(
        Key(0f, -240f, In), Key(0.16f, 0f), Key(0.28f, 0f, Out), Key(0.36f, -10f, In), Key(0.44f, 0f),
        Key(0.56f, 0f, Out), Key(0.64f, -14f, In), Key(0.71f, 0f), Key(0.78f, -14f, Out), Key(0.88f, -20f, In),
        Key(0.98f, 0f),
    ),
    rotation = track(
        Key(0.27f, 0f, InOut), Key(0.32f, -4.5f, InOut), Key(0.38f, 4.6f, InOut), Key(0.44f, 0f),
        Key(0.55f, 0f, InOut), Key(0.6f, -6.4f, InOut), Key(0.66f, 6.6f, InOut), Key(0.71f, 0f),
    ),
    scaleX = track(
        Key(0f, 0.94f, In), Key(0.15f, 0.93f, Out), Key(0.18f, 1.07f, Out), Key(0.22f, 1f),
        Key(0.7f, 1f, InOut), Key(0.78f, 1.06f), Key(0.781f, 0.94f, Out), Key(0.86f, 1.11f, Out), Key(0.96f, 1f),
    ),
    seamGlow = track(
        Key(0.26f, 0f, Out), Key(0.66f, 0.78f, Out), Key(0.78f, 1f, Out), Key(1.06f, 0.16f, Out), Key(1.46f, 0f),
    ),
)

private val GoldMotion = MailboxSceneMotion(
    endSec = 3.3f,
    holdMillis = 800L,
    stageOut = Reveal(2f, 2.3f),
    titleEnd = 2.24f,
    flight = Reveal(2.34f, 2.86f),
    upgrades = listOf(
        ToSilver,
        ChestUpgrade(
            at = 1.44f, grade = ChestGrade.Gold, glowSec = 0.6f, motes = 10,
            shake = CameraShake(start = 1.44f, duration = 0.22f, ampX = 5f, ampY = 3.5f, freqX = 5f, freqY = 4f),
        ),
    ),
    stageDim = track(
        Key(0f, 1f), Key(0.68f, 1f, InOut), Key(0.77f, 0.56f), Key(0.82f, 1.12f, Out), Key(1.02f, 1f),
        Key(1.34f, 1f, InOut), Key(1.43f, 0.46f), Key(1.48f, 1.16f, Out), Key(1.82f, 1f),
    ),
    goldWash = track(Key(1.43f, 0f), Key(1.48f, 0.92f, Out), Key(1.66f, 0.72f, InOut), Key(1.86f, 0f)),
    dropY = track(
        Key(0f, -240f, In), Key(0.16f, 0f), Key(0.28f, 0f, Out), Key(0.36f, -10f, In), Key(0.44f, 0f),
        Key(0.56f, 0f, Out), Key(0.64f, -14f, In), Key(0.71f, 0f), Key(0.78f, -14f, Out), Key(0.88f, -20f, In),
        Key(0.98f, 0f), Key(1.1f, 0f, Out), Key(1.2f, -16f, In), Key(1.3f, 0f), Key(1.44f, -16f, Out),
        Key(1.55f, -24f, In), Key(1.68f, 0f),
    ),
    rotation = track(
        Key(0.27f, 0f, InOut), Key(0.32f, -4.5f, InOut), Key(0.38f, 4.6f, InOut), Key(0.44f, 0f),
        Key(0.55f, 0f, InOut), Key(0.6f, -6.4f, InOut), Key(0.66f, 6.6f, InOut), Key(0.71f, 0f),
        Key(1.06f, 0f, InOut), Key(1.12f, -7.2f, InOut), Key(1.19f, 7.6f, InOut), Key(1.26f, -4f, Out), Key(1.32f, 0f),
    ),
    scaleX = track(
        Key(0f, 0.94f, In), Key(0.15f, 0.93f, Out), Key(0.18f, 1.07f, Out), Key(0.22f, 1f),
        Key(0.7f, 1f, InOut), Key(0.78f, 1.06f), Key(0.781f, 0.94f, Out), Key(0.86f, 1.11f, Out), Key(0.96f, 1f),
        Key(1.34f, 1f, InOut), Key(1.44f, 1.06f), Key(1.441f, 0.94f, Out), Key(1.54f, 1.14f, Out), Key(1.68f, 1f),
    ),
    scaleY = track(
        Key(0f, 1.06f, In), Key(0.15f, 1.07f, Out), Key(0.18f, 0.93f, Out), Key(0.22f, 1f),
        Key(0.7f, 1f, InOut), Key(0.78f, 0.94f), Key(0.781f, 1.1f, Out), Key(0.86f, 1.11f, Out), Key(0.96f, 1f),
        Key(1.34f, 1f, InOut), Key(1.44f, 0.94f), Key(1.441f, 1.12f, Out), Key(1.54f, 1.14f, Out), Key(1.68f, 1f),
    ),
    seamGlow = track(
        Key(0.26f, 0f, Out), Key(0.66f, 0.78f, Out), Key(0.78f, 1f), Key(0.781f, 0.95f, Out), Key(1f, 0.25f),
        Key(1.12f, 0.35f, Out), Key(1.32f, 0.95f, Out), Key(1.44f, 1.12f), Key(1.441f, 1.1f, Out),
        Key(1.86f, 0.22f, Out), Key(2.34f, 0f),
    ),
)
