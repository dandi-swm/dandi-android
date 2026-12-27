package com.dandi.nyummy.collection.presentation.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.HapticFeedbackConstantsCompat as Haptic
import com.dandi.nyummy.collection.entity.CutsceneBundleProgressVO
import com.dandi.nyummy.collection.presentation.R
import com.dandi.nyummy.collection.presentation.model.nameRes
import com.dandi.nyummy.common.presentation.R as CommonR
import com.dandi.nyummy.common.presentation.designsystem.component.NyummyText
import com.dandi.nyummy.common.presentation.designsystem.theme.NyummyTheme
import com.dandi.nyummy.common.presentation.designsystem.token.NyummyRewardScenePalette as Palette
import com.dandi.nyummy.common.presentation.reward.RewardStageWindowEffect
import com.dandi.nyummy.common.presentation.reward.scene.BackOut
import com.dandi.nyummy.common.presentation.reward.scene.BundleChestMotion
import com.dandi.nyummy.common.presentation.reward.scene.ChestImages
import com.dandi.nyummy.common.presentation.reward.scene.ChestSceneMotion
import com.dandi.nyummy.common.presentation.reward.scene.Out
import com.dandi.nyummy.common.presentation.reward.scene.RareChestMotion
import com.dandi.nyummy.common.presentation.reward.scene.Reveal
import com.dandi.nyummy.common.presentation.reward.scene.SceneClock
import com.dandi.nyummy.common.presentation.reward.scene.SceneHaptic
import com.dandi.nyummy.common.presentation.reward.scene.SceneMetrics
import com.dandi.nyummy.common.presentation.reward.scene.SceneShadow
import com.dandi.nyummy.common.presentation.reward.scene.SceneSlot
import com.dandi.nyummy.common.presentation.reward.scene.SceneStage
import com.dandi.nyummy.common.presentation.reward.scene.SceneText
import com.dandi.nyummy.common.presentation.reward.scene.WalletX
import com.dandi.nyummy.common.presentation.reward.scene.balanceAt
import com.dandi.nyummy.common.presentation.reward.scene.chestScene
import com.dandi.nyummy.common.presentation.reward.scene.lerp
import com.dandi.nyummy.common.presentation.reward.scene.rememberSceneClock
import com.dandi.nyummy.common.presentation.reward.scene.rememberSceneImages
import com.dandi.nyummy.common.presentation.reward.scene.reveal
import com.dandi.nyummy.common.presentation.reward.scene.textStyle
import com.dandi.nyummy.common.presentation.reward.scene.walletScaleAt
import java.text.NumberFormat

/**
 * 보상 받는 순간. 상자가 열리며 코인이 솟아 왼쪽 위 보유 코인으로 들어간다. 희귀 묶음([CutsceneBundleProgressVO.isRare])은 금색 상자다.
 * 계속하기를 누르면 도감으로 돌아가고 그 묶음 행은 받음 상태다.
 *
 * @param progress 보상을 받은 묶음. 받은 코인은 서버가 준 수로 이미 바뀌어 있다
 * @param balance 받은 뒤 보유 코인. 서버가 비워 보내 모르면 null이고 보유 코인을 보이지 않는다
 */
