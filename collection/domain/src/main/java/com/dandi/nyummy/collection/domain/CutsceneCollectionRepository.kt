package com.dandi.nyummy.collection.domain

import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.collection.entity.CutsceneBundleRewardVO
import com.dandi.nyummy.collection.entity.CutsceneCollectionVO
import kotlinx.coroutines.flow.StateFlow

/**
 * 냐미 이야기 도감. 서버 값이 기준이고, 앱은 화면용으로 마지막 응답의 새 컷신 여부와
 * 이번 로그인에서 얻은 컷신(처음 만난 시각), 연 컷신, 받은 묶음을 들고 있는다(먼저 보낸 조회가 늦게 와도 되돌아가지 않게 응답에 덧씌운다).
 */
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
     * 식사로 컷신 [cutsceneId]를 처음 얻었다. 서버는 받기 API에 답할 때 이미 저장했으므로 묻지 않고, 얻은 컷신과 시각을 기억해 두고 새 컷신 표시를 켠다.
     * (debug 가짜 저장소는 여기서 얻은 것으로 남긴다.)
     */
    fun onAcquired(cutsceneId: Int)

    /** 읽어 둔 도감에 이번 로그인에서 얻은 컷신, 연 컷신, 받은 보상을 덧씌운다(다시 읽기 전에 먼저 보이게). */
    fun withLocalChanges(collection: CutsceneCollectionVO): CutsceneCollectionVO

    /** 앞 계정의 새 컷신 표시와 기억한 얻은 컷신, 열람, 받기를 비운다(로그인 화면으로 돌아갈 때). */
    fun clear()
}
