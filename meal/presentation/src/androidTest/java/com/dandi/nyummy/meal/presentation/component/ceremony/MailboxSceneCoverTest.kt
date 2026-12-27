package com.dandi.nyummy.meal.presentation.component.ceremony

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.test.platform.app.InstrumentationRegistry
import com.dandi.nyummy.common.presentation.designsystem.theme.NyummyTheme
import com.dandi.nyummy.common.presentation.reward.scene.ChestGrade
import com.dandi.nyummy.common.presentation.reward.scene.SceneClock
import com.dandi.nyummy.meal.entity.RewardBoxGrade
import com.dandi.nyummy.meal.presentation.MealCeremonyStage
import com.dandi.nyummy.meal.presentation.R
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** 상자 무대가 덮은 동안에는 아래 화면을 누르거나 읽지 못하고, 무대가 걷히면 돌아오는지 확인합니다. */
class MailboxSceneCoverTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val motion = ChestGrade.Gold.mailboxMotion

    /** 장면을 [time]초에 멈춰 두고 아래 화면을 한 번 누른 뒤, 아래 화면이 눌린 횟수. */
    private fun clicksBelowAt(time: Float): Int {
        var clicks = 0
        composeRule.setContent {
            NyummyTheme {
                Box(Modifier.fillMaxSize().testTag("screen")) {
                    Box(Modifier.fillMaxSize().clickable { clicks++ })
                    MailboxScene(
                        state = MailboxSceneState(ChestGrade.Gold, motion, SceneClock(time, finished = true)),
                        chests = null,
                        mailCenter = { null },
                        noteTop = { null },
                    )
                }
            }
        }
        composeRule.onNodeWithTag("screen").performTouchInput { click() }
        composeRule.waitForIdle()
        return clicks
    }

    @Test
    fun 무대가_덮은_동안에는_아래_화면이_눌리지_않는다() {
        assertEquals(0, clicksBelowAt(motion.stageOut.start))
    }

    @Test
    fun 무대가_걷히면_아래_화면이_다시_눌린다() {
        assertEquals(1, clicksBelowAt(motion.endSec))
    }

    @Test
    fun 무대가_덮은_동안에는_알림_안내를_읽지_않고_걷히면_다시_읽는다() {
        val notice = InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.meal_ending_notification_off)
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            NyummyTheme {
                MealCeremony(
                    photoPath = "",
                    stage = MealCeremonyStage.BoxToMailbox,
                    cutscene = null,
                    rewardBoxGrade = RewardBoxGrade.GOLD,
                    roomBackgroundUrl = null,
                    notificationsOff = true,
                    onStageFinished = {},
                    onNotificationSettingsClick = {},
                    onSkipClick = {},
                    onCloseClick = {},
                    onDoneClick = {},
                )
            }
        }
        advanceUntil { !isRead(notice) }
        advanceUntil { isRead(notice) }
    }

    private fun isRead(text: String) = composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    private fun advanceUntil(condition: () -> Boolean) {
        repeat(MaxFrames) {
            if (condition()) return
            composeRule.mainClock.advanceTimeByFrame()
            Thread.sleep(FrameWaitMillis)
        }
        throw AssertionError("$MaxFrames 프레임 안에 바뀌지 않았다")
    }

    private companion object {
        const val MaxFrames = 600
        const val FrameWaitMillis = 5L
    }
}
