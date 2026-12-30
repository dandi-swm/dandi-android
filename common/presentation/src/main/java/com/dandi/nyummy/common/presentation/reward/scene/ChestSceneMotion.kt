package com.dandi.nyummy.common.presentation.reward.scene

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset

/** 화면 흔들림. [start]부터 [duration]초 동안 폭이 줄며 흔들린다. */
@Immutable
class CameraShake(
    val start: Float,
    val duration: Float,
    val ampX: Float,
    val ampY: Float,
    val freqX: Float,
    val freqY: Float,
)

/**
 * 상자에서 솟는 코인 하나.
 *
 * @property launchOffset 첫 코인보다 늦게 솟는 시간(초)
 * @property startDx 상자 가운데에서 떨어진 출발 자리
 * @property apexX 가장 높이 뜬 자리. [apexY]와 함께 화면 좌표다
 * @property fallDy 꼭대기에서 떨어지는 거리
 * @property driftX 떨어지며 옆으로 밀리는 거리
 * @property flips 솟는 동안 뒤집히는 횟수
 * @property streamOrder 보유 코인으로 빨려 가는 순서
 */
@Immutable
class SceneCoin(
    val launchOffset: Float,
    val startDx: Float,
    val apexX: Float,
    val apexY: Float,
    val fallDy: Float,
    val driftX: Float,
    val size: Float,
    val rotation: Float,
    val flips: Float,
    val streamOrder: Int,
)

/**
 * 상자 장면의 빛. 세기는 0..1, 너비는 상자 크기의 배수, 높이는 pt다.
 *
 * @property amount 받은 수 뒤의 빛 세기
 * @property floorClosed 닫힌 동안 바닥에 비치는 빛 세기. [floorOpened]는 열린 뒤다
 * @property coneWidth 상자 입구에서 위로 번지는 빛의 너비. [coneHeight]는 높이다
 * @property motes 빛 알갱이 세기
 * @property mouthFlash 상자 입구 바로 위에 흰빛을 한 겹 더 얹을지. 우편함 상자는 얹지 않는다
 */
@Immutable
class ChestLight(
    val amount: Float,
    val floorClosed: Float,
    val floorOpened: Float,
    val floorWidth: Float,
    val floorHeight: Float,
    val coneWidth: Float,
    val coneHeight: Float,
    val motes: Float,
    val mouthFlash: Boolean = true,
)

/** 닫힌 상자의 자세. [drop]은 바닥에서 뜬 높이(위가 음수), [seam]은 뚜껑 틈으로 새는 빛이다. */
@Immutable
class ClosedPose(val drop: Float = 0f, val rotation: Float = 0f, val scaleX: Float = 1f, val scaleY: Float = 1f, val seam: Float = 0f)

/** 상자가 놓이는 자리. [floorY]는 바닥 높이, [size]는 상자 그림 한 변이다. */
@Immutable
class ChestPlace(val floorY: Float, val size: Float)

/**
 * 상자 장면의 동작 값. 시각은 초, 길이는 390×844 화면의 pt다. iOS 앱과 같은 값이라 한쪽만 바꾸지 않는다.
 *
 * @property ajarEnd 뚜껑이 살짝 열린 그림을 보이는 끝 시각. [midEnd]까지 반쯤, 그 뒤로 활짝 열린 그림이다
 * @property flight 코인이 솟았다 떨어지기 시작할 때까지. [stream]은 보유 코인([coinTarget]이 있으면 거기)까지 빨려 가는 시간이다
 * @property coinPeak 솟는 시간 가운데 꼭대기에 닿는 때(0..1)
 * @property coinSpinEnd 솟는 시간 가운데 정해진 만큼 다 도는 때(0..1)
 * @property coinFallSpin 떨어지며 조금 더 도는 정도. 0이면 더 돌지 않는다
 * @property coinTarget 코인이 모여 사라지는 자리. 보유 코인으로 들어가는 장면은 null이다
 * @property cameraHeight 카메라가 다가가는 중심이 바닥에서 떨어진 높이
 * @property waitPlace 무엇이 나올지 몰라 답을 기다리는 동안 두는 자리. 열리기 [ApproachSec]초 전부터 제자리로 옮겨 간다
 * @property amountGlow 받은 수 뒤에서 번지는 빛의 세기. null이면 받은 수가 나타날 때 함께 켜진다
 */
