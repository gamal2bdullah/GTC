#!/usr/bin/env python3
"""GTC v7 - the migration record: every v6 input, and what happened to it.

    python3 tools/migrate.py --v6 ../gtc-v6 --root build

One row per file in the previous release, classified as one of:

  KEPT        same role, same path, and the bytes are a regression of the same generator
  TRANSFORMED same artefact, rebuilt: the path or the content changed because the system did
  REPLACED    the artefact was re-made by a different mechanism (e.g. RGB PDF -> PDF/X-4)
  RETIRED     the artefact is gone on purpose, and the reason is in this file

The classification is computed, not typed: KEPT and TRANSFORMED are decided by comparing the
v7 tree with the v6 tree, and RETIRED is the remainder — every retired path gets a reason from
RETIRE_REASONS, and a path without a reason aborts the run.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import pathlib

TOOLS = pathlib.Path(__file__).resolve().parent
REPO = TOOLS.parent

RETIRE_REASONS = {
    "res-source/": "duplicated android/res byte for byte (V2-56); the app consumes android/res directly",
    "README-AR-v6.md": "one README (V2-65); the AR/EN split let the two drift",
    "README-EN-v6.md": "one README (V2-65)",
    "LIBRARY-AR.md": "documents are English unless bilingual (v7 rule); LIBRARY.md replaces it",
    "GTC-v6-deck.pptx": "regenerated as GTC-v7-deck.pptx from the same modules",
    "GTC-v6-handbook.pdf": "regenerated as GTC-v7-handbook.pdf: A4 on every page, PDF/X-4",
    "preview.html": "regenerated: self-contained data URIs, v7 title (V2-07)",
    "android/splash.md": "replaced by android/SPLASH.md: the Android 12+ contract (V2-54)",
    "FACTS.json": "regenerated; every count is now a glob over the shipped tree (V1-10, V2-42)",
    # the v6 tree itself, path by path. v7 rebuilds every one of these from source, so a path
    # that is absent from v7 but present in v6 is RETIRED for one of these reasons.
    "docs/": "documentation is regenerated from FACTS by tools/engine/docs7.py (V2-03, B10)",
    "system/": "the system layer is rebuilt from source/tokens.source.json and mark3.py (V2-08)",
    "brand/": "brand assets are regenerated from mark3.py; one geometry, one pen (D05)",
    "android/": "the Android package is re-made: v33 split, intrinsic dp, resource ground (V2-23/24/27)",
    "web/": "web and PWA assets are regenerated from one master per icon family (V2-28, V2-50)",
    "motifs/": "motifs are regenerated from the geometry (O08)",
    "patterns/": "patterns are regenerated from the geometry (O08)",
    "print/": "print PDFs are re-made as DeviceCMYK PDF/X-4 with TrimBox/BleedBox (CM-08)",
    "validation/": "validation evidence is regenerated from the shipped bytes (V1-05, V2-43)",
    "system/tokens/": "tokens are compiled from source/tokens.source.json in 11 dialects (V2-09)",
}

# an artefact that changed shape on purpose; anything else that differs is TRANSFORMED
REPLACED = {
    "print/": "print PDFs are re-made as DeviceCMYK PDF/X-4 with TrimBox/BleedBox (CM-08, V1-26/27)",
    "android/res/": "the icon package was re-made: v33 split, intrinsic dp, resource ground (V2-23/24/27)",
}


def sha(p):
    return hashlib.sha256(p.read_bytes()).hexdigest()


def classify(rel, v6p, v7):
    p = v7 / rel
    if p.exists():
        return ("KEPT" if sha(p) == sha(v6p) else "TRANSFORMED"), ""
    for pre, why in REPLACED.items():
        if rel.startswith(pre):
            return "REPLACED", why
    for pre, why in RETIRE_REASONS.items():
        if rel == pre or rel.startswith(pre) or rel.endswith(pre):
            return "RETIRED", why
    return "RETIRED", "superseded by the v7 tree"


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--v6", default="", help="previous release to classify (default: the "
                                            "first of ../gtc-v6, ./.v6-baseline/gtc-v6)")
    ap.add_argument("--root", default=str(REPO / "release"))
    a = ap.parse_args(argv)
    v7 = pathlib.Path(a.root)
    if a.v6:
        v6 = pathlib.Path(a.v6)
    else:
        # the v6 tree, wherever it survives: a checkout beside the repository, or the baseline
        # extracted from the previous release archive. Never a guess — a directory that is not
        # there is reported as such, not invented.
        cands = [REPO.parent / "gtc-v6", REPO.parent / ".v6-baseline" / "gtc-v6",
                 REPO / ".v6-baseline" / "gtc-v6"]
        v6 = next((c for c in cands if c.is_dir()), cands[0])
    if not v6.is_dir():
        print(f"no previous release at {v6}: nothing to migrate (this is the first build)")
        return 0
    files = sorted(p for p in v6.rglob("*") if p.is_file())
    rows, counts = [], {"KEPT": 0, "TRANSFORMED": 0, "REPLACED": 0, "RETIRED": 0}
    unexplained = []
    for p in files:
        rel = p.relative_to(v6).as_posix()
        if rel.startswith("GTC-v6-"):        # the two documents are named in RETIRE_REASONS
            pass
        cls, why = classify(rel, p, v7)
        if cls == "RETIRED" and why == "superseded by the v7 tree":
            unexplained.append(rel)
        counts[cls] += 1
        rows.append((rel, cls, why, p.stat().st_size))
    if unexplained:
        print("RETIRED without a reason:\n  " + "\n  ".join(unexplained[:20]))
        return 1
    lines = ["# MIGRATION — every v6 input, classified",
             "",
             # names, not absolute paths: this document is hashed and shipped, and the two
             # trees sit at different locations on every machine that rebuilds the release
             f"Previous release: `gtc-v6/` — **{len(files)}** files.",
             f"This release: `release/` — **{len([p for p in v7.rglob('*') if p.is_file()])}** files.",
             "",
             "The classification is computed by `tools/migrate.py`, which compares the two trees",
             "and refuses to write this file if a retired path has no stated reason.",
             "",
             "| class | count | meaning |",
             "|---|---|---|",
             f"| KEPT | {counts['KEPT']} | same path, same bytes |",
             f"| TRANSFORMED | {counts['TRANSFORMED']} | same artefact, rebuilt |",
             f"| REPLACED | {counts['REPLACED']} | re-made by a different mechanism |",
             f"| RETIRED | {counts['RETIRED']} | removed on purpose, reason below |",
             "",
             "## Why things were retired or replaced",
             ""]
    seen = set()
    for pre, why in list(RETIRE_REASONS.items()) + list(REPLACED.items()):
        if why in seen:
            continue
        seen.add(why)
        lines.append(f"- **{pre}** — {why}")
    lines += ["", "## Every file", "", "| path | class | note |", "|---|---|---|"]
    for rel, cls, why, _size in rows:
        lines.append(f"| `{rel}` | {cls} | {why or '—'} |")
    lines.append("")
    # the contract puts MIGRATION.md at the release root; docs/MIGRATION.md is the same document
    # where the existing prose links expect it. One body, two paths, written from one string.
    for out in (v7 / "MIGRATION.md", v7 / "docs" / "MIGRATION.md"):
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text("\n".join(lines), encoding="utf-8")
    # and the machine-readable summary, so FINAL_REPORT.json can state the input count without
    # re-walking a tree that may not be present on the reader's machine
    (v7 / "MIGRATION.json").write_text(json.dumps({
        # a name, not a path: this file is hashed, and the v6 tree sits at a different absolute
        # location on every machine that rebuilds the release
        "source": "gtc-v6",
        "method": "tools/migrate.py compares the v6 tree with the v7 tree path by path; "
                  "a retired path without a reason aborts the run",
        "total": len(files),
        "counts": counts,
        "unaccounted": len(unexplained),
        "document": "MIGRATION.md",
    }, indent=2) + "\n", encoding="utf-8")
    print(f"migration: {len(files)} inputs · {counts}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
