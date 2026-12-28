package com.dandi.nyummy.common.presentation.reward.scene

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dandi.nyummy.common.presentation.designsystem.theme.NyummyTheme

/** 화면 가득한 장면(다시 보기, 보상, 새 컷신)의 아래 버튼 여백. */
val SceneButtonBottom = 52.dp

/** 버튼 아래 여백. 기준은 [base]이고, 시스템 막대가 두꺼우면 막대 위로 올린다. */
@Composable
fun sceneButtonBottom(base: Dp = SceneButtonBottom): Dp =
    maxOf(base, WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + NyummyTheme.spacing.s16)
