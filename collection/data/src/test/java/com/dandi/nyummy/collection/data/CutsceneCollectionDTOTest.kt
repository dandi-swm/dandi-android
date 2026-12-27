package com.dandi.nyummy.collection.data

import com.dandi.nyummy.collection.data.dto.CutsceneBundleDTO
import com.dandi.nyummy.collection.data.dto.CutsceneBundleRewardDTO
import com.dandi.nyummy.collection.data.dto.CutsceneCollectionDTO
import com.dandi.nyummy.collection.data.dto.CutsceneDTO
import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.collection.entity.CutsceneBundleRewardStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CutsceneCollectionDTOTest {

    @Test
    fun `빈 응답은 빈 도감이다`() {
        val vo = CutsceneCollectionDTO().toVO()

        assertTrue(vo.bundles.isEmpty())
        assertTrue(vo.cutscenes.isEmpty())
        assertEquals(0, vo.collectedCount)
        assertFalse(vo.hasNew)
    }

    @Test
    fun `묶음과 칸은 서버 displayOrder 순서로 맞춘다`() {
        val vo = CutsceneCollectionDTO(
            bundles = listOf(
                CutsceneBundleDTO(bundleId = "MORNING", displayOrder = 2),
                CutsceneBundleDTO(bundleId = "EVERYDAY", displayOrder = 1, rewardStatus = "CLAIMABLE"),
            ),
            cutscenes = listOf(
                CutsceneDTO(cutsceneId = 13, bundleId = "MORNING", displayOrder = 1),
                CutsceneDTO(cutsceneId = 2, bundleId = "EVERYDAY", displayOrder = 2),
                CutsceneDTO(cutsceneId = 1, bundleId = "EVERYDAY", displayOrder = 1),
            ),
        ).toVO()

        assertEquals(listOf(CutsceneBundle.EVERYDAY, CutsceneBundle.MORNING), vo.bundles.map { it.bundle })
        assertEquals(CutsceneBundleRewardStatus.CLAIMABLE, vo.bundles.first().rewardStatus)
        assertEquals(listOf(1, 2, 13), vo.cutscenes.map { it.cutsceneId })
    }

    @Test
    fun `앱이 모르는 컷신 id는 자리로 남기고 모르는 묶음은 버린다`() {
        val vo = CutsceneCollectionDTO(
            bundles = listOf(
                CutsceneBundleDTO(bundleId = "EVERYDAY", displayOrder = 1),
                CutsceneBundleDTO(bundleId = "SPRING", displayOrder = 2),
            ),
            cutscenes = listOf(
                CutsceneDTO(cutsceneId = 60, bundleId = "EVERYDAY", displayOrder = 13),
                CutsceneDTO(cutsceneId = 61, bundleId = "SPRING", displayOrder = 1),
            ),
        ).toVO()

        assertEquals(listOf(CutsceneBundle.EVERYDAY), vo.bundles.map { it.bundle })
        assertEquals(listOf(60), vo.cutscenes.map { it.cutsceneId })
    }

    @Test
    fun `모르는 묶음을 버리면 전체 수와 모은 수와 새 컷신 여부를 남은 칸으로 센다`() {
        val vo = CutsceneCollectionDTO(
            totalCount = 64,
            collectedCount = 16,
            hasNew = true,
            bundles = listOf(
                CutsceneBundleDTO(bundleId = "EVERYDAY", displayOrder = 1),
                CutsceneBundleDTO(bundleId = "SPRING", displayOrder = 2, hasNew = true),
            ),
            cutscenes = (1..12).map { CutsceneDTO(cutsceneId = it, bundleId = "EVERYDAY", displayOrder = it, isCollected = it <= 3) } +
                (60..64).map { CutsceneDTO(cutsceneId = it, bundleId = "SPRING", displayOrder = it, isCollected = true, isNew = it == 60) },
        ).toVO()

        assertEquals(12, vo.totalCount)
        assertEquals(3, vo.collectedCount)
        assertFalse(vo.hasNew)
    }

    @Test
    fun `모은 칸만 처음 만난 날과 NEW를 가진다`() {
        val vo = CutsceneCollectionDTO(
            bundles = listOf(CutsceneBundleDTO(bundleId = "EVERYDAY", displayOrder = 1)),
            cutscenes = listOf(
                CutsceneDTO(4, "EVERYDAY", 4, "미식 평론가", isCollected = true, firstMetAt = "2026-12-03T03:12:00Z", isNew = true),
                CutsceneDTO(5, "EVERYDAY", 5, "볼빵빵 햄스터", isCollected = false, firstMetAt = null, isNew = true),
            ),
        ).toVO()

        val (collected, locked) = vo.cutscenes
        assertEquals("미식 평론가", collected.name)
        assertNotNull(collected.firstMetAt)
        assertTrue(collected.isNew)
        assertNull(locked.firstMetAt)
        assertFalse(locked.isNew)
        assertEquals(1, vo.collectedCount)
        assertTrue(vo.hasNew)
    }

    @Test
    fun `보상 응답의 묶음 id가 없으면 요청한 묶음으로 둔다`() {
        val vo = CutsceneBundleRewardDTO(coinQuantity = 100, balance = 1_340).toVO(CutsceneBundle.RARE)

        assertEquals(CutsceneBundle.RARE, vo.bundle)
        assertEquals(100, vo.coinQuantity)
        assertEquals(1_340L, vo.balance)
    }

    @Test
    fun `보상 응답의 보유 코인이 비어 있으면 0이 아니라 모르는 값으로 둔다`() {
        assertNull(CutsceneBundleRewardDTO(coinQuantity = 300).toVO(CutsceneBundle.RARE).balance)
        assertEquals(0L, CutsceneBundleRewardDTO(coinQuantity = 300, balance = 0).toVO(CutsceneBundle.RARE).balance)
    }

    @Test
    fun `못 모은 안내 글은 서버 값을 쓰고 없으면 빈 문자열이다`() {
        val given = CutsceneBundleDTO(bundleId = "EVERYDAY", lockedDescription = "식사를 기록하면 만날 수 있어요.").toVO()
        val missing = CutsceneBundleDTO(bundleId = "EVERYDAY", lockedDescription = null).toVO()

        assertEquals("식사를 기록하면 만날 수 있어요.", given?.lockedDescription)
        assertEquals("", missing?.lockedDescription)
    }
}
