package com.dandi.nyummy.common.presentation.designsystem.foundation

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import kotlin.math.roundToInt

/**
 * 원래 크기로 다 들어가면 그대로 두고, 넘칠 때만 [minScale]까지 1%씩 줄여 들어가는 가장 큰 크기를 고른다.
 *
 * `TextAutoSize.StepBased`는 간격을 sp로 재는데, 안드로이드의 큰 글자 설정은 글자 크기마다 확대율이 달라서
 * 다 들어가는 글자도 줄고 하한도 어긋난다. 그래서 화면에 그려질 px 크기로 비율을 잰다.
 */
internal data class NyummyShrinkToFit(
    private val fontSize: TextUnit,
    private val minScale: Float,
) : TextAutoSize {

    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit {
        fun sizeAt(percent: Int): TextUnit = (fontSize.toPx() * percent / 100f).toSp()
        fun fits(size: TextUnit): Boolean {
            val layout = performLayout(constraints, text, size)
            return !layout.hasVisualOverflow && !layout.isLineEllipsized(layout.lineCount - 1)
        }

        if (fits(fontSize)) return fontSize
        var best = (minScale * 100).roundToInt()
        var tooBig = 100
        while (tooBig - best > 1) {
            val middle = (best + tooBig) / 2
            if (fits(sizeAt(middle))) best = middle else tooBig = middle
        }
        return sizeAt(best)
    }
}
