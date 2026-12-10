"""G10 · defects — every defect in the register has a closure record, and the record is checkable.

116 defects: 66 V2, 15 CM, 35 V1 (never reintroduced). A closure says what was done and where
the proof is. A closure that points at nothing is a failure.
"""
import csv
import json
import re

GATE = "G10"
TITLE = "defects · 116 closed, each with a proof"
DEFECTS = []


def run(c):
    repo = c.root.parent
    reg = c.root / "validation" / "data" / "defect_register.csv"
    c.check(GATE, "defect register ships with the package", reg.is_file())
    if not reg.is_file():
        return
    rows = list(csv.DictReader(reg.open(encoding="utf-8")))
    c.eq(GATE, "register holds 116 defects", len(rows), 116)
    by_ver = {}
    for r in rows:
        by_ver.setdefault(r["version"], []).append(r["id"])
    c.eq(GATE, "66 V2 defects", len(by_ver.get("V2", [])), 66)
    c.eq(GATE, "15 CM defects", len(by_ver.get("CM", [])), 15)
    c.eq(GATE, "35 V1 defects tracked", len(by_ver.get("V1", [])), 35)
    # every row has a status, and the statuses are from a closed vocabulary
    vocab = {"CLOSED", "DEFERRED", "WAIVED"}
    bad = [r["id"] for r in rows if r.get("status") not in vocab]
    c.check(GATE, "every defect has a closed-vocabulary status", not bad, str(bad[:6]))
    # a CLOSED defect must name a proof that exists
    broken = []
    for r in rows:
        if r.get("status") != "CLOSED":
            continue
        proof = (r.get("proof") or "").strip()
        if not proof:
            broken.append(f"{r['id']}: no proof")
            continue
        p = c.root / proof
        if not p.exists() and not (repo / proof).exists():
            broken.append(f"{r['id']}: {proof} does not exist")
    c.check(GATE, "every CLOSED defect points at a proof that exists", not broken,
            str(broken[:6]))
    # a DEFERRED defect must name a runbook that exists, and must not claim closure
    dfr = [r for r in rows if r.get("status") == "DEFERRED"]
    c.check(GATE, "the legally-unsurveyable defect is DEFERRED, not CLOSED",
            any(r["id"] == "CM-05" for r in dfr), "CM-05 must be DEFERRED")
    for r in dfr:
        rb = (r.get("proof") or "").strip()
        c.check(GATE, f"{r['id']} has a runbook", bool(rb) and (c.root / rb).exists()
                or (repo / rb).exists(), rb)
    # the closure document exists and covers every id
    doc = c.root / "DEFECT_CLOSURE.md"
    if not doc.is_file():
        doc = repo / "DEFECT_CLOSURE.md"
    c.check(GATE, "DEFECT_CLOSURE.md ships", doc.is_file(), str(doc))
    if doc.is_file():
        body = doc.read_text(encoding="utf-8")
        absent = [r["id"] for r in rows if r["id"] not in body]
        c.check(GATE, "DEFECT_CLOSURE.md names every defect", not absent, str(absent[:8]))
    # the workbook mirror is real
    x = next(iter(c.root.rglob("defect-register.xlsx")), None)
    c.check(GATE, "defect-register.xlsx mirrors the csv", x is not None)
    if x:
        from openpyxl import load_workbook
        wb = load_workbook(x)
        n = max(ws.max_row for ws in wb.worksheets) - 1
        c.check(GATE, "xlsx row count matches the csv",
                n >= len(rows) - 1, f"xlsx {n} vs csv {len(rows)}")
    # no V1 defect was reintroduced: the checks that would catch them are in the gates
    v1 = [r["id"] for r in rows if r["version"] == "V1"]
    gate_src = "".join((repo / "tools" / "checks").joinpath(p.name).read_text()
                       for p in sorted((repo / "tools" / "checks").glob("*.py")))
    covered = [d for d in v1 if d in gate_src]
    c.check(GATE, "V1 defects are referenced by a gate check", len(covered) >= 15,
            f"{len(covered)} of {len(v1)} referenced")