@Immutable
class ChestSceneMotion(
    val endSec: Float,
    val chestSize: Float,
    val amountTop: Float,
    val amountSize: Float,
    val burst: Float,
    val ajarEnd: Float,
    val midEnd: Float,
    val coinsBed: Reveal,
    val headline: Reveal,
    val amount: Reveal,
    val cta: Reveal,
    val zoom: Track,
    val stageDim: Track,
    val dropY: Track,
    val rotation: Track,
    val scaleX: Track,
    val scaleY: Track,
    val seamGlow: Track,
    val innerGlow: Track,
    val coneGlow: Track,
    val lidAjar: Track,
    val lidMid: Track,
    val lidWide: Track,
    val launch: Float,
    val flight: Float,
    val streamStagger: Float,
    val stream: Float,
    val coins: List<SceneCoin>,
    val light: ChestLight,
    val shake: CameraShake? = null,
    val goldWash: Track? = null,
    val floorY: Float = 654f,
    val cameraHeight: Float = 105f,
    val waitPlace: ChestPlace? = null,
    val motes: List<Mote> = BundleMotes,
    val coinPeak: Float = 0.54f,
    val coinSpinEnd: Float = 0.85f,
    val coinFallSpin: Float = 1f,
    val coinTarget: Offset? = null,
    val amountGlow: Track? = null,
) {
    fun closedAt(time: Float) = ClosedPose(dropY.at(time), rotation.at(time), scaleX.at(time), scaleY.at(time), seamGlow.at(time))

    internal fun placeAt(time: Float): ChestPlace {
        val from = waitPlace ?: return ChestPlace(floorY, chestSize)
        val moved = InOut.transform(progress(time, burst - ApproachSec, burst))
        return ChestPlace(lerp(from.floorY, floorY, moved), lerp(from.size, chestSize, moved))
    }

    companion object {
        /** 답이 늦게 왔을 때 상자가 마지막으로 흔들리는 시간. 이만큼 지난 뒤 열린다. */
        const val ApproachSec = 0.32f
    }
}

