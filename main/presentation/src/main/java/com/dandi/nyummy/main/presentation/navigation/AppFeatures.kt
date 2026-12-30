package com.dandi.nyummy.main.presentation.navigation

/**
 * 기능 스위치를 라우트 표와 하단 탭에 알린다. MainActivity가 화면을 그리기 전에 읽는 길을 넣는다.
 * 라우트 표(top-level 값)는 주입을 받을 수 없어 이 한 곳으로 모은다.
 */
internal object AppFeatures {
    /**
     * 냐미 이야기 도감([com.dandi.nyummy.common.domain.remoteconfig.CutsceneCollectionFeature])을 읽는 길.
     * 정하기 전에는 꺼짐을 돌려줘야 한다(인트로가 원격 구성을 받은 뒤 정한다). 테스트는 고정 값을 넣는다.
     */
    @Volatile
    var cutsceneCollection: () -> Boolean = { false }

    /** 도감을 켰는지. 꺼졌으면 도감 경로를 등록하지 않은 것처럼 두고, 하단 탭에 마이룸을 둔다. 기본은 꺼짐이다. */
    val cutsceneCollectionEnabled: Boolean
        get() = cutsceneCollection()

    /** 모든 기능을 켠 표로 [block]을 한 번 돌린다. 스위치를 정하기 전에 처음 보일 화면을 미리 볼 때만 쓴다. */
    inline fun <T> withEveryFeature(block: () -> T): T {
        val saved = cutsceneCollection
        cutsceneCollection = { true }
        try {
            return block()
        } finally {
            cutsceneCollection = saved
        }
    }
}
