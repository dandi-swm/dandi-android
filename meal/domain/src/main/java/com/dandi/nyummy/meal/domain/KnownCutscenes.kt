package com.dandi.nyummy.meal.domain

/**
 * 이 앱이 그림과 재생 정의를 가진 컷신인지 알려 준다. 서버가 앱보다 나중에 추가된 컷신 id를 줄 수 있어,
 * 재생이나 획득 화면을 열기 전에 확인한다. 컷신 표를 가진 `meal:presentation`이 구현한다(식사 상세처럼 컷신 표가 없는 화면이 쓴다).
 */
fun interface KnownCutscenes {
    fun contains(cutsceneId: Int): Boolean
}
