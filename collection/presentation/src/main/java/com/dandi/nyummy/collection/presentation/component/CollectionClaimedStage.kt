package com.dandi.nyummy.collection.presentation.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dandi.nyummy.collection.entity.CutsceneBundleRewardVO
import com.dandi.nyummy.collection.presentation.R
import com.dandi.nyummy.collection.presentation.model.nameRes
import com.dandi.nyummy.common.presentation.R as CommonR
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyText
import com.dandi.nyummy.common.presentation.designsystem.theme.NyummyTheme

/** 보상 받는 순간(08). 코인 아이콘과 받은 수. 계속하기를 누르면 도감으로 돌아가고 그 묶음 행은 받음 상태다. */
@Composable
internal fun CollectionClaimedStage(
    reward: CutsceneBundleRewardVO,
    onContinue: () -> Unit,
) {
    Dialog(
        onDismissRequest = onContinue,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        CollectionRewardStage(
            title = stringResource(R.string.collection_claim_title),
            pill = stringResource(R.string.collection_claim_bundle, stringResource(reward.bundle.nameRes)),
            buttonText = stringResource(R.string.collection_continue),
            onButtonClick = onContinue,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(NyummyTheme.spacing.s6),
            ) {
                Image(
                    painter = painterResource(CommonR.drawable.nyummy_asset_coin),
                    contentDescription = null,
                    modifier = Modifier.size(CoinSize),
                )
                NyummyText(
                    text = stringResource(R.string.collection_claim_amount, reward.coinQuantity),
                    style = NyummyTheme.typography.titleS,
                    color = NyummyTheme.colors.bg.surface,
                )
            }
        }
    }
}

private val CoinSize = 96.dp
