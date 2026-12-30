package com.dandi.nyummy.collection.presentation.component

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.collection.entity.CutsceneVO
import com.dandi.nyummy.collection.presentation.GridColumnGap
import com.dandi.nyummy.collection.presentation.GridColumns
import com.dandi.nyummy.collection.presentation.model.cutsceneTitleRes
import com.dandi.nyummy.collection.presentation.model.lockedCaptionRes
import com.dandi.nyummy.common.presentation.designsystem.theme.NyummyTheme
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 도감 격자 카드의 이름이 좁은 화면에서도 잘리지 않는지, 실제 카드를 그려 확인한다. */
@RunWith(AndroidJUnit4::class)
class CutsceneCardNameTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    private data class Case(val id: Int, val language: String, val screenWidth: Int = 360, val fontScale: Float = 1f, val lockedIn: CutsceneBundle? = null)

    private var case by mutableStateOf(Case(id = 1, language = "ko"))

    @Test
    fun allNamesFitAtDefaultFontSize() {
        setCard()
        val cut = listOf(360, 412).flatMap { width ->
            listOf("ko", "ja", "en").flatMap { language ->
                (1..59).map { Case(it, language, width) }
            }
        }.filter { show(it).isLineEllipsized(0) }
        assertEquals(emptyList<Case>(), cut)
    }

    @Test
    fun shortNameKeepsOriginalSize() {
        setCard()
        listOf(1f, 1.15f, 1.3f).forEach { fontScale ->
            assertEquals(1f, shrunkScale(Case(id = 32, language = "ja", fontScale = fontScale)), 0.001f)
        }
    }

    @Test
    fun longNameShrinksOnlyAsMuchAsNeeded() {
        setCard()
        val scale = shrunkScale(Case(id = 7, language = "ja"))
        assertTrue("줄인 비율 $scale", scale in 0.84f..0.87f)
    }

    @Test
    fun nameTooLongForMinimumSizeIsEllipsized() {
        setCard()
        val tooLong = Case(id = 7, language = "ja", fontScale = 1.3f)
        assertTrue(show(tooLong).isLineEllipsized(0))
        assertEquals(CardNameMinFontScale, shrunkScale(tooLong), 0.02f)
    }

    @Test
    fun allLockedCaptionsFitUpToLargerFontSize() {
        setCard()
        val cut = listOf("ko", "ja", "en").flatMap { language ->
            CutsceneBundle.entries.flatMap { bundle -> listOf(1f, 1.15f).map { Case(1, language, fontScale = it, lockedIn = bundle) } }
        }.filter { show(it).isLineEllipsized(0) }
        assertEquals(emptyList<Case>(), cut)
    }

    private fun setCard() = composeRule.setContent {
        NyummyTheme {
            val local = localized(case)
            CompositionLocalProvider(
                LocalContext provides local,
                LocalResources provides local.resources,
                LocalDensity provides Density(local),
            ) {
                val gaps = NyummyTheme.spacing.gutter * 2 + GridColumnGap * (GridColumns - 1)
                CutsceneCard(
                    cutscene = CutsceneVO(case.id, case.lockedIn ?: CutsceneBundle.EVERYDAY, name = nameOf(case), isCollected = case.lockedIn == null),
                    rare = false,
                    onClick = {},
                    modifier = Modifier.width((case.screenWidth.dp - gaps) / GridColumns),
                )
            }
        }
    }

    private fun show(next: Case): TextLayoutResult {
        case = next
        composeRule.waitForIdle()
        val results = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText(nameOf(next), useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        return results.single()
    }

    /** 넉넉한 폭에 그린 같은 이름과 글자 폭을 견준 비율. 레이아웃 결과의 글자 크기는 줄이기 전 값이라 쓰지 않는다. */
    private fun shrunkScale(case: Case): Float =
        show(case).multiParagraph.maxIntrinsicWidth / show(case.copy(screenWidth = 800)).multiParagraph.maxIntrinsicWidth

    private fun nameOf(case: Case): String = localized(case).getString(case.lockedIn?.lockedCaptionRes ?: cutsceneTitleRes(case.id))

    private fun localized(case: Case): Context = context.createConfigurationContext(
        Configuration(context.resources.configuration).apply {
            setLocale(Locale.forLanguageTag(case.language))
            fontScale = case.fontScale
        },
    )
}
