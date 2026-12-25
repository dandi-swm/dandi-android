package com.dandi.nyummy.collection.entity

/**
 * 컷신 묶음. [id]는 서버 `bundleId`와 같다. 칩 이름과 못 모은 칸의 안내 글을 고르는 데만 쓰고,
 * 묶음 순서와 묶음에 든 컷신, 개수는 서버 도감 조회가 정한다.
 */
enum class CutsceneBundle(val id: String) {
    EVERYDAY("EVERYDAY"),
    MORNING("MORNING"),
    LUNCH("LUNCH"),
    DINNER("DINNER"),
    LATE_NIGHT("LATE_NIGHT"),
    RARE("RARE"),
    WEEKDAY("WEEKDAY"),
    ;

    companion object {
        /** 서버 묶음 id로 찾는다. 앱이 모르는 묶음이면 null이다. */
        fun fromId(id: String?): CutsceneBundle? = entries.firstOrNull { it.id == id }
    }
}
