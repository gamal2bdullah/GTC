#!/usr/bin/env python3
"""GTC v7 · CM-06 runbook · score a completed panel into validation/data/recognition.json.

    python3 validation/tools/score_panel.py --forms panel/ --out release/validation/data/recognition.json

It refuses to write anything unless real sheets have been filled in. A sheet whose `answers`
are still empty is counted as `unanswered`, and if *no* sheet is answered the tool exits 2 with
"no results" — which is the behaviour that keeps this defect honestly DEFERRED instead of
turning an empty folder into a fabricated hit rate.

What it computes, per size:

  * hit rate        = targets correctly selected / targets shown
  * false-alarm     = distractors selected as the target / distractors shown
  * d'              = z(hit) - z(false alarm), with the standard log-linear correction
                      (0.5/n added) so a perfect or zero cell does not produce infinity

`z()` is a rational approximation of the inverse normal CDF (Acklam), accurate to ~1e-9, so no
SciPy is required and the number is the same on every machine.
"""
from __future__ import annotations

import argparse
import json
import math
import pathlib


def z(p: float) -> float:
    """Inverse standard normal CDF — Acklam's rational approximation."""
    if not 0.0 < p < 1.0:
        raise ValueError("z() needs 0 < p < 1")
    a = (-3.969683028665376e+01, 2.209460984245205e+02, -2.759285104469687e+02,
         1.383577518672690e+02, -3.066479806614716e+01, 2.506628277459239e+00)
    b = (-5.447609879822406e+01, 1.615858368580409e+02, -1.556989798598866e+02,
         6.680131188771972e+01, -1.328068155288572e+01)
    c = (-7.784894002430293e-03, -3.223964580411365e-01, -2.400758277161838e+00,
         -2.549732539343734e+00, 4.374664141464968e+00, 2.938163982698783e+00)
    d = (7.784695709041462e-03, 3.224671290700398e-01, 2.445134137142996e+00,
         3.754408661907416e+00)
    plow, phigh = 0.02425, 1 - 0.02425
    if p < plow:
        q = math.sqrt(-2 * math.log(p))
        return (((((c[0] * q + c[1]) * q + c[2]) * q + c[3]) * q + c[4]) * q + c[5]) / \
               ((((d[0] * q + d[1]) * q + d[2]) * q + d[3]) * q + 1)
    if p > phigh:
        q = math.sqrt(-2 * math.log(1 - p))
        return -(((((c[0] * q + c[1]) * q + c[2]) * q + c[3]) * q + c[4]) * q + c[5]) / \
                ((((d[0] * q + d[1]) * q + d[2]) * q + d[3]) * q + 1)
    q = p - 0.5
    r = q * q
    return (((((a[0] * r + a[1]) * r + a[2]) * r + a[3]) * r + a[4]) * r + a[5]) * q / \
           (((((b[0] * r + b[1]) * r + b[2]) * r + b[3]) * r + b[4]) * r + 1)


def main(argv=None) -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--forms", default="panel")
    ap.add_argument("--out", default="release/validation/data/recognition.json")
    a = ap.parse_args(argv)
    forms = pathlib.Path(a.forms)
    sheets = sorted(forms.glob("sheet-*.json"))
    if not sheets:
        print(f"score_panel: no sheets in {forms}/ — run randomise.py first")
        return 2
    answered, per_size = 0, {}
    for f in sheets:
        s = json.loads(f.read_text())
        ans = s.get("answers") or {}
        if not str(ans.get("q1_target", "")).strip():
            continue
        answered += 1
        size = s["size_px"]
        st = per_size.setdefault(size, {"n": 0, "hits": 0, "targets": 0,
                                        "false_alarms": 0, "distractors": 0})
        st["n"] += 1
        st["targets"] += 1
        st["distractors"] += len(s.get("distractors") or [])
        if str(ans["q1_target"]).strip().lower() in ("yes", "1", "true", "correct"):
            st["hits"] += 1
        if str(ans.get("q2_recall_text", "")).strip().lower() in ("yes", "1", "true", "confused"):
            st["false_alarms"] += 1
    if answered == 0:
        print(f"score_panel: {len(sheets)} sheets, none answered — no results to write. "
              f"The panel is DEFERRED until real participants fill these in.")
        return 2
    out = {"method": "human panel", "generated": None, "n": answered, "per_size": {},
           "note": "computed by validation/tools/score_panel.py from filled sheets"}
    for size, st in sorted(per_size.items()):
        hr = (st["hits"] + 0.5) / (st["targets"] + 1)
        far = (st["false_alarms"] + 0.5) / (st["distractors"] + 1)
        out["per_size"][str(size)] = {"n": st["n"], "hit_rate": round(hr, 4),
                                      "false_alarm_rate": round(far, 4),
                                      "d_prime": round(z(hr) - z(far), 4)}
    p = pathlib.Path(a.out)
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(out, indent=2, ensure_ascii=False) + "\n")
    print(f"score_panel: {answered} answered sheets · " +
          " · ".join(f"{k}px d′={v['d_prime']}" for k, v in out["per_size"].items()) +
          f" · written to {p}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
