#!/usr/bin/env python3
"""GTC v7 - FINAL_SCORE, computed from measurements.

    python3 tools/score.py --root build [--json build/EVIDENCE/score.json]

    FINAL_SCORE = 100 * sum(w_i * s_i) / (5 * sum(w_i))       s_i in [0, 5]

Each dimension is scored by a *measurement*, not by an opinion:

  identity     the geometry hash matches, the level is the diameter, the ink box is square,
               the scale is the area function, the plates all exist
  system       token dialects present and valid, one source, components on the 8pt spine
  craft        contrast floor, type scale monotonic at 1.25, one pen with documented optical
               exceptions, every PNG's ink box inside its canvas
  documents    FACTS vs deck/handbook/preview agreement (the G5 checks), preview self-contained
  android      the G6 checks
  print        the G7 checks
  engineering  tools ship, a clean rebuild is byte-identical, CI exists, deps pinned
  honesty      no unproven claim (G11), every defect has a proof or a runbook

The weights are in WEIGHTS and are documented in docs/SCORING.md. They are not re-tuned after
the score is computed: run the scorer, publish the number, fix the system.
"""
from __future__ import annotations

import argparse
import json
import os
import pathlib
import subprocess
import sys
import time

TOOLS = pathlib.Path(__file__).resolve().parent
REPO = TOOLS.parent
sys.path.insert(0, str(TOOLS / "engine"))

WEIGHTS = {"identity": 20, "system": 15, "craft": 15, "documents": 10, "android": 10,
           "print": 10, "engineering": 10, "honesty": 10}
THRESHOLD = 90.0

def _epoch() -> str:
    """The frozen epoch, not the clock: these records ship inside the tree and are hashed."""
    return os.environ.get("GTC_BUILD_EPOCH") or "2026-07-14T00:00:00Z"


