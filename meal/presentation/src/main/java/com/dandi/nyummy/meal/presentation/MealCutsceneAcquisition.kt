package com.dandi.nyummy.meal.presentation

import com.dandi.nyummy.collection.domain.CollectionAcquiredPage
import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.common.domain.analytics.AnalyticsEvent
import com.dandi.nyummy.meal.entity.MealCutsceneResultVO

/**
 * 음식 목록을 보낸 뒤 띄울 새 컷신 획득 화면. 처음 얻었고 앱이 아는 컷신일 때만 있다.
 * 앱이 모르는 id(앱보다 나중에 추가된 컷신)면 그림과 이름이 없어 띄우지 않는다. 기록 직후 고르기와 기록 탭 고르기가 같이 쓴다.
 */
internal fun MealCutsceneResultVO.acquiredPageOrNull(): CollectionAcquiredPage? {
    if (!isFirst || MealCutscene.fromId(cutsceneId) == null) return null
    return CollectionAcquiredPage(
        cutsceneId = cutsceneId,
        bundle = CutsceneBundle.fromId(bundleId),
        bundleCollectedCount = bundleCollectedCount,
        bundleTotalCount = bundleTotalCount,
        isBundleCompleted = isBundleCompleted,
    )
}

/** 처음 얻은 컷신의 분석 이벤트. 앱이 모르는 컷신도 서버 도감에는 들어가므로 남긴다. */
internal fun MealCutsceneResultVO.acquiredEvent(): AnalyticsEvent =
    AnalyticsEvent.CutsceneAcquired(cutsceneId = cutsceneId, bundleId = bundleId, isBundleCompleted = isBundleCompleted)
