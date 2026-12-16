package com.dandi.nyummy.collection.data

import com.dandi.nyummy.collection.domain.CutsceneCollectionRepository
import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.collection.entity.CutsceneBundleRewardVO
import com.dandi.nyummy.collection.entity.CutsceneCollectionVO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class CutsceneCollectionRepositoryImpl(
    private val dataSource: CutsceneCollectionDataSource,
) : CutsceneCollectionRepository {

    private val newState = MutableStateFlow(false)
    override val hasNew: StateFlow<Boolean> = newState.asStateFlow()

    /** 마지막 조회에서 NEW였던 컷신. 상세를 열면 빼서, 다시 읽지 않아도 하단 탭 점을 끌 수 있게 한다. */
    private val newIds = mutableSetOf<Int>()

    override suspend fun getCollection(): CutsceneCollectionVO =
        dataSource.getCollection().toVO().also { collection ->
            synchronized(newIds) {
                newIds.clear()
                newIds += collection.cutscenes.filter { it.isNew }.map { it.cutsceneId }
            }
            newState.value = collection.hasNew
        }

    /** 응답을 기다리지 않고 점을 먼저 끄도록, 서버에 알리기 전에 들고 있는 NEW에서 뺀다. */
    override suspend fun markViewed(cutsceneId: Int) {
        synchronized(newIds) {
            if (newIds.remove(cutsceneId)) newState.value = newIds.isNotEmpty()
        }
        dataSource.markViewed(cutsceneId)
    }

    override suspend fun claimBundleReward(bundle: CutsceneBundle): CutsceneBundleRewardVO =
        dataSource.claimBundleReward(bundle.id).toVO(bundle)

    override fun onAcquired(cutsceneId: Int) {
        newState.value = true
    }
}
