package com.dandi.nyummy.collection.domain

import com.dandi.nyummy.common.domain.error.runSuspendCatching
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/** 하단 탭 컬렉션의 빨간 점. 상세를 열지 않은 새 컷신이 하나라도 있으면 true다. */
class ObserveCutsceneCollectionNewUseCase @Inject constructor(
    private val repository: CutsceneCollectionRepository,
) {
    operator fun invoke(): StateFlow<Boolean> = repository.hasNew
}

/**
 * 하단 탭 빨간 점을 맞추려고 도감을 조용히 읽는다(홈이 맨 위에 올 때. 홈이 아닌 링크로 앱을 켜면 홈에 갈 때까지 점이 꺼져 있다). 실패해도 안내하지 않고 점은 그대로 둔다.
 * 서버가 홈 응답에 새 컷신 여부를 주지 않아 도감 조회의 hasNew를 쓴다.
 */
class RefreshCutsceneCollectionNewUseCase @Inject constructor(
    private val repository: CutsceneCollectionRepository,
) {
    suspend operator fun invoke() {
        runSuspendCatching { repository.getCollection() }
    }
}

/** 식사로 새 컷신 [cutsceneId]를 얻었다. 서버에 묻지 않고 하단 탭 빨간 점을 켠다. */
class NotifyCutsceneAcquiredUseCase @Inject constructor(
    private val repository: CutsceneCollectionRepository,
) {
    operator fun invoke(cutsceneId: Int) = repository.onAcquired(cutsceneId)
}

/** 로그인 화면으로 돌아갈 때(로그아웃, 탈퇴, 세션 만료) 앞 계정의 새 컷신 표시와 이번 로그인에서 기억한 얻은 컷신, 열람, 받기를 비운다. */
class ClearCutsceneCollectionUseCase @Inject constructor(
    private val repository: CutsceneCollectionRepository,
) {
    operator fun invoke() = repository.clear()
}
