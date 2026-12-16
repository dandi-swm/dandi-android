package com.dandi.nyummy.meal.entity

/**
 * 서버가 이번 기록에 고른 컷신(접수 응답의 `cutscene`). 주지 않으면 컷신이 없는 것이다.
 *
 * @property cutsceneId 재생할 컷신의 서버 숫자 id. 앱 안의 그림과 재생 정의는 이 id로 찾는다
 * @property bundleId 그 컷신의 묶음 id(EVERYDAY 등). 도감을 모르는 서버는 빈 값이다
 * @property isFirst 이번에 처음 얻었다. 완료 뒤 새 컷신 획득 화면을 띄운다
 * @property isBundleCompleted 이번 획득으로 그 묶음이 다 찼다
 * @property bundleCollectedCount 이번 것까지 포함한 그 묶음의 모은 수
 * @property bundleTotalCount 그 묶음의 전체 수
 */
data class MealCutsceneResultVO(
    val cutsceneId: Int = 0,
    val bundleId: String = "",
    val isFirst: Boolean = false,
    val isBundleCompleted: Boolean = false,
    val bundleCollectedCount: Int = 0,
    val bundleTotalCount: Int = 0,
)
