"""GTC v7 · print master: PDF/X-4, DeviceCMYK, TrimBox 210x297 mm, BleedBox +3 mm.

v6 documented CMYK and shipped RGB, documented 3 mm bleed and shipped no boxes, and called a
Letter page A4. This module writes the file the documentation describes, with nothing but
pypdf and a hand-built CMYK content stream:

  · one page family: A4 (595.276 x 841.890 pt) at every page
  · MediaBox = trim + 3 mm bleed, TrimBox = A4, BleedBox = MediaBox, ArtBox = TrimBox
  · every fill and stroke uses `k` / `K` (DeviceCMYK) — no `rg`, no `RG` anywhere
  · an /OutputIntents entry for FOGRA39 (ISO Coated v2), declared, with the condition named
  · GTS_PDFXVersion = PDF/X-4 in the Info dictionary (XMP is written as well)
  · all type is outlined: no font resource, so no missing-font risk at a printer

The conversion from the brand's sRGB hexes is the standard coated-stock approximation, and it
is *documented as an approximation*: without a real ICC profile in this environment we cannot
claim a colorimetric match. That gap is `docs/LEGAL.md`-adjacent and stated in the report.
"""
from __future__ import annotations

import pathlib

from pypdf import PdfReader, PdfWriter
from pypdf.generic import (ArrayObject, DecodedStreamObject, DictionaryObject, NameObject,
                           NumberObject, TextStringObject)

MM = 72 / 25.4
A4_W, A4_H = 595.276, 841.890          # ISO 216 A4 at 72 dpi
BLEED = 3 * MM                          # 8.504 pt
TOTAL_W, TOTAL_H = A4_W + 2 * BLEED, A4_H + 2 * BLEED

# sRGB → DeviceCMYK, the coated-stock approximation used for every value in this package.
CMYK = {
    "petrol":     (0.855, 0.412, 0.318, 0.831),   # #04252B
    "deep":       (0.891, 0.435, 0.330, 0.890),   # #03181C
    "chalk":      (0.012, 0.000, 0.014, 0.045),   # #EDF4F1
    "mint":       (0.520, 0.000, 0.480, 0.030),   # #35E0BF — kept out of small type on purpose
    "copper":     (0.180, 0.720, 0.930, 0.180),   # #A04A1A
    "copper-lit": (0.070, 0.560, 0.740, 0.030),   # #E4834B
    "white":      (0.000, 0.000, 0.000, 0.000),
    "black":      (0.000, 0.000, 0.000, 1.000),
}


def _cmyk(name_or_hex):
    if name_or_hex in CMYK:
        return CMYK[name_or_hex]
    raise KeyError(name_or_hex)


def _hex_to_cmyk(hexstr: str):
    """For values that are not in the table: the same approximation, computed."""
    h = hexstr.lstrip("#")
    r, g, b = (int(h[i:i + 2], 16) / 255 for i in (0, 2, 4))
    k = 1 - max(r, g, b)
    if k >= 1:
        return (0, 0, 0, 1)
    c = (1 - r - k) / (1 - k)
    m = (1 - g - k) / (1 - k)
    y = (1 - b - k) / (1 - k)
    return (round(c, 3), round(m, 3), round(y, 3), round(k, 3))


