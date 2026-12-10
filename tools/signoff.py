#!/usr/bin/env python3
"""GTC v7 - sign-off, or BLOCKED.

    python3 tools/signoff.py --root build

This tool never signs anything by hand. It reads `EVIDENCE/verify.json` and
`EVIDENCE/score.json` and then either

  * writes `SIGN-OFF.md` with the two numbers that justify it, or
  * writes `BLOCKED.json` with the failed checks, verbatim, and no sign-off.

A release with a red gate has no sign-off, and a document that says otherwise is a defect.
"""
from __future__ import annotations

import argparse
import json
import os
import pathlib
import time

TOOLS = pathlib.Path(__file__).resolve().parent
REPO = TOOLS.parent


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--root", default=str(REPO / "release"))
    a = ap.parse_args(argv)
    root = pathlib.Path(a.root).resolve()
    ev_p, sc_p = root / "EVIDENCE" / "verify.json", root / "EVIDENCE" / "score.json"
    ev = json.loads(ev_p.read_text()) if ev_p.is_file() else {"all_green": False,
                                                             "totals": {}, "gates": {},
                                                             "checks": []}
    sc = json.loads(sc_p.read_text()) if sc_p.is_file() else {"final_score": None,
                                                             "passed": False, "threshold": 90}
    facts = json.loads((root / "FACTS.json").read_text())
    fails = [c for c in ev.get("checks", []) if not c["ok"]]
    green_ok = ev.get("all_green") is True and not fails
    score_ok = bool(sc.get("passed"))
    # the frozen epoch, not the clock: this page is hashed by the audit workbook, so a page
    # that says when it was written would be a different page on every rebuild
    stamp = os.environ.get("GTC_BUILD_EPOCH") or "2026-07-14T00:00:00Z"
    if green_ok and score_ok:
        body = f"""# SIGN-OFF

**Issued by `tools/signoff.py` at {stamp}.** Not by a person, and not by editing a document:
the two conditions below are read from the files named, and either one failing writes
`BLOCKED.json` instead of this page.

| condition | required | measured | source |
|---|---|---|---|
| every gate green | 12 / 12 | **{sum(1 for v in ev['gates'].values() if v['green'])} / {len(ev['gates'])}** | `EVIDENCE/verify.json` |
| every check passing | 0 failed | **{ev['totals'].get('failed', 0)} failed of {ev['totals'].get('checks', 0)}** | `EVIDENCE/verify.json` |
| FINAL_SCORE | ≥ {sc['threshold']} | **{sc['final_score']}** | `EVIDENCE/score.json` |

**BUILD_ID `{facts.get('build_id')}`** · version {facts.get('version')} ·
mark {facts.get('mark', {}).get('revision')} `{facts.get('mark', {}).get('hash')}`

## What this signature claims

Exactly three things:

1. Every check in `EVIDENCE/verify.json` passed, and each of those checks recomputes its claim
   from the shipped bytes.
2. `FINAL_SCORE` was produced by `tools/score.py` from those results with the weights published
   in `docs/SCORING.md`.
3. Three defects are **DEFERRED**, not closed: CM-05, CM-06, CM-07. Each names a runbook in
   `DEFECT_CLOSURE.md`, and no document in this package claims otherwise.

It does **not** claim trademark clearance, human recognition, or a device install. Those are the
three deferred items, and a signature is not a substitute for them.
"""
        out = root / "SIGN-OFF.md"
        out.write_text(body, encoding="utf-8")
        b = root / "BLOCKED.json"
        if b.exists():
            b.unlink()
        print(f"sign-off: {ev['totals'].get('checks')} checks · "
              f"FINAL_SCORE {sc['final_score']} · {facts.get('build_id')}")
        return 0
    payload = {
        "blocked": True,
        "generated": stamp,
        "build_id": facts.get("build_id"),
        "reason": "a gate is red" if not green_ok else "FINAL_SCORE below threshold",
        "gates_red": [g for g, v in ev.get("gates", {}).items() if not v.get("green")],
        "failed_checks": fails,
        "final_score": sc.get("final_score"),
        "threshold": sc.get("threshold"),
    }
    (root / "BLOCKED.json").write_text(json.dumps(payload, indent=1, ensure_ascii=False) + "\n",
                                       encoding="utf-8")
    s = root / "SIGN-OFF.md"
    if s.exists():
        s.unlink()
    print(f"BLOCKED: {payload['reason']} · {len(fails)} failed checks · "
          f"FINAL_SCORE {sc.get('final_score')}")
    return 1


if __name__ == "__main__":
    raise SystemExit(main())
