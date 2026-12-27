package com.dandi.nyummy.collection.data

import com.dandi.nyummy.collection.data.dto.CutsceneBundleRewardDTO
import com.dandi.nyummy.collection.data.dto.CutsceneCollectionDTO
import com.dandi.nyummy.common.data.BaseRemoteDataSource

class CutsceneCollectionDataSource(
    private val apiService: CutsceneCollectionApiService,
) : BaseRemoteDataSource() {
    suspend fun getCollection(): CutsceneCollectionDTO =
        checkResponse(apiService.getCollection())

    suspend fun markViewed(cutsceneId: Int) =
        checkResponse(apiService.markViewed(cutsceneId))

    suspend fun claimBundleReward(bundleId: String): CutsceneBundleRewardDTO =
        checkResponse(apiService.claimBundleReward(bundleId))
}
