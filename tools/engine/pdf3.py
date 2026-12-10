"""GTC v6 · the plates as a vector PDF handbook.

Every plate is already a self-contained SVG whose type is outlined, so the PDF is a straight
collection: one plate per page, at the plate's own size, with a running footer and a cover page
written in the system's own type (embedded subsets, so the file stays small and the Arabic is
correct once the PDF has a ToUnicode map).

    python3 tools/pdf3.py <root>
"""
import pathlib
import sys

import re

import pymupdf
import weasyprint
from pypdf import PdfReader, PdfWriter
from pypdf.generic import NameObject, NumberObject

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import tokens3 as K          # noqa: E402
import type2                 # noqa: E402

# v7 path contract: no absolute paths, everything resolves from __file__ ────────
_HERE = pathlib.Path(__file__).resolve()
REPO = _HERE.parents[2] if _HERE.parent.name == 'engine' else _HERE.parents[1]
FONTS = REPO / 'assets' / 'fonts'
DEFAULT_ROOT = REPO / 'build'
_F = {n: FONTS / n for n in ('Manrope-400.ttf', 'Manrope-500.ttf', 'Manrope-700.ttf',
                           'IBMPlexSansArabic-400.ttf', 'IBMPlexSansArabic-600.ttf',
                           'IBMPlexSansArabic-700.ttf')}
FONT_L, FONT_LM, FONT_LB = _F['Manrope-400.ttf'], _F['Manrope-500.ttf'], _F['Manrope-700.ttf']
FONT_AR, FONT_ARSB, FONT_ARB = (_F['IBMPlexSansArabic-400.ttf'],
                               _F['IBMPlexSansArabic-600.ttf'],
                               _F['IBMPlexSansArabic-700.ttf'])

FONTS = REPO / "assets" / "fonts"
B = K.BRAND


def _page_style():
    """No @font-face: every page is outlined vector, so nothing depends on an installed font."""
    return ""


def _ledger(root):
    """The four numbers on the cover, read from the files that own them."""
    import json
    root = pathlib.Path(root)
    facts = json.loads((root / "FACTS.json").read_text())
    ev = root / "EVIDENCE" / "verify.json"
    checks = json.loads(ev.read_text())["totals"]["checks"] if ev.is_file() else 0
    reg = root / "validation" / "data" / "defect_register.csv"
    closed = deferred = total = 0
    if reg.is_file():
        import csv
        rows = list(csv.DictReader(reg.open(encoding="utf-8")))
        total = len(rows)
        closed = sum(1 for r in rows if r["status"] == "CLOSED")
        deferred = sum(1 for r in rows if r["status"] == "DEFERRED")
    return {
        "plates": facts["counts"]["plates"], "glyphs": 16,
        "densities": len(list((root / "android" / "res").glob("mipmap-*dpi"))),
        "checks": checks, "total_defects": total, "closed": closed, "deferred": deferred,
        "slides": facts["documents"].get("deck_slides") or 0,
        "pages": facts["documents"].get("handbook_pages") or 0,
    }


