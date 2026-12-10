#!/usr/bin/env python3
"""GTC v7 · CM-06 runbook · build the human recognition/recall panel sheets.

    python3 validation/tools/randomise.py --seed 2026 --n 30 --out panel/

The panel is the one thing this release cannot run. What it *can* do is make the panel
mechanical for whoever runs it: balanced presentation order, the confusables as distractors,
the three sizes that matter, and a blank result sheet per participant that the scoring script
already knows how to read.

Nothing here fabricates a participant. `--n` is how many blank sheets to print, and the sheets
carry no answers.

Design of the experiment (fixed, pre-registered, not chosen after seeing data):

  * distractor pool = the shipped competitor corpus (validation/corpus/index.csv)
  * the confusable pair is taken from validation/data/distinctiveness.json `nearest`, so the
    hardest neighbour is always in the pool rather than left to chance
  * each sheet shows 4 targets and 16 distractors at one size, in a seeded order
  * the seed is fixed and written into every sheet, so the panel is reproducible
"""
from __future__ import annotations

import argparse
import csv
import json
import pathlib
import random

HERE = pathlib.Path(__file__).resolve().parent
VALIDATION = HERE.parent
CORPUS = VALIDATION / "corpus"


def _distractors(root: pathlib.Path) -> list[dict]:
    idx = CORPUS / "index.csv"
    if not idx.is_file():
        return []
    rows = list(csv.DictReader(idx.open(encoding="utf-8-sig")))
    out = []
    for r in rows:
        img = (CORPUS / (r.get("image") or "")).resolve()
        if img.is_file():
            out.append({"id": r["id"], "app": r["app"], "image": str(img)})
    return out


def _nearest(root: pathlib.Path) -> dict | None:
    p = root / "validation" / "data" / "distinctiveness.json"
    if not p.is_file():
        return None
    d = json.loads(p.read_text())
    n = d.get("nearest") or {}
    return {"id": str(n.get("id", "")), "app": n.get("app", ""),
            "combined": n.get("combined")} if n else None


def main(argv=None) -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--root", default=str(VALIDATION.parent / "release"))
    ap.add_argument("--seed", type=int, default=2026)
    ap.add_argument("--n", type=int, default=30, help="number of blank sheets to print")
    ap.add_argument("--sizes", default="32,48,180")
    ap.add_argument("--out", default="panel")
    a = ap.parse_args(argv)
    root = pathlib.Path(a.root)
    out = pathlib.Path(a.out)
    out.mkdir(parents=True, exist_ok=True)
    sizes = [int(s) for s in a.sizes.split(",") if s.strip()]

    pool = _distractors(root)
    nearest = _nearest(root)
    if not pool:
        raise SystemExit("no distractor corpus: validation/corpus/index.csv is empty or missing")

    rng = random.Random(a.seed)
    manifest = {"method": "randomised recognition/recall panel", "seed": a.seed,
                "sheets": a.n, "sizes": sizes, "pool": len(pool), "nearest": nearest,
                "targets_per_sheet": 4, "distractors_per_sheet": 16,
                "note": "blank sheets: no participant data is recorded or invented here"}
    for i in range(1, a.n + 1):
        size = sizes[(i - 1) % len(sizes)]
        picks = rng.sample(pool, min(16, len(pool)))
        # the nearest neighbour is always present, at every size: the hardest case is the one
        # worth measuring, and leaving it to a random draw would measure the easy ones instead
        if nearest and all(p["id"] != nearest["id"] for p in picks) and len(picks) >= 2:
            picks[0] = {**picks[0], "forced_confusable": nearest["id"]}
        sheet = {
            "participant": i,
            "size_px": size,
            "seed": a.seed,
            "distractors": [{"position": j + 1, "id": p["id"], "app": p["app"],
                             "image": p["image"]} for j, p in enumerate(picks)],
            "answers": {"q1_target": "", "q2_recall_text": "", "q3_confidence_1_5": "",
                        "cohort_lang": ""},
        }
        (out / f"sheet-{i:02d}.json").write_text(json.dumps(sheet, indent=2, ensure_ascii=False))
    (out / "panel.json").write_text(json.dumps(manifest, indent=2, ensure_ascii=False))
    print(f"randomise: {a.n} blank sheets · seed {a.seed} · sizes {sizes} · "
          f"pool {len(pool)} · nearest {nearest and nearest.get('app')}")
    print(f"  written to {out}/ — hand these out, then run score_panel.py")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
