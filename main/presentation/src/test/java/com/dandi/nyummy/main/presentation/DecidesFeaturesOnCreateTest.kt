package com.dandi.nyummy.main.presentation

import com.dandi.nyummy.home.domain.HomePage
import com.dandi.nyummy.intro.domain.IntroPage
import com.dandi.nyummy.main.presentation.navigation.GenericNavKey
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DecidesFeaturesOnCreateTest {

    @Test
    fun `처음 보일 화면이 인트로면 인트로가 받은 뒤로 미룬다`() {
        assertFalse(decidesFeaturesOnCreate(restoredAfterProcessDeath = false, firstScreenIsIntro = true))
    }

    @Test
    fun `링크나 푸시로 다른 화면부터 열면 바로 정한다`() {
        assertTrue(decidesFeaturesOnCreate(restoredAfterProcessDeath = false, firstScreenIsIntro = false))
    }

    @Test
    fun `되살아난 실행은 바로 정한다`() {
        assertTrue(decidesFeaturesOnCreate(restoredAfterProcessDeath = true, firstScreenIsIntro = true))
        assertTrue(decidesFeaturesOnCreate(restoredAfterProcessDeath = true, firstScreenIsIntro = false))
    }

    @Test
    fun `인트로 하나뿐인 시작 스택만 인트로로 본다`() {
        assertTrue(listOf(GenericNavKey(IntroPage.PATH)).isIntroOnly())
        assertFalse(listOf(GenericNavKey(HomePage.PATH)).isIntroOnly())
        assertFalse(listOf(GenericNavKey(HomePage.PATH), GenericNavKey("/meal/record")).isIntroOnly())
    }
}