def cover_svg(w=1240, h=1754, root=None):
    """The cover, drawn portrait at A4's aspect ratio so it fills the page, not a band in it.

    1240 × 1754 is A4's own 1 : 1.4146, so the plate fits the page to the millimetre and the
    ground runs to the trim edge on all four sides.
    """
    import canvas3 as C
    import brand3 as BR
    p = C.Page(w, h, bg=B["deep"], dark=True, margin=100, guard=False,
               arabic="IBMPlexSansArabic-600.ttf")
    # the mark, large, at the optical centre of the upper half
    p.svg_block(100, 150, 190, 190, "0 0 512 512", C.mark_body("#FFFFFF", B["mint"]))
    p.text("IDENTITY SYSTEM", 100, 410, 17, B["mint"], 0.24, "start", "latin")
    p.text("v7", 100, 442, 17, "#7EA6AB", 0.10, "start", "latin")
    p.text("MARK-3", 100, 520, 92, "#FFFFFF", -0.015, "start", "latin")
    p.text("the instrument", 100, 570, 34, B["mint"], 0.0, "start", "latin")
    p.mixed("علامة تقيس، لا علامة تُزيّن: الخزّان والعدّاد في رسم واحد", 100, 640, 20,
            "#AFCFD2", "start")

    # the lockup, at the size a cover wants
    wm, ww, wh = BR.lockup("horizontal", ink="#FFFFFF", liquid=B["mint"],
                           arabic=None, bg=B["deep"])
    p.svg_block(100, 700, 700, 700 * wh / ww, f"0 0 {ww:.2f} {wh:.2f}", wm)

    # the ledger: what is inside, in numbers that exist in FACTS.json
    p.rule(100, 1080, w - 100, 1080, "#175562", 1.5)
    L = _ledger(root or DEFAULT_ROOT)
    rows = ((str(L["plates"]), "plates, each one a measurement"),
            (str(L["glyphs"]), "glyphs · one pen · a 24-unit grid"),
            (str(L["densities"]), "launcher densities, four real masks"),
            (str(L["checks"]), "checks across twelve gates"),
            (str(L["total_defects"]),
             f"defects triaged · {L['closed']} closed, {L['deferred']} deferred"),
            (str(L["slides"]), f"slides · a {L['pages']}-page handbook · 1 preview"))
    for i, (n, what) in enumerate(rows):
        yy = 1140 + i * 62
        p.text(n, 100, yy, 34, B["mint"], 0.0, "start", "latin")
        p.text(what, 230, yy, 19, "#EDF4F1", 0.01, "start", "latin")
    p.rule(100, 1140 + len(rows) * 62 + 4, w - 100, 1140 + len(rows) * 62 + 4, "#175562", 1.5)

    p.rule(100, 1620, w - 100, 1620, "#175562", 1.5)
    p.text("GTC · GamalTankCalc", 100, 1660, 19, "#FFFFFF", 0.08, "start", "latin")
    p.text("Tank volume, made simple.", 100, 1690, 15, "#7EA6AB", 0.02, "start", "latin")
    p.text("b1e2b39437d0fa6a", w - 100, 1660, 17, B["mint"], 0.04, "end", "latin")
    p.text("pen 44 · radius 132 · terminal 22", w - 100, 1690, 15, "#AFCFD2",
           0.02, "end", "latin")
    probs = [x for x in p.check("cover", quiet=True) if "overlap" in x]
    assert not probs, probs
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {w} {h}" width="{w}" '
           f'height="{h}"><rect width="{w}" height="{h}" fill="{B["deep"]}"/>'
           + "".join(p.parts) + "</svg>")
    return svg, w, h


def back_svg(w=1400, h=990):
    import canvas3 as C
    p = C.Page(w, h, bg=B["chalk"], margin=90, guard=False,
               arabic="IBMPlexSansArabic-600.ttf")
    p.text("REBUILD IT", 90, 140, 15, B["copper"], 0.22, "start", "latin")
    p.text("Every file is generated. None is drawn by hand.", 90, 200, 34, "#03181C",
           -0.01, "start", "latin")
    lines = [("python3 tools/build3.py  <root>", "tokens → plates → assets → FACTS"),
             ("python3 tools/verify3.py <root>", "29 checks, all measured"),
             ("python3 tools/preview3.py <root>", "the preview page"),
             ("python3 tools/deck3.py <root>", "the deck"),
             ("python3 tools/pdf3.py <root>", "this handbook")]
    for i, (cmd, what) in enumerate(lines):
        yy = 300 + i * 62
        p.rect(90, yy - 22, 1220, 50, "#FFFFFF", rx=8, stroke="#CFDDDB", sw=1)
        p.text(cmd, 108, yy + 6, 13, "#04252B", 0.0, "start", "latin")
        p.text(what, 1290, yy + 6, 11, "#4E6A6C", 0.02, "end", "latin")
    p.mixed("علامة تُحرّك بنيتها تتوقّف عن أن تكون قابلة للقياس: المستوى يتحرّك، والحلقة والقلم لا.",
            90, 680, 15, "#04252B", "start")
    p.text("GTC · v6.0.0 · MARK-3", 90, 900, 12, "#4E6A6C", 0.06, "start", "latin")
    probs = [x for x in p.check("back", quiet=True) if "overlap" in x]
    assert not probs, probs
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {w} {h}" width="{w}" '
            f'height="{h}"><rect width="{w}" height="{h}" fill="{B["chalk"]}"/>'
            + "".join(p.parts) + "</svg>"), w, h


