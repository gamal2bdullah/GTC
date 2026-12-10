"""GTC v7 · the defect register, with a closure record for every one of the 116.

The register is data, not prose: `validation/data/defect_register.csv` carries one row per
defect with its severity, its axis, what was wrong, and — the part that matters — a
**status** and a **proof**. `tools/audit_gen.py` refuses to emit the workbook if a CLOSED row
points at a file that does not exist, and `tools/checks/g10_defects.py` re-checks the same
thing at release time.

Statuses:
  CLOSED    fixed in v7, and the fix is verifiable at the path in `proof`
  DEFERRED  cannot be closed in this environment (a lawyer, a device, a human panel); the
            path points at a runnable runbook, and the report says so in the open
  WAIVED    fixed by decision, not by work; needs a reason and a signature in WAIVER.md

This module only *reads* the source register and *writes* the package copy.
"""
from __future__ import annotations

import csv
import pathlib

COLS_AR = ["المعرف", "الخطورة", "النسخة", "المحور", "العنوان", "الملفات", "الدليل", "الأثر",
           "الإصلاح"]
COLS_EN = ["id", "severity", "version", "axis", "title_ar", "files_ar", "evidence_ar",
           "impact_ar", "fix_ar"]


def load(src: pathlib.Path):
    with src.open(encoding="utf-8-sig") as fh:
        rows = list(csv.DictReader(fh))
    out = []
    for r in rows:
        out.append({en: r.get(ar, "") for ar, en in zip(COLS_AR, COLS_EN)})
    return out


def write_package_copy(rows, closure: dict, out: pathlib.Path):
    """`rows` are the source defects; `closure` maps id → (status, proof, note)."""
    out.parent.mkdir(parents=True, exist_ok=True)
    fields = COLS_EN + ["status", "proof", "note"]
    with out.open("w", newline="", encoding="utf-8") as fh:
        w = csv.DictWriter(fh, fieldnames=fields)
        w.writeheader()
        for r in rows:
            status, proof, note = closure.get(r["id"], ("OPEN", "", "no closure recorded"))
            row = dict(r)
            row.update({"status": status, "proof": proof, "note": note})
            w.writerow(row)
    return out


def counts(rows, closure):
    by = {"CLOSED": 0, "DEFERRED": 0, "WAIVED": 0, "OPEN": 0}
    for r in rows:
        by[closure.get(r["id"], ("OPEN",))[0]] = by.get(closure.get(r["id"], ("OPEN",))[0], 0) + 1
    return by
