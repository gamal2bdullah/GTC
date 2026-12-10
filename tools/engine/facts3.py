"""GTC v7 · FACTS.json — every number in it is read back from the files on disk.

No literal in this file is a count. Each entry is a glob, a hash, or a measurement taken
after the build finished, so FACTS can never disagree with the package: it is the package,
described.

`docs/UNITS.md` defines the counting units used by the keys below.
"""
from __future__ import annotations

import hashlib
import json
import pathlib
import zipfile

import mark3 as M
import tokens3 as K

VERSION = "7.0.0.0"


def sha16(path) -> str:
    return hashlib.sha1(pathlib.Path(path).read_bytes()).hexdigest()[:16]


def sha256(path) -> str:
    return hashlib.sha256(pathlib.Path(path).read_bytes()).hexdigest()


def _count(paths) -> int:
    return len([p for p in paths if p.is_file()])


def _png_max(pngs):
    from PIL import Image
    return max(Image.open(p).size[0] for p in pngs if p.exists())


def _in_id_scope(p: pathlib.Path, root: pathlib.Path) -> bool:
    """Is this file part of the release's measurable substance? Same rule as manifest.py."""
    return (p.suffix not in {".md", ".json"} and p.name != "FACTS.json"
            and not p.name.startswith("FACTS")
            and p.name not in {"brand-audit.xlsx", "defect-register.xlsx", "asset-index.xlsx"})