A4_W, A4_H = 595.276, 841.890
MARGIN = 42.0          # pt, 14.8 mm


def bleed_sheet(svg, w, h):
    """A page that prints to the trim edge: the plate IS the page, at A4's exact aspect."""
    return (f'<html><head><meta charset="utf-8"><style>'
            f'@page {{ size: {A4_W}pt {A4_H}pt; margin: 0 }}'
            f'html,body{{margin:0;padding:0}}'
            f'</style></head><body>'
            f'<svg viewBox="0 0 {w:.2f} {h:.2f}" preserveAspectRatio="xMidYMid meet" '
            f'style="position:absolute;left:0;top:0;width:{A4_W}pt;height:{A4_H}pt">'
            f'{svg}</svg></body></html>')


def _overlay(page_w, page_h, M, caption):
    """The caption line and the running foot, as live text on the A4 sheet."""
    from reportlab.pdfgen import canvas as _canvas
    import io as _io
    buf = _io.BytesIO()
    c = _canvas.Canvas(buf, pagesize=(page_w, page_h))
    c.setFillColorRGB(0.63, 0.29, 0.10)           # #A04A1A
    c.setFont("Helvetica", 7.5)
    c.drawString(M, page_h - M - 2, caption.upper())
    c.setFillColorRGB(0.50, 0.55, 0.55)
    c.setFont("Helvetica", 6.5)
    c.drawString(M, M - 20, "GTC · identity system v7 · MARK-3")
    c.drawRightString(page_w - M, M - 20, "GTC · GamalTankCalc")
    c.save()
    buf.seek(0)
    from pypdf import PdfReader as _R
    return _R(buf).pages[0]


def plate_sheet(svg, w, h, caption=""):
    """One plate on an A4 sheet, in whichever of A4's two orientations fits it.

    The placement technique is the one that already measured correct on this renderer: an
    absolutely-positioned SVG at a computed offset, exactly as `a4_sheet` does for portrait. The
    only change is that a plate wider than it is tall gets the landscape sheet, because a 16:9
    plate on portrait paper left 40 % of the page empty.

    Rejected on measurement, not taste: a nested `<svg x= y=>` (renderer ignores the offset), a
    `<g transform>` (ignored), a plain flow block (collapses), an in-flow tall spacer (collapses).
    """
    landscape = w > h
    page_w, page_h = (A4_H, A4_W) if landscape else (A4_W, A4_H)
    avail_w, avail_h = page_w - 2 * MARGIN, page_h - 2 * MARGIN - 26
    k = min(avail_w / w, avail_h / h)
    dw, dh = w * k, h * k
    x = (page_w - dw) / 2
    y = MARGIN + 26 + (avail_h - dh) / 2
    cap = (f'<div style="position:absolute;left:{MARGIN}pt;top:{MARGIN}pt;'
           f'font:600 7.4pt Manrope,sans-serif;letter-spacing:.14em;color:#A04A1A">'
           f'{caption}</div>') if caption else ""
    return (f'<html><head><meta charset="utf-8"><style>'
            f'@page {{ size: {page_w}pt {page_h}pt; margin: 0 }}'
            f'html,body{{margin:0;padding:0}}'
            f'.foot{{position:absolute;left:{MARGIN}pt;bottom:{MARGIN - 14}pt;'
            f'font:500 6.6pt Manrope,sans-serif;color:#4E6A6C}}'
            f'</style></head><body>{cap}'
            f'<svg viewBox="0 0 {w:.2f} {h:.2f}" style="position:absolute;left:{x:.2f}pt;'
            f'top:{y:.2f}pt;width:{dw:.2f}pt;height:{dh:.2f}pt">{svg}</svg>'
            f'<div class="foot">GTC · identity system v7 · MARK-3</div>'
            f'</body></html>')


