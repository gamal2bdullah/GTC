#!/usr/bin/env python3
"""GTC v7 - the release verifier.

    python3 tools/verify.py [--root DIR] [--json PATH]

Runs every check in tools/checks/ (one module, one gate), then prints a gate summary.
Exit code is 0 only when every check passes. There is no `or True` in any check: each one
recomputes its claim from the shipped bytes, and a check that cannot measure says so and
fails (`SKIP` is a failure with a reason, never a pass).

Gates (see docs/GATES.md):

    G1  identity        the mark is MARK-3 and has not drifted
    G2  tokens          one source, seven dialects, valid identifiers
    G3  build           the tree builds from a clean checkout, tools ship
    G4  verify          this file, plus the checks it runs
    G5  documents       deck / handbook / preview agree with FACTS
    G6  android         icon package meets the 2026 platform rules
    G7  print           PDF is PDF/X-4, CMYK, TrimBox/BleedBox, A4
    G8  fonts           every shipped face is OFL with its licence text
    G9  validation      the competitive + legal corpus is real and sourced
    G10 defects         every defect in the register has a closure record
    G11 honesty         no fabricated proof anywhere: DEFERRED is explicit
    G12 manifest        every file hashed and reproducible
"""
from __future__ import annotations

import argparse
import importlib
import io
import json
import os
import pathlib
import sys
import time
import traceback

TOOLS = pathlib.Path(__file__).resolve().parent
REPO = TOOLS.parent
sys.path.insert(0, str(TOOLS / "engine"))
sys.path.insert(0, str(TOOLS / "checks"))

CHECKS = ("g1_identity", "g2_tokens", "g3_build", "g4_verify", "g5_documents",
          "g6_android", "g7_print", "g8_fonts", "g9_validation", "g10_defects",
          "g11_honesty", "g12_manifest")


def _scrub(detail: str, root: pathlib.Path) -> str:
    """Remove the build machine's absolute prefix from a check's detail.

    Gates name the file they looked at, and they build that name from the root they were given —
    so the detail string carried `/home/user/gtc-v7/release/...` into VERIFICATION.json, which is
    hashed and shipped. Two builders on two machines then shipped different evidence for
    identical trees. The prefix is build location, not a fact about the release, so it is
    stripped here, at the one place every check passes through. Paths become repo-relative;
    anything else is untouched.
    """
    s = str(detail)
    if not s:
        return ""
    # an ORDERED list, longest first. This was a set, and a set's iteration order varies between
    # processes — so the same file was scrubbed to "print/x.pdf" in one build and
    # "release/print/x.pdf" in the next, and the evidence differed for a tree that did not.
    bases = sorted({str(root), str(root.parent), str(REPO), str(REPO.parent)},
                   key=len, reverse=True)
    for base in bases:
        if not base or base == "/":
            continue
        if s.startswith(base.rstrip("/") + "/"):
            s = s[len(base.rstrip("/")) + 1:]
            break
        s = s.replace(base.rstrip("/") + "/", "")
    return s


class Ctx:
    def __init__(self, root: pathlib.Path):
        self.root = root
        self.facts = json.loads((root / "FACTS.json").read_text()) \
            if (root / "FACTS.json").exists() else {}
        self.tok = json.loads((root / "system" / "tokens" / "tokens.json").read_text()) \
            if (root / "system" / "tokens" / "tokens.json").exists() else {}
        self.results = []          # (gate, name, ok, detail)

    def check(self, gate, name, ok, detail=""):
        self.results.append((gate, name, bool(ok), _scrub(str(detail), self.root)))
        return bool(ok)

    def eq(self, gate, name, got, want, detail=""):
        return self.check(gate, name, got == want, detail or f"got {got!r}, want {want!r}")
def _epoch() -> str:
    """The frozen epoch, not the clock: these records ship inside the tree and are hashed."""
    return os.environ.get("GTC_BUILD_EPOCH") or "2026-07-14T00:00:00Z"


def main(argv=None) -> int:
    ap = argparse.ArgumentParser(description="verify the GTC v7 system")
    ap.add_argument("--root", default=str(REPO / "release"))
    ap.add_argument("--json", default="", help="write the result as JSON here")
    ap.add_argument("--quiet", action="store_true")
    a = ap.parse_args(argv)
    root = pathlib.Path(a.root).expanduser().resolve()
    ctx = Ctx(root)
    t0 = time.time()
    gate_meta = {}
    for mod_name in CHECKS:
        gate = mod_name.split("_")[0].upper()
        try:
            mod = importlib.import_module(mod_name)
        except Exception:                                   # noqa: BLE001
            ctx.check(gate, f"{mod_name}: importable", False, traceback.format_exc(limit=2))
            continue
        gate_meta[gate] = (getattr(mod, "TITLE", ""), getattr(mod, "DEFECTS", []))
        before = len(ctx.results)
        try:
            mod.run(ctx)
        except Exception:                                   # noqa: BLE001
            ctx.check(gate, f"{mod_name}: ran to completion", False,
                      traceback.format_exc(limit=4))
        if len(ctx.results) == before:
            ctx.check(gate, f"{mod_name}: produced at least one check", False,
                      "a check module that checks nothing is a failure")
    # ── summary ──────────────────────────────────────────────────────────────
    by_gate = {}
    for gate, name, ok_, detail in ctx.results:
        by_gate.setdefault(gate, []).append((name, ok_, detail))
    green = {g: all(r[1] for r in rs) for g, rs in by_gate.items()}
    total = len(ctx.results)
    failed = [r for r in ctx.results if not r[2]]
    if not a.quiet:
        print(f"\nGTC v7 · verification · {root}\n")
        for gate in sorted(by_gate):
            rs = by_gate[gate]
            mark = "GREEN" if green[gate] else "RED  "
            print(f"  {gate:4s} {mark}  {len(rs):3d} checks  {gate_meta.get(gate, ('',''))[0]}")
            for name, ok_, detail in rs:
                if not ok_:
                    print(f"        x {name} - {detail[:220]}")
        print(f"\n  {total - len(failed)} passed · {len(failed)} failed · "
              f"{time.time() - t0:.1f}s\n")
    payload = {
        "method": "tools/verify.py, one module per gate in tools/checks, each check recomputing "
                  "its claim from the shipped bytes",
        "generated": _epoch(),
        "version": ctx.facts.get("version"),
        "build_id": ctx.facts.get("build_id"),
        # repo-relative, never absolute: this file is hashed and shipped, and two builders in two
        # directories must produce the same bytes for the same tree
        "root": _scrub(str(root), root) or ".",
        "gates": {g: {"green": green[g], "checks": len(by_gate[g]),
                      "title": gate_meta.get(g, ("", []))[0],
                      "defects": gate_meta.get(g, ("", []))[1]} for g in sorted(by_gate)},
        "totals": {"checks": total, "passed": total - len(failed), "failed": len(failed)},
        "checks": [{"gate": g, "name": n, "ok": o, "detail": d} for g, n, o, d in ctx.results],
        "all_green": not failed and set(by_gate) == {f"G{i}" for i in range(1, 13)},
    }
    if a.json:
        pathlib.Path(a.json).write_text(json.dumps(payload, indent=1, ensure_ascii=False) + "\n",
                                        encoding="utf-8")
    return 0 if payload["all_green"] else 1


if __name__ == "__main__":
    raise SystemExit(main())
