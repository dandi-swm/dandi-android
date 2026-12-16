package com.dandi.nyummy.collection.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dandi.nyummy.collection.domain.ObserveCutsceneCollectionNewUseCase
import com.dandi.nyummy.collection.domain.RefreshCutsceneCollectionNewUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 하단 탭 컬렉션의 빨간 점. 앱 셸이 들고, 앱 실행과 홈 진입 때 도감을 조용히 다시 읽어 맞춘다
 * (서버가 홈 응답에 새 컷신 여부를 주지 않는다).
 */
@HiltViewModel
class CollectionBadgeViewModel @Inject constructor(
    observeNew: ObserveCutsceneCollectionNewUseCase,
    private val refreshNew: RefreshCutsceneCollectionNewUseCase,
) : ViewModel() {

    val hasNew: StateFlow<Boolean> = observeNew()

    fun refresh() {
        viewModelScope.launch { refreshNew() }
    }
}
