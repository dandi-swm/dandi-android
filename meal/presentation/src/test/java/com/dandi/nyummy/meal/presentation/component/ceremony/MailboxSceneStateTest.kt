package com.dandi.nyummy.meal.presentation.component.ceremony

import com.dandi.nyummy.common.presentation.reward.scene.ChestGrade
import com.dandi.nyummy.common.presentation.reward.scene.SceneClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MailboxSceneStateTest {

    /** 장면이 끝나 홈으로 가기 전에 머무는 동안의 모습. */
    private fun finished(grade: ChestGrade, motion: MailboxSceneMotion) =
        MailboxSceneState(grade, motion, SceneClock(motion.endSec, finished = true))

    @Test
    fun `움직임 줄이기에서는 우편 아이콘이 보통 크기이고 고리가 없다`() {
        ChestGrade.entries.forEach { grade ->
            val state = finished(grade, grade.stillMailboxMotion())

            assertTrue(state.isDelivered)
            assertEquals(1f, MailGulp.at(state.gulpSec), 0f)
            // 0보다 작으면 고리를 그리지 않는다.
            assertTrue(state.gulpSec < 0f)
        }
    }

    @Test
    fun `평소에는 장면이 끝나기 전에 우편 아이콘이 제 크기로 돌아오고 고리가 사라진다`() {
        ChestGrade.entries.forEach { grade ->
            val state = finished(grade, grade.mailboxMotion)

            assertTrue(state.isDelivered)
            assertEquals(1f, MailGulp.at(state.gulpSec), 0f)
            assertTrue(state.gulpSec >= MailRingSec)
        }
    }

    @Test
    fun `무대가 보이는 동안만 아래 화면을 가리고 다 걷히면 다시 누르고 읽을 수 있다`() {
        fun isShownAt(grade: ChestGrade, motion: MailboxSceneMotion, time: Float) =
            MailboxSceneState(grade, motion, SceneClock(time, finished = true)).isStageShown

        ChestGrade.entries.forEach { grade ->
            val motion = grade.mailboxMotion
            val fading = (motion.stageOut.start + motion.stageOut.end) / 2
            assertTrue(isShownAt(grade, motion, 0f))
            assertTrue(isShownAt(grade, motion, fading))
            assertFalse(isShownAt(grade, motion, motion.endSec))

            val still = grade.stillMailboxMotion()
            assertTrue(isShownAt(grade, still, 0f))
            assertFalse(isShownAt(grade, still, still.endSec))
        }
    }
}
