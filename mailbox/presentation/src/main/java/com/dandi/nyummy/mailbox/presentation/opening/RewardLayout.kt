package com.dandi.nyummy.mailbox.presentation.opening

import com.dandi.nyummy.common.presentation.reward.scene.CenterX
import com.dandi.nyummy.common.presentation.reward.scene.ChestPlace
import com.dandi.nyummy.common.presentation.reward.scene.SceneMetrics
import kotlin.math.min

/**
 * 물건 한 칸. ([x], [y])는 물건 가운데, [labelY]는 이름 윗변이다.
 *
 * @property delay 첫 물건보다 늦게 솟는 시간(초)
 */
internal class RewardSlot(
    val x: Float,
    val y: Float,
    val size: Float,
    val labelY: Float,
    val labelWidth: Float,
    val labelSize: Float,
    val delay: Float,
)

/**
 * 물건 1~9개의 자리. 이름은 물건이 모두 앉은 뒤 [labelsStart]초부터 나타난다.
 *
 * @property chest 상자가 놓이는 자리
 */
internal class RewardLayout(
    val slots: List<RewardSlot>,
    val chest: ChestPlace,
    val headlineTop: Float,
    val labelsStart: Float,
    val isCompact: Boolean = false,
)

/**
 * 물건 [count]개의 자리. 상자가 없으면([hasChest]가 false) 화면 가운데로 내린다. 낮은 화면의 7~9칸은 이름을 읽을 수 있게 따로 정한 자리를 쓴다.
 *
 * @param compactRaise 낮은 화면에서 버튼이 시스템 막대를 피해 기준보다 올라간 길이(dp). 상자가 버튼에 가리지 않게 같이 올린다
 */
internal fun rewardLayout(count: Int, hasChest: Boolean, metrics: SceneMetrics, compactRaise: Float = 0f): RewardLayout {
    val screenHeight = metrics.height * metrics.scale
    if (count >= 7 && screenHeight <= CompactMaxHeight) {
        val unit = min(metrics.width * metrics.scale / CompactWidth, screenHeight / CompactHeight) / metrics.scale
        return compactGrid(count, compactRaise.coerceAtMost(CompactMaxRaise)).placed(hasChest, unit, centerX = CompactWidth / 2, shiftY = 0f)
    }
    val grid = if (hasChest) chestGrid(count) else chestlessGrid(count)
    return grid.placed(hasChest || count == 1 || count == 3, unit = 1f, centerX = CenterX, shiftY = metrics.slack / 2)
}

private class Grid(
    val rows: List<List<Float>>,
    val ys: List<Float>,
    val labelYs: List<Float>,
    val size: Float,
    val labelWidths: List<Float>,
    val labelSize: Float,
    val delays: List<Float>,
    val chest: ChestPlace,
    val headlineTop: Float,
    val labelsStart: Float,
    val isCompact: Boolean = false,
)

private fun chestGrid(count: Int): Grid = when (count) {
    1 -> Grid(listOf(listOf(195f)), listOf(312f), listOf(370f), 88f, listOf(144f), 13f, listOf(0f), LowRowChest, 122f, 1.54f)
    2 -> Grid(listOf(listOf(118f, 272f)), listOf(312f), listOf(370f), 88f, listOf(144f), 13f, listOf(0f, 0.06f), LowRowChest, 122f, 1.54f)
    3 -> Grid(listOf(Thirds), listOf(316f), listOf(368f), 78f, listOf(114f), 12.5f, listOf(0f, 0.05f, 0.1f), LowRowChest, 122f, 1.58f)
    4 -> Grid(
        listOf(listOf(116f, 274f), listOf(116f, 274f)), listOf(248f, 386f), listOf(298f, 436f), 76f, listOf(148f, 148f), 12.5f,
        listOf(0f, 0.05f, 0.1f, 0.15f), ChestPlace(670f, 246f), 116f, 1.62f,
    )
    5 -> Grid(
        listOf(listOf(68f, 195f, 322f), listOf(106f, 284f)), listOf(254f, 390f), listOf(304f, 440f), 74f, listOf(118f, 168f), 12.5f,
        listOf(0f, 0.05f, 0.1f, 0.14f, 0.18f), ChestPlace(670f, 246f), 122f, 1.64f,
    )
    6 -> Grid(
        listOf(Thirds, Thirds), listOf(248f, 386f), listOf(294f, 432f), 70f, listOf(114f, 114f), 12f,
        List(6) { it * 0.04f }, ChestPlace(674f, 240f), 116f, 1.66f,
    )
    else -> Grid(
        listOf(Thirds, Thirds, lastRow(count, Thirds, listOf(133f, 257f))),
        listOf(194f, 304f, 414f), listOf(228f, 338f, 448f), 58f, listOf(108f, 108f, 108f), 11.5f,
        List(count) { it * 0.028f }, ChestPlace(696f, 204f), 92f, 1.54f + count * 0.02f,
    )
}

