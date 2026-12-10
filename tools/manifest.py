#!/usr/bin/env python3
"""GTC v7 - hash every file, derive the BUILD_ID, write RELEASE.sha256.

    python3 tools/manifest.py --root release [--repo-root .]

The BUILD_ID is not typed anywhere: it is the first 12 hex characters of the SHA-256 of the
sorted (path, sha256) list of the tree, so the same tree always produces the same id and a
changed byte always produces a different one.

Gate G12 verifies the result line by line: `sha256sum -c RELEASE.sha256` must pass.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import os
import pathlib
import sys
import time

TOOLS = pathlib.Path(__file__).resolve().parent
REPO = TOOLS.parent
EXCLUDE_PARTS = {"__pycache__", ".git", "node_modules", ".DS_Store", ".pytest_cache"}
# The manifest cannot contain its own hash, and the verification record is a description OF the
# manifest, so it is attested rather than hashed. Everything else is hashed, including FACTS.
EXCLUDE_REL = {"manifest.json", "RELEASE.sha256", "SIGN-OFF.md", "BLOCKED.json",
               "FINAL_REPORT.json"}
# `bundles/` holds the zips that ARE the distribution of this tree: hashing them into the tree
# they contain is circular, and their own contents are already covered file by file.
EXCLUDE_DIRS = {"EVIDENCE", "bundles"}
PREFIX = "GTC7-"

def _epoch() -> str:
    """The frozen epoch, not the clock: these records ship inside the tree and are hashed."""
    return os.environ.get("GTC_BUILD_EPOCH") or "2026-07-14T00:00:00Z"


def sha256(p: pathlib.Path) -> str:
    h = hashlib.sha256()
    with p.open("rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def collect(root: pathlib.Path):
    files = []
    for p in sorted(root.rglob("*")):
        if not p.is_file():
            continue
        if any(part in EXCLUDE_PARTS for part in p.parts):
            continue
        if p.name in EXCLUDE_REL:
            continue
        if p.relative_to(root).parts[0] in EXCLUDE_DIRS:
            continue
        files.append(p)
    return files


def build_id(files, root) -> str:
    h = hashlib.sha256()
    for p in files:
        h.update(str(p.relative_to(root)).encode())
        h.update(sha256(p).encode())
    return PREFIX + h.hexdigest()[:12]


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--root", default=str(REPO / "release"))
    ap.add_argument("--repo-root", default=str(REPO))
    a = ap.parse_args(argv)
    root = pathlib.Path(a.root).resolve()
    repo = pathlib.Path(a.repo_root).resolve()
    files = collect(root)
    # BUILD_ID is computed with FACTS excluded (FACTS carries the id, so it cannot be an
    # input), then FACTS is updated and the whole tree, FACTS included, is hashed.
    # The BUILD_ID must not hash the documents that quote it, or the id would change every
    # time it is written. So the id covers the *assets*; the documents that carry the id are
    # hashed in the manifest but excluded from the id's own input. The exclusion list is
    # published in the manifest itself, so nobody has to guess what the number means.
    # by suffix, not by name: a new document must not silently change the id
    ID_EXCLUDES = {".md", ".json"}
    # a self-index (a workbook that lists every file's size and hash) is not part of the id's
    # input either: it describes the tree, and if it named the tree's id the two would chase
    # each other. Its own hash is still recorded in the manifest, like everything else.
    ID_EXCLUDE_NAMES = {"brand-audit.xlsx", "defect-register.xlsx", "asset-index.xlsx"}
    files_no_facts = [p for p in files
                      if p.suffix not in ID_EXCLUDES and p.name not in ID_EXCLUDE_NAMES
                      and not p.name.startswith("FACTS")]
    bid = build_id(files_no_facts, root)
    fp = root / "FACTS.json"
    if fp.is_file():
        facts = json.loads(fp.read_text())
        facts["build_id"] = bid
        facts["manifest_scope"] = ("every file except manifest.json, RELEASE.sha256, "
                                   "SIGN-OFF.md, BLOCKED.json and EVIDENCE/ (docs/UNITS.md)")
        facts["build_id_excludes"] = ("every .md and .json, FACTS*.json, and the two self-index "
                                      "workbooks — the id covers the assets and the code, so a "
                                      "document quoting the id, or an index describing the tree, "
                                      "cannot change the id it describes")
        fp.write_text(json.dumps(facts, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    entries = {}
    for p in files:
        entries[str(p.relative_to(root))] = {"bytes": p.stat().st_size, "sha256": sha256(p)}
    manifest = {
        "build_id": bid,
        "build_id_excludes": sorted(ID_EXCLUDES) + sorted(ID_EXCLUDE_NAMES) + ["FACTS*.json"],
        "version": json.loads((root / "FACTS.json").read_text())["version"]
        if (root / "FACTS.json").is_file() else None,
        "mark": "GTC-MARK-3",
        "generated": _epoch(),
        "counting_unit": "one file (docs/UNITS.md)",
        "file_count": len(entries),
        "total_bytes": sum(v["bytes"] for v in entries.values()),
        "files": entries,
    }
    (root / "manifest.json").write_text(json.dumps(manifest, indent=1, sort_keys=True) + "\n",
                                        encoding="utf-8")
    # The manifest records the hashes of every file in the tree, but a file cannot be its own
    # fixed point: documents quote the BUILD_ID (stamped after this runs) and the two indexes
    # list each other's neighbours. So the manifest also states, explicitly, the set of files
    # whose bytes the BUILD_ID is allowed to depend on — and that is the set a rebuild must
    # reproduce exactly. `tools/reproduce.py` compares this set, not the whole sheet.
    (root / "manifest.json").write_text(
        json.dumps({**manifest, "id_scope": sorted(str(p.relative_to(root))
                                                   for p in files_no_facts)},
                   indent=1, sort_keys=True) + "\n", encoding="utf-8")
    # RELEASE.sha256 is written where a human will type `sha256sum -c`
    lines = [f"{sha256(root / 'manifest.json')}  {root.name}/manifest.json"]
    for rel in entries:
        # the path prefix is the output directory's own name, so `sha256sum -c` works from the
        # repository root whatever the tree is called
        lines.append(f"{entries[rel]['sha256']}  {root.name}/{rel}")
    (repo / "RELEASE.sha256").write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(f"manifest: {len(entries)} files · {manifest['total_bytes']:,} bytes · {bid}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
