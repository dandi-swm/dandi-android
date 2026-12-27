package com.dandi.nyummy.collection.domain

import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.common.domain.navigation.NavRoute
import com.dandi.nyummy.common.domain.navigation.Page

/**
 * 냐미 이야기 도감(하단 탭 컬렉션)으로 이동하기 위한 네비게이션 정보입니다.
 *
 * [PATH]는 앱 내 이동, 백스택, 화면 등록, 딥링크에서 공통으로 사용하는 도감 화면의 식별자입니다.
 * [ARG_BUNDLE]이 있으면 그 묶음 칩을 골라 연다(새 컷신 획득의 "완성 선물 보기").
 */
object CollectionPage : Page {

    const val PATH = "/collection"

    /** 처음 고를 묶음. 값은 [CutsceneBundle.id]다. */
    const val ARG_BUNDLE = "bundle"

    override fun toRoute(): NavRoute = NavRoute(PATH)

    /** [bundle] 칩을 골라 여는 도감. */
    fun of(bundle: CutsceneBundle): Page = object : Page {
        override fun toRoute(): NavRoute = NavRoute(PATH, mapOf(ARG_BUNDLE to bundle.id))
    }
}

/**
 * 컷신 재생. 컷신을 처음부터 화면 가득 재생하고, 재생 중에는 왼쪽 위 X로, 끝난 뒤에는 아래 확인 버튼으로 닫는다.
 *
 * @property closesAtEnd 재생이 끝나면 스스로 닫는다. 받은 컷신을 처음 보여 줄 때(기록 탭 고르기, 식사 상세) 쓴다.
 *   도감의 다시 보기는 끝나도 마지막 그림에 머물며 확인 버튼을 보인다
 */
data class CollectionReplayPage(val cutsceneId: Int, val closesAtEnd: Boolean = false) : Page {

    override fun toRoute(): NavRoute = NavRoute(
        PATH,
        buildMap {
            put(ARG_CUTSCENE_ID, cutsceneId.toString())
            if (closesAtEnd) put(ARG_CLOSES_AT_END, true.toString())
        },
    )

    companion object {
        const val ARG_CUTSCENE_ID = "cutsceneId"
        const val ARG_CLOSES_AT_END = "closesAtEnd"
        const val PATH = "/collection/replay/{$ARG_CUTSCENE_ID}"
    }
}

/**
 * 새 컷신 획득. 식사 기록 직후, 기록 탭 고르기, 식사 상세에서 컷신을 받아 처음 얻었을 때만 뜬다.
 *
 * @property cutsceneId 서버 컷신 숫자 id
 * @property bundle 그 컷신의 묶음. 앱이 모르는 묶음이면 null이고 묶음 진행과 완성 선물 보기를 보이지 않는다
 * @property bundleCollectedCount 이번 것까지 포함한 그 묶음의 모은 수
 * @property bundleTotalCount 그 묶음의 전체 수
 * @property isBundleCompleted 이번 획득으로 묶음이 다 찼다. 버튼이 "완성 선물 보기"가 된다
 * @property returnsToPrevious 확인을 누르면 홈 대신 앞 화면으로 돌아간다(기록 탭에서 음식을 골라 얻었을 때). 뒤로 가기와 같다
 */
data class CollectionAcquiredPage(
    val cutsceneId: Int,
    val bundle: CutsceneBundle?,
    val bundleCollectedCount: Int,
    val bundleTotalCount: Int,
    val isBundleCompleted: Boolean,
    val returnsToPrevious: Boolean = false,
) : Page {

    override fun toRoute(): NavRoute = NavRoute(
        PATH,
        mapOf(
            ARG_CUTSCENE_ID to cutsceneId.toString(),
            ARG_BUNDLE to bundle?.id.orEmpty(),
            ARG_BUNDLE_COLLECTED to bundleCollectedCount.toString(),
            ARG_BUNDLE_TOTAL to bundleTotalCount.toString(),
            ARG_COMPLETED to isBundleCompleted.toString(),
            ARG_RETURNS_TO_PREVIOUS to returnsToPrevious.toString(),
        ),
    )

    companion object {
        const val ARG_CUTSCENE_ID = "cutsceneId"
        const val ARG_BUNDLE = "bundle"
        const val ARG_BUNDLE_COLLECTED = "bundleCollected"
        const val ARG_BUNDLE_TOTAL = "bundleTotal"
        const val ARG_COMPLETED = "completed"
        const val ARG_RETURNS_TO_PREVIOUS = "returnsToPrevious"
        const val PATH = "/collection/acquired/{$ARG_CUTSCENE_ID}"
    }
}
