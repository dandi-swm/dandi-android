package com.dandi.nyummy.common.presentation.reward.scene

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalView
import androidx.core.view.HapticFeedbackConstantsCompat
import androidx.core.view.ViewCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.dandi.nyummy.common.presentation.reward.rememberReducedMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** [time]초에 울리는 진동. [feedback]은 [HapticFeedbackConstantsCompat] 값이다. */
class SceneHaptic(val time: Float, val feedback: Int)

/**
 * 장면의 시계. 그리는 쪽은 [value]로 지금 값을 읽는다.
 * 그림을 다 읽을 때까지 0초에 멈춰 있고([isWaiting]), 재생 중에 누르면 보던 값에서 마지막 값으로 0.12초 동안 옮겨 간다.
 * [reducedMotion]이면 첫 자세가 번쩍이지 않게 처음부터 숨겨 두고 [appear]로만 보인다.
 */
@Stable
class SceneClock(val endSec: Float, finished: Boolean, reducedMotion: Boolean = false) {

    private enum class Phase { Waiting, Playing, Settling, Finished }

    private var phase by mutableStateOf(if (finished) Phase.Finished else Phase.Waiting)

    var time by mutableFloatStateOf(if (finished) endSec else 0f)
        private set

    /** 마지막 모습으로 옮겨 간 정도(0..1). 누르지 않았으면 0이다. */
    var settled by mutableFloatStateOf(0f)
        private set

    /** 장면 전체의 불투명도. 움직임 줄이기에서만 0으로 시작해 마지막 모습이 나타날 때 1로 간다. */
    var appearance by mutableFloatStateOf(if (reducedMotion && !finished) 0f else 1f)
        private set

    /** 버튼을 누를 수 있는지. 건너뛰려고 빠르게 두 번 누른 것이 버튼에 닿지 않게 끝난 뒤 잠깐 기다렸다가 켠다. */
    var isButtonReady by mutableStateOf(finished)
        private set

    val isWaiting: Boolean get() = phase == Phase.Waiting
    val isFinished: Boolean get() = phase == Phase.Finished

    inline fun value(at: (Float) -> Float): Float =
        if (settled == 0f) at(time) else lerp(at(time), at(endSec), settled)

    /** 화면을 눌렀다. 막 시작했을 때의 잘못 누름은 넘긴다. */
    fun skip() {
        if (phase == Phase.Playing && time >= MIN_SKIP_SEC) phase = Phase.Settling
    }

    /** 옮겨 가는 움직임 없이 바로 마지막 모습이 된다. */
    fun finish() {
        showEnd()
        isButtonReady = true
    }

    private fun showEnd() {
        time = endSec
        settled = 0f
        appearance = 1f
        phase = Phase.Finished
    }

    suspend fun play(onFrame: (from: Float, to: Float) -> Unit) {
        if (!isWaiting) return
        phase = Phase.Playing
        val start = withFrameNanos { it }
        while (phase == Phase.Playing) {
            val now = withFrameNanos { secondsSince(start, it) }.coerceAtMost(endSec)
            if (phase != Phase.Playing) break
            onFrame(time, now)
            time = now
            if (now >= endSec) showEnd()
        }
        if (phase == Phase.Settling) {
            animate(SETTLE_SEC) { settled = it }
            showEnd()
        }
        readyButton()
    }

    /** 움직임 없이 마지막 모습을 서서히 보인다. */
    suspend fun appear() {
        if (!isWaiting) return
        appearance = 0f
        time = endSec
        phase = Phase.Settling
        animate(APPEAR_SEC) { appearance = it }
        showEnd()
        readyButton()
    }

    private suspend fun readyButton() {
        if (!isButtonReady) delay(BUTTON_DELAY_MILLIS)
        isButtonReady = true
    }

    private suspend fun animate(duration: Float, onProgress: (Float) -> Unit) {
        val start = withFrameNanos { it }
        var done = 0f
        while (done < 1f && phase == Phase.Settling) {
            done = (withFrameNanos { secondsSince(start, it) } / duration).coerceAtMost(1f)
            if (phase == Phase.Settling) onProgress(Out.transform(done))
        }
    }

    private fun secondsSince(start: Long, now: Long): Float = (now - start) / 1_000_000_000f
}

/**
 * [ready](그림을 다 읽음)이고 화면이 앞에 있으면 재생하는 시계.
 * 한 번 시작한 장면은 화면이 다시 만들어지거나 앱이 뒤로 갔다 와도 처음부터 틀지 않고 마지막 모습을 보인다.
 *
 * @param reducedMotion 움직임 없이 마지막 모습만 서서히 보일지
 */
@Composable
fun rememberSceneClock(
    endSec: Float,
    ready: Boolean,
    haptics: List<SceneHaptic>,
    reducedMotion: Boolean = rememberReducedMotion(),
): SceneClock {
    val view = LocalView.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var started by rememberSaveable { mutableStateOf(false) }
    val clock = remember { SceneClock(endSec, finished = started, reducedMotion = reducedMotion) }
    val isReady by rememberUpdatedState(ready)
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        started = true
        clock.finish()
    }
    LaunchedEffect(clock) {
        // 그림을 끝내 읽지 못해도 버튼이 없는 화면에 갇히지 않게 기다림에 끝을 둔다.
        withTimeoutOrNull(MAX_WAIT_MILLIS) { snapshotFlow { isReady }.first { it } }
        // 화면 전환이 끝난 뒤에 시작해 떨어지는 첫 장면이 전환에 묻히지 않게 한다.
        lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) }
        started = true
        if (reducedMotion) clock.appear() else clock.play { from, to -> view.perform(haptics, from, to) }
    }
    return clock
}

/** 이번 프레임에 지나온 진동을 울린다. 화면이 멈칫해 많이 늦은 것은 울리지 않는다. */
private fun View.perform(haptics: List<SceneHaptic>, from: Float, to: Float) {
    haptics.filter { it.time > from && it.time <= to && to - it.time < MAX_HAPTIC_DELAY_SEC }
        .forEach { ViewCompat.performHapticFeedback(this, it.feedback) }
}

private const val MIN_SKIP_SEC = 0.15f
private const val SETTLE_SEC = 0.12f
private const val APPEAR_SEC = 0.25f
private const val BUTTON_DELAY_MILLIS = 400L
private const val MAX_WAIT_MILLIS = 3_000L
private const val MAX_HAPTIC_DELAY_SEC = 0.1f
