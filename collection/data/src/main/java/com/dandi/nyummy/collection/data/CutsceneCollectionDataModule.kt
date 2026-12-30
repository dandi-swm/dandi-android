package com.dandi.nyummy.collection.data

import com.dandi.nyummy.collection.domain.CutsceneCollectionRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object CutsceneCollectionDataModule {

    @Provides
    @Singleton
    fun provideCutsceneCollectionApiService(retrofit: Retrofit): CutsceneCollectionApiService =
        retrofit.create(CutsceneCollectionApiService::class.java)

    @Provides
    @Singleton
    fun provideCutsceneCollectionDataSource(apiService: CutsceneCollectionApiService): CutsceneCollectionDataSource =
        CutsceneCollectionDataSource(apiService)

    /** debug에서 `COLLECTION_FAKE_DATA=true`면 서버 없이 도는 가짜 저장소를 쓴다. release는 늘 서버다. */
    @Provides
    @Singleton
    fun provideCutsceneCollectionRepository(dataSource: CutsceneCollectionDataSource): CutsceneCollectionRepository =
        if (BuildConfig.COLLECTION_FAKE_DATA) {
            FakeCutsceneCollectionRepository()
        } else {
            CutsceneCollectionRepositoryImpl(dataSource)
        }
}
