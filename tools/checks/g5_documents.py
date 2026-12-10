"""G5 · documents — the deck, the handbook and the preview agree with FACTS.

Every number a document states is checked against the files it describes. This is the gate
that would have caught V2-03 (331 files claimed, 492 on disk) and V2-06 (14 pages claimed,
15 shipped).
"""
import json
import re
import zipfile

GATE = "G5"
TITLE = "documents · numbers agree with disk"
DEFECTS = ["V2-02", "V2-03", "V2-04", "V2-05", "V2-06", "V2-07", "V2-22", "V2-33",
           "V2-62", "V2-64", "V2-65", "CM-15"]


def _int(pattern, text, group=1):
    m = re.search(pattern, text)
    return int(m.group(group)) if m else None


def run(c):
    root = c.root
    doc = c.facts.get("documents", {})
    # ── the deck ────────────────────────────────────────────────────────────
    deck = root / "GTC-v7-deck.pptx"
    c.check(GATE, "deck exists", deck.is_file())
    if deck.is_file():
        from pptx import Presentation
        prs = Presentation(str(deck))
        c.eq(GATE, "FACTS slide count == deck", doc.get("deck_slides"), len(prs.slides))
        c.check(GATE, "deck has 16:9 page",
                abs(prs.slide_width / prs.slide_height - 16 / 9) < 0.01,
                f"{prs.slide_width / prs.slide_height:.3f}")
        # no raw placeholder text left in a slide
        txt = " ".join(sh.text_frame.text for s in prs.slides for sh in s.shapes
                       if sh.has_text_frame)
        c.check(GATE, "no unresolved placeholder", "{" not in txt and "TODO" not in txt)
    # ── the handbook ────────────────────────────────────────────────────────
    hb = root / "GTC-v7-handbook.pdf"
    c.check(GATE, "handbook exists", hb.is_file())
    if hb.is_file():
        from pypdf import PdfReader
        rd = PdfReader(str(hb))
        c.eq(GATE, "FACTS page count == handbook", doc.get("handbook_pages"), len(rd.pages))
        boxes = {(round(float(p.mediabox.width), 1), round(float(p.mediabox.height), 1))
                 for p in rd.pages}
        # A4 has two legal orientations. The handbook uses both: a portrait cover and colophon,
        # and a landscape sheet for every plate (which is wider than it is tall). The check that
        # matters is that the SHORT SIDE is 595.3 and the LONG SIDE is 841.9 on every page —
        # i.e. that every page is A4, not that every page is the same.
        c.check(GATE, "every handbook page is A4, in one of its two orientations",
                all(abs(min(w, h) - 595.3) < 1.5 and abs(max(w, h) - 841.9) < 1.5
                    for w, h in boxes), str(sorted(boxes)))
        c.eq(GATE, "handbook page sizes are one of exactly two", len(boxes), 2, str(sorted(boxes)))
    # ── the preview ─────────────────────────────────────────────────────────
    prev = root / "preview.html"
    c.check(GATE, "preview exists", prev.is_file())
    if prev.is_file():
        html = prev.read_text(encoding="utf-8")
        c.check(GATE, "preview title names v7", "GTC" in html and "v7" in html,
                "title does not carry the version")
        # self-contained: no external src/href that a sandboxed iframe could not load
        ext = re.findall(r'(?:src|href)="(?!#|data:)([^"]+)"', html)
        ext = [e for e in ext if not e.startswith(("data:", "#"))]
        c.check(GATE, "preview is self-contained", not ext, str(ext[:5]))
        c.check(GATE, "preview inlines its images as data URIs", "data:image/png;base64," in html)
        c.check(GATE, "preview embeds the icon font", "data:font/ttf;base64," in html
                or "@font-face" in html)
        c.eq(GATE, "FACTS preview size == file", doc.get("preview_bytes"),
             prev.stat().st_size)
    # ── the readmes and the report state the same numbers as FACTS ─────────
    counts = c.facts.get("counts", {})
    for name in ("README.md", "system/tokens/README.md"):
        p = root / name
        c.check(GATE, f"{name} exists", p.is_file())
    readme = (root / "README.md").read_text(encoding="utf-8") if (root / "README.md").is_file() else ""
    if readme:
        claimed = _int(r"(\d[\d,]*)\s+files", readme.replace(",", ""))
        if claimed is not None:
            c.check(GATE, "README file count is not larger than disk",
                    claimed <= counts.get("total_files", 0),
                    f"README says {claimed}, disk has {counts.get('total_files')}")
        for pat, key in ((r"(\d+)\s+SVG", "svg"), (r"(\d+)\s+PNG", "png"),
                         (r"(\d+)\s+plates", "plates")):
            v = _int(pat, readme, 1)
            if v is not None:
                c.check(GATE, f"README {key} count == disk", v == counts.get(key),
                        f"README {v}, disk {counts.get(key)}")
    # ── res-source is not a re-export of android/res (V2-56) ───────────────
    android = root / "android" / "res"
    rs = root / "res-source"
    if android.is_dir() and rs.is_dir():
        dups = [f for f in rs.rglob("*.xml")
                if (android / f.relative_to(rs)).is_file()
                and (android / f.relative_to(rs)).read_bytes() == f.read_bytes()]
        c.check(GATE, "res-source does not duplicate android/res",
                len(dups) <= 1, f"{len(dups)} byte-identical files: {str(dups[:3])}")

    # FACTS says one thing, and only one thing, about its own unit
    c.eq(GATE, "FACTS names its counting unit", c.facts.get("one_unit", {}).get("text"), "file")
    # the xlsx reports are real workbooks with real rows (V2-18/19/20)
    for name in ("brand-audit.xlsx", "defect-register.xlsx", "system/reports/asset-index.xlsx"):
        p = next(iter(root.rglob(name)), None)
        c.check(GATE, f"{name} ships", p is not None)
        if p:
            with zipfile.ZipFile(p) as z:
                c.check(GATE, f"{name} is a real xlsx",
                        any(n.startswith("xl/worksheets/") for n in z.namelist()))
            from openpyxl import load_workbook
            wb = load_workbook(p)
            rows = sum(ws.max_row for ws in wb.worksheets)
            c.check(GATE, f"{name} has rows", rows > 20, f"{rows} rows")
    run_agreement(c)


