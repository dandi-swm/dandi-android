package com.dandi.nyummy.home.presentation.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.dandi.nyummy.common.presentation.R as CommonR
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyText
import com.dandi.nyummy.common.presentation.designsystem.foundation.nyummyClickable
import com.dandi.nyummy.common.presentation.designsystem.theme.NyummyTheme
import com.dandi.nyummy.common.presentation.designsystem.theme.nyummyShadow
import com.dandi.nyummy.home.presentation.R

/**
 * 홈의 마이룸 버튼(연속 기록 배너 아래). 방 미니어처 그림 45 아래에 이름표 "마이룸". 마이룸은 하단 탭에서 빠지고 이 버튼으로 간다.
 * 이름표는 그림과 가운데를 맞추고, 글자가 커져 그림 칸보다 넓어지면 왼쪽과 아래로만 늘어난다. 그림을 덮거나 화면 밖으로 나가지 않는다.
 * 그림은 Figma 원본 에셋 `room`(3907:5207)이고, 아래쪽 그림자가 파일 끝까지 차 있어 그림 칸 바로 밑이 그림자 끝이다.
 */
@Composable
internal fun HomeMyRoomButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .nyummyClickable(onClick = onClick, singleClick = true)
            .semantics(mergeDescendants = true) { role = Role.Button },
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(NyummyTheme.spacing.s6),
    ) {
        Box(modifier = Modifier.width(ButtonWidth), contentAlignment = Alignment.Center) {
            Image(
                painter = painterResource(R.drawable.home_my_room_miniature),
                contentDescription = null,
                modifier = Modifier
                    .testTag(MyRoomMiniatureTag)
                    .size(MiniatureSize),
            )
        }
        val shape = RoundedCornerShape(NyummyTheme.radius.full)
        Box(modifier = Modifier.widthIn(min = ButtonWidth), contentAlignment = Alignment.Center) {
            NyummyText(
                text = stringResource(CommonR.string.nyummy_nav_my_room),
                style = NyummyTheme.typography.labelS,
                color = NyummyTheme.colors.content.primary,
                maxLines = 1,
                modifier = Modifier
                    .testTag(MyRoomLabelTag)
                    .heightIn(min = LabelHeight)
                    .nyummyShadow(shape, NyummyTheme.elevation.soft)
                    .background(NyummyTheme.colors.bg.surface, shape)
                    .padding(horizontal = NyummyTheme.spacing.s8, vertical = NyummyTheme.spacing.s2),
            )
        }
    }
}

internal const val MyRoomMiniatureTag = "home_my_room_miniature"
internal const val MyRoomLabelTag = "home_my_room_label"

/** 누르는 자리의 폭. 이름표가 이보다 넓으면 이름표만큼 넓어진다. */
private val ButtonWidth = 56.dp
private val MiniatureSize = 45.dp
private val LabelHeight = 18.dp
