package com.dandi.nyummy.meal.entity

/**
 * 서버가 이번 기록에 고른 컷신(접수 응답의 `cutscene`). 옛 서버는 주지 않아 앱이 스스로 고른다.
 *
 * @property cutsceneId 재생할 컷신의 서버 숫자 id. 앱 안의 그림과 재생 정의는 이 id로 찾는다
 */
data class MealCutsceneResultVO(
    val cutsceneId: Int = 0,
)
