package com.dandi.nyummy.collection.domain

import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.collection.entity.CutsceneBundleRewardVO
import com.dandi.nyummy.collection.entity.CutsceneCollectionVO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * 다른 feature 테스트가 쓰는 도감 저장소. 빨간 점을 켠([onAcquired]) 컷신 id만 기록하고, 보상은 주지 않는다.
 * 홈 튜토리얼 건너뛰기와 기록 탭 고르기처럼 "처음 얻은 컷신을 알렸는지"만 보는 테스트에 쓴다.
 */
class RecordingCutsceneCollectionRepository : CutsceneCollectionRepository {
    val ids = mutableListOf<Int>()
    override val hasNew: StateFlow<Boolean> = MutableStateFlow(false)
    override suspend fun getCollection(): CutsceneCollectionVO = CutsceneCollectionVO.empty
    override suspend fun markViewed(cutsceneId: Int) = Unit
    override suspend fun claimBundleReward(bundle: CutsceneBundle): CutsceneBundleRewardVO = error("이 테스트는 보상을 받지 않는다")
    override fun onAcquired(cutsceneId: Int) {
        ids += cutsceneId
    }
    override fun withLocalChanges(collection: CutsceneCollectionVO): CutsceneCollectionVO = collection
    override fun clear() = Unit
}
