package com.dandi.nyummy.collection.domain

import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.collection.entity.CutsceneBundleRewardVO
import com.dandi.nyummy.collection.entity.CutsceneCollectionVO
import kotlinx.coroutines.flow.StateFlow

/** 냐미 이야기 도감. 서버 값이 기준이고, 앱은 화면용으로 마지막 응답의 새 컷신 여부만 들고 있는다. */
interface CutsceneCollectionRepository {

    /** 상세를 열지 않은 새 컷신이 하나라도 있는지. 하단 탭 빨간 점이 본다. 조회·열람 표시 때마다 바뀐다. */
    val hasNew: StateFlow<Boolean>

    /** 도감 전체를 읽는다. */
    suspend fun getCollection(): CutsceneCollectionVO

    /** 컷신 상세를 열었다고 남긴다(NEW 끄기). 여러 번 불러도 같다. */
    suspend fun markViewed(cutsceneId: Int)

    /** 묶음 보상을 받는다. 이미 받았으면 처음과 같은 값을 준다. */
    suspend fun claimBundleReward(bundle: CutsceneBundle): CutsceneBundleRewardVO

    /**
     * 식사로 컷신 [cutsceneId]를 처음 얻었다. 서버는 접수 때 이미 저장했으므로 묻지 않고 새 컷신 표시만 켠다.
     * (debug 가짜 저장소는 여기서 얻은 것으로 남긴다.)
     */
    fun onAcquired(cutsceneId: Int)
}
