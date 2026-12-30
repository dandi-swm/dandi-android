package com.dandi.nyummy.common.presentation.designsystem.token

import androidx.compose.ui.graphics.Color

/**
 * 상자와 새 컷신 장면에서만 쓰는 색. 빛, 코인 옆면, 카드처럼 그림을 그리는 색이라 화면 색 토큰에 넣지 않는다.
 * iOS 앱과 같은 값이라 한쪽만 바꾸지 않는다.
 */
object NyummyRewardScenePalette {
    /** 무대 바탕. 가운데에서 가장자리로 어두워지고, 희귀 보상이 열릴 때 금빛으로 물든다. */
    val StageCenter = Color(0xFF193826)
    val StageEdge = Color(0xFF09170F)
    val StageGoldCenter = Color(0xFF543E14)
    val StageGoldEdge = Color(0xFF221808)

    /** 바닥에 고인 빛. */
    val PoolCenter = Color(0xFF3C7652)
    val PoolMiddle = Color(0xFF265036)
    val PoolGoldCenter = Color(0xFF946E22)
    val PoolGoldMiddle = Color(0xFF5C4416)
    val PoolOuter = Color(0xFF163020)
    val PoolEdge = Color(0xFF0C1C13)

    val Shadow = Color(0xFF030A06)
    val TextShadow = Color(0xFF040C08)
    val AmountShadow = Color(0xFF0A180F)
    val AmountShadowRare = Color(0xFF1C1204)

    /** 빛. 흰빛에서 금빛, 호박빛 순으로 짙어진다. */
    val LightWhite = Color(0xFFFFFADA)
    val LightCream = Color(0xFFFFF8CE)
    val LightYellow = Color(0xFFFFE280)
    val LightGold = Color(0xFFFFD666)
    val LightSeam = Color(0xFFF8B62A)
    val LightDeepGold = Color(0xFFF5C14E)
    val LightAmber = Color(0xFFE89822)
    val LightBrown = Color(0xFFAA600E)

    /** 상자 등급이 오를 때 상자 뒤에서 번지는 빛. */
    val UpgradeSilverCenter = Color(0xFFFFF8E0)
    val UpgradeSilverMiddle = Color(0xFFD2E4FF)
    val UpgradeGoldCenter = Color(0xFFFFF4C6)
    val UpgradeGoldMiddle = Color(0xFFFFCE56)

    /** 코인 옆면. */
    val CoinRimDark = Color(0xFF784806)
    val CoinRimGold = Color(0xFFF4C444)
    val CoinRimLight = Color(0xFFFFF2B2)
    val CoinRimShade = Color(0xFFC98512)
    val CoinRimBottom = Color(0xFF6B3E05)

    /** 카드. 뒷면은 초록 바탕에 크림 발자국, 앞면은 크림 종이에 금빛 테두리다. */
    val CardBackTop = Color(0xFF285C3F)
    val CardBackBottom = Color(0xFF1B422D)
    val CardPaw = Color(0xFFF5E7C6)
    val CardPaper = Color(0xFFFFF9EC)
    val CardFrame = Color(0xFFFFE291)
    val CardFrameBack = Color(0xFFF6E0A8)
    val CardEdgeTop = Color(0xFFD9B166)
    val CardEdgeMiddle = Color(0xFFFFF3D1)
    val CardEdgeBottom = Color(0xFFB5893C)

    /** 상자에서 나온 방 배경을 담는 카드의 테두리. */
    val RoomCardRim = Color(0xFFF6E5BE)

    val Cream = Color(0xFFFFF9EC)
    val SubCream = Color(0xC7F6EAD0)
    val Amount = Color(0xFFFFE184)
    val AmountRare = Color(0xFFFFE792)
}
