# 냐미 이야기 도감 기능 스위치

도감과 서버가 고르는 식사 컷신은 새 서버 API가 있어야 동작한다. Android가 서버보다 먼저 나갈 수 있어서 원격 구성 스위치 뒤에 둔다.

| 빌드 | 키 | 켜는 값 |
|---|---|---|
| release | `android_cutscene_collection_enabled` | `true` (Boolean) |
| debug | `android_cutscene_collection_enabled_debug` | `true` (Boolean) |

- 기본값은 꺼짐이다. 키가 없거나, 받지 못했거나, Firebase가 Boolean으로 읽지 못하는 값이면 꺼짐이다. Firebase는 `true` 말고도 `1`, `t`, `yes`, `y`, `on`을 켜짐으로, `false`, `0`, `f`, `no`, `n`, `off`를 꺼짐으로 읽는다(대소문자 구분 없음). 콘솔에 아무것도 올리지 않아도 지금 출시된 앱과 같다.
- 한 번 정하면 그 실행 동안 바꾸지 않는다(`CutsceneCollectionFeature`). 쓰는 중에 하단 탭이 바뀌지 않게 하려는 것이다.
- 언제 정하나:
  - 아이콘으로 켜 인트로부터 시작하면 인트로가 원격 구성을 받은 뒤(`GetIntroUseCase`) 정한다. 인트로가 원래 기다리는 시간 안이라 시작이 늦어지지 않는다. 받지 못했으면 앞서 받아 둔 값, 그것도 없으면 꺼짐이다. 그래서 새로 설치한 사람도 첫 실행부터 콘솔 값을 따른다.
  - 링크, 푸시, 위젯으로 인트로가 아닌 화면부터 열거나 시스템이 종료한 앱이 되살아나면 화면이 뜰 때(`MainActivity`) 앞서 받아 둔 값으로 바로 정한다. 인트로가 받는 동안 링크나 위젯이 들어와도 그때 정한다.
  - 앱 업데이트 링크나 모르는 링크로 켜도 처음 보일 화면이 인트로라서 인트로가 받은 뒤 정한다. 설정 변경(다크 모드, 글자 크기 등)으로 화면이 다시 만들어지면 같은 프로세스라 정한 값을 그대로 쓴다.
  - 새 값을 받는 것은 인트로를 거치는 실행뿐이다. 푸시, 링크, 위젯, 되살리기로 뜬 실행은 받지 않고 받아 둔 값을 쓴다. 그래서 콘솔에서 꺼도 인트로를 거치지 않는 사람에게는 한동안 켜진 앱이 남는다.
  - release는 받은 지 1시간 안이면 다시 받지 않는다(`minimumFetchIntervalInSeconds = 3600`). 그래서 콘솔에서 바꾼 값은 인트로를 거치는 실행이라도 늦으면 1시간 뒤에 적용된다. debug는 매번 받는다.
- 켰다가 끈 뒤 되살아난 앱의 백스택에 도감 화면이 남아 있으면, 등록되지 않은 경로를 뺀다. 빠진 것이 있고 남은 맨 아래가 탭 화면이 아니면 홈을 맨 아래에 넣는다(`RootComposable`).
- 되돌리기: 콘솔에서 끄면 인트로를 거치는 다음 실행부터 꺼진다. 링크, 푸시, 위젯, 되살리기로만 여는 사람은 인트로를 거칠 때까지 켜진 채일 수 있다.

## 꺼졌을 때

지금 출시된 앱과 같다. 식사 뒤 컷신은 앱이 시각과 요일로 고르고, 하단 탭에 마이룸이 있다. 도감 화면, 컷신 받기, 새 컷신 획득 화면, 묶음 보상, 빨간 점이 없고 도감과 컷신 받기 API를 부르지 않는다. 도감 링크로 들어와도 열리지 않는다.

## 켜졌을 때

식사 뒤 컷신은 서버가 고르고(`POST /api/v2/meals/{mealId}/cutscene`), 하단 탭에 컬렉션이 생기며 마이룸은 홈의 버튼으로 간다. 서버가 새 API를 모르면 컷신 받기가 실패해 컷신 없이 넘어가고, 식사 기록은 끝까지 된다.

## 스위치를 없앨 때

서버 배포가 끝나면 아래를 지운다.

- 이 문서, `RemoteConfigKey.CutsceneCollectionEnabled`, `CutsceneCollectionFeature`
- `MainActivity`의 `decidesFeaturesOnCreate`와 스위치 정하기, `GetIntroUseCase`의 `decide()` 한 줄
- `main/presentation/.../navigation/AppFeatures.kt`, `AppRoute.needsCutsceneCollection`, `AppRouteRegistry`의 도감 경로 거르기, `RootComposable`의 되살린 백스택 거르기(`dropUnregisteredRoutes`)와 빨간 점 조회 조건
- `RootComposable`의 `MyRoomMainTabs`와 마이룸 탭 코치마크, `NyummyMyRoomMainTabs`
- `MealRecordViewModel`, `MealFoodPickViewModel`, `MealDetailV2ViewModel`, `HomeViewModel`의 꺼짐 분기(`pickCutsceneOnDevice`, 가져가기 진행 표시 조건, 식사 상세의 다시 받기 잠금 조건 포함)
- 꺼짐 분기에만 쓰는 `pickMealCutscene`의 기록 경로
