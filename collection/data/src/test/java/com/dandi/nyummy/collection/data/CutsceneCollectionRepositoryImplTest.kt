package com.dandi.nyummy.collection.data

import com.dandi.nyummy.collection.data.dto.CutsceneBundleDTO
import com.dandi.nyummy.collection.data.dto.CutsceneBundleRewardDTO
import com.dandi.nyummy.collection.data.dto.CutsceneCollectionDTO
import com.dandi.nyummy.collection.data.dto.CutsceneDTO
import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.collection.entity.CutsceneBundleRewardStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class CutsceneCollectionRepositoryImplTest {

    private val api = FakeCollectionApi()
    private val repository = CutsceneCollectionRepositoryImpl(CutsceneCollectionDataSource(api))

    @Test
    fun `열람 표시 뒤 늦게 온 조회가 NEW를 되돌리지 않는다`() = runTest {
        api.collection = collectionWithNew(4)
        val gate = CompletableDeferred<Unit>()
        api.collectionGate = gate
        val late = async { repository.getCollection() }
        testScheduler.advanceUntilIdle()

        repository.markViewed(4)
        gate.complete(Unit)
        val collection = late.await()

        assertFalse(collection.cutscenes.first { it.cutsceneId == 4 }.isNew)
        assertFalse(collection.hasNew)
        assertFalse(collection.bundles.first { it.bundle == CutsceneBundle.EVERYDAY }.hasNew)
        assertFalse(repository.hasNew.value)
    }

    @Test
    fun `받은 뒤 늦게 온 조회가 받음 상태와 코인을 되돌리지 않는다`() = runTest {
        api.collection = collectionWithNew(rewardStatus = "CLAIMABLE", rewardCoins = 0)
        api.reward = CutsceneBundleRewardDTO(bundleId = "EVERYDAY", coinQuantity = 100, balance = 300)
        val gate = CompletableDeferred<Unit>()
        api.collectionGate = gate
        val late = async { repository.getCollection() }
        testScheduler.advanceUntilIdle()

        repository.claimBundleReward(CutsceneBundle.EVERYDAY)
        gate.complete(Unit)
        val everyday = late.await().bundles.first { it.bundle == CutsceneBundle.EVERYDAY }

        assertEquals(CutsceneBundleRewardStatus.CLAIMED, everyday.rewardStatus)
        assertEquals(100, everyday.rewardCoinQuantity)
    }

    @Test
    fun `열람 표시가 실패하면 다음 조회는 서버 값을 따른다`() = runTest {
        api.collection = collectionWithNew(4)
        api.markViewedCode = 500

        runCatching { repository.markViewed(4) }
        val collection = repository.getCollection()

        assertTrue(collection.cutscenes.first { it.cutsceneId == 4 }.isNew)
        assertTrue(repository.hasNew.value)
    }

    @Test
    fun `식사로 얻은 컷신은 다른 NEW를 열어도 빨간 점을 남긴다`() = runTest {
        api.collection = collectionWithNew(4)
        repository.getCollection()

        repository.onAcquired(7)
        repository.markViewed(4)

        assertTrue(repository.hasNew.value)

        repository.markViewed(7)
        assertFalse(repository.hasNew.value)
    }

    @Test
    fun `이미 연 컷신을 받기가 다시 주면 빨간 점을 켜지 않는다`() = runTest {
        api.collection = collectionWithNew(4)
        repository.getCollection()
        repository.markViewed(4)
        assertFalse(repository.hasNew.value)

        repository.onAcquired(4)

        assertFalse(repository.hasNew.value)
    }

    @Test
    fun `NEW를 하나씩 열면 마지막에 빨간 점이 꺼진다`() = runTest {
        api.collection = collectionWithNew(4, 5)
        repository.getCollection()
        assertTrue(repository.hasNew.value)

        repository.markViewed(4)
        assertTrue(repository.hasNew.value)
        repository.markViewed(5)
        assertFalse(repository.hasNew.value)
        assertEquals(listOf(4, 5), api.viewed)
    }

    @Test
    fun `비우면 빨간 점이 꺼진다`() = runTest {
        api.collection = collectionWithNew(4)
        repository.getCollection()

        repository.clear()

        assertFalse(repository.hasNew.value)
    }

    @Test
    fun `계정을 바꾸면 앞 계정이 연 컷신을 다음 계정 응답에 덧씌우지 않는다`() = runTest {
        api.collection = collectionWithNew(4)
        repository.markViewed(4)

        repository.clear()
        val next = repository.getCollection()

        assertTrue(next.cutscenes.first { it.cutsceneId == 4 }.isNew)
        assertTrue(repository.hasNew.value)
    }

    @Test
    fun `계정을 바꾸면 앞 계정이 받은 묶음을 다음 계정 응답에 덧씌우지 않는다`() = runTest {
        api.collection = collectionWithNew(rewardStatus = "CLAIMABLE", rewardCoins = 100)
        api.reward = CutsceneBundleRewardDTO(bundleId = "EVERYDAY", coinQuantity = 100)
        repository.claimBundleReward(CutsceneBundle.EVERYDAY)

        repository.clear()
        val everyday = repository.getCollection().bundles.first { it.bundle == CutsceneBundle.EVERYDAY }

        assertEquals(CutsceneBundleRewardStatus.CLAIMABLE, everyday.rewardStatus)
    }

    @Test
    fun `비우기 전에 보낸 조회가 늦게 오면 다음 계정에 빨간 점을 켜지 않는다`() = runTest {
        api.collection = collectionWithNew(4)
        val gate = CompletableDeferred<Unit>()
        api.collectionGate = gate
        val late = async { runCatching { repository.getCollection() } }
        testScheduler.advanceUntilIdle()

        repository.clear()
        gate.complete(Unit)

        assertTrue(late.await().exceptionOrNull() is CancellationException)
        assertFalse(repository.hasNew.value)
    }

    @Test
    fun `비우기 전에 보낸 보상 받기가 늦게 오면 다음 계정 묶음을 받음으로 덧씌우지 않는다`() = runTest {
        api.collection = collectionWithNew(rewardStatus = "CLAIMABLE", rewardCoins = 100)
        api.reward = CutsceneBundleRewardDTO(bundleId = "EVERYDAY", coinQuantity = 100)
        val gate = CompletableDeferred<Unit>()
        api.rewardGate = gate
        val late = async { repository.claimBundleReward(CutsceneBundle.EVERYDAY) }
        testScheduler.advanceUntilIdle()

        repository.clear()
        gate.complete(Unit)
        late.await()
        val everyday = repository.getCollection().bundles.first { it.bundle == CutsceneBundle.EVERYDAY }

        assertEquals(CutsceneBundleRewardStatus.CLAIMABLE, everyday.rewardStatus)
    }

    @Test
    fun `비우기 전에 보낸 열람 표시가 늦게 실패해도 다음 계정이 연 컷신을 지우지 않는다`() = runTest {
        api.collection = collectionWithNew(4)
        api.markViewedCode = 500
        val gate = CompletableDeferred<Unit>()
        api.markViewedGate = gate
        val late = async { runCatching { repository.markViewed(4) } }
        testScheduler.advanceUntilIdle()

        repository.clear()
        api.markViewedCode = 200
        repository.markViewed(4)
        gate.complete(Unit)
        late.await()
        val collection = repository.getCollection()

        assertFalse(collection.cutscenes.first { it.cutsceneId == 4 }.isNew)
        assertFalse(repository.hasNew.value)
    }

    @Test
    fun `먼저 보낸 조회가 나중에 와도 새 조회가 켠 빨간 점을 끄지 않는다`() = runTest {
        api.collection = collectionWithNew()
        val gate = CompletableDeferred<Unit>()
        api.collectionGate = gate
        val old = async { repository.getCollection() }
        testScheduler.advanceUntilIdle()

        api.collection = collectionWithNew(7)
        repository.getCollection()
        assertTrue(repository.hasNew.value)
        gate.complete(Unit)
        old.await()

        assertTrue(repository.hasNew.value)
    }

    @Test
    fun `식사로 얻기 전에 보낸 조회가 늦게 와도 빨간 점을 끄지 않는다`() = runTest {
        api.collection = collectionWithNew()
        val gate = CompletableDeferred<Unit>()
        api.collectionGate = gate
        val old = async { repository.getCollection() }
        testScheduler.advanceUntilIdle()

        repository.onAcquired(7)
        gate.complete(Unit)
        old.await()

        assertTrue(repository.hasNew.value)
    }

    @Test
    fun `식사로 얻은 컷신은 읽어 둔 도감에 먼저 덧씌워 수와 NEW가 바로 보인다`() = runTest {
        api.collection = collectionWithLockedMorning()
        val cached = repository.getCollection()

        repository.onAcquired(13)
        val overlaid = repository.withLocalChanges(cached)

        assertEquals(13, overlaid.collectedCount)
        val morning = overlaid.bundles.first { it.bundle == CutsceneBundle.MORNING }
        assertEquals(1, morning.collectedCount)
        assertTrue(morning.hasNew)
        val slot = overlaid.cutscenes.first { it.cutsceneId == 13 }
        assertTrue(slot.isCollected && slot.isNew && slot.firstMetAt != null)
        // 다시 덧씌워도 두 번 세지 않는다.
        assertEquals(13, repository.withLocalChanges(overlaid).collectedCount)
    }

    @Test
    fun `얻기 전에 보낸 조회가 늦게 와도 얻은 컷신이 사라지지 않는다`() = runTest {
        api.collection = collectionWithLockedMorning()
        val gate = CompletableDeferred<Unit>()
        api.collectionGate = gate
        val old = async { repository.getCollection() }
        testScheduler.advanceUntilIdle()

        repository.onAcquired(13)
        gate.complete(Unit)

        assertEquals(13, old.await().collectedCount)
        assertTrue(old.await().cutscenes.first { it.cutsceneId == 13 }.isCollected)
    }

    @Test
    fun `서버가 얻은 컷신을 알면 서버 값을 그대로 쓰고 계정을 바꾸면 덧씌우지 않는다`() = runTest {
        api.collection = collectionWithLockedMorning(collected13 = true)
        repository.onAcquired(13)
        assertEquals(13, repository.getCollection().collectedCount)

        repository.clear()
        api.collection = collectionWithLockedMorning()
        assertEquals(12, repository.getCollection().collectedCount)
    }

    @Test
    fun `이미 연 컷신을 다시 얻어도 NEW가 아니다`() = runTest {
        api.collection = collectionWithLockedMorning()
        val cached = repository.getCollection()
        repository.markViewed(13)

        repository.onAcquired(13)

        assertFalse(repository.withLocalChanges(cached).cutscenes.first { it.cutsceneId == 13 }.isNew)
    }

    @Test
    fun `얻은 컷신으로 묶음이 다 차면 받기를 켜고 받은 묶음과 얻은 것이 없는 묶음은 그대로 둔다`() = runTest {
        api.collection = collectionWithLockedMorning()
        val cached = repository.getCollection()
        repository.onAcquired(13)

        val overlaid = repository.withLocalChanges(cached)
        assertEquals(CutsceneBundleRewardStatus.CLAIMABLE, overlaid.bundles.first { it.bundle == CutsceneBundle.MORNING }.rewardStatus)
        overlaid.bundles.filter { it.bundle != CutsceneBundle.MORNING }.forEach { progress ->
            assertEquals(cached.bundles.first { it.bundle == progress.bundle }.rewardStatus, progress.rewardStatus)
        }

        api.collection = collectionWithLockedMorning(morningStatus = "CLAIMED")
        val claimed = repository.getCollection()
        assertEquals(CutsceneBundleRewardStatus.CLAIMED, claimed.bundles.first { it.bundle == CutsceneBundle.MORNING }.rewardStatus)
    }

    private fun collectionWithLockedMorning(collected13: Boolean = false, morningStatus: String = "LOCKED"): CutsceneCollectionDTO {
        val base = collectionWithNew()
        return base.copy(
            totalCount = 13,
            collectedCount = if (collected13) 13 else 12,
            bundles = base.bundles.orEmpty() + CutsceneBundleDTO(
                bundleId = "MORNING",
                displayOrder = 2,
                totalCount = 1,
                collectedCount = if (collected13) 1 else 0,
                rewardCoinQuantity = 100,
                rewardStatus = morningStatus,
                hasNew = collected13,
            ),
            cutscenes = base.cutscenes.orEmpty() + CutsceneDTO(
                cutsceneId = 13,
                bundleId = "MORNING",
                displayOrder = 1,
                isCollected = collected13,
                isNew = collected13,
            ),
        )
    }

    private fun collectionWithNew(
        vararg newIds: Int,
        rewardStatus: String = "LOCKED",
        rewardCoins: Int = 100,
    ): CutsceneCollectionDTO {
        val ids = newIds.toSet()
        return CutsceneCollectionDTO(
            bundles = listOf(
                CutsceneBundleDTO(
                    bundleId = "EVERYDAY",
                    displayOrder = 1,
                    totalCount = 12,
                    collectedCount = 12,
                    rewardCoinQuantity = rewardCoins,
                    rewardStatus = rewardStatus,
                    hasNew = ids.isNotEmpty(),
                ),
            ),
            cutscenes = (1..12).map { id ->
                CutsceneDTO(cutsceneId = id, bundleId = "EVERYDAY", displayOrder = id, isCollected = true, isNew = id in ids)
            },
        )
    }
}