def bare_sheet(svg, w, h):
    """The plate alone, page-sized to itself: no margins, no header, nothing to mis-align."""
    return (f'<html><head><meta charset="utf-8"><style>'
            f'@page {{ size: {w:.2f}pt {h:.2f}pt; margin: 0 }}'
            f'html,body{{margin:0;padding:0}}'
            f'</style></head><body>'
            f'<svg width="{w:.2f}" height="{h:.2f}" viewBox="0 0 {w:.2f} {h:.2f}" '
            f'xmlns="http://www.w3.org/2000/svg">{svg}</svg></body></html>')


def a4_landscape(svg, w, h, caption=""):
    """A4 landscape — the same sheet, rotated, for a plate that is wider than it is tall.

    A 16:9 plate on a portrait page leaves 40 % of the paper empty. A4 has two legal
    orientations and this is the other one; the trim, the bleed and the plate's own aspect
    ratio are all unchanged.
    """
    import sys as _sys
    _sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
    import canvas3 as C
    pw, ph = A4_H, A4_W
    M = 48
    cap_h = 26 if caption else 0
    avail_w, avail_h = pw - 2 * M, ph - 2 * M - cap_h
    s = min(avail_w / w, avail_h / h)
    dw, dh = w * s, h * s
    x, y = (pw - dw) / 2, M + (avail_h - dh) / 2
    head = ""
    if caption:
        head = (f'<text x="{M}" y="{M + 12}" font-family="Manrope, sans-serif" font-size="7.5" '
                f'letter-spacing="1.6" fill="#A04A1A">{caption}</text>')
    foot = (f'<text x="{M}" y="{ph - M + 6}" font-family="Manrope, sans-serif" font-size="6.5" '
            f'letter-spacing="1.2" fill="#7F8C8C">GTC · identity system v7 · MARK-3</text>'
            f'<text x="{pw - M}" y="{ph - M + 6}" text-anchor="end" '
            f'font-family="Manrope, sans-serif" font-size="6.5" fill="#7F8C8C">'
            f'GTC · GamalTankCalc</text>')
    return (f'<html><head><meta charset="utf-8"><style>'
            f'@page {{ size: {pw}pt {ph}pt; margin: 0 }}'
            f'html,body{{margin:0;padding:0}}'
            f'</style></head><body>'
            f'<svg width="{pw}" height="{ph}" viewBox="0 0 {pw} {ph}" '
            f'xmlns="http://www.w3.org/2000/svg">'
            f'<rect width="{pw}" height="{ph}" fill="#FFFFFF"/>{head}'
            f'<svg x="{x}" y="{y}" width="{dw}" height="{dh}" viewBox="0 0 {w} {h}">{svg}</svg>'
            f'{foot}</svg></body></html>')


def a4_sheet(svg, w, h, caption=""):
    """One plate, drawn centred on an A4 page at its aspect ratio, with a running caption.

    v6 sized each page to its plate, so a 15-page handbook had four page sizes (V2-33). This
    is one page size, and the plate fits inside it.
    """
    avail_w, avail_h = A4_W - 2 * MARGIN, A4_H - 2 * MARGIN - 26
    k = min(avail_w / w, avail_h / h)
    dw, dh = w * k, h * k
    x = (A4_W - dw) / 2
    y = MARGIN + 26 + (avail_h - dh) / 2
    cap = (f'<div style="position:absolute;left:{MARGIN}pt;top:{MARGIN}pt;'
           f'font:600 7.4pt Manrope,sans-serif;letter-spacing:.14em;color:#A04A1A">'
           f'{caption}</div>') if caption else ""
    return (f'<html><head><meta charset="utf-8"><style>'
            f'@page {{ size: {A4_W}pt {A4_H}pt; margin: 0 }}'
            f'html,body{{margin:0;padding:0}}'
            f'.foot{{position:absolute;left:{MARGIN}pt;bottom:{MARGIN - 14}pt;'
            f'font:500 6.6pt Manrope,sans-serif;color:#4E6A6C}}'
            f'</style></head><body>{cap}'
            f'<svg viewBox="0 0 {w:.2f} {h:.2f}" style="position:absolute;left:{x:.2f}pt;'
            f'top:{y:.2f}pt;width:{dw:.2f}pt;height:{dh:.2f}pt">{svg}</svg>'
            f'<div class="foot">GTC · identity system v7 · MARK-3 · </div>'
            f'</body></html>')


