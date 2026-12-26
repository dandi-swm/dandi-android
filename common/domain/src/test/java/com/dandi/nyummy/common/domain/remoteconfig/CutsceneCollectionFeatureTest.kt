package com.dandi.nyummy.common.domain.remoteconfig

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CutsceneCollectionFeatureTest {

    /** [value]가 null이면 콘솔에 값이 없는 것(기본값)이다. 읽은 횟수를 센다. */
    private class FakeRemoteConfig(var value: Boolean?) : RemoteConfigHelper {
        var reads = 0

        override suspend fun sync() = Unit

        @Suppress("UNCHECKED_CAST")
        override fun <T> get(key: RemoteConfigKey<T>): T {
            reads++
            return (if (key == RemoteConfigKey.CutsceneCollectionEnabled) value ?: key.defaultValue else key.defaultValue) as T
        }
    }

    @Test
    fun `콘솔에 값이 없으면 꺼짐이다`() {
        assertFalse(CutsceneCollectionFeature(FakeRemoteConfig(null)).isEnabled)
    }

    @Test
    fun `키 이름과 기본값은 정한 그대로다`() {
        assertTrue(RemoteConfigKey.CutsceneCollectionEnabled.key == "android_cutscene_collection_enabled")
        assertFalse(RemoteConfigKey.CutsceneCollectionEnabled.defaultValue)
    }

    @Test
    fun `처음 읽은 값을 프로세스 동안 그대로 쓴다`() {
        val config = FakeRemoteConfig(true)
        val feature = CutsceneCollectionFeature(config)
        assertTrue(feature.isEnabled)

        config.value = false

        assertTrue(feature.isEnabled)
        assertTrue(config.reads == 1)
    }

    @Test
    fun `정하기 전에는 꺼짐으로 보이고 원격 구성을 읽지 않는다`() {
        val config = FakeRemoteConfig(true)
        val feature = CutsceneCollectionFeature(config)

        assertFalse(feature.isEnabledIfDecided)
        assertTrue(config.reads == 0)
    }

    @Test
    fun `정한 뒤에는 정한 값을 바꾸지 않는다`() {
        val config = FakeRemoteConfig(false)
        val feature = CutsceneCollectionFeature(config)
        assertFalse(feature.decide())

        config.value = true

        assertFalse(feature.decide())
        assertFalse(feature.isEnabled)
        assertFalse(feature.isEnabledIfDecided)
        assertTrue(config.reads == 1)
    }
}