/** 응답을 정해 두고, 문(gate)이 있으면 그 요청의 응답을 문이 열릴 때까지 붙잡는다. */
private class FakeCollectionApi : CutsceneCollectionApiService {
    var collection = CutsceneCollectionDTO()
    var collectionGate: CompletableDeferred<Unit>? = null
    var reward = CutsceneBundleRewardDTO()
    var rewardGate: CompletableDeferred<Unit>? = null
    var markViewedCode = 200
    var markViewedGate: CompletableDeferred<Unit>? = null
    val viewed = mutableListOf<Int>()

    override suspend fun getCollection(): Response<CutsceneCollectionDTO> {
        // 보낸 때의 응답을 들고 기다린다(늦게 도착하는 옛 응답).
        val snapshot = collection
        collectionGate?.also { collectionGate = null }?.await()
        return Response.success(snapshot)
    }

    override suspend fun markViewed(cutsceneId: Int): Response<Unit> {
        val code = markViewedCode
        markViewedGate?.also { markViewedGate = null }?.await()
        if (code != 200) return Response.error(code, "".toResponseBody())
        viewed += cutsceneId
        return Response.success(Unit)
    }

    override suspend fun claimBundleReward(bundleId: String): Response<CutsceneBundleRewardDTO> {
        val snapshot = reward
        rewardGate?.also { rewardGate = null }?.await()
        return Response.success(snapshot)
    }
}
