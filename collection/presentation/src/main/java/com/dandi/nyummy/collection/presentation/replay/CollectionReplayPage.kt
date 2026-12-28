package com.dandi.nyummy.collection.presentation.replay

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.dandi.nyummy.collection.presentation.R
import com.dandi.nyummy.collection.presentation.component.LocalCutsceneSpecs
import com.dandi.nyummy.collection.presentation.model.cutsceneTitleRes
import com.dandi.nyummy.common.presentation.R as CommonR
import com.dandi.nyummy.common.presentation.cutscene.CutscenePlayer
import com.dandi.nyummy.common.presentation.cutscene.CutsceneSpec
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyButton
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyIconButton
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyIconButtonSize
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyIconButtonStyle
import com.dandi.nyummy.common.presentation.designsystem.theme.NyummyTheme
import com.dandi.nyummy.common.presentation.reward.scene.sceneButtonBottom
import kotlinx.coroutines.delay

/**
 * 모은 컷신 다시 보기. 컷신을 처음부터 화면 가득 재생하고 끝나면 마지막 그림에 머문다(재생기가 그렇게 멈춘다).
 * 재생하는 동안은 왼쪽 위 X로, 끝난 뒤에는 X 대신 나타나는 아래 확인 버튼으로 닫는다. 어느 쪽이든
 * 연 곳(상세 시트가 열린 도감, 기록 탭, 식사 상세, 그 위의 획득 화면)으로 돌아간다. 횟수 제한은 없다.
 * [closesAtEnd]면 확인 버튼 없이 끝나는 대로 스스로 닫는다(받은 컷신을 처음 보여 줄 때). X로 건너뛸 수 있다.
 */
@Composable
fun CollectionReplayPage(
    cutsceneId: Int,
    closesAtEnd: Boolean = false,
    viewModel: CollectionReplayViewModel = hiltViewModel(),
) {
    // 뒤로 가기도 X, 확인과 같은 닫기를 거친다.
    BackHandler(onBack = viewModel::close)
    CollectionReplayContent(
        spec = LocalCutsceneSpecs.current(cutsceneId),
        title = stringResource(cutsceneTitleRes(cutsceneId)),
        closesAtEnd = closesAtEnd,
        onClose = viewModel::close,
    )
}

/**
 * @param spec 재생할 컷신. 앱이 모르는 번호라 null이면 재생이 끝나는 일도 없어 X가 계속 남는다
 * @param title 끝나고 확인 버튼이 나타날 때 화면 낭독기가 읽는 컷신 이름
 */
@Composable
internal fun CollectionReplayContent(
    spec: CutsceneSpec?,
    title: String,
    closesAtEnd: Boolean,
    onClose: () -> Unit,
) {
    // 화면이 다시 만들어지면 컷신도 처음부터 재생하므로 저장하지 않는다.
    var isFinished by remember(spec) { mutableStateOf(false) }
    var isConfirmShown by remember(spec) { mutableStateOf(false) }
    LaunchedEffect(isFinished) {
        if (!isFinished) return@LaunchedEffect
        delay(ConfirmDelayMillis)
        isConfirmShown = true
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NyummyTheme.colors.bg.sceneCutscenePaper),
    ) {
        if (spec != null) {
            CutscenePlayer(
                spec = spec,
                modifier = Modifier.fillMaxSize(),
                onFinished = { if (closesAtEnd) onClose() else isFinished = true },
            )
        }
        AnimatedVisibility(
            visible = !isConfirmShown,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = NyummyTheme.spacing.gutter, top = NyummyTheme.spacing.s8),
            enter = EnterTransition.None,
            exit = fadeOut(tween(ConfirmFadeMillis)),
        ) {
            NyummyIconButton(
                icon = CommonR.drawable.nyummy_ic_x,
                contentDescription = stringResource(R.string.collection_close),
                onClick = onClose,
                style = NyummyIconButtonStyle.Filled,
                size = NyummyIconButtonSize.M,
            )
        }
        val rise = with(LocalDensity.current) { ConfirmRise.roundToPx() }
        // 자리와 여백은 새 컷신 획득 화면의 버튼과 같다.
        AnimatedVisibility(
            visible = isConfirmShown,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = NyummyTheme.spacing.gutter)
                .padding(bottom = sceneButtonBottom()),
            enter = fadeIn(tween(ConfirmFadeMillis)) + slideInVertically(tween(ConfirmFadeMillis)) { rise },
            exit = ExitTransition.None,
        ) {
            // 새 창처럼 알려, X가 사라질 때 화면 낭독기의 초점이 이 버튼으로 오게 한다.
            Box(Modifier.semantics { paneTitle = title }) {
                NyummyButton(
                    text = stringResource(R.string.collection_confirm),
                    onClick = onClose,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** 마지막 그림에 멈춘 뒤 확인 버튼이 나타나기까지. */
private const val ConfirmDelayMillis = 300L
private const val ConfirmFadeMillis = 220
private val ConfirmRise = 12.dp