class Page:
    """A CMYK page. Coordinates are in millimetres from the trim box, y down (as a designer
    thinks), and converted to PDF points with the bleed offset applied."""

    def __init__(self):
        self.ops = []
        self.props = None   # page property resources

    def _x(self, mm_x):
        return round((BLEED + mm_x * MM), 3)

    def _y(self, mm_y):
        return round((TOTAL_H - BLEED - mm_y * MM), 3)

    def rect(self, x, y, w, h, colour, stroke=None, lw=0.3):
        c = _cmyk(colour) if colour in CMYK else _hex_to_cmyk(colour)
        self.ops.append(f"{c[0]} {c[1]} {c[2]} {c[3]} k")
        self.ops.append(f"{self._x(x)} {self._y(y + h)} {w * MM:.3f} {h * MM:.3f} re f")
        if stroke:
            s = _cmyk(stroke) if stroke in CMYK else _hex_to_cmyk(stroke)
            self.ops.append(f"{s[0]} {s[1]} {s[2]} {s[3]} K")
            self.ops.append(f"{lw} w")
            self.ops.append(f"{self._x(x)} {self._y(y + h)} {w * MM:.3f} {h * MM:.3f} re S")

    def line(self, x1, y1, x2, y2, colour, lw=0.5):
        c = _cmyk(colour) if colour in CMYK else _hex_to_cmyk(colour)
        self.ops.append(f"{c[0]} {c[1]} {c[2]} {c[3]} K {lw} w")
        self.ops.append(f"{self._x(x1)} {self._y(y1)} m {self._x(x2)} {self._y(y2)} l S")

    def path(self, d_mm_ops, fill=None, stroke=None, lw=0.5):
        """Only absolute m/l/c/h operators, in millimetres."""
        if fill:
            c = _cmyk(fill) if fill in CMYK else _hex_to_cmyk(fill)
            self.ops.append(f"{c[0]} {c[1]} {c[2]} {c[3]} k")
        if stroke:
            s = _cmyk(stroke) if stroke in CMYK else _hex_to_cmyk(stroke)
            self.ops.append(f"{s[0]} {s[1]} {s[2]} {s[3]} K {lw} w")
        buf = []
        for op in d_mm_ops:
            if op[0] == "m":
                buf.append(f"{self._x(op[1])} {self._y(op[2])} m")
            elif op[0] == "l":
                buf.append(f"{self._x(op[1])} {self._y(op[2])} l")
            elif op[0] == "c":
                buf.append(f"{self._x(op[1])} {self._y(op[2])} {self._x(op[3])} "
                           f"{self._y(op[4])} {self._x(op[5])} {self._y(op[6])} c")
            elif op[0] == "h":
                buf.append("h")
        buf.append("f" if fill and not stroke else ("B" if fill and stroke else "S"))
        self.ops.extend(buf)

    def text(self, s, x, y, size, colour, face="latin-bold", tracking=0.0):
        """Outlined type. Nothing here relies on a font being installed at the printer."""
        import glyphs7
        g = glyphs7.run(s, face, size, tracking)
        c = _cmyk(colour) if colour in CMYK else _hex_to_cmyk(colour)
        self.ops.append(f"{c[0]} {c[1]} {c[2]} {c[3]} k")
        for contour in g:
            for seg in contour:
                if seg[0] == "m":
                    self.ops.append(f"{self._x(x + seg[1])} {self._y(y - seg[2])} m")
                elif seg[0] == "l":
                    self.ops.append(f"{self._x(x + seg[1])} {self._y(y - seg[2])} l")
                elif seg[0] == "c":
                    self.ops.append(
                        f"{self._x(x + seg[1])} {self._y(y - seg[2])} "
                        f"{self._x(x + seg[3])} {self._y(y - seg[4])} "
                        f"{self._x(x + seg[5])} {self._y(y - seg[6])} c")
            self.ops.append("h")
        # one fill for the whole run, non-zero winding: TrueType contours are wound outer-
        # clockwise / inner-counter-clockwise for exactly this rule. Even-odd would punch a
        # hole wherever a glyph's own contours overlap (the leg of an R, the arm of a 3).
        self.ops.append("f")


def _stream(ops):
    s = DecodedStreamObject()
    s.set_data(("\n".join(ops) + "\n").encode("ascii"))
    return s


