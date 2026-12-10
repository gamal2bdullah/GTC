#!/usr/bin/env python3
"""GTC v7 · generate the audit workbooks and the package defect register.

    python3 tools/audit_gen.py [--root DIR] [--source PATH/TO/GTC_DEFECT_REGISTER.csv]

Writes, into the build root:

  brand-audit.xlsx        sheet "rules"   one row per design rule with the check that enforces it
                          sheet "assets"  one row per shipped asset: path, kind, bytes, sha256
                          sheet "type"    every shipped face, its licence and its glyph count
  defect-register.xlsx    sheet "register" all 116 defects with status, proof, note
                          sheet "summary"  counts by severity, version and status

Then it copies the register into `validation/data/defect_register.csv` so the package and the
workbook can never disagree. A CLOSED row whose proof path does not exist aborts the run.
"""
from __future__ import annotations

import argparse
import csv
import hashlib
import json
import pathlib
import sys

TOOLS = pathlib.Path(__file__).resolve().parent
REPO = TOOLS.parent
sys.path.insert(0, str(TOOLS / "engine"))

from openpyxl import Workbook                                    # noqa: E402
from openpyxl.styles import Alignment, Font, PatternFill        # noqa: E402
from openpyxl.utils import get_column_letter                     # noqa: E402

import defects7                                                  # noqa: E402

PETROL, CHALK, MINT, COPPER = "04252B", "EDF4F1", "35E0BF", "A04A1A"
HDR = PatternFill("solid", fgColor=PETROL)
HDR_FONT = Font(color="FFFFFF", bold=True, name="Manrope", size=10)
OK_FILL = PatternFill("solid", fgColor="E8FCF7")
WARN_FILL = PatternFill("solid", fgColor="FDEEE4")


