package com.dandi.nyummy.meal.data

import com.dandi.nyummy.common.data.BaseRemoteDataSource
import com.dandi.nyummy.meal.data.dto.CreateMealRequestDTO
import com.dandi.nyummy.meal.data.dto.CreatedMealDTO
import com.dandi.nyummy.meal.data.dto.MealFoodConfirmDTO
import com.dandi.nyummy.meal.data.dto.MealFoodsStatusDTO
import com.dandi.nyummy.meal.data.dto.TutorialMealDTO
import com.dandi.nyummy.meal.data.dto.UpdateMealFoodsRequestDTO

class MealRecordDataSource(
    private val apiService: MealRecordApiService,
) : BaseRemoteDataSource() {
    suspend fun createMeal(request: CreateMealRequestDTO): CreatedMealDTO =
        checkResponse(apiService.createMeal(request))

    /** 본문 없는 204가 성공이다. */
    /** 도감 앱이면 200과 본문, 옛 서버는 204로 본문이 없어 null이다. */
    suspend fun createTutorialMeal(): TutorialMealDTO? {
        val response = apiService.createTutorialMeal()
        if (response.isSuccessful) return response.body()
        throw response.toHttpResponseException()
    }

    suspend fun getMealFoods(mealId: Long): MealFoodConfirmDTO =
        checkResponse(apiService.getMealFoods(mealId))

    /** 응답의 분석 상태는 쓰지 않는다(영양 계산 결과는 알림으로 온다). 서버가 고른 컷신만 읽는다. */
    suspend fun updateMealFoods(mealId: Long, request: UpdateMealFoodsRequestDTO): MealFoodsStatusDTO =
        checkResponse(apiService.updateMealFoods(mealId, request))

    /** 본문 없는 204가 성공이다. */
    suspend fun cancelMeal(mealId: Long): Unit =
        checkResponse(apiService.cancelMeal(mealId))
}
