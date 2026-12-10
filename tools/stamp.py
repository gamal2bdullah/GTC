#!/usr/bin/env python3
"""GTC v7 - stamp the release id into the documents that quote it.

    python3 tools/stamp.py --root build

The BUILD_ID is a hash of the assets, and the documents that quote it are excluded from that
hash (tools/manifest.py publishes the exclusion list). But the documents are written *before*
the final manifest, so they would quote a provisional id.

This tool closes that gap the only honest way: it reads the id from `manifest.json` and rewrites
the id in the documents that carry it, then the manifest is rebuilt over the final bytes. Because
the documents are not part of the id's input, the id does not change when they are stamped —
which is exactly the property that makes the stamp trustworthy. Gate G12 checks that every
document quotes the manifest's id and nothing else.
"""
from __future__ import annotations

import argparse
import json
import pathlib
import re

TOOLS = pathlib.Path(__file__).resolve().parent
REPO = TOOLS.parent

ID_RE = re.compile(r"GTC7-[0-9a-f]{12}")


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--root", default=str(REPO / "release"))
    a = ap.parse_args(argv)
    root = pathlib.Path(a.root).resolve()
    mp = root / "manifest.json"
    if not mp.is_file():
        raise SystemExit("no manifest.json: run tools/manifest.py first")
    bid = json.loads(mp.read_text())["build_id"]
    # every markdown file that quotes an id, not a hand-kept list: a new document that quotes
    # a stale id is a defect, and a list someone has to remember to edit is how that happens
    targets = sorted(p for p in root.rglob("*.md") if "EVIDENCE" not in p.parts)
    stamped, missing = [], []
    for p in targets:
        body = p.read_text(encoding="utf-8")
        if not ID_RE.search(body):
            continue
        new = ID_RE.sub(bid, body)
        if new != body:
            p.write_text(new, encoding="utf-8")
            stamped.append(str(p.relative_to(root)))
    print(f"stamp: {bid} · rewritten in {len(stamped)} document(s) {stamped}"
          if stamped else f"stamp: {bid} · every document already current")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
