package com.dandi.nyummy.collection.presentation.replay

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.dandi.nyummy.collection.presentation.R
import com.dandi.nyummy.collection.presentation.component.LocalCutsceneSpecs
import com.dandi.nyummy.common.presentation.R as CommonR
import com.dandi.nyummy.common.presentation.cutscene.CutscenePlayer
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyIconButton
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyIconButtonSize
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyIconButtonStyle
import com.dandi.nyummy.common.presentation.designsystem.theme.NyummyTheme

/**
 * 모은 컷신 다시 보기. 컷신을 처음부터 화면 가득 재생하고 끝나면 마지막 그림에 머문다(재생기가 그렇게 멈춘다).
 * 버튼은 왼쪽 위 닫기 X 하나뿐이고, 누르면 연 곳(상세 시트가 열린 도감, 기록 탭, 식사 상세, 그 위의 획득 화면)으로 돌아간다.
 * 횟수 제한은 없다.
 * [closesAtEnd]면 끝나는 대로 스스로 닫는다(받은 컷신을 처음 보여 줄 때). X로 건너뛸 수 있다.
 */
@Composable
fun CollectionReplayPage(
    cutsceneId: Int,
    closesAtEnd: Boolean = false,
    viewModel: CollectionReplayViewModel = hiltViewModel(),
) {
    // 뒤로 가기도 X와 같은 닫기를 거친다.
    BackHandler(onBack = viewModel::close)
    val spec = LocalCutsceneSpecs.current(cutsceneId)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NyummyTheme.colors.bg.sceneCutscenePaper),
    ) {
        if (spec != null) {
            CutscenePlayer(
                spec = spec,
                modifier = Modifier.fillMaxSize(),
                onFinished = { if (closesAtEnd) viewModel.close() },
            )
        }
        NyummyIconButton(
            icon = CommonR.drawable.nyummy_ic_x,
            contentDescription = stringResource(R.string.collection_close),
            onClick = viewModel::close,
            style = NyummyIconButtonStyle.Filled,
            size = NyummyIconButtonSize.M,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = NyummyTheme.spacing.gutter, top = NyummyTheme.spacing.s8),
        )
    }
}