/** 묶음 보상. 은색 상자, 코인 12개. */
val BundleChestMotion = ChestSceneMotion(
    endSec = 2.4f,
    chestSize = 284f,
    amountTop = 240f,
    amountSize = 86f,
    burst = 1f,
    ajarEnd = 1.045f,
    midEnd = 1.085f,
    coinsBed = Reveal(1.085f, 1.165f),
    headline = Reveal(1.8f, 1.96f),
    amount = Reveal(1.84f, 2.02f),
    cta = Reveal(2.14f, 2.34f),
    zoom = track(
        Key(0f, 1f), Key(0.9f, 1f, InOut), Key(1f, 1.008f, Out), Key(1.12f, 1.032f, InOut),
        Key(1.54f, 1f),
    ),
    stageDim = track(
        Key(0f, 0.92f, Out), Key(0.24f, 1f), Key(0.88f, 1f, InOut), Key(0.99f, 0.54f),
        Key(1.04f, 1.14f, Out), Key(1.42f, 1f),
    ),
    dropY = track(
        Key(0f, -250f, In), Key(0.18f, 0f), Key(0.34f, 0f, Out), Key(0.4f, -6f, In),
        Key(0.46f, 0f), Key(0.6f, 0f, Out), Key(0.69f, -14f, In), Key(0.78f, 0f),
        Key(1f, 0f, Out), Key(1.06f, -9f, In), Key(1.14f, 0f),
    ),
    rotation = track(
        Key(0f, 0f), Key(0.33f, 0f, InOut), Key(0.38f, -3.5f, InOut), Key(0.43f, 3.6f, InOut),
        Key(0.48f, -1.6f, Out), Key(0.53f, 0f), Key(0.59f, 0f, InOut), Key(0.64f, -6.4f, InOut),
        Key(0.7f, 6.6f, InOut), Key(0.76f, -4.2f, InOut), Key(0.82f, 2f, Out), Key(0.88f, 0f),
    ),
    scaleX = track(
        Key(0f, 0.94f, In), Key(0.16f, 0.93f, Out), Key(0.2f, 1.09f, Out), Key(0.23f, 0.98f, Out),
        Key(0.25f, 1f), Key(0.46f, 1.04f, Out), Key(0.52f, 1f), Key(0.6f, 0.97f, Out),
        Key(0.69f, 0.96f, In), Key(0.79f, 1.05f, Out), Key(0.88f, 1f), Key(0.9f, 1f, InOut),
        Key(1f, 1.042f, InOut), Key(1.05f, 0.962f, Out), Key(1.13f, 1.028f, Out), Key(1.22f, 0.992f, Out),
        Key(1.32f, 1f),
    ),
    scaleY = track(
        Key(0f, 1.06f, In), Key(0.16f, 1.07f, Out), Key(0.2f, 0.91f, Out), Key(0.23f, 1.02f, Out),
        Key(0.25f, 1f), Key(0.46f, 0.96f, Out), Key(0.52f, 1f), Key(0.6f, 1.03f, Out),
        Key(0.69f, 1.04f, In), Key(0.79f, 0.95f, Out), Key(0.88f, 1f), Key(0.9f, 1f, InOut),
        Key(1f, 0.952f, InOut), Key(1.05f, 1.046f, Out), Key(1.13f, 0.972f, Out), Key(1.22f, 1.008f, Out),
        Key(1.32f, 1f),
    ),
    seamGlow = track(
        Key(0f, 0f), Key(0.34f, 0f, Out), Key(0.42f, 0.44f, Out), Key(0.54f, 0.18f),
        Key(0.6f, 0.22f, Out), Key(0.75f, 0.78f, Out), Key(0.9f, 0.66f, InOut), Key(1f, 1f),
    ),
    innerGlow = track(
        Key(1f, 0.92f, Out), Key(1.08f, 1.06f, Out), Key(1.42f, 0.48f, Out), Key(2.1f, 0.42f),
    ),
    coneGlow = track(
        Key(1f, 0.65f, Out), Key(1.08f, 0.98f, Out), Key(1.4f, 0.22f, Out), Key(2.1f, 0.16f),
    ),
    lidAjar = track(
        Key(1f, 0.97f, Out), Key(1.045f, 1.03f),
    ),
    lidMid = track(
        Key(1.045f, 0.96f, Out), Key(1.085f, 1.06f),
    ),
    lidWide = track(
        Key(1.085f, 0.92f, Out), Key(1.16f, 1.05f, Out), Key(1.25f, 1f),
    ),
    launch = 1.045f,
    flight = 0.36f,
    streamStagger = 0.011f,
    stream = 0.28f,
    coins = listOf(
        SceneCoin(0f, -34f, 82f, 226f, 36f, -10f, 29f, -0.38f, 1.55f, 0),
        SceneCoin(0.032f, 28f, 300f, 192f, 34f, 10f, 33f, 0.34f, 1.45f, 2),
        SceneCoin(0.064f, -8f, 176f, 178f, 38f, -4f, 35f, -0.2f, 1.6f, 1),
        SceneCoin(0.018f, 42f, 246f, 232f, 38f, 8f, 37f, 0.26f, 1.5f, 3),
        SceneCoin(0.01f, -46f, 62f, 305f, 42f, -12f, 47f, -0.32f, 1.35f, 4),
        SceneCoin(0.048f, 38f, 324f, 278f, 40f, 12f, 52f, 0.29f, 1.3f, 6),
        SceneCoin(0.024f, -18f, 148f, 262f, 44f, -6f, 58f, -0.17f, 1.4f, 5),
        SceneCoin(0.072f, 14f, 230f, 298f, 42f, 6f, 54f, 0.22f, 1.45f, 7),
        SceneCoin(0.088f, -26f, 98f, 378f, 38f, -9f, 62f, -0.24f, 1.25f, 8),
        SceneCoin(0.028f, 32f, 281f, 373f, 48f, 11f, 82f, 0.16f, 1.12f, 9),
        SceneCoin(0.056f, -24f, 113f, 317f, 46f, -10f, 88f, -0.14f, 1.18f, 10),
        SceneCoin(0.082f, 4f, 203f, 268f, 52f, 3f, 95f, -0.05f, 1.06f, 11),
    ),
    light = ChestLight(
        amount = 0.17f, floorClosed = 0.34f, floorOpened = 0.72f, floorWidth = 1.15f,
        floorHeight = 62f, coneWidth = 1.05f, coneHeight = 220f, motes = 0.78f,
    ),
)

