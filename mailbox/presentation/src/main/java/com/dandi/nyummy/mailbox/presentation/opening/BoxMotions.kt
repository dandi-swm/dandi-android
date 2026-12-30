package com.dandi.nyummy.mailbox.presentation.opening

import androidx.compose.ui.geometry.Offset
import com.dandi.nyummy.common.presentation.reward.scene.CameraShake
import com.dandi.nyummy.common.presentation.reward.scene.CenterX
import com.dandi.nyummy.common.presentation.reward.scene.ChestLight
import com.dandi.nyummy.common.presentation.reward.scene.ChestPlace
import com.dandi.nyummy.common.presentation.reward.scene.ChestSceneMotion
import com.dandi.nyummy.common.presentation.reward.scene.In
import com.dandi.nyummy.common.presentation.reward.scene.InOut
import com.dandi.nyummy.common.presentation.reward.scene.Key
import com.dandi.nyummy.common.presentation.reward.scene.MailboxMotes
import com.dandi.nyummy.common.presentation.reward.scene.Out
import com.dandi.nyummy.common.presentation.reward.scene.Reveal
import com.dandi.nyummy.common.presentation.reward.scene.SceneCoin
import com.dandi.nyummy.common.presentation.reward.scene.track

/*
 * 우편함 상자 장면의 동작 값. 시각은 초, 길이는 390×844 화면의 pt다. iOS 앱과 같은 값이라 한쪽만 바꾸지 않는다.
 */

/** 무엇이 나올지 모르는 동안 닫힌 상자가 머무는 자리. 받지 못했을 때도 여기 그대로 있다. */
internal val WaitPlace = ChestPlace(floorY = 646f, size = 268f)

