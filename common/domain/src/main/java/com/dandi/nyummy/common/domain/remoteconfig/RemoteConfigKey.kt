package com.dandi.nyummy.common.domain.remoteconfig

import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.serializer

/**
 * 원격 구성 키 정의. 키 하나가 이름, 값의 직렬화기, 기본값을 함께 가져서 읽는 쪽에서 형 변환과 기본값 처리가 필요 없다.
 *
 * @param key 콘솔의 키 이름(release 기준). 개발 빌드는 이름 뒤에 환경 접미사를 붙여 읽는다(`_debug`).
 * @param serializer 값의 직렬화기. 원시 타입(Boolean, Int, Long, Double, Float, String)은 Firebase의 타입별 조회로 읽고,
 *   그 밖의 타입(목록, VO)은 문자열 값을 JSON으로 파싱한다.
 * @param defaultValue 콘솔에 값이 없거나, 아직 받지 못했거나, 파싱에 실패했을 때 쓰는 값.
 *
 * 새 키는 `data object`를 하나 추가한다.
 */
sealed class RemoteConfigKey<T>(
    val key: String,
    val serializer: KSerializer<T>,
    val defaultValue: T,
) {
    // ---- 강제 업데이트(docs/remote-config-force-update.md) ----

    /** 최소 요구 버전 이름. 표시용이고 강제 업데이트 판단에는 쓰지 않는다. */
    data object MinimumVersion : RemoteConfigKey<String>(
        key = "android_minimum_version",
        serializer = String.serializer(),
        defaultValue = "",
    )

    /** 최소 요구 versionCode. 앱 versionCode가 이보다 작으면 강제 업데이트. 0이면 끈다(값이 없을 때도 끈 것과 같다). */
    data object MinimumVersionCode : RemoteConfigKey<Long>(
        key = "android_minimum_version_code",
        serializer = Long.serializer(),
        defaultValue = 0L,
    )

    /** 강제 업데이트 다이얼로그의 업데이트 버튼이 여는 링크. */
    data object LatestVersionUpdateLink : RemoteConfigKey<String>(
        key = "android_latest_version_update_link",
        serializer = String.serializer(),
        defaultValue = "",
    )

    /** 강제 업데이트 다이얼로그 문구. 비어 있으면 앱 기본 문구를 쓴다. */
    data object MinimumVersionReleaseNote : RemoteConfigKey<String>(
        key = "android_minimum_version_release_note",
        serializer = String.serializer(),
        defaultValue = "",
    )

    // ---- 홈 새 소식 공지(docs/remote-config-home-notice.md) ----

    /** 홈 첫 진입 때 띄울 새 소식 공지 JSON. 비어 있거나 형식이 맞지 않으면 띄우지 않는다. 파싱은 홈 데이터 계층이 한다. */
    data object HomeNotice : RemoteConfigKey<String>(
        key = "android_home_notice",
        serializer = String.serializer(),
        defaultValue = "",
    )

    // ---- 코인 충전 이벤트(docs/remote-config-coin-charge-event.md) ----

    /**
     * 코인 충전 이벤트(가짜 결제 A/B 테스트) JSON. Firebase A/B Testing 실험이 그룹마다 다른 값(가격표, 그룹 이름)을 준다.
     * 비어 있거나 형식이 맞지 않으면 이벤트가 없다(홈 공지도 충전 화면도 없음). 파싱은 상점 데이터 계층이 한다.
     */
    data object CoinChargeEvent : RemoteConfigKey<String>(
        key = "android_coin_charge_event",
        serializer = String.serializer(),
        defaultValue = "",
    )

    // ---- 상점 추천 탭 배치 A/B(docs/remote-config-shop-layout-variant.md) ----

    /**
     * 상점 추천 탭 배치 그룹(A, B). 추천 탭 조회 때 `X-Shop-Layout-Variant` 헤더로 보내면 서버가 그룹에 맞는 칸 순서를 준다.
     * Firebase A/B Testing 실험이 그룹마다 다른 값을 준다. 비었거나 모르는 값이면 A다(서버 기본과 같다).
     */
    data object ShopLayoutVariant : RemoteConfigKey<String>(
        key = "android_shop_layout_variant",
        serializer = String.serializer(),
        defaultValue = "",
    )

    // ---- 냐미 이야기 도감(docs/remote-config-cutscene-collection.md) ----

    /**
     * 냐미 이야기 도감을 켤지. 꺼져 있으면 서버가 아직 도감 API를 모르는 지금 출시된 앱과 똑같이 동작한다.
     * 값이 없거나, 받지 못했거나, Boolean으로 읽지 못하면 꺼짐이다. 한 번 정하면 그 실행 동안 바꾸지 않는다([CutsceneCollectionFeature]).
     * 인트로로 시작하면 인트로가 받은 뒤에, 링크나 되살리기로 시작하면 화면이 뜰 때 받아 둔 값으로 정한다.
     */
    data object CutsceneCollectionEnabled : RemoteConfigKey<Boolean>(
        key = "android_cutscene_collection_enabled",
        serializer = Boolean.serializer(),
        defaultValue = false,
    )
}
