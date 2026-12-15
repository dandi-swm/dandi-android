# 식사 컷신 CDN 그림

서버가 컷신을 숫자 id로 고르고(`MealCutscene.id`, 표는 `cutscene-files.md`), 앱은 그 id로 앱 안의 그림과 재생 정의를 찾는다.
**앱은 CDN에서 컷신을 내려받지 않는다.** CDN 사본은 서버와 나중의 웹 공유가 같은 id로 그림을 찾기 위한 것이다.

## 경로 규칙

```
cutscenes/{cutsceneId}/panel_{n}.webp   # 칸 그림, n은 재생 순서 1부터(편마다 3~4칸)
cutscenes/{cutsceneId}/final.webp       # 마지막 장면
```

- 음식 아이콘(`icons/{iconId}.png`)과 같은 버킷과 도메인을 쓴다.
- WebP만 쓴다. 앱 리소스 중 가장 큰 밀도(`drawable-xxhdpi`)의 파일을 다시 인코딩하지 않고 그대로 복사한다.
- id는 한 번 정하면 바꾸지 않고, 새 컷신은 60부터 붙인다.

## 뽑기

```bash
python3 tools/cutscene-assets/export_cutscene_cdn.py --out build/cutscene-cdn   # build/cutscene-cdn/cutscenes/{id}/ 와 목록
python3 tools/cutscene-assets/export_cutscene_cdn.py --list > tools/cutscene-assets/cutscene-files.md
```

스크립트는 `MealCutscene.kt`(id)와 `MealCutscenes*.kt`(칸 그림 순서, 마지막 장면)를 읽는다. 컷신을 더하거나 그림을 바꾸면
목록을 다시 뽑아 함께 커밋한다. 업로드는 이 스크립트가 하지 않는다.
