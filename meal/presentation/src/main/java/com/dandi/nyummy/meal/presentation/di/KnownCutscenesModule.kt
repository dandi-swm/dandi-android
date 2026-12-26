package com.dandi.nyummy.meal.presentation.di

import com.dandi.nyummy.meal.domain.KnownCutscenes
import com.dandi.nyummy.meal.presentation.MealCutscene
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** 앱 컷신 표([MealCutscene])로 아는 컷신인지 답한다. 식사 상세처럼 컷신 표가 없는 모듈이 쓴다. */
@Module
@InstallIn(SingletonComponent::class)
object KnownCutscenesModule {

    @Provides
    fun provideKnownCutscenes(): KnownCutscenes = KnownCutscenes { MealCutscene.fromId(it) != null }
}
