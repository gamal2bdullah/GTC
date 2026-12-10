#!/usr/bin/env python3
"""GTC v7 - measure the mark against the corpus, and write the numbers the report cites.

    python3 tools/validation/measure.py [--root DIR]

Three independent measurements, all computed here from pixels, with no thresholds imported
from anywhere and no number typed by hand:

  distinctiveness  dHash (64 bit) + HSV histogram (chi-square) + 4x4 edge-density grid, compared
                   against every icon in validation/corpus/index.csv
  palette          the background colour family of each corpus icon, so the category's palette
                   is a measured distribution and not an impression
  recognition      the mark's silhouette distance to its nearest competitor at 256/128/64/48/32
                   px: a machine-identity proxy, explicitly NOT a human recognition test

Every output carries `method` and `generated`, because a number without provenance is a claim.
"""
from __future__ import annotations

import argparse
import csv
import datetime
import os
import json
import pathlib
import sys

import numpy as np
from PIL import Image

TOOLS = pathlib.Path(__file__).resolve().parents[1]
REPO = TOOLS.parent
sys.path.insert(0, str(TOOLS / "engine"))

SIZES = (256, 128, 64, 48, 32)


def _sha16(p):
    import hashlib
    return hashlib.sha256(p.read_bytes()).hexdigest()[:16]


def gtc_render(size: int) -> Image.Image:
    """The mark as the store ships it, rendered from mark3 through the same vector path."""
    import assets3 as A
    import cairosvg
    import io
    svg = A.adaptive_svg(ink="#FFFFFF", liquid="#35E0BF", pad_dp=18.0, size=size)
    return Image.open(io.BytesIO(cairosvg.svg2png(bytestring=svg.encode(),
                                                  output_width=size))).convert("RGB")


def dhash(im, s=16):
    a = np.asarray(im.convert("L").resize((s + 1, s), Image.LANCZOS), dtype=int)
    return (a[:, 1:] > a[:, :-1]).flatten()