def build(root) -> dict:
    root = pathlib.Path(root)
    tok = json.loads((root / "system" / "tokens" / "tokens.json").read_text())
    svgs = sorted(root.rglob("*.svg"))
    pngs = sorted(root.rglob("*.png"))
    pdfs = sorted(root.rglob("*.pdf"))
    xlsxs = sorted(root.rglob("*.xlsx"))
    docxs = sorted(root.rglob("*.docx"))
    lowest = min((v["ratio"], k) for k, v in tok["contrast"].items() if v["text"])

    def has_file(*rel):
        return bool(list(root.rglob(rel[-1]))) if len(rel) == 1 else (root.joinpath(*rel).exists())

    plates = sorted((root / "system" / "plates").glob("*.png"))
    deck = root / "GTC-v7-deck.pptx"
    handbook = root / "GTC-v7-handbook.pdf"
    preview = root / "preview.html"

    def slides():
        if not deck.exists():
            return None
        try:
            from pptx import Presentation
            return len(Presentation(str(deck)).slides)
        except Exception:                              # noqa: BLE001 - a half-written deck is None
            return None

    def pages():
        if not handbook.exists():
            return None
        try:
            from pypdf import PdfReader
            return len(PdfReader(str(handbook)).pages)
        except Exception:                              # noqa: BLE001
            return None

    facts = {
        "brand": "GTC — GamalTankCalc",
        "version": VERSION,
        "build_id": None,          # filled by tools/manifest.py; FACTS never guesses a hash
        "mark": {
            "revision": M.MARK_REV,
            "hash": M.MARK_HASH,
            "mark_svg_sha16": sha16(root / "brand" / "gtc-mark.svg"),
            "pen": M.T, "radius": M.R, "terminal": M.TERM,
            "level": "the diameter — 50.000 % of the counter by symmetry",
            "aperture_deg": [M.GAP_A, M.GAP_B],
            "cut": "T/1.8 = 24.3 units",
            "scale_levels": list(M.TICKS),
            "ink_box": [M.INK_L, M.INK_T, M.INK_R, M.INK_B],
            "cap": M.CAP, "ink_square": M.CAP, "level_share": "50.000 %",
        },
        "wordmark": {"advance": round(M.wordmark()[1], 1),
                     "ink_ratio": round((M.wordmark()[2][2] - M.wordmark()[2][0]) / M.CAP, 3),
                     "drawing": "the G of GTC is the mark's own paths"},
        "type": {"latin": "Manrope 400/500/700", "arabic": "IBM Plex Sans Arabic 400/600/700",
                 "licence": "SIL Open Font License 1.1", "outlined": True,
                 "scale_ratio": K.RATIO, "base": K.BASE, "steps": tok["type"]["scale"],
                 "shipped_ttf": [p.name for p in sorted((root / "assets" / "fonts").glob("*.ttf"))]},
        "colour": {"roles": K.BRAND,
                   "lowest_text_pair": {"pair": lowest[1], "ratio": round(lowest[0], 2)},
                   "forbidden": {"pair": "white on mint",
                                 "ratio": round(K.contrast("#FFFFFF", K.BRAND["mint"]), 2)}},
        "counts": {
            "svg": len(svgs), "png": len(pngs), "pdf": len(pdfs),
            "xlsx": len(xlsxs), "docx": len(docxs),
            "plates": len(plates),
            "brand_svg": _count((root / "brand").rglob("*.svg")),
            "lockups": _count((root / "brand" / "lockups").glob("*.svg")),
            "icons_svg": _count((root / "system" / "icons").glob("*.svg")),
            "pictograms": _count((root / "system" / "pictograms").glob("*.svg")),
            "motifs": _count((root / "motifs").glob("*.svg")),
            "patterns": _count((root / "patterns").glob("*.svg")),
            "variants": _count((root / "brand" / "mark-variants").glob("*.svg")),
            "gradients": _count((root / "brand" / "gradients").glob("*.svg")),
            "windows": _count((root / "brand" / "windows").glob("*.svg")),
            "favicons_png": _count((root / "brand" / "favicons").glob("*.png")),
            "launchers_png": _count((root / "brand" / "app-icons").rglob("*.png")),
            "social_png": _count((root / "brand" / "social").glob("*.png")),
            "print_svg": _count((root / "system" / "print").glob("*.svg")),
            "android_res": _count((root / "android" / "res").rglob("*.*")),
            "android_xml": _count((root / "android" / "res").rglob("*.xml")),
            "token_files": _count((root / "system" / "tokens").rglob("*.*")),
            "validation_files": _count((root / "validation").rglob("*.*")),
            # one counting unit, and the unit is the release's payload: EVIDENCE/ is the record
            # OF the run, not part of the release, and it grows as it describes itself
            "total_files": __import__("scope").payload_count(root),
        },
        "one_unit": {"text": "file", "note": "docs/UNITS.md — a count is a file count unless named"},
        "plates": [p.stem for p in plates],
        "documents": {
            "deck": deck.name if deck.exists() else None,
            "deck_slides": slides(),
            "deck_bytes": deck.stat().st_size if deck.exists() else None,
            "handbook": handbook.name if handbook.exists() else None,
            "handbook_pages": pages(),
            "handbook_bytes": handbook.stat().st_size if handbook.exists() else None,
            "preview": preview.name if preview.exists() else None,
            "preview_bytes": preview.stat().st_size if preview.exists() else None,
        },
        "sizes": {"mark_svg_bytes": (root / "brand" / "gtc-mark.svg").stat().st_size,
                  "min_svg_bytes": min(p.stat().st_size for p in svgs),
                  "max_svg_bytes": max(p.stat().st_size for p in svgs),
                  # the same scope the BUILD_ID uses: assets and code, not the documents that
                  # quote these numbers (a byte total that counts itself never settles)
                  "total_bytes": sum(p.stat().st_size for p in root.rglob("*")
                                     if p.is_file() and _in_id_scope(p, root))},
        "png_max": _png_max(pngs),
        "hashes": {
            "gtc-mark.svg": sha256(root / "brand" / "gtc-mark.svg"),
            "tokens.json": sha256(root / "system" / "tokens" / "tokens.json"),
            "MARK_HASH": M.MARK_HASH,
        },
    }
    # documents were written against `files` in v6; v7 names the block `counts`. A view is
    # cheaper than a second source: the same dict, under both keys, so no reader can drift.
    facts["files"] = facts["counts"]
    (root / "FACTS.json").write_text(json.dumps(facts, ensure_ascii=False, indent=2) + "\n",
                                     encoding="utf-8")
    return facts