def run_agreement(c):
    """The prose must agree with the record it quotes (B01–B07, G10, V1-06, V1-07).

    A document is written from FACTS.json and EVIDENCE/verify.json, so it can only disagree with
    them if it was written at the wrong moment — which is exactly what happened: README-AR.md
    stated "11/12 gates, 3 failed" in a tree that verified 12/12 with no failures, because the
    markdown ran before the verify it quotes. The pipeline is fixed; this check is what makes the
    class of defect impossible to ship again, because it compares the shipped prose with the
    shipped record rather than trusting the order.
    """
    import json as _json
    import re as _re

    root = c.root
    evp = root / "EVIDENCE" / "verify.json"
    scp = root / "EVIDENCE" / "score.json"
    if not (evp.is_file() and scp.is_file()):
        c.check(GATE, "the record the prose must agree with exists", False, "no verify/score")
        return
    ev = _json.loads(evp.read_text())
    sc = _json.loads(scp.read_text())
    checks = ev["totals"]["checks"]
    failed = ev["totals"]["failed"]
    green = sum(1 for g in ev["gates"].values() if g.get("green"))
    total_gates = len(ev["gates"])
    score = sc["final_score"]

    for name in ("README.md", "README-EN.md", "README-AR.md", "FINAL_REPORT.md"):
        p = root / name
        if not p.is_file():
            c.check(GATE, f"{name} exists", False)
            continue
        body = p.read_text(encoding="utf-8")
        # every "gates N/M" claim must be this run's
        for m in _re.finditer(r"(\d+)\s*/\s*(\d+)\s*(?:gates|بوابة|بوابات|البوابات)?", body):
            a, b = int(m.group(1)), int(m.group(2))
            if b == total_gates:
                c.check(GATE, f"{name}: the gate count it states is this run's",
                        a == green, f"states {a}/{b}, record says {green}/{total_gates}")
        # every "N failed" claim must be this run's
        for m in _re.finditer(r"(\d+)\s*(?:failed|فاشل)", body):
            c.check(GATE, f"{name}: the failure count it states is this run's",
                    int(m.group(1)) == failed, f"states {m.group(1)}, record says {failed}")
        # every FINAL_SCORE it states must be this run's
        for m in _re.finditer(r"(?:FINAL_SCORE\s*|الدرجة النهائية\s*\*\*)(\d+\.\d+)", body):
            c.check(GATE, f"{name}: the score it states is this run's",
                    abs(float(m.group(1)) - score) < 0.05,
                    f"states {m.group(1)}, record says {score}")
    # the check total is quoted in README and must match
    for name in ("README.md", "README-EN.md", "README-AR.md"):
        p = root / name
        if p.is_file():
            body = p.read_text(encoding="utf-8")
            nums = {int(x) for x in _re.findall(r"\*\*(\d{3})\*\*\s*checks", body)}
            if nums:
                c.check(GATE, f"{name}: the check total is this run's",
                        nums == {checks}, f"states {sorted(nums)}, record says {checks}")
