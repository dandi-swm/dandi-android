package com.dandi.nyummy.collection.data

import com.dandi.nyummy.collection.data.dto.CutsceneBundleRewardDTO
import com.dandi.nyummy.collection.data.dto.CutsceneCollectionDTO
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

/** 냐미 이야기 도감 API */
interface CutsceneCollectionApiService {
    /** 도감 조회 */
    @GET(COLLECTION_PATH)
    suspend fun getCollection(): Response<CutsceneCollectionDTO>

    /** 상세 열람 표시 */
    @POST("$COLLECTION_PATH/cutscenes/{cutsceneId}/view")
    suspend fun markViewed(@Path("cutsceneId") cutsceneId: Int): Response<Unit>

    /** 묶음 보상 받기 */
    @POST("$COLLECTION_PATH/bundles/{bundleId}/reward")
    suspend fun claimBundleReward(@Path("bundleId") bundleId: String): Response<CutsceneBundleRewardDTO>

    companion object {
        const val COLLECTION_PATH = "/api/v1/cutscene-collection"
    }
}
