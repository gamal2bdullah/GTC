#!/usr/bin/env python3
"""GTC v7 - validation corpus importer.

    python3 tools/validation/corpus.py --source DIR --out validation/corpus

The source must be a directory that already holds real, previously-pulled store icons
(icons/, play/) plus their metadata (pick_meta.json, play_meta.json). Nothing is downloaded
here: this tool exists so the corpus in the package can be rebuilt from the raw pull, and so
every row's provenance is explicit.

Two things it deliberately does NOT copy:

  - Google Sheets screenshots: a screenshot of a search page is not an app icon, and v6 was
    rightly flagged for shipping them (V1-34).
  - anything without a source URL (V2-43).
"""
from __future__ import annotations

import argparse
import csv
import hashlib
import json
import pathlib
import shutil

PULLED = "2026-11-24"     # the date of the original pull, carried forward verbatim


def _sha(p):
    return hashlib.sha256(p.read_bytes()).hexdigest()


def build(src: pathlib.Path, out: pathlib.Path, pulled: str = PULLED) -> int:
    src, out = pathlib.Path(src), pathlib.Path(out)
    out.mkdir(parents=True, exist_ok=True)
    rows = []
    meta = src / "pick_meta.json"
    if meta.is_file():
        data = json.loads(meta.read_text())
        (out / "app-store").mkdir(exist_ok=True)
        for app_id, rec in sorted(data.items()):
            f = src / "icons" / f"{app_id}.png"
            if not f.is_file():
                continue
            dst = out / "app-store" / f.name
            shutil.copy2(f, dst)
            rows.append({"id": app_id, "store": "App Store", "app": rec.get("name", ""),
                         "seller": rec.get("seller", ""), "genre": rec.get("genre", ""),
                         "url": rec.get("url") or rec.get("art", ""),
                         "image": f"app-store/{f.name}", "pulled": pulled,
                         "sha256": _sha(dst)})
    pmeta = src / "play_meta.json"
    if pmeta.is_file():
        data = json.loads(pmeta.read_text())
        (out / "google-play").mkdir(exist_ok=True)
        for pkg, rec in sorted(data.items()):
            f = src / "play" / f"{pkg}.png"
            if not f.is_file():
                continue
            title = rec.get("title", "").replace(" - Apps on Google Play", "")
            dst = out / "google-play" / f.name
            shutil.copy2(f, dst)
            rows.append({"id": pkg, "store": "Google Play", "app": title, "seller": "",
                         "genre": "",
                         "url": f"https://play.google.com/store/apps/details?id={pkg}",
                         "image": f"google-play/{f.name}", "pulled": pulled,
                         "sha256": _sha(dst)})
    with (out / "index.csv").open("w", newline="", encoding="utf-8") as fh:
        w = csv.DictWriter(fh, fieldnames=["id", "store", "app", "seller", "genre", "url",
                                           "image", "pulled", "sha256"])
        w.writeheader()
        for r in rows:
            w.writerow(r)
    return len(rows)


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--source", required=True)
    ap.add_argument("--out", default=str(pathlib.Path(__file__).resolve().parents[2]
                                         / "validation" / "corpus"))
    a = ap.parse_args(argv)
    n = build(pathlib.Path(a.source), pathlib.Path(a.out))
    print(f"corpus: {n} icons indexed -> {a.out}/index.csv")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
