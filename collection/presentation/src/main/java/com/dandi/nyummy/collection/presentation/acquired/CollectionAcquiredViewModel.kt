package com.dandi.nyummy.collection.presentation.acquired

import androidx.lifecycle.ViewModel
import com.dandi.nyummy.collection.domain.CollectionPage
import com.dandi.nyummy.collection.domain.NotifyCutsceneAcquiredUseCase
import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.common.domain.helper.NavigationHelper
import com.dandi.nyummy.home.domain.HomePage
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** 새 컷신 획득 화면. 뜨면 하단 탭 빨간 점을 켜고, 버튼으로 홈이나 도감의 그 묶음으로 간다. */
@HiltViewModel
class CollectionAcquiredViewModel @Inject constructor(
    private val notifyAcquired: NotifyCutsceneAcquiredUseCase,
    private val navigationHelper: NavigationHelper,
) : ViewModel() {

    /** 화면이 다시 만들어져도 같은 컷신은 한 번만 알린다. */
    private val notified = mutableSetOf<Int>()

    fun onShown(cutsceneId: Int) {
        if (notified.add(cutsceneId)) notifyAcquired(cutsceneId)
    }

    /**
     * 확인. 이 화면을 닫고 홈으로 간다(식사 기록을 마친 것과 같다).
     * [returnsToPrevious]면 뒤로 가기처럼 앞 화면(기록 탭)으로만 돌아간다.
     */
    fun confirm(returnsToPrevious: Boolean) {
        navigationHelper.navigateToBack()
        if (!returnsToPrevious) navigationHelper.navigateTo(HomePage)
    }

    /** 완성 선물 보기. 도감에서 그 묶음 칩을 골라 받기 버튼을 보여 준다. */
    fun openBundle(bundle: CutsceneBundle) {
        navigationHelper.navigateToBack()
        navigationHelper.navigateTo(CollectionPage.of(bundle))
    }
}
