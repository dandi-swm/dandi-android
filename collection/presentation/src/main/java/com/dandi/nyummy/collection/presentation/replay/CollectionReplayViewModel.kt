package com.dandi.nyummy.collection.presentation.replay

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dandi.nyummy.common.domain.helper.NavigationHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 다시 보기 화면. 닫기만 한다. 재생이 끝나 스스로 닫는 것과 X가 겹쳐도 한 번만 뒤로 간다.
 * 닫았는데도 화면이 남아 있으면(뒤로 가기가 위에 열린 다른 화면을 닫았다) 잠깐 뒤 다시 닫을 수 있다.
 */
@HiltViewModel
class CollectionReplayViewModel @Inject constructor(
    private val navigationHelper: NavigationHelper,
) : ViewModel() {
    private var closeJob: Job? = null

    fun close() {
        if (closeJob?.isActive == true) return
        navigationHelper.navigateToBack()
        closeJob = viewModelScope.launch { delay(CLOSE_GUARD_MILLIS) }
    }
}

/** 한 번 닫은 뒤 다시 닫기를 받지 않는 시간. 겹친 닫기는 한 번으로 보고, 남은 화면은 이 뒤에 다시 닫을 수 있다. */
private const val CLOSE_GUARD_MILLIS = 500L