/** 코인만 든 상자. 브론즈, 실버, 골드가 똑같이 움직이고 코인 8개가 받은 수 자리로 모인다. */
internal val CoinBoxMotion = ChestSceneMotion(
    endSec = 1.95f,
    floorY = WaitPlace.floorY,
    chestSize = WaitPlace.size,
    cameraHeight = 100f,
    amountTop = 236f,
    amountSize = 86f,
    amount = Reveal(1.35f, 1.53f),
    amountGlow = track(Key(1.32f, 0f, Out), Key(1.4f, 0.65f, Out), Key(1.7f, 0.18f)),
    burst = 0.78f,
    ajarEnd = 0.822f,
    midEnd = 0.862f,
    coinsBed = Reveal(0.862f, 0.94f),
    headline = Reveal(1.28f, 1.46f),
    cta = Reveal(1.62f, 1.82f),
    zoom = track(
        Key(0f, 1f), Key(0.7f, 1f, InOut), Key(0.78f, 1.008f, Out), Key(0.89f, 1.028f, InOut), Key(1.26f, 1f),
    ),
    stageDim = track(
        Key(0f, 0.92f, Out), Key(0.18f, 1f), Key(0.68f, 1f, InOut), Key(0.77f, 0.56f), Key(0.82f, 1.12f, Out),
        Key(1.18f, 1f),
    ),
    dropY = track(
        Key(0f, -240f, In), Key(0.16f, 0f), Key(0.46f, 0f, Out), Key(0.54f, -12f, In), Key(0.62f, 0f),
        Key(0.78f, -2f, Out), Key(0.84f, -8f, In), Key(0.92f, 0f),
    ),
    rotation = track(
        Key(0f, 0f), Key(0.46f, 0f, InOut), Key(0.51f, -5.8f, InOut), Key(0.57f, 6f, InOut), Key(0.63f, -2.6f, Out),
        Key(0.69f, 0f),
    ),
    scaleX = track(
        Key(0f, 0.94f, In), Key(0.15f, 0.93f, Out), Key(0.18f, 1.07f, Out), Key(0.22f, 1f),
        Key(0.34f, 0.986f, InOut), Key(0.46f, 1f, Out), Key(0.54f, 0.965f, In), Key(0.63f, 1.045f, Out),
        Key(0.7f, 1f, InOut), Key(0.78f, 1.042f, InOut), Key(0.83f, 0.962f, Out), Key(0.91f, 1.026f, Out),
        Key(1.02f, 1f),
    ),
    scaleY = track(
        Key(0f, 1.06f, In), Key(0.15f, 1.07f, Out), Key(0.18f, 0.93f, Out), Key(0.22f, 1f),
        Key(0.34f, 1.016f, InOut), Key(0.46f, 1f, Out), Key(0.54f, 1.035f, In), Key(0.63f, 0.955f, Out),
        Key(0.7f, 1f, InOut), Key(0.78f, 0.95f, InOut), Key(0.83f, 1.046f, Out), Key(0.91f, 0.974f, Out),
        Key(1.02f, 1f),
    ),
    seamGlow = track(
        Key(0f, 0f), Key(0.22f, 0.14f, InOut), Key(0.34f, 0.28f, InOut), Key(0.46f, 0.2f, Out),
        Key(0.6f, 0.78f, Out), Key(0.7f, 0.68f, InOut), Key(0.78f, 0.98f),
    ),
    innerGlow = track(
        Key(0.78f, 0.9f, Out), Key(0.86f, 1.04f, Out), Key(1.16f, 0.44f, Out), Key(1.78f, 0.38f),
    ),
    coneGlow = track(
        Key(0.78f, 0.58f, Out), Key(0.86f, 0.92f, Out), Key(1.14f, 0.2f, Out), Key(1.78f, 0.14f),
    ),
    lidAjar = track(
        Key(0.78f, 0.97f, Out), Key(0.822f, 1.03f),
    ),
    lidMid = track(
        Key(0.822f, 0.96f, Out), Key(0.862f, 1.06f),
    ),
    lidWide = track(
        Key(0.862f, 0.92f, Out), Key(0.935f, 1.05f, Out), Key(1.02f, 1f),
    ),
    launch = 0.822f,
    flight = 0.28f,
    streamStagger = 0f,
    stream = 0.17f,
    coinPeak = 0.56f,
    coinSpinEnd = 1f,
    coinFallSpin = 0f,
    coinTarget = Offset(CenterX, 278f),
    coins = listOf(
        SceneCoin(0f, -32f, 96f, 224f, 30f, 0f, 34f, -0.34f, 1.4f, 0),
        SceneCoin(0.022f, 30f, 294f, 212f, 30f, 0f, 38f, 0.32f, 1.3f, 1),
        SceneCoin(0.044f, -10f, 162f, 196f, 30f, 0f, 44f, -0.2f, 1.5f, 2),
        SceneCoin(0.016f, 40f, 254f, 258f, 30f, 0f, 52f, 0.24f, 1.3f, 3),
        SceneCoin(0.036f, -42f, 86f, 318f, 30f, 0f, 58f, -0.26f, 1.25f, 4),
        SceneCoin(0.058f, 24f, 298f, 334f, 30f, 0f, 70f, 0.18f, 1.15f, 5),
        SceneCoin(0.03f, -20f, 132f, 356f, 30f, 0f, 78f, -0.14f, 1.12f, 6),
        SceneCoin(0.068f, 4f, 212f, 294f, 30f, 0f, 86f, -0.06f, 1.05f, 7),
    ),
    light = ChestLight(
        amount = 0.45f, floorClosed = 0.3f, floorOpened = 0.68f, floorWidth = 1.12f, floorHeight = 60f,
        coneWidth = 1f, coneHeight = 200f, motes = 0.72f, mouthFlash = false,
    ),
    motes = MailboxMotes,
)

