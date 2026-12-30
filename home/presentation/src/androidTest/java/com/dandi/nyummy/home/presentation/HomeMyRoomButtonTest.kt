package com.dandi.nyummy.home.presentation

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.dandi.nyummy.common.presentation.R as CommonR
import com.dandi.nyummy.common.presentation.designsystem.theme.NyummyTheme
import com.dandi.nyummy.home.presentation.component.MyRoomLabelTag
import com.dandi.nyummy.home.presentation.component.MyRoomMiniatureTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

/** 마이룸 이름표가 어느 언어와 글자 크기에서도 그림을 덮거나 화면 밖으로 나가지 않는지. 폭 360의 작은 화면에서 본다. */
@RunWith(AndroidJUnit4::class)
class HomeMyRoomButtonTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var condition by mutableStateOf(Locale.KOREAN to 1f)

    @Test
    fun 이름표는_그림에서_4dp_이상_떨어지고_화면_안에_있다() {
        composeRule.setContent {
            val base = LocalContext.current
            val configuration = Configuration(LocalConfiguration.current).apply { setLocale(condition.first) }
            val context = base.createConfigurationContext(configuration)
            CompositionLocalProvider(
                LocalContext provides context,
                LocalResources provides context.resources,
                LocalConfiguration provides configuration,
                LocalDensity provides Density(LocalDensity.current.density, condition.second),
            ) {
                NyummyTheme {
                    Box(Modifier.requiredSize(360.dp, 640.dp)) {
                        HomeScreen(uiState = HomeUIState(showsMyRoomButton = true), onIntent = {})
                    }
                }
            }
        }
        for (locale in listOf(Locale.KOREAN, Locale.ENGLISH, Locale.JAPANESE)) {
            for (fontScale in listOf(1f, 1.15f, 2f)) {
                condition = locale to fontScale
                composeRule.waitForIdle()
                check("$locale $fontScale", locale)
            }
        }
    }

    private fun check(name: String, locale: Locale) {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        val strings = target.createConfigurationContext(Configuration(target.resources.configuration).apply { setLocale(locale) })
        val density = target.resources.displayMetrics.density
        val image = boundsOf(MyRoomMiniatureTag)
        val label = boundsOf(MyRoomLabelTag)
        val settings = composeRule.onNodeWithContentDescription(strings.getString(R.string.home_action_settings))
            .fetchSemanticsNode().boundsInRoot
        val button = composeRule.onNode(hasClickAction() and hasText(strings.getString(CommonR.string.nyummy_nav_my_room)))
            .fetchSemanticsNode().boundsInRoot
        val streak = composeRule.onNodeWithText(strings.getString(R.string.home_streak_days, 0), useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot

        assertTrue("$name 간격 ${(label.top - image.bottom) / density}", label.top - image.bottom >= 4 * density)
        assertEquals("$name 그림 크기", 45f, image.height / density, 0.5f)
        assertEquals("$name 설정 버튼과 가운데", settings.center.x, image.center.x, 1f)
        assertTrue("$name 오른쪽 $label", label.right <= settings.right + 8 * density + 1)
        assertTrue("$name 연속 기록 배너", image.top > streak.bottom)
        assertTrue("$name 누르는 자리 $button", button.width >= 48 * density && button.height >= 48 * density)
    }

    private fun boundsOf(tag: String): Rect =
        composeRule.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
}