@Composable
internal fun CollectionClaimedStage(
    progress: CutsceneBundleProgressVO,
    balance: Long?,
    onContinue: () -> Unit,
) {
    Dialog(
        onDismissRequest = onContinue,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        // 우편함 상자 열기와 같은 창 설정으로 바 뒤까지 무대를 편다.
        RewardStageWindowEffect()
        val isRare = progress.isRare
        val motion = if (isRare) RareChestMotion else BundleChestMotion
        val images = rememberSceneImages(if (isRare) GoldChest else SilverChest)?.toChestImages()
        val clock = rememberSceneClock(motion.endSec, ready = images != null, haptics = if (isRare) RareHaptics else BundleHaptics)
        val coins = progress.rewardCoinQuantity
        val bundleName = stringResource(progress.bundle.nameRes)
        SceneStage(
            clock = clock,
            cta = motion.cta,
            description = if (coins > 0) {
                stringResource(R.string.collection_claim_description, bundleName, coins)
            } else {
                stringResource(R.string.collection_claim_title, bundleName)
            },
            buttonText = stringResource(R.string.collection_continue),
            onButtonClick = onContinue,
            draw = { metrics, time -> chestScene(motion, images, isRare, metrics, time) },
        ) { metrics ->
            if (balance != null) Wallet(clock, motion, metrics, from = walletStart(balance, coins), to = balance)
            SceneSlot(metrics, top = HeadlineTop, height = HeadlineHeight, margin = HeadlineMargin) {
                SceneText(
                    text = stringResource(R.string.collection_claim_title, bundleName),
                    style = metrics.textStyle(NyummyTheme.typography.displayL, size = 25f, lineHeight = 1.3f, letterSpacing = -0.25f),
                    color = Palette.Cream,
                    modifier = Modifier.reveal(clock, motion.headline, metrics.dp(10f)),
                )
            }
            // 받은 수를 모르면(서버가 비워 보냄) "+0"을 크게 보이지 않는다.
            if (coins > 0) Amount(clock, motion, metrics, isRare, coins)
        }
    }
}

/**
 * 코인이 들어오기 전의 보유 코인. 이미 받은 묶음의 응답은 그 뒤에 코인을 써서 [balance]가 받은 수보다 적을 수 있다.
 * 그때는 0보다 작은 수에서 오르지 않게 처음부터 [balance]를 보인다.
 */
internal fun walletStart(balance: Long, coins: Int): Long = (balance - coins).takeIf { it >= 0 } ?: balance