/** 아이템이 든 상자 하나(첫 기록 상자). 상자는 [place]에 놓인다. */
internal fun itemBoxMotion(place: ChestPlace) = ChestSceneMotion(
    endSec = 2.55f,
    floorY = place.floorY,
    chestSize = place.size,
    waitPlace = WaitPlace,
    cameraHeight = 120f,
    amountTop = 0f,
    amountSize = 0f,
    amount = Reveal(1.64f, 1.82f),
    burst = 0.96f,
    ajarEnd = 1.002f,
    midEnd = 1.042f,
    coinsBed = Reveal(1.042f, 1.12f),
    headline = Reveal(1.64f, 1.82f),
    cta = Reveal(2.12f, 2.34f),
    zoom = track(
        Key(0f, 1f), Key(0.84f, 1f, InOut), Key(0.96f, 1.01f, Out), Key(1.08f, 1.036f, InOut), Key(1.5f, 1f),
    ),
    stageDim = track(
        Key(0f, 0.92f, Out), Key(0.18f, 1f), Key(0.82f, 1f, InOut), Key(0.95f, 0.46f), Key(1f, 1.16f, Out),
        Key(1.44f, 1f),
    ),
    goldWash = track(
        Key(0.95f, 0f), Key(1f, 0.95f, Out), Key(1.18f, 0.8f, InOut), Key(1.4f, 0f),
    ),
    shake = CameraShake(start = 0.96f, duration = 0.24f, ampX = 5.5f, ampY = 3.8f, freqX = 5f, freqY = 4f),
    dropY = track(
        Key(0f, -240f, In), Key(0.16f, 0f), Key(0.42f, 0f, Out), Key(0.48f, -7f, In), Key(0.54f, 0f),
        Key(0.6f, 0f, Out), Key(0.69f, -16f, In), Key(0.78f, 0f), Key(0.96f, -2f, Out), Key(1.02f, -10f, In),
        Key(1.1f, 0f),
    ),
    rotation = track(
        Key(0f, 0f), Key(0.42f, 0f, InOut), Key(0.46f, -4f, InOut), Key(0.51f, 4.2f, InOut), Key(0.56f, 0f),
        Key(0.6f, 0f, InOut), Key(0.65f, -7.2f, InOut), Key(0.71f, 7.4f, InOut), Key(0.77f, -3.4f, Out),
        Key(0.83f, 0f),
    ),
    scaleX = track(
        Key(0f, 0.94f, In), Key(0.15f, 0.93f, Out), Key(0.18f, 1.08f, Out), Key(0.22f, 1f),
        Key(0.32f, 0.986f, InOut), Key(0.42f, 1f), Key(0.54f, 1.04f, Out), Key(0.58f, 1f), Key(0.69f, 0.96f, In),
        Key(0.79f, 1.05f, Out), Key(0.84f, 1f, InOut), Key(0.96f, 1.048f, InOut), Key(1.01f, 0.96f, Out),
        Key(1.09f, 1.028f, Out), Key(1.2f, 1f),
    ),
    scaleY = track(
        Key(0f, 1.06f, In), Key(0.15f, 1.07f, Out), Key(0.18f, 0.92f, Out), Key(0.22f, 1f),
        Key(0.32f, 1.016f, InOut), Key(0.42f, 1f), Key(0.54f, 0.96f, Out), Key(0.58f, 1f), Key(0.69f, 1.04f, In),
        Key(0.79f, 0.95f, Out), Key(0.84f, 1f, InOut), Key(0.96f, 0.946f, InOut), Key(1.01f, 1.048f, Out),
        Key(1.09f, 0.972f, Out), Key(1.2f, 1f),
    ),
    seamGlow = track(
        Key(0f, 0f), Key(0.22f, 0.16f, InOut), Key(0.32f, 0.3f, InOut), Key(0.42f, 0.22f, Out),
        Key(0.52f, 0.52f, Out), Key(0.58f, 0.3f), Key(0.74f, 0.88f, Out), Key(0.84f, 0.76f, InOut), Key(0.96f, 1.1f),
    ),
    innerGlow = track(
        Key(0.96f, 0.94f, Out), Key(1.04f, 1.18f, Out), Key(1.38f, 0.56f, Out), Key(2.06f, 0.48f),
    ),
    coneGlow = track(
        Key(0.96f, 0.65f, Out), Key(1.04f, 1.1f, Out), Key(1.36f, 0.28f, Out), Key(2.06f, 0.2f),
    ),
    lidAjar = track(
        Key(0.96f, 0.97f, Out), Key(1.002f, 1.03f),
    ),
    lidMid = track(
        Key(1.002f, 0.96f, Out), Key(1.042f, 1.06f),
    ),
    lidWide = track(
        Key(1.042f, 0.92f, Out), Key(1.115f, 1.05f, Out), Key(1.2f, 1f),
    ),
    launch = 1.008f,
    flight = 0.44f,
    streamStagger = 0f,
    stream = 0f,
    coins = emptyList(),
    light = ChestLight(
        amount = 0f, floorClosed = 0.4f, floorOpened = 0.85f, floorWidth = 1.24f, floorHeight = 66f,
        coneWidth = 1.25f, coneHeight = 245f, motes = 0.85f, mouthFlash = false,
    ),
    motes = MailboxMotes,
)