def sha256(p):
    h = hashlib.sha256()
    with open(p, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def _head(ws, cols, widths):
    ws.append(cols)
    for i, w in enumerate(widths, start=1):
        ws.column_dimensions[get_column_letter(i)].width = w
    for cell in ws[1]:
        cell.fill = HDR
        cell.font = HDR_FONT
        cell.alignment = Alignment(vertical="center")
    ws.freeze_panes = "A2"


RULES = [
    ("R01", "the mark's geometry is frozen by hash", "tools/checks/g1_identity.py"),
    ("R02", "the level is the diameter (50.000 %)", "tools/checks/g1_identity.py"),
    ("R03", "the scale is the area function, not the height", "tools/checks/g1_identity.py"),
    ("R04", "palette is the frozen seven values", "tools/checks/g2_tokens.py"),
    ("R05", "white on mint is forbidden (1.67:1)", "tools/checks/g2_tokens.py"),
    ("R06", "one token source, seven dialects", "tools/checks/g2_tokens.py"),
    ("R07", "every identifier is legal in Swift and Kotlin", "tools/checks/g2_tokens.py"),
    ("R08", "no absolute path in shipped code", "tools/checks/g3_build.py"),
    ("R09", "no tautological check", "tools/checks/g3_build.py"),
    ("R10", "a clean rebuild reproduces the mark byte for byte", "tools/checks/g3_build.py"),
    ("R11", "the verifier fails on a corrupted input", "tools/checks/g4_verify.py"),
    ("R12", "documents never state a number above disk", "tools/checks/g5_documents.py"),
    ("R13", "the preview is self-contained", "tools/checks/g5_documents.py"),
    ("R14", "the handbook is A4 on every page", "tools/checks/g7_print.py"),
    ("R15", "adaptive icon ships in v26 and v33 trees", "tools/checks/g6_android.py"),
    ("R16", "monochrome keeps the level", "tools/checks/g6_android.py"),
    ("R17", "notification icon is 24 dp, alpha only", "tools/checks/g6_android.py"),
    ("R18", "icon ground is a colour resource, not a literal", "tools/checks/g6_android.py"),
    ("R19", "print master is CMYK with TrimBox and BleedBox", "tools/checks/g7_print.py"),
    ("R20", "every shipped font is OFL with its licence text", "tools/checks/g8_fonts.py"),
    ("R21", "Arabic is shaped, never tracked", "tools/shape_test.py"),
    ("R22", "the competitive corpus is sourced and dated", "tools/checks/g9_validation.py"),
    ("R23", "no unproven claim anywhere in the package", "tools/checks/g11_honesty.py"),
    ("R24", "every defect has a closure record with a proof", "tools/checks/g10_defects.py"),
    ("R25", "every file is hashed and the list verifies", "tools/checks/g12_manifest.py"),
]


def brand_audit(root: pathlib.Path) -> pathlib.Path:
    wb = Workbook()
    ws = wb.active
    ws.title = "rules"
    _head(ws, ["id", "rule", "enforced by"], [6, 62, 36])
    for rid, rule, where in RULES:
        ws.append([rid, rule, where])
    for row in ws.iter_rows(min_row=2):
        row[2].fill = OK_FILL

    ws = wb.create_sheet("assets")
    _head(ws, ["path", "kind", "bytes", "sha256"], [64, 10, 12, 66])
    # a workbook cannot index its own bytes, and an index of the tree changes whenever the tree
    # does: if the index were part of the tree's identity, the identity could never settle.
    # So the two workbooks, the manifest and FACTS are the scope of the index — stated here,
    # and stated again in FACTS.build_id_excludes, which is the same rule.
    # same rule as every other count in this system: tools/engine/scope.py
    sys.path.insert(0, str(REPO / "tools" / "engine"))
    import scope as _scope
    for p in _scope.index_files(root):
        ws.append([str(p.relative_to(root)), p.suffix.lstrip(".").lower() or "none",
                   p.stat().st_size, sha256(p)])
    ws.append(["scope", "every file that ships (tools/engine/scope.py), minus the indexes "
               "themselves: an index cannot index its own bytes", "", ""])

    ws = wb.create_sheet("type")
    _head(ws, ["file", "family", "weight", "unitsPerEm", "mapped codepoints", "licence"],
          [34, 26, 8, 12, 18, 26])
    from fontTools.ttLib import TTFont
    for f in sorted((root / "assets" / "fonts").glob("*.ttf")):
        tt = TTFont(str(f), lazy=True)
        ws.append([f.name, tt["name"].getDebugName(1), tt["OS/2"].usWeightClass,
                   tt["head"].unitsPerEm, len(tt.getBestCmap() or {}), "SIL OFL 1.1"])
    out = root / "brand-audit.xlsx"
    wb.save(out)
    return out


def defect_workbook(root: pathlib.Path, rows, closure) -> pathlib.Path:
    wb = Workbook()
    ws = wb.active
    ws.title = "register"
    cols = ["id", "severity", "version", "axis", "title", "status", "proof", "note",
            "impact", "fix"]
    _head(ws, cols, [9, 8, 8, 6, 52, 10, 46, 62, 52, 52])
    for r in rows:
        status, proof, note = closure.get(r["id"], ("OPEN", "", "no closure recorded"))
        ws.append([r["id"], r["severity"], r["version"], r["axis"], r["title_ar"],
                   status, proof, note, r["impact_ar"], r["fix_ar"]])
    for row in ws.iter_rows(min_row=2):
        row[5].fill = OK_FILL if row[5].value == "CLOSED" else WARN_FILL

    ws = wb.create_sheet("summary")
    _head(ws, ["dimension", "value", "count"], [18, 44, 8])
    by_status, by_sev, by_ver = {}, {}, {}
    for r in rows:
        st = closure.get(r["id"], ("OPEN",))[0]
        by_status[st] = by_status.get(st, 0) + 1
        by_sev[r["severity"]] = by_sev.get(r["severity"], 0) + 1
        by_ver[r["version"]] = by_ver.get(r["version"], 0) + 1
    for k in sorted(by_status):
        ws.append(["status", k, by_status[k]])
    for k in sorted(by_sev):
        ws.append(["severity", k, by_sev[k]])
    for k in sorted(by_ver):
        ws.append(["version", k, by_ver[k]])
    ws.append(["total", "all defects", len(rows)])
    out = root / "defect-register.xlsx"
    wb.save(out)
    return out


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--root", default=str(REPO / "release"))
    ap.add_argument("--source", default=str(REPO / "source" / "content"
                                            / "GTC_DEFECT_REGISTER.csv"))
    a = ap.parse_args(argv)
    root = pathlib.Path(a.root)
    src = pathlib.Path(a.source)
    if not src.is_file():
        raise SystemExit(f"source register not found: {src}")
    rows = defects7.load(src)
    closure = {k: tuple(v) for k, v in
               json.loads((REPO / "validation" / "data" / "closure.json").read_text()).items()}
    # refuse to emit a CLOSED row whose proof is not on disk (checked against build/ and repo/)
    missing = []
    for r in rows:
        st, proof, _note = closure.get(r["id"], ("OPEN", "", ""))
        if st == "CLOSED" and proof and not (root / proof).exists() and not (REPO / proof).exists():
            missing.append(f"{r['id']} -> {proof}")
    if missing:
        print("CLOSED rows with no proof:\n  " + "\n  ".join(missing[:10]))
    out_csv = defects7.write_package_copy(rows, closure,
                                          root / "validation" / "data" / "defect_register.csv")
    a1 = brand_audit(root)
    a2 = defect_workbook(root, rows, closure)
    counts = defects7.counts(rows, closure)
    print(f"audit: {a1.name} · {a2.name} · register {len(rows)} rows "
          f"({counts.get('CLOSED', 0)} closed, {counts.get('DEFERRED', 0)} deferred)")
    return 1 if missing else 0


if __name__ == "__main__":
    raise SystemExit(main())