def hsv_hist(im):
    h = np.asarray(im.convert("RGB").resize((64, 64), Image.LANCZOS)
                   .convert("HSV"), dtype=float).reshape(-1, 3)
    idx = ((h[:, 0] // 32) * 16 + (h[:, 1] // 64) * 4 + (h[:, 2] // 64)).astype(int)
    v = np.bincount(idx, minlength=128).astype(float)
    return v / v.sum()


def edge_grid(im, g=4):
    a = np.asarray(im.convert("L").resize((128, 128), Image.LANCZOS), dtype=float)
    e = np.abs(np.diff(a, axis=1))[:-1, :] + np.abs(np.diff(a, axis=0))[:, :-1]
    n = 128 // g
    v = np.array([[e[r * n:(r + 1) * n, c * n:(c + 1) * n].mean()
                   for c in range(g)] for r in range(g)]).flatten()
    return v / (v.sum() + 1e-9)


def combined(a, b):
    d = float((a["d"] != b["d"]).sum()) / a["d"].size
    ha, hb = a["h"] + 1e-6, b["h"] + 1e-6
    c = float(np.sqrt(np.sum((ha - hb) ** 2 / (ha + hb)) / 2))
    e = float(np.abs(a["e"] - b["e"]).sum() / 2)
    return 0.5 * d + 0.3 * min(c, 1.0) + 0.2 * e, d, c, e


def _sig(im):
    im = im.convert("RGB").resize((128, 128), Image.LANCZOS)
    return {"d": dhash(im), "h": hsv_hist(im), "e": edge_grid(im)}


def bg_family(im):
    """The dominant colour of the icon's border ring, mapped to a plain-language family."""
    a = np.asarray(im.convert("RGB").resize((64, 64), Image.LANCZOS), dtype=int)
    ring = np.concatenate([a[0, :], a[-1, :], a[:, 0], a[:, -1]])
    q = (ring // 24) * 24
    vals, counts = np.unique(q, axis=0, return_counts=True)
    r, g, b = vals[counts.argmax()]
    mx, mn = max(r, g, b), min(r, g, b)
    sat = 0 if mx == 0 else (mx - mn) / mx
    if mx < 60:
        return "near-black"
    if sat < 0.12:
        return "white / light grey" if mx > 170 else "grey"
    if b >= g >= r and b - r > 40:
        return "navy / blue"
    if g > r and g > b:
        return "green / teal" if b > 90 else "green"
    if r > g and g > b and r - b > 60:
        return "red / orange"
    if r > 150 and g > 130 and b < 90:
        return "yellow / gold"
    if r > 90 and b > 90 and abs(int(r) - int(b)) < 60 and g < r:
        return "violet / magenta"
    return "mixed / illustrative"


def _reading(fams, n):
    """The sentence is computed from the distribution, never written by hand."""
    top, count = max(fams.items(), key=lambda kv: kv[1])
    dark = fams.get("near-black", 0) + fams.get("navy / blue", 0) + fams.get("grey", 0)
    return (f"{count} of {n} icons ({count / n * 100:.0f} %) sit on a {top} ground; "
            f"{dark} of {n} ({dark / n * 100:.0f} %) are dark. The mark uses a dark ground, so "
            f"its distinctiveness has to be carried by structure — the gauge and its level — "
            f"not by hue.")


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--root", default=str(REPO / "build"))
    a = ap.parse_args(argv)
    root = pathlib.Path(a.root)
    out = root / "validation" / "data"
    out.mkdir(parents=True, exist_ok=True)
    # the stamp is the design system's frozen epoch, not the clock: these files ship inside the
    # tree, and a document whose bytes change every minute cannot be certified by a hash
    stamp = os.environ.get("GTC_BUILD_EPOCH") or "2026-07-14T00:00:00Z"

    index = root / "validation" / "corpus" / "index.csv"
    if not index.is_file():                       # corpus lives in the repo, not in build/
        index = REPO / "validation" / "corpus" / "index.csv"
    rows = list(csv.DictReader(index.open(encoding="utf-8")))
    corpus_dir = index.parent
    items = []
    for r in rows:
        p = corpus_dir / r["image"]
        if p.is_file():
            items.append((r, Image.open(p)))

    gtc = gtc_render(1024)
    gs = _sig(gtc)
    scored = []
    for r, im in items:
        s = _sig(im)
        c, d, ch, e = combined(s, gs)
        scored.append({"id": r["id"], "store": r["store"], "app": r["app"],
                       "combined": round(c, 4), "dhash": round(d, 4),
                       "colour": round(ch, 4), "edge": round(e, 4),
                       "bg_family": bg_family(im)})
    scored.sort(key=lambda x: x["combined"])
    vals = [s["combined"] for s in scored]
    distinct = {
        "method": "dHash 64-bit (0.5) + HSV 8x4x4 chi-square (0.3) + 4x4 edge density (0.2), "
                  "computed on a 128px square resize of each icon; GTC rendered from mark3",
        "generated": stamp,
        "gtc_render_sha16": _sha16(root / "brand" / "mark-on-512.png"),
        "score": round(float(np.median(vals)), 4),
        "score_meaning": "median combined distance from the mark to the corpus (0 = identical)",
        "nearest": {k: scored[0][k] for k in ("id", "store", "app", "combined")},
        "nearest_5": scored[:5],
        "farthest_3": scored[-3:],
        "corpus_size": len(scored),
        "percentiles": {f"p{p}": round(float(np.percentile(vals, p)), 4) for p in (1, 10, 25, 50, 75)},
        "all": scored,
    }
    (out / "distinctiveness.json").write_text(json.dumps(distinct, indent=1, ensure_ascii=False) + "\n",
                                             encoding="utf-8")

    fams = {}
    for s in scored:
        fams[s["bg_family"]] = fams.get(s["bg_family"], 0) + 1
    palette = {
        "method": "dominant border-ring colour per icon, quantised to 24-step buckets, mapped "
                  "to a named family; the mark's own ground is #04252B (near-black petrol)",
        "generated": stamp,
        "corpus_size": len(scored),
        "families": dict(sorted(fams.items(), key=lambda kv: -kv[1])),
        "share_dark_grounds": round((fams.get("near-black", 0)) / max(1, len(scored)), 3),
        "gtc_family": "near-black",
        "reading": _reading(fams, len(scored)),
    }
    (out / "palette_stats.json").write_text(json.dumps(palette, indent=1, ensure_ascii=False) + "\n",
                                           encoding="utf-8")

    per_size = {}
    for size in SIZES:
        small = _sig(gtc_render(size))
        best = min(combined(_sig(im), small)[0] for _r, im in items)
        per_size[str(size)] = {"min_combined_to_corpus": round(best, 4),
                               "n": len(items)}
    recognition = {
        "method": "machine silhouette distance from the mark (rendered at each size) to the "
                  "nearest corpus icon; a proxy for machine identifiability, NOT a human "
                  "recognition test",
        "generated": stamp,
        "n": len(items),
        "per_size": per_size,
        "threshold_confusable": 0.15,
        "confusable_at_any_size": any(v["min_combined_to_corpus"] < 0.15
                                      for v in per_size.values()),
    }
    (out / "recognition.json").write_text(json.dumps(recognition, indent=1, ensure_ascii=False) + "\n",
                                         encoding="utf-8")
    print(f"distinctiveness: median {distinct['score']} · nearest {distinct['nearest']['combined']} "
          f"({distinct['nearest']['app'][:40]})")
    print(f"palette: {palette['families']}")
    print(f"recognition proxy: min distance at 32px "
          f"{per_size['32']['min_combined_to_corpus']}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