/** 모두 받기. 가장 높은 등급 상자 하나에서 모두 솟는다. 상자는 [place]에 놓인다. */
internal fun claimAllMotion(place: ChestPlace) = ChestSceneMotion(
    endSec = 2.55f,
    floorY = place.floorY,
    chestSize = place.size,
    waitPlace = WaitPlace,
    cameraHeight = 110f,
    amountTop = 0f,
    amountSize = 0f,
    amount = Reveal(1.72f, 1.9f),
    burst = 0.96f,
    ajarEnd = 1.002f,
    midEnd = 1.042f,
    coinsBed = Reveal(1.042f, 1.12f),
    headline = Reveal(1.72f, 1.9f),
    cta = Reveal(2.12f, 2.34f),
    zoom = track(
        Key(0f, 1f), Key(0.84f, 1f, InOut), Key(0.96f, 1.01f, Out), Key(1.08f, 1.032f, InOut), Key(1.5f, 1f),
    ),
    stageDim = track(
        Key(0f, 0.92f, Out), Key(0.18f, 1f), Key(0.82f, 1f, InOut), Key(0.95f, 0.46f), Key(1f, 1.16f, Out),
        Key(1.44f, 1f),
    ),
    goldWash = track(
        Key(0.95f, 0f), Key(1f, 0.95f, Out), Key(1.18f, 0.8f, InOut), Key(1.4f, 0f),
    ),
    shake = CameraShake(start = 0.96f, duration = 0.24f, ampX = 5f, ampY = 3.4f, freqX = 5f, freqY = 4f),
    dropY = track(
        Key(0f, -220f, In), Key(0.16f, 0f), Key(0.42f, 0f, Out), Key(0.48f, -7f, In), Key(0.54f, 0f),
        Key(0.6f, 0f, Out), Key(0.69f, -15f, In), Key(0.78f, 0f), Key(0.96f, -2f, Out), Key(1.02f, -9f, In),
        Key(1.1f, 0f),
    ),
    rotation = track(
        Key(0.42f, 0f, InOut), Key(0.46f, -4f, InOut), Key(0.51f, 4.2f, InOut), Key(0.56f, 0f), Key(0.6f, 0f, InOut),
        Key(0.65f, -7f, InOut), Key(0.71f, 7.2f, InOut), Key(0.77f, -3.2f, Out), Key(0.83f, 0f),
    ),
    scaleX = track(
        Key(0f, 0.94f, In), Key(0.15f, 0.93f, Out), Key(0.18f, 1.08f, Out), Key(0.22f, 1f), Key(0.54f, 1.04f, Out),
        Key(0.58f, 1f), Key(0.69f, 0.96f, In), Key(0.79f, 1.05f, Out), Key(0.84f, 1f, InOut),
        Key(0.96f, 1.048f, InOut), Key(1.01f, 0.96f, Out), Key(1.09f, 1.028f, Out), Key(1.2f, 1f),
    ),
    scaleY = track(
        Key(0f, 1.06f, In), Key(0.15f, 1.07f, Out), Key(0.18f, 0.92f, Out), Key(0.22f, 1f), Key(0.54f, 0.96f, Out),
        Key(0.58f, 1f), Key(0.69f, 1.04f, In), Key(0.79f, 0.95f, Out), Key(0.84f, 1f, InOut),
        Key(0.96f, 0.952f, InOut), Key(1.01f, 1.04f, Out), Key(1.09f, 0.972f, Out), Key(1.2f, 1f),
    ),
    seamGlow = track(
        Key(0f, 0f), Key(0.22f, 0.16f, InOut), Key(0.42f, 0.22f, Out), Key(0.52f, 0.52f, Out), Key(0.58f, 0.3f),
        Key(0.74f, 0.88f, Out), Key(0.84f, 0.76f, InOut), Key(0.96f, 1.1f),
    ),
    innerGlow = track(
        Key(0.96f, 0.94f, Out), Key(1.04f, 1.18f, Out), Key(1.38f, 0.54f, Out), Key(2.06f, 0.46f),
    ),
    coneGlow = track(
        Key(0.96f, 0.65f, Out), Key(1.04f, 1.06f, Out), Key(1.36f, 0.26f, Out), Key(2.06f, 0.18f),
    ),
    lidAjar = track(
        Key(0.96f, 0.97f, Out), Key(1.002f, 1.03f),
    ),
    lidMid = track(
        Key(1.002f, 0.96f, Out), Key(1.042f, 1.06f),
    ),
    lidWide = track(
        Key(1.042f, 0.92f, Out), Key(1.115f, 1.05f, Out), Key(1.2f, 1f),
    ),
    launch = 1.008f,
    flight = 0.42f,
    streamStagger = 0f,
    stream = 0f,
    coins = emptyList(),
    light = ChestLight(
        amount = 0f, floorClosed = 0.4f, floorOpened = 0.85f, floorWidth = 1.24f, floorHeight = 66f,
        coneWidth = 1.25f, coneHeight = 230f, motes = 0.8f, mouthFlash = false,
    ),
    motes = MailboxMotes,
)
