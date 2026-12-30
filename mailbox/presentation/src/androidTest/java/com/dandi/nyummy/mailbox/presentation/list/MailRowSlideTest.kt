package com.dandi.nyummy.mailbox.presentation.list

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.dandi.nyummy.common.presentation.designsystem.theme.NyummyTheme
import com.dandi.nyummy.common.presentation.jank.DebugJankReport
import com.dandi.nyummy.common.presentation.jank.JankReporter
import com.dandi.nyummy.common.presentation.jank.LocalJankReporter
import com.dandi.nyummy.mailbox.entity.MailCategory
import kotlinx.collections.immutable.toImmutableList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** 우편 목록의 행이 새 자리로 옮겨 가는 모습. */
class MailRowSlideTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var items by mutableStateOf(MailItemsUiState())

    private fun row(id: Long, isClaimed: Boolean) = MailRowUiModel(
        mailId = id,
        category = MailCategory.ITEM,
        title = "우편 $id",
        content = "내용",
        imageUrl = "",
        timeLabel = "오후 1:00",
        remainingDays = if (isClaimed) null else 7,
        isClaimed = isClaimed,
    )

    private fun setRows(isClaimed: Boolean) {
        items = MailItemsUiState(mails = List(4) { row(it + 1L, isClaimed) }.toImmutableList(), isLoaded = true)
        composeRule.setContent {
            CompositionLocalProvider(LocalJankReporter provides JankReporter(DebugJankReport())) {
                NyummyTheme { MailboxScreen(uiState = MailboxUIState(items = items), onIntent = {}) }
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.autoAdvance = false
    }

    private fun top(id: Long): Float =
        composeRule.onNodeWithText("우편 $id", useUnmergedTree = true).fetchSemanticsNode().positionInRoot.y

    /** [change] 뒤 움직임이 끝날 때까지 우편 [id]의 위치를 프레임마다 모은다. */
    private fun topsAfter(id: Long, change: () -> Unit): List<Float> {
        composeRule.runOnIdle(change)
        return List(FRAME_COUNT) {
            composeRule.mainClock.advanceTimeByFrame()
            top(id)
        }
    }

    @Test
    fun 처음_지워도_아래_행은_제자리에서_위로_미끄러진다() {
        setRows(isClaimed = true)
        val target = top(2)
        val start = top(3)

        val tops = topsAfter(id = 3) {
            items = items.copy(mails = items.mails.filterNot { it.mailId == 2L }.toImmutableList(), slidesRows = true)
        }

        assertTrue("아래로 벗어남: $tops", tops.all { it <= start })
        assertTrue("미끄러지지 않음: $tops", tops.any { it > target && it < start })
        assertEquals(target, tops.last(), 1f)
    }

    @Test
    fun 우편을_받아_행이_낮아지면_아래_행은_바로_옮겨_간다() {
        setRows(isClaimed = false)
        val start = top(4)

        val tops = topsAfter(id = 4) {
            items = items.copy(mails = items.mails.map { row(it.mailId, isClaimed = true) }.toImmutableList())
        }

        assertTrue("행이 낮아지지 않음: $tops", tops.last() < start)
        assertEquals("미끄러짐: $tops", setOf(tops.last()), tops.filter { it != start }.toSet())
    }

    private companion object {
        const val FRAME_COUNT = 60
    }
}