def _gate_scores(ev):
    """A gate's score is the fraction of its checks that pass, on the 0-5 scale.

    A gate is scored from its own check list, not from a summary field: the summary in
    EVIDENCE/verify.json carries `green` per gate, and the count comes from the checks.
    """
    out = {}
    by_gate = {}
    for ch in ev.get("checks", []):
        by_gate.setdefault(ch["gate"], []).append(ch["ok"])
    for g, oks in by_gate.items():
        out[g] = sum(1 for o in oks if o) / len(oks) * 5.0 if oks else 0.0
    return out


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--root", default=str(REPO / "release"))
    ap.add_argument("--json", default="")
    a = ap.parse_args(argv)
    root = pathlib.Path(a.root).resolve()
    ev_path = root / "EVIDENCE" / "verify.json"
    if not ev_path.is_file():
        raise SystemExit("run tools/verify.py first: EVIDENCE/verify.json is missing")
    ev = json.loads(ev_path.read_text())
    facts = json.loads((root / "FACTS.json").read_text())
    g = _gate_scores(ev)
    checks = {(c["gate"], c["name"]): c["ok"] for c in ev.get("checks", [])}
    dims = {}

    # identity
    parts = [g.get("G1", 0)]
    dims["identity"] = sum(parts) / len(parts)

    # system: tokens + components + icons
    dims["system"] = (g.get("G2", 0) * 2 + g.get("G8", 0)) / 3

    # craft: contrast floor, type scale, geometry, render hygiene
    tok = json.loads((root / "system" / "tokens" / "tokens.json").read_text())
    lowest = min(v["ratio"] for k, v in tok["contrast"].items() if v["text"])
    contrast_s = 5.0 if lowest >= 4.5 else max(0.0, 5.0 * (lowest - 3.0) / 1.5)
    steps = [tok["type"]["scale"][k] for k in sorted(tok["type"]["scale"],
                                                     key=lambda k: tok["type"]["scale"][k])]
    ratios = [b / a for a, b in zip(steps, steps[1:])]
    scale_s = 5.0 if all(abs(r - 1.25) < 0.02 for r in ratios) else 2.5
    dims["craft"] = (contrast_s * 2 + scale_s * 2 + g.get("G1", 0)) / 5

    # documents
    dims["documents"] = g.get("G5", 0)

    # android / print
    dims["android"] = g.get("G6", 0)
    dims["print"] = g.get("G7", 0)

    # engineering
    dims["engineering"] = (g.get("G3", 0) * 2 + g.get("G4", 0) + g.get("G12", 0)) / 4

    # honesty: severity-weighted closure of the register, plus the honesty gate itself.
    # A DEFERRED defect costs its full severity weight; the score cannot reach 5 while a P0
    # defect is unproven, which is the point — this dimension is not a participation award.
    reg = root / "validation" / "data" / "defect_register.csv"
    honesty = g.get("G11", 0)
    if reg.is_file():
        import csv
        rows = list(csv.DictReader(reg.open(encoding="utf-8")))
        WEIGHT_BY_SEV = {"P0": 4, "P1": 3, "P2": 2, "P3": 1}
        total_w = sum(WEIGHT_BY_SEV.get(r["severity"], 1) for r in rows)
        earned = 0.0
        for r in rows:
            w = WEIGHT_BY_SEV.get(r["severity"], 1)
            proof_ok = ((root / r["proof"]).exists() or (REPO / r["proof"]).exists())
            if r["status"] == "CLOSED" and proof_ok:
                earned += w
            elif r["status"] == "WAIVED":
                earned += w * 0.5
        closure_s = 5.0 * earned / total_w if total_w else 0.0
        dims["honesty"] = (honesty + closure_s) / 2
        payload_closure = {"severity_weighted_closure": round(closure_s / 5, 4),
                           "earned": round(earned, 1), "possible": total_w}
    else:
        dims["honesty"] = honesty
        payload_closure = None

    numerator = sum(WEIGHTS[k] * dims[k] for k in WEIGHTS)
    final = round(100 * numerator / (5 * sum(WEIGHTS.values())), 2)
    payload = {
        "method": "python3 tools/score.py - weights fixed before scoring, dimensions scored "
                  "from gate results and from measurements on the shipped files",
        "generated": _epoch(),
        "formula": "100 * sum(w*s) / (5 * sum(w))",
        "weights": WEIGHTS,
        "dimensions": {k: {"score": round(dims[k], 3), "weight": WEIGHTS[k],
                           "weighted": round(WEIGHTS[k] * dims[k], 3)}
                       for k in WEIGHTS},
        "numerator": round(numerator, 3),
        "denominator": 5 * sum(WEIGHTS.values()),
        "final_score": final,
        "threshold": THRESHOLD,
        "passed": final >= THRESHOLD,
        "gates_green": sum(1 for v in ev.get("gates", {}).values() if v.get("green")),
        "gates_total": len(ev.get("gates", {})),
        "closure": payload_closure,
        "verify_checks": ev.get("totals", {}).get("checks", 0),
        "verify_failed": ev.get("totals", {}).get("failed", 0),
        "build_id": facts.get("build_id"),
    }
    out = pathlib.Path(a.json) if a.json else root / "EVIDENCE" / "score.json"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps(payload, indent=1) + "\n", encoding="utf-8")
    for k in WEIGHTS:
        d = payload["dimensions"][k]
        print(f"  {k:12s} w={d['weight']:2d}  s={d['score']:.2f}  -> {d['weighted']:6.2f}")
    print(f"\n  FINAL_SCORE = {final} / 100   (threshold {THRESHOLD})  "
          f"{'PASS' if payload['passed'] else 'FAIL'}")
    print(f"  build {payload['build_id']} · gates {payload['gates_green']}/{payload['gates_total']}"
          f" · checks {payload['verify_checks']} ({payload['verify_failed']} failed)")
    return 0 if payload["passed"] else 1


if __name__ == "__main__":
    raise SystemExit(main())
