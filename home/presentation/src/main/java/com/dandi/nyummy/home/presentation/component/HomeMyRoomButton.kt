package com.dandi.nyummy.home.presentation.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import com.dandi.nyummy.common.presentation.R as CommonR
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyText
import com.dandi.nyummy.common.presentation.designsystem.foundation.nyummyClickable
import com.dandi.nyummy.common.presentation.designsystem.theme.NyummyTheme
import com.dandi.nyummy.common.presentation.designsystem.theme.nyummyShadow
import com.dandi.nyummy.home.presentation.R

/**
 * 홈의 마이룸 버튼(눈 버튼 아래). 방 미니어처 그림 56 위에 이름표 "마이룸". 마이룸은 하단 탭에서 빠지고 이 버튼으로 간다.
 * 그림은 Figma 원본 에셋 `room`(3907:5207)이다.
 */
@Composable
internal fun HomeMyRoomButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(CommonR.string.nyummy_nav_my_room)
    Column(
        modifier = modifier
            .nyummyClickable(onClick = onClick, singleClick = true)
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(NyummyTheme.spacing.s2),
    ) {
        Image(
            painter = painterResource(R.drawable.home_my_room_miniature),
            contentDescription = null,
            modifier = Modifier.size(MiniatureSize),
        )
        val shape = RoundedCornerShape(NyummyTheme.radius.full)
        NyummyText(
            text = label,
            style = NyummyTheme.typography.labelS,
            color = NyummyTheme.colors.content.primary,
            maxLines = 1,
            modifier = Modifier
                .heightIn(min = LabelHeight)
                .nyummyShadow(shape, NyummyTheme.elevation.soft)
                .background(NyummyTheme.colors.bg.surface, shape)
                .padding(horizontal = NyummyTheme.spacing.s8, vertical = NyummyTheme.spacing.s2),
        )
    }
}

private val MiniatureSize = 56.dp
private val LabelHeight = 18.dp
