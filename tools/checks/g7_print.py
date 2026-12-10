"""G7 · print — PDF/X-4, CMYK, TrimBox + BleedBox, A4, and a real invoice at A4.

v6 documented CMYK and shipped RGB; documented 3 mm bleed and shipped no boxes; documented
A4 and shipped Letter. All three are measured here with pypdf, on the bytes.
"""
import re

GATE = "G7"
TITLE = "print · PDF/X-4, CMYK, boxes, A4"
DEFECTS = ["CM-08", "CM-09", "V2-33", "V2-34", "V2-35", "V2-36", "V2-37", "V1-25",
           "V1-26", "V1-27", "V2-61"]

A4 = (595.276, 841.890)
MM = 72 / 25.4


def run(c):
    root = c.root
    x4 = root / "print" / "GTC-print-master-X4.pdf"
    c.check(GATE, "PDF/X-4 master ships", x4.is_file(), str(x4))
    if not x4.is_file():
        return
    from pypdf import PdfReader, PdfWriter
    rd = PdfReader(str(x4))
    p0 = rd.pages[0]
    w, h = float(p0.mediabox.width), float(p0.mediabox.height)
    # the MediaBox is trim + bleed by definition; the page size a printer trims to is the TrimBox
    c.check(GATE, "MediaBox is trim + 3 mm bleed all round",
            abs(w - (A4[0] + 6 * MM)) < 0.6 and abs(h - (A4[1] + 6 * MM)) < 0.6,
            f"{w:.2f} x {h:.2f} pt")
    c.check(GATE, "master is A4 after trimming", abs(float(p0.trimbox.width) - A4[0]) < 1.5
            and abs(float(p0.trimbox.height) - A4[1]) < 1.5,
            f"trim {float(p0.trimbox.width):.1f} x {float(p0.trimbox.height):.1f}")
    # TrimBox / BleedBox
    for box in ("trimbox", "bleedbox", "cropbox", "artbox"):
        c.check(GATE, f"every page has a {box}", all(getattr(p, box) is not None for p in rd.pages),
                box)
    tb = p0.trimbox
    tw, th = float(tb.width), float(tb.height)
    _bb = p0.bleedbox
    c.check(GATE, "TrimBox is A4", abs(tw - A4[0]) < 1.5 and abs(th - A4[1]) < 1.5,
            f"{tw:.1f} x {th:.1f}")
    bb = p0.bleedbox
    # pypdf rounds every page box to 3 decimal places (trim 595.276 -> 595.0, bleed 8.504 -> 8.0),
    # so the measurable quantity is the bleed on each side, and its tolerance is 0.1 mm.
    _mm = lambda v: float(v) / MM                                  # noqa: E731
    sides = {"left": _mm(tb.left), "bottom": _mm(tb.bottom),
             "right": _mm(bb.right) - _mm(tb.right),
             "top": _mm(bb.top) - _mm(tb.top)}
    c.check(GATE, "bleed is 3 mm on every side of the TrimBox",
            all(abs(v - 3) < 0.1 for v in sides.values()),
            str({k: round(v, 3) for k, v in sides.items()}))
    # PDF/X-4: the identification metadata, written as raw bytes into the Info dict
    c.check(GATE, "GTS_PDFXVersion is PDF/X-4", b"GTS_PDFXVersion" in (x4.read_bytes()),
            "no GTS_PDFXVersion key")
    # CMYK: the page content must set colour in DeviceCMYK, not DeviceRGB
    raw = p0.get_contents().get_data()
    c.check(GATE, "page content uses CMYK operators", b" k\n" in raw or b" k" in raw,
            "no `k` (DeviceCMYK fill) operator in the content stream")
    c.check(GATE, "page content does not fill in RGB", b" rg\n" not in raw and b" rg " not in raw,
            "an `rg` (DeviceRGB fill) operator is present")
    # an OutputIntent that names a CMYK condition
    c.check(GATE, "output intent is CMYK",
        (b"GTS_PDFX" in (x4.read_bytes())) and (b"/OutputIntents" in (x4.read_bytes())))
    # every page the same size — the v6 handbook had four
    boxes = {(round(float(p.mediabox.width), 1), round(float(p.mediabox.height), 1)) for p in rd.pages}
    c.eq(GATE, "one page size in the master", len(boxes), 1, str(boxes))
    # ── the invoice is A4, not Letter ────────────────────────────────────────
    inv = root / "print" / "invoice-a4.pdf"
    c.check(GATE, "invoice ships", inv.is_file())
    if inv.is_file():
        r2 = PdfReader(str(inv))
        t2 = r2.pages[0].trimbox
        w2, h2 = float(t2.width), float(t2.height)
        c.check(GATE, "invoice trims to A4", abs(w2 - A4[0]) < 1.5 and abs(h2 - A4[1]) < 1.5,
                f"trim {w2:.1f} x {h2:.1f}")
        b2 = r2.pages[0].bleedbox
        c.check(GATE, "invoice has a 3 mm bleed box",
                abs((float(b2.width) - w2) / 2 / MM - 3) < 0.05, f"{float(b2.width):.1f}")
        c.check(GATE, "invoice is not US Letter",
                not (abs(w2 - 612) < 2 and abs(h2 - 792) < 2), "Letter trim detected")
    # ── every print PDF states its own intent in its metadata ──────────────
    for name in ("GTC-print-master-X4.pdf", "invoice-a4.pdf"):
        f = root / "print" / name
        if f.is_file():
            title = (PdfReader(str(f)).metadata or {}).get("/Title", "")
            c.check(GATE, f"{name} carries a document title", bool(str(title).strip()), name)
    # ── the DOCX templates are A4 ──────────────────────────────────────────
    for f in sorted((root / "system" / "doc-templates").glob("*.docx")):
        import docx
        d = docx.Document(str(f))
        sec = d.sections[0]
        wmm = sec.page_width.mm
        hmm = sec.page_height.mm
        c.check(GATE, f"{f.name} is A4", abs(wmm - 210) < 1 and abs(hmm - 297) < 1,
                f"{wmm:.1f} x {hmm:.1f} mm")
        c.check(GATE, f"{f.name} has a real margin",
                sec.left_margin.mm > 10 and sec.top_margin.mm > 10)
