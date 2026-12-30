package com.dandi.nyummy.meal.presentation.component.ceremony

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** 개발자 옵션이나 접근성에서 애니메이션을 끈 기기인지. 끈 기기에는 흔들림, 컷신 없이 정지컷만 보여 준다. */
@Composable
internal fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}
