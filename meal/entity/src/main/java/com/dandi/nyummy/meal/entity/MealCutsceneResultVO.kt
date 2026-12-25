package com.dandi.nyummy.meal.entity

/**
 * 컷신 받기 응답으로 받은 이 식사의 컷신. 받기에 실패하면 없다.
 *
 * @property cutsceneId 재생할 컷신의 서버 숫자 id. 앱 안의 그림과 재생 정의는 이 id로 찾는다
 */
data class MealCutsceneResultVO(
    val cutsceneId: Int = 0,
)