/** 상자 없이 물건만 솟을 때. 한 개와 세 개는 정해 둔 자리가 있고, 나머지는 상자가 있을 때의 자리를 내려 쓴다. */
private fun chestlessGrid(count: Int): Grid = when (count) {
    1 -> Grid(listOf(listOf(195f)), listOf(386f), listOf(482f), 148f, listOf(260f), 17f, listOf(0f), LowRowChest, 152f, 0.64f)
    3 -> Grid(listOf(Thirds), listOf(386f), listOf(446f), 82f, listOf(114f), 12.5f, listOf(0f, 0.05f, 0.1f), LowRowChest, 166f, 0.76f)
    else -> chestGrid(count)
}

/** 360×640 화면의 좌표. */
private fun compactGrid(count: Int, raise: Float): Grid {
    val thirds = listOf(64f, 180f, 296f)
    return Grid(
        listOf(thirds, thirds, lastRow(count, thirds, listOf(122f, 238f))),
        listOf(134f, 226f, 318f), listOf(160f, 252f, 344f), 46f, listOf(100f, 100f, 100f), 10.5f,
        List(count) { it * 0.025f }, ChestPlace(528f - raise, 148f), 52f, 1.54f + count * 0.02f, isCompact = true,
    )
}

private fun lastRow(count: Int, three: List<Float>, two: List<Float>): List<Float> = when (count) {
    7 -> three.subList(1, 2)
    8 -> two
    else -> three
}

/** [unit]배로 키우고 가운데를 맞춘 자리로 바꾼다. [isFinal]이 아니면 상자가 있을 때의 자리라 가운데로 내린다. */
private fun Grid.placed(isFinal: Boolean, unit: Float, centerX: Float, shiftY: Float): RewardLayout {
    val down = if (isFinal) 0f else ChestlessShift
    val slots = rows.flatMapIndexed { row, xs ->
        xs.map { x -> Triple(row, x, ys[row]) }
    }.mapIndexed { index, (row, x, y) ->
        RewardSlot(
            x = CenterX + (x - centerX) * unit,
            y = (y + down) * unit + shiftY,
            size = size * unit,
            labelY = (labelYs[row] + down) * unit + shiftY,
            labelWidth = labelWidths[row] * unit,
            labelSize = labelSize * unit,
            delay = delays[index],
        )
    }
    return RewardLayout(
        slots = slots,
        chest = ChestPlace(chest.floorY * unit, chest.size * unit),
        headlineTop = (headlineTop + down) * unit,
        // 상자가 없으면 물건이 답이 온 뒤 바로 솟아, 마지막 물건이 앉고 0.06초 뒤에 이름이 나온다.
        labelsStart = if (isFinal) labelsStart else ChestlessLanding + delays.last() + 0.06f,
        isCompact = isCompact,
    )
}

private val Thirds = listOf(72f, 195f, 318f)
private val LowRowChest = ChestPlace(658f, 252f)
private const val ChestlessShift = 78f
private const val ChestlessLanding = 0.6f
private const val CompactMaxHeight = 680f
private const val CompactWidth = 360f
private const val CompactHeight = 640f

/** 이보다 더 올리면 열린 뚜껑이 셋째 줄 이름에 닿는다. */
private const val CompactMaxRaise = 44f
