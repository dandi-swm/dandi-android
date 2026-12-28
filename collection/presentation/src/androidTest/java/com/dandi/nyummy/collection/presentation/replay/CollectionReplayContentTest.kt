package com.dandi.nyummy.collection.presentation.replay

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.dandi.nyummy.collection.presentation.R
import com.dandi.nyummy.common.presentation.R as CommonR
import com.dandi.nyummy.common.presentation.cutscene.CutsceneBackdrop
import com.dandi.nyummy.common.presentation.cutscene.CutsceneFinale
import com.dandi.nyummy.common.presentation.cutscene.CutscenePage
import com.dandi.nyummy.common.presentation.cutscene.CutsceneSpec
import com.dandi.nyummy.common.presentation.designsystem.theme.NyummyTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 다시 보기 화면의 버튼: 재생 중에는 닫기 X, 끝나면 X 대신 확인. */
@RunWith(AndroidJUnit4::class)
class CollectionReplayContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private var closeCount = 0

    @Test
    fun confirmReplacesCloseAfterPlaybackEnds() {
        setContent()
        composeRule.onNodeWithContentDescription(text(R.string.collection_close)).assertExists()
        assertEquals(0, confirmCount())

        composeRule.waitUntil(WaitMillis) { confirmCount() == 1 && closeButtonCount() == 0 }
        assertEquals(0, closeCount)

        composeRule.onNodeWithText(text(R.string.collection_confirm)).assertHeightIsAtLeast(48.dp).performClick()
        composeRule.waitUntil(WaitMillis) { closeCount == 1 }
    }

    @Test
    fun closeWorksWhilePlaying() {
        setContent()
        composeRule.onNodeWithContentDescription(text(R.string.collection_close)).performClick()
        composeRule.waitUntil(WaitMillis) { closeCount == 1 }
        assertEquals(0, confirmCount())
    }

    @Test
    fun closesAtEndNeverShowsConfirm() {
        setContent(closesAtEnd = true)
        composeRule.waitUntil(WaitMillis) { closeCount == 1 }
        composeRule.mainClock.advanceTimeBy(AfterEndMillis)
        assertEquals(0, confirmCount())
        assertEquals(1, closeButtonCount())
        assertEquals(1, closeCount)
    }

    @Test
    fun closeStaysWhenThereIsNothingToPlay() {
        setContent(spec = null)
        composeRule.mainClock.advanceTimeBy(AfterEndMillis)
        assertEquals(1, closeButtonCount())
        assertEquals(0, confirmCount())
    }

    private fun setContent(spec: CutsceneSpec? = ShortCutscene, closesAtEnd: Boolean = false) = composeRule.setContent {
        NyummyTheme {
            CollectionReplayContent(spec = spec, title = "컷신", closesAtEnd = closesAtEnd, onClose = { closeCount++ })
        }
    }

    private fun confirmCount() =
        composeRule.onAllNodesWithText(text(R.string.collection_confirm)).fetchSemanticsNodes().size

    private fun closeButtonCount() =
        composeRule.onAllNodesWithContentDescription(text(R.string.collection_close)).fetchSemanticsNodes().size

    private fun text(@StringRes id: Int) = context.getString(id)
}

private const val WaitMillis = 10_000L
private const val AfterEndMillis = 5_000L

private val ShortCutscene = CutsceneSpec(
    backdrop = CutsceneBackdrop.Paper,
    panels = emptyList(),
    words = emptyList(),
    finale = CutsceneFinale(
        image = CommonR.drawable.nyummy_asset_coin,
        shape = CutscenePage.row(CutscenePage.Top, CutscenePage.Bottom),
        atMillis = 300L,
        expandAtMillis = 600L,
        focus = Offset(0.5f, 0.5f),
        word = R.string.collection_title,
        wordTop = 120f,
        holdMillis = 300L,
    ),
)
