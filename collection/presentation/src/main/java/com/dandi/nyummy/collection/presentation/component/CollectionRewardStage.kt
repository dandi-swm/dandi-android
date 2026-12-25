package com.dandi.nyummy.collection.presentation.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyButton
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyText
import com.dandi.nyummy.common.presentation.designsystem.theme.NyummyTheme
import com.dandi.nyummy.common.presentation.reward.RewardConfetti
import com.dandi.nyummy.common.presentation.reward.RewardHeadline
import com.dandi.nyummy.common.presentation.reward.RewardLightRays
import com.dandi.nyummy.common.presentation.reward.rememberReducedMotion

/**
 * 새 컷신 획득과 보상 받는 순간의 무대. 짙은 초록 바탕에 도는 빛줄기와 한 번 터지는 색종이,
 * 위에 제목과 알약([pill]이 비면 알약 없음), 가운데 [content], 아래 큰 버튼. 시스템 바 뒤까지 채운다.
 * 움직임 줄이기가 켜져 있으면 빛줄기와 색종이를 그리지 않는다.
 */
@Composable
internal fun CollectionRewardStage(
    title: String,
    pill: String,
    buttonText: String,
    onButtonClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val reducedMotion = rememberReducedMotion()
    val confetti = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (!reducedMotion) confetti.animateTo(1f, tween(ConfettiMillis))
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(NyummyTheme.colors.bg.sceneRewardStage),
        contentAlignment = Alignment.Center,
    ) {
        if (!reducedMotion) {
            RewardLightRays(modifier = Modifier.requiredSize(RaysSize))
            RewardConfetti(progress = { confetti.value }, modifier = Modifier.fillMaxSize())
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = NyummyTheme.spacing.gutter),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(TitleTop))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(NyummyTheme.spacing.s8),
            ) {
                // 글자를 크게 키운 기기에서 잘리지 않게 제목과 알약은 두 줄까지 쓰고, "もらいま/した"처럼 낱말 가운데서 끊지 않는다.
                RewardHeadline(text = title, maxLines = 2, style = NyummyTheme.typography.displayL.copy(lineBreak = PhraseLineBreak))
                // 앱이 모르는 묶음이면 알약 글자가 비어 흰 알약만 남지 않게 그리지 않는다.
                if (pill.isNotBlank()) NyummyText(
                    text = pill,
                    // 일본어 큰 글자에서 "コンプリー/ト"처럼 낱말 가운데가 끊기지 않게 도감 제목과 같은 줄바꿈을 쓴다.
                    style = NyummyTheme.typography.labelS.copy(lineBreak = PhraseLineBreak),
                    color = NyummyTheme.colors.content.brand,
                    maxLines = 2,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .background(NyummyTheme.colors.bg.surface, RoundedCornerShape(NyummyTheme.radius.full))
                        .padding(horizontal = NyummyTheme.spacing.s12, vertical = NyummyTheme.spacing.s4),
                )
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { content() }
            NyummyButton(text = buttonText, onClick = onButtonClick, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(NyummyTheme.spacing.s16))
        }
    }
}

private val PhraseLineBreak = LineBreak.Paragraph.copy(wordBreak = LineBreak.WordBreak.Phrase)

private const val ConfettiMillis = 1_600
private val RaysSize = 609.dp
private val TitleTop = 56.dp
