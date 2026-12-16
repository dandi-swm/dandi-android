package com.dandi.nyummy.collection.presentation.replay

import androidx.lifecycle.ViewModel
import com.dandi.nyummy.common.domain.helper.NavigationHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** 다시 보기 화면. 상태 없이 닫기만 한다. */
@HiltViewModel
class CollectionReplayViewModel @Inject constructor(
    private val navigationHelper: NavigationHelper,
) : ViewModel() {
    fun close() = navigationHelper.navigateToBack()
}