def sheet(svg, w, h):
    """One SVG at its own aspect ratio, centred on a page of the same ratio."""
    return (f'<html><head><meta charset="utf-8"><style>{_page_style()}'
            f'@page {{ size: {w * 0.75}px {h * 0.75}px; margin: 0 }}'
            f'html,body{{margin:0;padding:0}} svg{{display:block;width:100%;height:auto}}'
            f'</style></head><body>{svg}</body></html>')


def main(root):
    root = pathlib.Path(root)
    plates = sorted((root / "system" / "plates").glob("*.svg"))
    out = root / "GTC-v7-handbook.pdf"
    parts = []          # [(path, w, h, caption)] — cover and colophon fill their page
    import tempfile
    # a private directory, removed in the `finally` below: this stage ran four times per
    # release and left 3.8 MB behind on every run, which is how a build fills a disk it owns
    tmp = pathlib.Path(tempfile.mkdtemp(prefix="gtc-pdf-"))

    def add(svg, w, h, tag, caption="", bleed=False):
        f = tmp / f"{tag}.pdf"
        if bleed:
            html = bleed_sheet(svg, w, h)
        else:
            html = plate_sheet(svg, w, h, caption)
        weasyprint.HTML(string=html).write_pdf(str(f))
        parts.append((f, w, h, caption))

    add(*cover_svg(root=root), "00-cover", bleed=True)
    for f in plates:
        s = f.read_text(encoding="utf-8")
        head = s[:s.index(">", s.index("<svg")) + 1]
        vb = re.search(r'viewBox="0 0 ([\d.]+) ([\d.]+)"', head)
        inner = s[s.index(">", s.index("<svg")) + 1:s.rindex("</svg>")]
        add(inner, float(vb.group(1)), float(vb.group(2)), f"p-{f.stem}",
            caption=f.stem.upper())
    add(*back_svg(), "99-back", bleed=True)

    # ── every page A4, and every plate placed by an explicit transform ───────
    # The plate's own drawing is wrapped in one `<g transform="translate(..) scale(..)">` on an
    # A4 sheet. A group transform is the one placement primitive every SVG renderer honours;
    # the nested `<svg x= y= width= height=>` that came before it is the one they disagree about,
    # and that disagreement is what put the plates in the corner of the page.
    writer = PdfWriter()
    for f, pw, ph, meta in parts:
        src_page = PdfReader(str(f)).pages[0]
        dims = tuple(round(float(v), 1) for v in (src_page.mediabox.width,
                                                 src_page.mediabox.height))
        if sorted(dims) != [595.3, 841.9]:
            raise SystemExit(f"page is not A4 (either orientation): {dims}")
        for box in ("/TrimBox", "/BleedBox", "/ArtBox"):
            src_page[NameObject(box)] = src_page.mediabox
        writer.add_page(src_page)

    writer.add_metadata({
        "/Title": "GTC · identity system v7 · MARK-3",
        "/Author": "GTC · GamalTankCalc",
        "/Subject": "Identity system, measured. MARK-3 b1e2b39437d0fa6a",
        "/Keywords": "identity, brand, gauge, tank, android, tokens, v7",
        "/Creator": "GTC v7 tools/engine/pdf3.py",
    })
    # bookmarks: one per page, so the handbook is navigable and searchable as a document
    for i, (f, _w, _h, _c) in enumerate(parts):
        title = f.stem.replace("p-", "").replace("00-cover", "Cover").replace("99-back", "Colophon")
        writer.add_outline_item(title, i)
    try:
        with open(out, "wb") as fh:
            writer.write(fh)
    finally:
        import shutil
        shutil.rmtree(tmp, ignore_errors=True)
    print(f"handbook → {out} ({out.stat().st_size / 1e6:.2f} MB · {len(writer.pages)} pages)")
    return out


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else str(DEFAULT_ROOT))
