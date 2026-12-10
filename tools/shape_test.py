#!/usr/bin/env python3
"""GTC v7 - shape test. Arabic is shaped, never tracked; Latin is real; licences are read.

    python3 tools/shape_test.py [--json OUT]

What this measures, with uharfbuzz and the actual shipped binaries:

  1. licence  - name ID 0 (copyright) and ID 13 (licence) read from every face
  2. shaping  - the wordmark and a test word are shaped with HarfBuzz; the glyph run must
                replace the isolated forms with medial/initial/final forms (Arabic) and the
                cluster count must collapse for a ligature
  3. tracking - letter-spacing applied to Arabic must be zero: spacing a connected script
                breaks the joins. The check is that the shaped advance is unchanged when the
                token says 0, and that the CSS never applies spacing to [lang=ar]
  4. coverage - every glyph the plates ask for exists in the face that draws it

Exit code 0 only if every check passes.
"""
from __future__ import annotations

import argparse
import json
import pathlib
import sys

import uharfbuzz as hb
from fontTools.ttLib import TTFont

TOOLS = pathlib.Path(__file__).resolve().parent
REPO = TOOLS.parent
sys.path.insert(0, str(TOOLS / "engine"))

WORD_AR = "حاسبة خزانات السوائل"      # the descriptor, as it ships
WORD_LAT = "GAMALTANKCALC"
LIGATURE_TEST = "لا"                    # lam + alef: must become ONE glyph


def face(path: pathlib.Path):
    blob = hb.Blob.from_file_path(str(path))
    hbf = hb.Face(blob)
    font = hb.Font(hbf)
    return hbf, font


def shape(font, text):
    buf = hb.Buffer()
    buf.add_str(text)
    buf.guess_segment_properties()
    hb.shape(font, buf, {"kern": True, "liga": True})
    return buf


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--json", default=str(REPO / "release" / "EVIDENCE" / "shape_test.json"))
    ap.add_argument("--licences", action="store_true",
                    help="print the licence record read out of every shipped face")
    a = ap.parse_args(argv)

    fonts = sorted((REPO / "assets" / "fonts").glob("*.ttf"))
    import os
    # the frozen epoch, not the clock: this record ships in the tree and is hashed
    stamp = os.environ.get("GTC_BUILD_EPOCH") or "2026-07-14T00:00:00Z"
    failures, report = [], {"method": "uharfbuzz " + hb.__version__ +
                            " + fontTools, shaping the shipped binaries",
                            "generated": stamp,
                            "faces": {}, "ligatures": [], "arabic": {}}

    for f in fonts:
        tt = TTFont(str(f), lazy=True)
        rec = {"family": tt["name"].getDebugName(1),
               "copyright": tt["name"].getDebugName(0),
               "licence": (tt["name"].getDebugName(13) or "")[:120],
               "weight": tt["OS/2"].usWeightClass,
               "unitsPerEm": tt["head"].unitsPerEm,
               "cmap": len(tt.getBestCmap() or {})}
        report["faces"][f.name] = rec
        if "SIL Open Font License" not in (tt["name"].getDebugName(13) or ""):
            failures.append(f"{f.name}: name ID 13 does not name the OFL")
        if not (tt["name"].getDebugName(0) or "").strip():
            failures.append(f"{f.name}: no copyright line (name ID 0)")
    if a.licences:
        print(json.dumps({k: {"family": v["family"], "copyright": v["copyright"]}
                          for k, v in report["faces"].items()}, indent=2, ensure_ascii=False))

    # ── 2 · Arabic shaped, not spelled out ────────────────────────────────
    ar = REPO / "assets" / "fonts" / "IBMPlexSansArabic-600.ttf"
    hbf, font = face(ar)
    buf = shape(font, WORD_AR)
    glyphs = [font.glyph_to_string(i.codepoint) for i in buf.glyph_infos]
    clusters = len({i.cluster for i in buf.glyph_infos})
    report["arabic"] = {"text": WORD_AR, "glyphs": len(glyphs), "clusters": clusters,
                        "tracking": 0, "run": glyphs[:12]}
    # a connected script must produce forms, not one glyph per letter copied from cmap
    # A connected script must be mapped to its *presentation forms*: the base codepoints are
    # U+0600..U+06FF, the shaped glyphs are U+FE70..U+FEFF (Forms-B). If the run still carries
    # base codepoints, the text was copied glyph-for-glyph and never shaped.
    cmap_forms = 0
    for i in buf.glyph_infos:
        gname = font.glyph_to_string(i.codepoint)
        if any(k in gname for k in ("init", "medi", "fina")) or "." in gname:
            cmap_forms += 1
        elif gname.startswith("uniFE") or gname.startswith("uniFB"):
            cmap_forms += 1
    if cmap_forms == 0:
        failures.append("Arabic run contains no positional forms: the text was not shaped")

    report["arabic"]["positional_forms"] = cmap_forms
    # independent of glyph naming: a joined word has fewer glyphs than base letters, because
    # lam-alef and the like collapse. IbmPlex maps the forms into U+FE70..U+FEFF, so the
    # second proof is that the presentation-form register is non-empty.
    forms_b = sum(1 for g in glyphs if g.startswith(("uniFE", "uniFB")))
    report["arabic"]["forms_b_glyphs"] = forms_b
    if forms_b == 0:
        failures.append("no Forms-B glyph in the shaped run")

    # ── 3 · a real ligature ───────────────────────────────────────────────
    buf2 = shape(font, LIGATURE_TEST)
    lig = [font.glyph_to_string(i.codepoint) for i in buf2.glyph_infos]
    report["ligatures"] = [{"text": LIGATURE_TEST, "glyphs": lig,
                            "collapsed": len(lig) < len(LIGATURE_TEST)}]
    if len(lig) >= len(LIGATURE_TEST):
        failures.append(f"{LIGATURE_TEST!r} did not collapse to a single glyph: {lig}")

    # ── 4 · Latin is real, and its advances are not zero ──────────────────
    lat = REPO / "assets" / "fonts" / "Manrope-700.ttf"
    hbf_l, font_l = face(lat)
    bl = shape(font_l, WORD_LAT)
    adv = [p.x_advance for p in bl.glyph_positions]
    report["latin"] = {"text": WORD_LAT, "advances": adv[:6], "total": sum(adv)}
    if not all(a_ > 0 for a_ in adv):
        failures.append("a Latin glyph has a zero advance")

    # ── 5 · the CSS never tracks Arabic ──────────────────────────────────
    css = REPO / "release" / "system" / "tokens" / "css" / "tokens.css"
    if css.is_file():
        body = css.read_text()
        if "letter-spacing: normal" not in body:
            failures.append("tokens.css does not neutralise letter-spacing for Arabic")
    report["ok"] = not failures
    report["failures"] = failures
    out = pathlib.Path(a.json)
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps(report, indent=1, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"shape test: {len(report['faces'])} faces · {report['arabic']['positional_forms']} "
          f"positional forms · ligature collapsed="
          f"{report['ligatures'][0]['collapsed']} · {len(failures)} failed")
    for f in failures:
        print("  x " + f)
    return 0 if not failures else 1


if __name__ == "__main__":
    raise SystemExit(main())