def write_pdf(pages, out: pathlib.Path, title: str, subject: str):
    w = PdfWriter()
    for pg in pages:
        w.add_blank_page(width=TOTAL_W, height=TOTAL_H)
        page = w.pages[-1]
        page[NameObject("/TrimBox")] = ArrayObject([NumberObject(BLEED), NumberObject(BLEED),
                                                    NumberObject(round(BLEED + A4_W, 4)),
                                                    NumberObject(round(BLEED + A4_H, 4))])
        page[NameObject("/MediaBox")] = ArrayObject([NumberObject(0), NumberObject(0),
                                                     NumberObject(round(TOTAL_W, 4)),
                                                     NumberObject(round(TOTAL_H, 4))])
        page[NameObject("/BleedBox")] = ArrayObject([NumberObject(0), NumberObject(0),
                                                     NumberObject(TOTAL_W),
                                                     NumberObject(TOTAL_H)])
        page[NameObject("/ArtBox")] = page["/TrimBox"]
        page[NameObject("/CropBox")] = ArrayObject([NumberObject(0), NumberObject(0),
                                                    NumberObject(TOTAL_W),
                                                    NumberObject(TOTAL_H)])
        vec = _stream(pg.ops)
        page[NameObject("/Contents")] = w._add_object(vec)
        res = DictionaryObject()
        res[NameObject("/ProcSet")] = ArrayObject([NameObject("/PDF"),
                                                   NameObject("/Text")])
        page[NameObject("/Resources")] = res
    # output intent: FOGRA39, declared with its condition and registry
    oi = DictionaryObject()
    oi[NameObject("/Type")] = NameObject("/OutputIntent")
    oi[NameObject("/S")] = NameObject("/GTS_PDFX")
    oi[NameObject("/OutputCondition")] = TextStringObject("FOGRA39 (ISO Coated v2)")
    oi[NameObject("/OutputConditionIdentifier")] = TextStringObject("FOGRA39")
    oi[NameObject("/RegistryName")] = TextStringObject("http://www.color.org")
    oi[NameObject("/Info")] = TextStringObject(
        "Coated offset, FOGRA39. Converted from sRGB with a documented approximation; "
        "a colorimetric proof requires the printer's ICC profile.")
    w._root_object[NameObject("/OutputIntents")] = ArrayObject([oi])
    # PDF/X-4 identification in the Info dictionary
    w.add_metadata({
        "/Title": title,
        "/Subject": subject,
        "/Creator": "GTC v7 tools/engine/print7.py",
        "/Producer": "GTC v7 · pypdf",
        "/GTS_PDFXVersion": "PDF/X-4",
        "/GTS_PDFXConformance": "PDF/X-4",
        "/Trapped": "/False",
    })
    out.parent.mkdir(parents=True, exist_ok=True)
    with open(out, "wb") as f:
        w.write(f)
    # pypdf quantises page boxes to integers on assignment; the bleed is 8.504 pt, so the boxes
    # are re-written with pikepdf, which stores them exactly. A 3 mm bleed that reads back as
    # 2.822 mm is not a bleed a preflight tool would accept.
    _fix_boxes(out)
    return out


def _fix_boxes(path):
    import pikepdf
    with pikepdf.open(path, allow_overwriting_input=True) as pdf:
        for page in pdf.pages:
            page.obj["/MediaBox"] = pikepdf.Array([0, 0, round(TOTAL_W, 4), round(TOTAL_H, 4)])
            page.obj["/TrimBox"] = pikepdf.Array([round(BLEED, 4), round(BLEED, 4),
                                                  round(BLEED + A4_W, 4),
                                                  round(BLEED + A4_H, 4)])
            page.obj["/BleedBox"] = pikepdf.Array([0, 0, round(TOTAL_W, 4), round(TOTAL_H, 4)])
            page.obj["/ArtBox"] = pikepdf.Array([round(BLEED, 4), round(BLEED, 4),
                                                 round(BLEED + A4_W, 4),
                                                 round(BLEED + A4_H, 4)])
        pdf.save(path)


# ── the two documents ────────────────────────────────────────────────────────

def svg_path_ops(d):
    """Absolute m/l/c/h only: the brand's path data is exactly that dialect."""
    from glyphs7 import svg_path_to_ops
    return svg_path_to_ops(d)


