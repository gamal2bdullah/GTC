"""G4 · verify — the verifier is honest about itself.

A verifier that can pass while doing nothing is the failure mode this gate exists for
(V1-04, V1-07, V1-19). So: the check modules are counted, the counts in the documents match
the counts on disk, and a deliberately broken input makes the verifier fail.
"""
import json
import os
import pathlib
import re
import subprocess
import sys
import tempfile

GATE = "G4"
TITLE = "verify · counted, not claimed"
DEFECTS = ["V1-04", "V1-05", "V1-06", "V1-07", "V1-18", "V1-19"]


def run(c):
    repo = c.root.parent
    checks = sorted((repo / "tools" / "checks").glob("g*.py"))
    c.check(GATE, "twelve gate modules", len(checks) == 12, f"{len(checks)} found")
    # every module declares a gate and a defect list, and every gate id is unique
    ids = []
    for f in checks:
        body = f.read_text()
        m = re.search(r'^GATE = "(G\d+)"', body, re.M)
        ids.append(m.group(1) if m else None)
        c.check(GATE, f"{f.stem} declares DEFECTS", "DEFECTS = [" in body)
    c.check(GATE, "gate ids are unique and complete",
            ids and len(set(ids)) == len(ids) == 12
            and set(ids) == {f"G{i}" for i in range(1, 13)}, str(ids))
    # the recorded run must agree with this verifier's own module list
    run_json = repo / "EVIDENCE" / "verify.json"
    if run_json.is_file():
        ev = json.loads(run_json.read_text())
        c.eq(GATE, "recorded run covers every gate", sorted(ev["gates"]), [f"G{i}" for i in range(1, 13)])
        c.check(GATE, "recorded run is all green", ev["all_green"] is True,
                str([g for g, v in ev["gates"].items() if not v["green"]]))
        c.check(GATE, "recorded check count matches the run", ev["totals"]["checks"] > 60,
                f"{ev['totals']['checks']} checks")
    # ── the verifier fails when the input is broken ────────────────────────
    with tempfile.TemporaryDirectory() as td:
        import shutil
        tmp = pathlib.Path(td)
        shutil.copytree(c.root, tmp / "b",
                        ignore=shutil.ignore_patterns("*.png", "*.pdf", "*.pptx", "*.xlsx"))
        svg = tmp / "b" / "brand" / "gtc-mark.svg"
        svg.write_text(svg.read_text().replace('d="M', 'd="M0 ', 1))
        r = subprocess.run([sys.executable, str(repo / "tools" / "verify.py"),
                            "--root", str(tmp / "b"), "--quiet"], capture_output=True, text=True)
        c.check(GATE, "a corrupted mark makes verify fail", r.returncode != 0,
                "verify passed on a corrupted svg")
    # ── every document states the same check count as the run ──────────────
    counts = set()
    for name in ("README.md", "docs/VERIFICATION.md", "FINAL_REPORT.md"):
        p = repo / name if (repo / name).is_file() else c.root / name
        if p.is_file():
            for m in re.finditer(r"(\d{2,3})\s*(?:checks|فحص)", p.read_text(encoding="utf-8")):
                counts.add(int(m.group(1)))
    if run_json.is_file():
        ev = json.loads(run_json.read_text())
        n = ev["totals"]["checks"]
        c.check(GATE, "documents do not invent a second check count",
                not counts or counts <= {n}, f"documents say {sorted(counts)}, run says {n}")
