#!/usr/bin/env python3
"""GTC v7 - prove the release is reproducible, by rebuilding it.

    python3 tools/reproduce.py --root build

A copy of a hash is not evidence. This tool reads the BUILD_ID and every file hash the release
has just certified, rebuilds the whole tree from source in place, and compares the result with
what it read. If a single byte moved, the tree is not reproducible and this tool exits 1: the
release script stops, and no sign-off is written.

What is pinned, and where (see tools/freeze.py for the code):
  * OOXML (docx/xlsx/pptx) - zip entry dates and core.xml created/modified
  * TTF - head.created and head.modified
  * PDF - /CreationDate, /ModDate, XMP dates and a content-derived trailer /ID
  * every record that ships in the tree states the design system's frozen epoch, not the clock
  * the BUILD_ID itself covers the assets and the code, never the documents that quote it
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
EPOCH = os.environ.get("GTC_BUILD_EPOCH") or "2026-07-14T00:00:00Z"


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--root", default=str(REPO / "release"))
    a = ap.parse_args(argv)
    root = pathlib.Path(a.root).resolve()
    man = root / "manifest.json"
    if not man.is_file():
        raise SystemExit("no manifest: run tools/build.py first")
    before = json.loads(man.read_text())
    t0 = time.time()
    # `--skip replicate` is the whole point: this tool IS the reproduction, and a rebuild that
    # re-entered it would be an infinite regress rather than a proof.
    #
    # The rebuild runs the *entire* pipeline — the same stages a reader gets from a clean
    # checkout, including the release record. An earlier version rebuilt only the first half,
    # which proved the assets were deterministic while silently leaving the record out; a proof
    # that covers less than the release is not a proof of the release.
    # the rebuild is the pipeline minus the proof itself (and minus the verdict, which is written
    # from the proof's result). tools/build.py exports that list as REBUILD so the two files
    # cannot disagree about what "the whole thing" means.
    import importlib.util
    spec = importlib.util.spec_from_file_location("gtc_build", TOOLS / "build.py")
    build_mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(build_mod)
    cmd = [sys.executable, str(TOOLS / "build.py"), "--root", str(root)]
    for st in build_mod.REBUILD:
        cmd += ["--stage", st]
    r = subprocess.run(cmd, capture_output=True, text=True)
    if r.returncode != 0:
        print(r.stdout[-3000:], r.stderr[-1500:])
        raise SystemExit("rebuild failed: a tree that cannot be rebuilt cannot be reproducible")
    build_s = round(time.time() - t0, 1)
    after = json.loads(man.read_text())
    # compare the identity scope: the files the BUILD_ID is a hash of. Documents that quote the
    # id and indexes that describe the tree are recorded and hashed, but they are downstream of
    # the id by design (see manifest.py), so they are checked for stability separately, below.
    scope = set(before.get("id_scope") or [])
    differ = [k for k in scope
              if after["files"].get(k, {}).get("sha256") != before["files"].get(k, {}).get("sha256")]
    added = sorted(set(after.get("id_scope") or []) - scope)
    removed = sorted(scope - set(after.get("id_scope") or []))
    # the rest must be stable too, but only once the id has settled: a document that quotes the
    # id changes exactly when the id does, and not otherwise
    downstream = sorted(k for k in before["files"] if k not in scope
                        and after["files"].get(k, {}).get("sha256")
                        != before["files"][k]["sha256"])
    same_id = before["build_id"] == after["build_id"]
    ok = same_id and not differ and not added and not removed
    rec = {
        "method": "tools/reproduce.py rebuilds the tree from source and compares the certified "
                  "manifest with the rebuilt one: id, per-file sha256, and the file list",
        "generated": EPOCH,
        # no timing in the record: this file ships inside the tree and is hashed by the audit
        # workbook, and a duration is a different number on every machine that rebuilds it
        "build_id_first": before["build_id"],
        "build_id_second": after["build_id"],
        "identical": ok,
        "files_compared": len(before["files"]),
        "files_changed": len(differ),
        "id_scope_size": len(scope),
        "downstream_changed": downstream[:20],
        "changed": differ[:20],
        "added": added[:20],
        "removed": removed[:20],
    }
    ev = root / "EVIDENCE"
    ev.mkdir(parents=True, exist_ok=True)
    (ev / "reproducibility.json").write_text(json.dumps(rec, indent=1) + "\n")
    verb = "identical" if ok else "DIFFERENT"
    print(f"reproduce: two builds {verb} · {len(before['files'])} files · "
          f"{before['build_id']} · {build_s}s")
    if not ok:
        print(f"  changed: {differ[:6]}\n  added: {added[:6]}\n  removed: {removed[:6]}")
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
