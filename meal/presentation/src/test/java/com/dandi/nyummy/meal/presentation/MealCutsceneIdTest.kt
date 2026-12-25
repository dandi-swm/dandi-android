package com.dandi.nyummy.meal.presentation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 서버 컷신 테이블과 맞춘 숫자 id. 한 번 정한 id는 바꾸지 않으므로 59편 모두 값까지 못 박아 둔다. */
class MealCutsceneIdTest {

    @Test
    fun `처음 59편은 1부터 59까지 빠짐없이 한 번씩 쓴다`() {
        assertEquals((1..59).toList(), MealCutscene.entries.map { it.id }.sorted())
    }

    @Test
    fun `59편의 이름과 id가 컷신 id 표와 같다`() {
        // 서버와 두 앱이 함께 쓰는 번호라, 두 편을 맞바꿔도 잡히도록 표 전체를 적는다(컷신_id_표.md).
        val table = linkedMapOf(
            MealCutscene.Tiyot to 1, // 기본 띠욧
            MealCutscene.HotFuuFuu to 2, // 앗뜨거
            MealCutscene.StrayParty to 3, // 길냥이 습격
            MealCutscene.FoodCritic to 4, // 미식 평론가
            MealCutscene.HamsterCheeks to 5, // 볼빵빵 햄스터
            MealCutscene.SneakyBite to 6, // 시치미 뚝
            MealCutscene.DivingCatch to 7, // 다이빙 캐치
            MealCutscene.FoodFighter to 8, // 푸드 파이터
            MealCutscene.Foodstagram to 9, // 먹스타그램
            MealCutscene.ChopstickChallenge to 10, // 젓가락 대작전
            MealCutscene.SpicyFire to 11, // 매운맛
            MealCutscene.EndlessNoodle to 12, // 끝없는 면
            MealCutscene.MorningWakeUp to 13, // 잠 깨는 맛
            MealCutscene.BlanketBurrito to 14, // 이불 밖은 위험해
            MealCutscene.LateToast to 15, // 지각 토스트
            MealCutscene.MilkMustache to 16, // 우유 콧수염
            MealCutscene.CerealFlood to 17, // 시리얼 대홍수
            MealCutscene.LoafMorning to 18, // 식빵 굽는 아침
            MealCutscene.DoubleYolk to 19, // 쌍란
            MealCutscene.MorningStretch to 20, // 기지개
            MealCutscene.WakeOwner to 21, // 집사 깨우기
            MealCutscene.SparrowGuest to 22, // 참새 손님
            MealCutscene.BlenderScare to 23, // 믹서기 깜짝
            MealCutscene.EatBeforeYouGo to 24, // 밥 먹고 가!
            MealCutscene.MenuRoulette to 25, // 메뉴 룰렛
            MealCutscene.LunchLine to 26, // 맛집 웨이팅
            MealCutscene.LunchboxReveal to 27, // 도시락 뚜껑
            MealCutscene.FoodComa to 28, // 식곤증
            MealCutscene.SoupSplash to 29, // 국물 한 방울
            MealCutscene.GimbapEnd to 30, // 김밥 꽁다리
            MealCutscene.SaladTwist to 31, // 샐러드의 반전
            MealCutscene.SushiBelt to 32, // 회전초밥
            MealCutscene.WelcomeHome to 33, // 퇴근 마중
            MealCutscene.GrillDay to 34, // 고기 굽는 날
            MealCutscene.CheesePull to 35, // 치즈 쭈욱
            MealCutscene.MealShow to 36, // 밥친구 고르기
            MealCutscene.LastPiece to 37, // 마지막 한 조각
            MealCutscene.TasteTest to 38, // 간 보기
            MealCutscene.TakeoutBag to 39, // 포장 봉지
            MealCutscene.RainyPajeon to 40, // 비 오는 날 파전
            MealCutscene.MidnightAccomplice to 41, // 한밤의 공범
            MealCutscene.RamenCountdown to 42, // 3분이 제일 길다
            MealCutscene.DeliveryEars to 43, // 배달 기다리는 귀
            MealCutscene.MidnightAsmr to 44, // 한밤의 ASMR
            MealCutscene.ConvenienceStore to 45, // 편의점 삼각김밥
            MealCutscene.AngelDevil to 46, // 천사와 악마
            MealCutscene.DrumstickShare to 47, // 치킨 다리
            MealCutscene.FishCakeCart to 48, // 포장마차 어묵
            MealCutscene.HotteokMoon to 49, // 호떡 같은 달
            MealCutscene.OvertimeMate to 50, // 야근 메이트
            MealCutscene.CosmicTaste to 51, // 우주의 맛
            MealCutscene.GiantNyummy to 52, // 거대 냐미 출현
            MealCutscene.LuckyNyummy to 53, // 복냐미
            MealCutscene.AllStars to 54, // 냐미 올스타
            MealCutscene.RoyalFeast to 55, // 수라상 냐미
            MealCutscene.PuddingDetective to 56, // 명탐정 냐미
            MealCutscene.MondayBlues to 57, // 월요일
            MealCutscene.FridayParty to 58, // 금요일
            MealCutscene.WeekendBrunch to 59, // 주말 브런치
        )
        assertEquals(table, MealCutscene.entries.associateWith { it.id })
    }

    @Test
    fun `id로 다시 찾을 수 있고 모르는 id는 null이다`() {
            MealCutscene.entries.forEach { assertEquals(it, MealCutscene.fromId(it.id)) }
        assertNull(MealCutscene.fromId(0))
        assertNull(MealCutscene.fromId(60))
    }
}