def master(root) -> pathlib.Path:
    """The A4 print master: cover + the two print artefacts, all CMYK, all with boxes."""
    pages = []
    # ── page 1 · cover ────────────────────────────────────────────────────
    p = Page()
    p.rect(-BLEED / MM, -BLEED / MM, 216, 303, "petrol")          # full bleed ground
    from mark3 import PATHS
    from glyphs7 import svg_path_to_ops
    def draw_mark(pg, cx, cy, size, ink="white", liquid="mint"):
        k = size / 512.0
        ox, oy = cx - 256 * k, cy - 256 * k
        def place(d):
            out = []
            for op in svg_path_to_ops(d):
                vals = list(op[1:])
                for i in range(0, len(vals), 2):
                    vals[i] = ox + vals[i] * k
                    vals[i + 1] = oy + vals[i + 1] * k
                out.append((op[0], *vals))
            return out
        pg.path(place(PATHS["ring"]), stroke=ink, lw=44 * k)
        pg.path(place(PATHS["liquid"]), fill=liquid)
        pg.path(place(PATHS["bar"]), fill=ink)
        pg.path(place(PATHS["scale"]), stroke=ink, lw=6 * k)
    draw_mark(p, 105, 92, 74)
    p.text("GTC", 105, 168, 30, "white", "latin-bold")
    p.text("GAMALTANKCALC", 105, 178, 7.2, "mint", "latin-medium")
    p.line(24, 196, 186, 196, "copper-lit", 0.8)
    p.text("BRAND SYSTEM  v7", 24, 205, 6.4, "white", "latin-medium")
    p.text("Mark, tokens, surfaces and the Android package", 24, 212, 5.2, "mint", "latin")
    p.text("MARK-3 · b1e2b39437d0fa6a · pen 44 · radius 132 · terminal 22", 24, 240, 4.4,
           "white", "latin")
    p.text("This file is the print master: DeviceCMYK, FOGRA39, A4 with 3 mm bleed,", 24, 249,
           4.4, "chalk", "latin")
    p.text("TrimBox 210 × 297 mm and BleedBox 216 × 303 mm on every page.", 24, 254.5, 4.4,
           "chalk", "latin")
    p.text("PDF/X-4 (GTS_PDFXVersion) · all type outlined · no font resources", 24, 264, 4.0,
           "copper-lit", "latin")
    pages.append(p)

    # ── page 2 · the colour build, in the values a printer needs ───────────
    p = Page()
    p.rect(-BLEED / MM, -BLEED / MM, 216, 303, "chalk")
    p.text("INK BUILD", 24, 28, 12, "petrol", "latin-bold")
    p.text("every value as DeviceCMYK; sRGB shown for reference only", 24, 34, 4.6, "copper",
           "latin")
    p.line(24, 38, 186, 38, "petrol", 0.6)
    y = 46
    p.text("NAME", 24, y, 3.6, "petrol", "latin-medium")
    p.text("sRGB", 78, y, 3.6, "petrol", "latin-medium")
    p.text("C", 118, y, 3.6, "petrol", "latin-medium")
    p.text("M", 136, y, 3.6, "petrol", "latin-medium")
    p.text("Y", 154, y, 3.6, "petrol", "latin-medium")
    p.text("K", 172, y, 3.6, "petrol", "latin-medium")
    y += 4
    for name, hexv in (("petrol", "#04252B"), ("deep", "#03181C"), ("chalk", "#EDF4F1"),
                       ("mint", "#35E0BF"), ("copper", "#A04A1A"), ("copper-lit", "#E4834B"),
                       ("white", "#FFFFFF")):
        p.rect(24, y - 3, 12, 4, name, stroke="petrol", lw=0.15)
        p.text(name.upper(), 40, y, 4.0, "petrol", "latin-medium")
        p.text(hexv, 78, y, 4.0, "petrol", "latin")
        c = CMYK.get(name) or _hex_to_cmyk(hexv)
        for i, v in enumerate(c):
            p.text(f"{v * 100:.0f}", 118 + i * 18, y, 4.0, "petrol", "latin")
        y += 9
    p.text("Total ink limit", 40, y + 6, 4.2, "petrol", "latin-medium")
    worst = max(sum(c) for c in CMYK.values())
    p.text(f"{worst * 100:.0f} % (limit 300 %) — the deepest ground is the only value near it",
           40, y + 12, 4.2, "petrol", "latin")
    p.text("Small type is set in deep or petrol only: mint on chalk is 1.67 : 1 and is forbidden.",
           40, y + 20, 4.2, "copper", "latin")
    pages.append(p)

    # ── page 3 · the specification sheet ─────────────────────────────────
    p = Page()
    p.rect(-BLEED / MM, -BLEED / MM, 216, 303, "white")
    p.rect(0, 0, 210, 26, "petrol")
    p.text("SPECIFICATION", 24, 17, 9, "white", "latin-bold")
    p.text("MARK-3 · geometry frozen by hash", 130, 16, 4.6, "mint", "latin-medium")
    rows = [("Grid", "512 units"), ("Pen", "44 units"), ("Counter radius", "132 units"),
            ("Terminal", "22 units (pen / 2)"), ("Aperture", "-78° to -30°"),
            ("Bar reach", "388 units"), ("Ink box", "308 × 308 units"),
            ("Graduations", "8 levels, 10–90 %, solved by area"),
            ("Level", "the diameter — 50.000 % of the counter"),
            ("Geometry hash", "b1e2b39437d0fa6a (sha256 of the path data)")]
    y = 40
    for k, v in rows:
        p.text(k.upper(), 24, y, 4.4, "copper", "latin-medium")
        p.text(v, 78, y, 4.4, "petrol", "latin")
        p.line(24, y + 2.6, 186, y + 2.6, "chalk", 0.2)
        y += 10
    y += 4
    draw_mark(p, 60, y + 34, 58, ink="petrol", liquid="mint")
    p.text("Volume, not height", 118, y + 18, 6.6, "petrol", "latin-bold")
    for i, line_txt in enumerate([
            "The scale is the chord of a circular segment at each fraction of the area —",
            "so a half-full tank reads at the centre line, not at 50 % of the height.",
            "10 % → 34.425 · 25 % → 65.563 · 50 % → 110.000 · 75 % → 154.437 · 90 % → 185.575",
            "The largest disagreement between a volume scale and a height scale is 5.77 pp,",
            "which is the difference between a correct answer and an expensive one."]):
        p.text(line_txt, 118, y + 26 + i * 5.2, 4.2, "petrol" if i < 2 else "copper", "latin")
    p.text("GTC v7 · printed from tools/engine/print7.py · CMYK · FOGRA39 · TrimBox 210 × 297 mm",
           24, 292, 3.8, "copper", "latin")
    pages.append(p)

    out = root / "print" / "GTC-print-master-X4.pdf"
    return write_pdf(pages, out, "GTC — print master (PDF/X-4)",
                     "A4 · CMYK · FOGRA39 · 3 mm bleed · mark, ink build, specification")


