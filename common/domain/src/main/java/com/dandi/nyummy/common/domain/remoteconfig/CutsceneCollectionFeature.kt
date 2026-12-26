package com.dandi.nyummy.common.domain.remoteconfig

import javax.inject.Inject
import javax.inject.Singleton

/**
 * 냐미 이야기 도감 기능 스위치(원격 구성 [RemoteConfigKey.CutsceneCollectionEnabled]).
 *
 * 한 번 정하면 프로세스가 살아 있는 동안 바꾸지 않는다. 쓰는 중에 하단 탭이 바뀌지 않게 하려는 것이다.
 * 아이콘으로 켜 인트로부터 시작하면 인트로가 원격 구성을 받은 뒤(GetIntroUseCase) 정하고, 링크나 푸시로 켜졌거나
 * 시스템이 종료한 앱이 되살아나면 화면이 뜰 때(MainActivity) 앞서 받아 둔 값으로 바로 정한다. 어느 쪽도 받기를 더 기다리지 않는다.
 *
 * 서버 배포가 끝나 스위치를 없앨 때는 이 파일과 키, 이 클래스를 주입받는 곳의 꺼짐 분기를 함께 지운다.
 */
@Singleton
class CutsceneCollectionFeature @Inject constructor(
    private val remoteConfigHelper: RemoteConfigHelper,
) {
    @Volatile
    private var decided: Boolean? = null

    /** 도감을 켰는지. 아직 정하지 않았으면 지금 받아 둔 값으로 정한다. 기본은 꺼짐이다. */
    val isEnabled: Boolean
        get() = decided ?: decide()

    /** 정했으면 그 값, 아직이면 정하지 않고 꺼짐. 인트로가 정하기 전에도 그려지는 라우트 표와 하단 탭이 읽는다. */
    val isEnabledIfDecided: Boolean
        get() = decided ?: false

    /** 아직 정하지 않았으면 지금 받아 둔 값으로 정한다. 이미 정했으면 그 값을 그대로 돌려준다. */
    @Synchronized
    fun decide(): Boolean = decided ?: remoteConfigHelper.get(RemoteConfigKey.CutsceneCollectionEnabled).also { decided = it }
}
