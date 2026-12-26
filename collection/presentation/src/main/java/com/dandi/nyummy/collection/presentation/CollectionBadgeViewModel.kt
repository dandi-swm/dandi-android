package com.dandi.nyummy.collection.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dandi.nyummy.collection.domain.ClearCutsceneCollectionUseCase
import com.dandi.nyummy.collection.domain.ObserveCutsceneCollectionNewUseCase
import com.dandi.nyummy.collection.domain.RefreshCutsceneCollectionNewUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 하단 탭 컬렉션의 빨간 점. 앱 셸이 들고, 홈이 맨 위에 올 때마다 도감을 조용히 다시 읽어 맞춘다
 * (서버가 홈 응답에 새 컷신 여부를 주지 않는다. 홈이 아닌 링크로 앱을 켜면 홈에 갈 때까지 점이 꺼져 있다). 로그인 화면으로 돌아가면 앞 계정의 점을 비운다.
 */
@HiltViewModel
class CollectionBadgeViewModel @Inject constructor(
    observeNew: ObserveCutsceneCollectionNewUseCase,
    private val refreshNew: RefreshCutsceneCollectionNewUseCase,
    private val clearCollection: ClearCutsceneCollectionUseCase,
) : ViewModel() {

    val hasNew: StateFlow<Boolean> = observeNew()

    fun refresh() {
        viewModelScope.launch { refreshNew() }
    }

    fun clear() = clearCollection()
}