/** 희귀 묶음 보상. 금색 상자, 코인 20개, 화면이 금빛으로 물들고 흔들린다. */
val RareChestMotion = ChestSceneMotion(
    endSec = 3f,
    chestSize = 290f,
    amountTop = 244f,
    amountSize = 78f,
    burst = 1.3f,
    ajarEnd = 1.345f,
    midEnd = 1.385f,
    coinsBed = Reveal(1.385f, 1.465f),
    headline = Reveal(2.22f, 2.38f),
    amount = Reveal(2.26f, 2.44f),
    cta = Reveal(2.64f, 2.86f),
    zoom = track(
        Key(0f, 1f), Key(1.14f, 1f, InOut), Key(1.3f, 1.012f, Out), Key(1.42f, 1.044f, InOut),
        Key(1.88f, 1f),
    ),
    shake = CameraShake(start = 1.3f, duration = 0.26f, ampX = 6.5f, ampY = 4.5f, freqX = 5f, freqY = 4.2f),
    stageDim = track(
        Key(0f, 0.92f, Out), Key(0.24f, 1f), Key(1.1f, 1f, InOut), Key(1.29f, 0.44f),
        Key(1.34f, 1.18f, Out), Key(1.78f, 1f),
    ),
    goldWash = track(
        Key(1.29f, 0f), Key(1.34f, 1f, Out), Key(1.52f, 0.88f, InOut), Key(1.74f, 0f),
    ),
    dropY = track(
        Key(0f, -250f, In), Key(0.18f, 0f), Key(0.32f, 0f, Out), Key(0.37f, -5f, In),
        Key(0.42f, 0f), Key(0.54f, 0f, Out), Key(0.61f, -12f, In), Key(0.68f, 0f),
        Key(0.8f, 0f, Out), Key(0.89f, -20f, In), Key(0.98f, 0f), Key(1.3f, 0f, Out),
        Key(1.36f, -12f, In), Key(1.44f, 0f),
    ),
    rotation = track(
        Key(0f, 0f), Key(0.31f, 0f, InOut), Key(0.35f, -3.2f, InOut), Key(0.4f, 3.4f, InOut),
        Key(0.45f, 0f), Key(0.53f, 0f, InOut), Key(0.58f, -5.8f, InOut), Key(0.64f, 6f, InOut),
        Key(0.7f, -2.8f, Out), Key(0.74f, 0f), Key(0.79f, 0f, InOut), Key(0.84f, -8.2f, InOut),
        Key(0.9f, 8.6f, InOut), Key(0.96f, -5.8f, InOut), Key(1.02f, 3f, Out), Key(1.09f, 0f),
    ),
    scaleX = track(
        Key(0f, 0.94f, In), Key(0.16f, 0.93f, Out), Key(0.2f, 1.09f, Out), Key(0.23f, 0.98f, Out),
        Key(0.25f, 1f), Key(0.42f, 1.03f, Out), Key(0.47f, 1f), Key(0.68f, 1.045f, Out),
        Key(0.74f, 1f), Key(0.89f, 0.96f, In), Key(0.99f, 1.055f, Out), Key(1.09f, 1f),
        Key(1.12f, 1f, InOut), Key(1.3f, 1.048f, InOut), Key(1.35f, 0.96f, Out), Key(1.43f, 1.028f, Out),
        Key(1.52f, 0.992f, Out), Key(1.62f, 1f),
    ),
    scaleY = track(
        Key(0f, 1.06f, In), Key(0.16f, 1.07f, Out), Key(0.2f, 0.91f, Out), Key(0.23f, 1.02f, Out),
        Key(0.25f, 1f), Key(0.42f, 0.97f, Out), Key(0.47f, 1f), Key(0.68f, 0.955f, Out),
        Key(0.74f, 1f), Key(0.89f, 1.04f, In), Key(0.99f, 0.945f, Out), Key(1.09f, 1f),
        Key(1.12f, 1f, InOut), Key(1.3f, 0.946f, InOut), Key(1.35f, 1.05f, Out), Key(1.43f, 0.972f, Out),
        Key(1.52f, 1.008f, Out), Key(1.62f, 1f),
    ),
    seamGlow = track(
        Key(0f, 0f), Key(0.32f, 0f, Out), Key(0.4f, 0.36f, Out), Key(0.48f, 0.16f),
        Key(0.54f, 0.22f, Out), Key(0.65f, 0.66f, Out), Key(0.74f, 0.44f), Key(0.8f, 0.52f, Out),
        Key(0.96f, 0.94f, Out), Key(1.12f, 0.78f, InOut), Key(1.3f, 1.12f),
    ),
    innerGlow = track(
        Key(1.3f, 0.94f, Out), Key(1.38f, 1.2f, Out), Key(1.72f, 0.62f, Out), Key(2.4f, 0.52f),
    ),
    coneGlow = track(
        Key(1.3f, 0.68f, Out), Key(1.38f, 1.15f, Out), Key(1.7f, 0.34f, Out), Key(2.4f, 0.24f),
    ),
    lidAjar = track(
        Key(1.3f, 0.97f, Out), Key(1.345f, 1.03f),
    ),
    lidMid = track(
        Key(1.345f, 0.96f, Out), Key(1.385f, 1.06f),
    ),
    lidWide = track(
        Key(1.385f, 0.92f, Out), Key(1.46f, 1.05f, Out), Key(1.55f, 1f),
    ),
    launch = 1.345f,
    flight = 0.35f,
    streamStagger = 0.0085f,
    stream = 0.27f,
    coins = listOf(
        SceneCoin(0f, -42f, 70f, 188f, 36f, -10f, 27f, -0.42f, 1.65f, 0),
        SceneCoin(0.014f, 36f, 312f, 173f, 34f, 10f, 30f, 0.36f, 1.55f, 2),
        SceneCoin(0.028f, -12f, 160f, 158f, 38f, -4f, 32f, -0.25f, 1.7f, 1),
        SceneCoin(0.042f, 20f, 242f, 180f, 36f, 8f, 35f, 0.28f, 1.5f, 3),
        SceneCoin(0.056f, -28f, 113f, 223f, 36f, -8f, 36f, -0.3f, 1.6f, 4),
        SceneCoin(0.07f, 48f, 339f, 235f, 36f, 12f, 38f, 0.32f, 1.45f, 5),
        SceneCoin(0.008f, -50f, 51f, 288f, 42f, -12f, 46f, -0.34f, 1.4f, 6),
        SceneCoin(0.022f, 44f, 288f, 250f, 40f, 10f, 50f, 0.26f, 1.35f, 8),
        SceneCoin(0.036f, -20f, 136f, 246f, 42f, -6f, 54f, -0.18f, 1.45f, 7),
        SceneCoin(0.05f, 12f, 218f, 228f, 44f, 5f, 56f, 0.15f, 1.4f, 9),
        SceneCoin(0.064f, 34f, 328f, 328f, 40f, 12f, 58f, 0.3f, 1.3f, 11),
        SceneCoin(0.078f, -38f, 86f, 356f, 42f, -10f, 60f, -0.24f, 1.35f, 10),
        SceneCoin(0.09f, 6f, 183f, 305f, 44f, 2f, 64f, 0.12f, 1.3f, 12),
        SceneCoin(0.102f, 26f, 261f, 310f, 44f, 8f, 68f, 0.2f, 1.25f, 13),
        SceneCoin(0.03f, -30f, 121f, 308f, 48f, -9f, 78f, -0.16f, 1.18f, 14),
        SceneCoin(0.052f, 28f, 246f, 378f, 46f, 9f, 84f, 0.18f, 1.14f, 15),
        SceneCoin(0.076f, -6f, 187f, 249f, 50f, -3f, 92f, -0.08f, 1.1f, 16),
        SceneCoin(0.094f, 18f, 300f, 398f, 44f, 10f, 88f, 0.22f, 1.12f, 17),
        SceneCoin(0.044f, -36f, 62f, 410f, 54f, -14f, 116f, -0.22f, 0.95f, 18),
        SceneCoin(0.086f, 34f, 316f, 350f, 56f, 14f, 126f, 0.19f, 0.9f, 19),
    ),
    light = ChestLight(
        amount = 0.24f, floorClosed = 0.44f, floorOpened = 0.92f, floorWidth = 1.3f,
        floorHeight = 72f, coneWidth = 1.24f, coneHeight = 250f, motes = 0.9f,
    ),
)