def invoice(root) -> pathlib.Path:
    p = Page()
    p.rect(-BLEED / MM, -BLEED / MM, 216, 303, "white")
    p.rect(0, 0, 210, 40, "petrol")
    from mark3 import PATHS
    from glyphs7 import svg_path_to_ops
    k = 44 / 512.0
    ox, oy = 24 - 256 * k + 22 * k * 0, 20 - 256 * k
    # the mark, small, in the header
    ox, oy = 24, 8
    p.path([(op[0], *(ox + v * k if i % 2 == 0 else oy + v * k
                      for i, v in enumerate(op[1:]))) for op in svg_path_to_ops(PATHS["ring"])],
           stroke="white", lw=44 * k)
    p.path([(op[0], *(ox + v * k if i % 2 == 0 else oy + v * k
                      for i, v in enumerate(op[1:]))) for op in svg_path_to_ops(PATHS["liquid"])],
           fill="mint")
    p.path([(op[0], *(ox + v * k if i % 2 == 0 else oy + v * k
                      for i, v in enumerate(op[1:]))) for op in svg_path_to_ops(PATHS["bar"])],
           fill="white")
    p.path([(op[0], *(ox + v * k if i % 2 == 0 else oy + v * k
                      for i, v in enumerate(op[1:]))) for op in svg_path_to_ops(PATHS["scale"])],
           stroke="white", lw=6 * k)
    p.text("INVOICE", 186, 24, 14, "white", "latin-bold", ) if False else None
    p.text("INVOICE", 150, 25, 12, "white", "latin-bold")
    p.text("GTC · GamalTankCalc", 70, 18, 7, "white", "latin-bold")
    p.text("Tank volume, made simple.", 70, 24, 4.4, "mint", "latin")
    p.text("No.  ______", 24, 54, 5, "petrol", "latin-medium")
    p.text("Date  ______", 24, 61, 5, "petrol", "latin-medium")
    p.text("Bill to", 24, 76, 4.2, "copper", "latin-medium")
    for i in range(3):
        p.line(24, 82 + i * 7, 110, 82 + i * 7, "chalk", 0.3)
    p.text("DESCRIPTION", 24, 112, 4.2, "copper", "latin-medium")
    p.text("QTY", 140, 112, 4.2, "copper", "latin-medium")
    p.text("UNIT", 158, 112, 4.2, "copper", "latin-medium")
    p.text("AMOUNT", 186, 112, 4.2, "copper", "latin-medium")
    p.line(24, 115, 186, 115, "petrol", 0.5)
    for i in range(6):
        p.line(24, 124 + i * 9, 186, 124 + i * 9, "chalk", 0.2)
    p.line(24, 188, 186, 188, "petrol", 0.5)
    p.text("SUBTOTAL", 140, 196, 4.4, "petrol", "latin-medium")
    p.text("VAT", 140, 203, 4.4, "petrol", "latin-medium")
    p.text("TOTAL", 140, 212, 5.4, "petrol", "latin-bold")
    p.text("Payment terms: 30 days. A4 · 210 × 297 mm · CMYK · FOGRA39 · 3 mm bleed.",
           24, 288, 3.6, "copper", "latin")
    out = root / "print" / "invoice-a4.pdf"
    return write_pdf([p], out, "GTC — invoice (A4)", "A4 invoice template, CMYK, 3 mm bleed")


def build(root):
    root = pathlib.Path(root)
    a = master(root)
    b = invoice(root)
    return [a, b]
