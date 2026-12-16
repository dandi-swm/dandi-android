#!/usr/bin/env python3
"""식사 컷신 그림을 CDN 경로 규칙(cutscenes/{id}/panel_{n}.webp, final.webp)으로 뽑는다.

앱은 CDN에서 컷신을 내려받지 않는다. 서버(그리고 나중의 웹 공유)가 같은 숫자 id로 그림을 찾을 수 있게
앱 리소스를 그 구조로 복사만 한다. 업로드는 하지 않는다.

읽는 곳(코드가 정답):
- MealCutscene.kt: 컷신 이름과 서버 숫자 id(`Tiyot(1)`).
- MealCutscenes*.kt: 컷신 이름 → 재생 정의(`CutsceneSpec`)의 칸 그림(재생 순서)과 마지막 장면(finale).
- res/drawable-xxhdpi: 가장 큰 밀도의 WebP를 그대로 쓴다(다시 인코딩하지 않는다).

쓰기:
  python3 tools/cutscene-assets/export_cutscene_cdn.py --out build/cutscene-cdn   # 파일 복사 + 목록
  python3 tools/cutscene-assets/export_cutscene_cdn.py --list                     # 목록만 출력(markdown)
"""
import argparse
import re
import shutil
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT / "meal/presentation/src/main/java/com/dandi/nyummy/meal/presentation"
RES = ROOT / "meal/presentation/src/main/res/drawable-xxhdpi"


def read_ids():
    text = (SRC / "MealCutscene.kt").read_text()
    body = text[text.index("enum class MealCutscene(") :]
    body = body[: body.index("\n    ;\n")]
    return {name: int(i) for name, i in re.findall(r"^    ([A-Z]\w+)\((\d+)\),?$", body, re.M)}


def spec_blocks(text):
    """`val 이름 = 무엇(` 로 시작하는 정의마다 괄호를 맞춰 본문을 돌려준다(CutsceneSpec, fourRowCutscene 모두)."""
    for match in re.finditer(r"^(?:private |internal )?val (\w+) = \w+\(", text, re.M):
        depth, i = 1, match.end()
        while depth:
            depth += {"(": 1, ")": -1}.get(text[i], 0)
            i += 1
        yield match.group(1), text[match.end() : i - 1]


def read_specs():
    """재생 정의마다 (칸 그림들(재생 순서), 마지막 장면). 칸은 정의에 적힌 순서가 재생 순서다."""
    files = sorted((SRC / "component/ceremony").glob("MealCutscenes*.kt"))
    text = "\n".join(f.read_text() for f in files)
    mapping = dict(re.findall(r"MealCutscene\.(\w+) -> (\w+)", text))
    specs = {}
    for name, body in spec_blocks(text):
        cut = re.search(r"\bfinale(?:Image)? = ", body)
        if not cut:
            continue
        panels = re.findall(r"R\.drawable\.(\w+)", body[: cut.start()])
        finale = re.search(r"R\.drawable\.(\w+)", body[cut.end() :])
        specs[name] = (panels, finale.group(1) if finale else None)
    return mapping, specs


def plan():
    ids = read_ids()
    mapping, specs = read_specs()
    rows, problems = [], []
    for name, cutscene_id in sorted(ids.items(), key=lambda kv: kv[1]):
        spec = specs.get(mapping.get(name, ""))
        if spec is None or not spec[0] or spec[1] is None:
            problems.append(f"{name}({cutscene_id}): 재생 정의에서 칸 그림이나 마지막 장면을 찾지 못함")
            continue
        panels, finale = spec
        files = [(f"panel_{n}.webp", image) for n, image in enumerate(panels, 1)] + [("final.webp", finale)]
        for _, image in files:
            if not (RES / f"{image}.webp").exists():
                problems.append(f"{name}({cutscene_id}): {RES.name}/{image}.webp 없음")
        rows.append((cutscene_id, name, files))
    return rows, problems


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--out", type=Path, help="뽑을 폴더. 그 아래 cutscenes/{id}/ 를 만든다")
    parser.add_argument("--list", action="store_true", help="파일 목록만 markdown으로 출력")
    args = parser.parse_args()
    rows, problems = plan()
    if problems:
        print("\n".join(problems), file=sys.stderr)
        return 1
    lines = ["| id | 컷신 | CDN 파일 ← 앱 리소스 |", "|---|---|---|"]
    for cutscene_id, name, files in rows:
        cell = "<br>".join(f"`{target}` ← `{image}`" for target, image in files)
        lines.append(f"| {cutscene_id} | {name} | {cell} |")
    listing = "\n".join(lines) + "\n"
    if args.list or not args.out:
        sys.stdout.write(listing)
    if args.out:
        for cutscene_id, _, files in rows:
            folder = args.out / "cutscenes" / str(cutscene_id)
            folder.mkdir(parents=True, exist_ok=True)
            for target, image in files:
                shutil.copyfile(RES / f"{image}.webp", folder / target)
        (args.out / "cutscene-files.md").write_text(listing)
        print(f"{len(rows)}편, {sum(len(f) for _, _, f in rows)}개 파일 → {args.out / 'cutscenes'}", file=sys.stderr)
    return 0


if __name__ == "__main__":
    sys.exit(main())
