package com.dandi.nyummy.common.presentation.reward.scene

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import com.dandi.nyummy.common.presentation.R

/** 상자 등급. 상자 그림과 그 그림에 맞는 높이만 정한다. 움직임과 빛은 [ChestSceneMotion]이 따로 정해 같은 상자를 다른 장면에도 쓸 수 있다. */
enum class ChestGrade { Bronze, Silver, Gold }

/** [grade] 상자 그림. 읽는 동안은 null이다. 그림이 아직 없는 브론즈는 늘 null이라 [chestScene]이 무대만 그린다. */
@Composable
fun rememberChestImages(grade: ChestGrade): ChestImages? {
    val art = grade.art ?: return null
    val images = rememberSceneImages(art.drawables) ?: return null
    return remember(images) { art.toChestImages(images) }
}

/** 등급마다 다른 것. [drawables]는 [ChestImages] 순서이고, 높이의 뜻은 [ChestImages]와 같다. */
internal class ChestArt(val drawables: List<Int>, val bottom: Float, val hinge: Float, val seam: Float)

/** 그림이 아직 없으면 null이다. */
internal val ChestGrade.art: ChestArt?
    get() = when (this) {
        ChestGrade.Bronze -> null
        ChestGrade.Silver -> SilverChest
        ChestGrade.Gold -> GoldChest
    }

private val SilverChest = ChestArt(
    drawables = listOf(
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
    ),
    bottom = 0.90625f, hinge = 0.5332f, seam = 0.618f,
)

private val GoldChest = ChestArt(
    drawables = listOf(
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
    ),
    bottom = 0.91406f, hinge = 0.51758f, seam = 0.598f,
)

private fun ChestArt.toChestImages(images: List<ImageBitmap>) = ChestImages(
    images[0], images[1], images[2], images[3], images[4], images[5], images[6], images[7], images[8], images[9], images[10],
    bottom, hinge, seam,
)
