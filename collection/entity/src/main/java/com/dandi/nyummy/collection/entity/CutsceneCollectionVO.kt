package com.dandi.nyummy.collection.entity

import java.time.ZonedDateTime

/** 묶음 보상 상태. */
enum class CutsceneBundleRewardStatus {
    /** 모으는 중. */
    LOCKED,

    /** 다 모았고 아직 받지 않았다. 받기 버튼이 켜진다. */
    CLAIMABLE,

    /** 받았다. */
    CLAIMED,
    ;

    companion object {
        fun from(raw: String?): CutsceneBundleRewardStatus = entries.firstOrNull { it.name == raw } ?: LOCKED
    }
}

/**
 * 묶음 하나의 진행.
 *
 * @property displayOrder 칩과 모은 현황의 순서(서버 값)
 * @property isRare 희귀 묶음이다(못 모은 카드를 크림 바탕과 별로 그린다)
 * @property rewardCoinQuantity 보상 코인. 받은 묶음은 받을 때 준 코인이다. 액수는 서버 값만 쓴다.
 * @property hasNew 상세를 열지 않은 새 컷신이 있다(칩·모은 현황 행의 빨간 점).
 * @property lockedDescription 못 만난 칸 상세에 보여 줄 안내 글(서버가 언어에 맞춰 준다). 비었으면 앱 문자열을 쓴다
 */
data class CutsceneBundleProgressVO(
    val bundle: CutsceneBundle,
    val displayOrder: Int = 0,
    val isRare: Boolean = false,
    val totalCount: Int = 0,
    val collectedCount: Int = 0,
    val rewardCoinQuantity: Int = 0,
    val rewardStatus: CutsceneBundleRewardStatus = CutsceneBundleRewardStatus.LOCKED,
    val hasNew: Boolean = false,
    val lockedDescription: String = "",
)

/**
 * 도감 칸 하나(못 모은 편도 서버가 준다).
 *
 * @property cutsceneId 서버 컷신 숫자 id. 앱은 이 id로 그림을 찾고, 모르는 id면 자리만 보인다
 * @property displayOrder 묶음 안 순서(서버 값)
 * @property name 서버가 `X-Language`에 맞춰 준 이름. 비었으면 화면이 앱 문자열을 쓴다
 * @property firstMetAt 처음 만난 때. 기기 타임존으로 바꾼 값이고, 못 모았으면 null이다
 * @property isNew 모았고 상세를 아직 한 번도 열지 않았다(카드의 NEW)
 */
data class CutsceneVO(
    val cutsceneId: Int,
    val bundle: CutsceneBundle,
    val displayOrder: Int = 0,
    val name: String = "",
    val isCollected: Boolean = false,
    val firstMetAt: ZonedDateTime? = null,
    val isNew: Boolean = false,
)

/**
 * 냐미 이야기 도감 전체. [bundles]는 묶음 순서대로, [cutscenes]는 묶음 순서 → 묶음 안 순서대로 모든 칸이 들어 있다.
 */
data class CutsceneCollectionVO(
    val totalCount: Int = 0,
    val collectedCount: Int = 0,
    val hasNew: Boolean = false,
    val bundles: List<CutsceneBundleProgressVO> = emptyList(),
    val cutscenes: List<CutsceneVO> = emptyList(),
) {
    companion object {
        val empty = CutsceneCollectionVO()
    }
}

/**
 * 묶음 보상을 받은 결과.
 *
 * @property coinQuantity 받은 코인(이미 받았으면 처음 받은 수).
 * @property balance 지금 보유 코인. 서버가 비워 보내면 0과 구분되게 null이다.
 */
data class CutsceneBundleRewardVO(
    val bundle: CutsceneBundle,
    val coinQuantity: Int = 0,
    val balance: Long? = null,
)
