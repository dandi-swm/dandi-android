package com.dandi.nyummy.common.presentation.reward.scene

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import com.dandi.nyummy.common.presentation.R

/** 상자 등급. 상자 그림만 정한다. 움직임과 빛은 [ChestSceneMotion]이 따로 정해 같은 상자를 다른 장면에도 쓸 수 있다. */
enum class ChestGrade { Bronze, Silver, Gold }

/** [grade] 상자 그림. 읽는 동안은 null이다. 그림이 아직 없는 브론즈는 늘 null이라 [chestScene]이 무대만 그린다. */
@Composable
fun rememberChestImages(grade: ChestGrade): ChestImages? {
    val ids = grade.drawables ?: return null
    val images = rememberSceneImages(ids) ?: return null
    return remember(images) { images.toChestImages() }
}

/** [ChestImages] 순서의 그림. 그림이 아직 없으면 null이다. */
internal val ChestGrade.drawables: List<Int>?
    get() = when (this) {
        ChestGrade.Bronze -> null
        ChestGrade.Silver -> SilverChest
        ChestGrade.Gold -> GoldChest
    }

private val SilverChest = listOf(
    R.drawable.nyummy_chest_silver_closed,
    R.drawable.nyummy_chest_silver_body_front,
    R.drawable.nyummy_chest_silver_cavity_back,
    R.drawable.nyummy_chest_silver_cavity_mask,
    R.drawable.nyummy_chest_silver_lid_ajar,
    R.drawable.nyummy_chest_silver_lid_mid,
    R.drawable.nyummy_chest_silver_lid_mid_mask,
    R.drawable.nyummy_chest_silver_lid_wide,
    R.drawable.nyummy_chest_silver_lid_wide_mask,
    R.drawable.nyummy_chest_coins_bed,
    R.drawable.nyummy_chest_coin,
)

private val GoldChest = listOf(
    R.drawable.nyummy_chest_gold_closed,
    R.drawable.nyummy_chest_gold_body_front,
    R.drawable.nyummy_chest_gold_cavity_back,
    R.drawable.nyummy_chest_gold_cavity_mask,
    R.drawable.nyummy_chest_gold_lid_ajar,
    R.drawable.nyummy_chest_gold_lid_mid,
    R.drawable.nyummy_chest_gold_lid_mid_mask,
    R.drawable.nyummy_chest_gold_lid_wide,
    R.drawable.nyummy_chest_gold_lid_wide_mask,
    R.drawable.nyummy_chest_coins_bed,
    R.drawable.nyummy_chest_coin,
)

private fun List<ImageBitmap>.toChestImages() =
    ChestImages(this[0], this[1], this[2], this[3], this[4], this[5], this[6], this[7], this[8], this[9], this[10])