/** 왼쪽 위 보유 코인. 바탕 없이 코인과 숫자만 둔다. */
@Composable
private fun BoxScope.Wallet(clock: SceneClock, motion: ChestSceneMotion, metrics: SceneMetrics, from: Long, to: Long) {
    val balance by remember(clock, from, to) { derivedStateOf { motion.balanceAt(clock.time, from, to) } }
    Row(
        modifier = Modifier
            .align(Alignment.TopStart)
            .offset(x = metrics.dp(WalletX - WalletIcon / 2 - metrics.left), y = metrics.dp(metrics.walletY - WalletIcon / 2))
            .graphicsLayer {
                alpha = clock.value { WalletReveal.at(it) }
                transformOrigin = TransformOrigin(0f, 0.5f)
                val pop = clock.value { motion.walletScaleAt(it) }
                scaleX = pop
                scaleY = pop
            },
        horizontalArrangement = Arrangement.spacedBy(metrics.dp(7f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(painterResource(CommonR.drawable.nyummy_chest_coin), contentDescription = null, Modifier.size(metrics.dp(WalletIcon)))
        NyummyText(
            text = NumberFormat.getIntegerInstance().format(balance),
            style = metrics.textStyle(NyummyTheme.typography.numberM, size = 18f, lineHeight = 1f),
            color = Palette.Cream,
            maxLines = 1,
        )
    }
}

/** 받은 코인 "+300". 작게 튀어 오르며 나타난다. */
@Composable
private fun BoxScope.Amount(clock: SceneClock, motion: ChestSceneMotion, metrics: SceneMetrics, isRare: Boolean, coins: Int) {
    val start = motion.amount.start
    val shadow = if (isRare) Palette.AmountShadowRare.copy(alpha = 0.5f) else Palette.AmountShadow.copy(alpha = 0.44f)
    SceneSlot(metrics, top = motion.amountTop, height = motion.amountSize, margin = 0f) {
        SceneText(
            text = stringResource(R.string.collection_claim_amount, coins),
            style = metrics.textStyle(
                base = NyummyTheme.typography.numberXl,
                size = motion.amountSize,
                lineHeight = 1f,
                letterSpacing = -1.5f,
                shadow = SceneShadow(shadow, y = 6f, blur = 0f),
            ),
            color = if (isRare) Palette.AmountRare else Palette.Amount,
            modifier = Modifier.graphicsLayer {
                alpha = clock.value { Reveal(start, start + 0.1f).at(it) }
                translationY = metrics.dp(14f).toPx() * (1f - clock.value { Reveal(start, start + 0.16f).at(it) })
                val scale = clock.value { lerp(0.62f, 1f, motion.amount.at(it, BackOut)) }
                scaleX = scale
                scaleY = scale
            },
        )
    }
}

private val WalletReveal = Reveal(0.1f, 0.28f)
private const val WalletIcon = 24f
private const val HeadlineTop = 138f
private const val HeadlineHeight = 70f
private const val HeadlineMargin = 32f

private val SilverChest = listOf(
    CommonR.drawable.nyummy_chest_silver_closed,
    CommonR.drawable.nyummy_chest_silver_body_front,
    CommonR.drawable.nyummy_chest_silver_cavity_back,
    CommonR.drawable.nyummy_chest_silver_cavity_mask,
    CommonR.drawable.nyummy_chest_silver_lid_ajar,
    CommonR.drawable.nyummy_chest_silver_lid_mid,
    CommonR.drawable.nyummy_chest_silver_lid_mid_mask,
    CommonR.drawable.nyummy_chest_silver_lid_wide,
    CommonR.drawable.nyummy_chest_silver_lid_wide_mask,
    CommonR.drawable.nyummy_chest_coins_bed,
    CommonR.drawable.nyummy_chest_coin,
)

private val GoldChest = listOf(
    CommonR.drawable.nyummy_chest_gold_closed,
    CommonR.drawable.nyummy_chest_gold_body_front,
    CommonR.drawable.nyummy_chest_gold_cavity_back,
    CommonR.drawable.nyummy_chest_gold_cavity_mask,
    CommonR.drawable.nyummy_chest_gold_lid_ajar,
    CommonR.drawable.nyummy_chest_gold_lid_mid,
    CommonR.drawable.nyummy_chest_gold_lid_mid_mask,
    CommonR.drawable.nyummy_chest_gold_lid_wide,
    CommonR.drawable.nyummy_chest_gold_lid_wide_mask,
    CommonR.drawable.nyummy_chest_coins_bed,
    CommonR.drawable.nyummy_chest_coin,
)

private fun List<ImageBitmap>.toChestImages() =
    ChestImages(this[0], this[1], this[2], this[3], this[4], this[5], this[6], this[7], this[8], this[9], this[10])

// 착지, 들썩임, 열림, 코인 흡수, 받은 수가 자리 잡는 때.
private val BundleHaptics = listOf(
    SceneHaptic(0.18f, Haptic.CONTEXT_CLICK),
    SceneHaptic(0.46f, Haptic.CLOCK_TICK),
    SceneHaptic(0.78f, Haptic.CONTEXT_CLICK),
    SceneHaptic(1f, Haptic.LONG_PRESS),
    SceneHaptic(1.68f, Haptic.CLOCK_TICK),
    SceneHaptic(1.75f, Haptic.CLOCK_TICK),
    SceneHaptic(1.82f, Haptic.CLOCK_TICK),
    SceneHaptic(1.86f, Haptic.CONFIRM),
)

private val RareHaptics = listOf(
    SceneHaptic(0.18f, Haptic.CONTEXT_CLICK),
    SceneHaptic(0.42f, Haptic.CLOCK_TICK),
    SceneHaptic(0.68f, Haptic.CONTEXT_CLICK),
    SceneHaptic(0.98f, Haptic.CONTEXT_CLICK),
    SceneHaptic(1.3f, Haptic.LONG_PRESS),
    SceneHaptic(1.368f, Haptic.CONTEXT_CLICK),
    SceneHaptic(1.95f, Haptic.CLOCK_TICK),
    SceneHaptic(2.015f, Haptic.CLOCK_TICK),
    SceneHaptic(2.08f, Haptic.CLOCK_TICK),
    SceneHaptic(2.145f, Haptic.CLOCK_TICK),
    SceneHaptic(2.28f, Haptic.CONFIRM),
)
