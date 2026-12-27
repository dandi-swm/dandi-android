package com.dandi.nyummy.collection.presentation.scene

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.runtime.Immutable

// 장면이 쓰는 가속 곡선. iOS 앱과 같은 값이다.
internal val In = CubicBezierEasing(0.55f, 0f, 1f, 0.45f)
internal val Out = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
internal val InOut = CubicBezierEasing(0.45f, 0f, 0.55f, 1f)
internal val ExpoOut = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
internal val BackOut = CubicBezierEasing(0.34f, 1.48f, 0.64f, 1f)

/** [time]초에 [value]다. [easing]은 여기서 다음 키까지 가는 곡선이다. */
@Immutable
internal class Key(val time: Float, val value: Float, val easing: Easing = LinearEasing)

/** 시간에 따라 바뀌는 값 하나. 첫 키 앞과 마지막 키 뒤에서는 그 키의 값에 머문다. */
@Immutable
internal class Track(private val keys: List<Key>) {

    fun at(time: Float): Float {
        val next = keys.indexOfFirst { time < it.time }
        if (next == 0) return keys.first().value
        if (next < 0) return keys.last().value
        val from = keys[next - 1]
        val to = keys[next]
        return lerp(from.value, to.value, from.easing.transform(progress(time, from.time, to.time)))
    }
}

internal fun track(vararg keys: Key) = Track(keys.toList())

/** [start]초부터 [end]초 사이에 나타난다. */
@Immutable
internal class Reveal(val start: Float, val end: Float) {
    fun at(time: Float, easing: Easing = Out): Float = easing.transform(progress(time, start, end))
}

/** [time]이 [start]와 [end] 사이 어디쯤인지(0..1). */
internal fun progress(time: Float, start: Float, end: Float): Float =
    ((time - start) / (end - start)).coerceIn(0f, 1f)

internal fun lerp(from: Float, to: Float, amount: Float): Float = from + (to - from) * amount
