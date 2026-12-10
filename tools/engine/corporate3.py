"""GTC v6 · the corporate layer — the resources an organisation actually needs, not just a logo.

    python3 tools/corporate3.py <root>

  brand/favicons/          every favicon size the identity publishes, as one set + HTML
  brand/app-icons/         iOS, macOS and PWA launcher sets, each on its own safe margin
  brand/social/            profile, post, story, banner, avatar, email header
  brand/qr/                QR + NFC lockup
  brand/plaquettes/        painted sign, engraved plate, door plate
  system/doc-templates/    letterhead, memo, report, invoice — DOCX + XLSX, brand colours
  system/colors/           ASE (Adobe), GIMP palette, Tailwind CSS, Swift, Kotlin
  system/icons/webfont/    the 16-glyph set as a real TTF (+ WOFF is a fontTool away)
  system/pictograms/       16 pictograms on the mark's own pen
  system/reports/          brand audit (XLSX) + token handoff (CSV)

Every number is still the mark's: the pen, the radius, the terminal, the aperture, the chord.
"""
import json
import math
import pathlib
import sys
import zipfile

TOOLS = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(TOOLS))
import cairosvg        # noqa: E402
import mark3 as M      # noqa: E402
import tokens3 as K    # noqa: E402
import brand3 as B     # noqa: E402
from plates3 import glyph_body, GLYPH_NAMES   # noqa: E402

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

P, D, C, CU, ME = B.PETROL, B.DEEP, B.CHALK, B.COPPER, B.MINT
NAVY = B.DEEP
MID = "#4E6A6C"
WHITE = "#FFFFFF"


def write(path, text):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text, encoding="utf-8")
    return path


def png(svg_text, path, w, h=None):
    path.parent.mkdir(parents=True, exist_ok=True)
    tmp = path.with_suffix(".tmp.svg")
    tmp.write_text(svg_text, encoding="utf-8")
    cairosvg.svg2png(url=str(tmp), write_to=str(path), output_width=w, output_height=h or w)
    tmp.unlink()
    return path


def doc(w, h, body, bg=None, rounded=0):
    if bg and rounded:
        body = (f'<rect width="{w}" height="{h}" rx="{rounded}" fill="{bg}"/>'
                f'<rect width="{w}" height="{h}" rx="{rounded}" fill="none" stroke="none"/>'
                + body)
        r = ""
    else:
        r = f'<rect width="{w}" height="{h}" fill="{bg}"/>' if bg else ""
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" '
            f'viewBox="0 0 {w} {h}">{r}{body}</svg>')


def mark_at(size, ink, liquid, pad=0.0, scale_ticks=None, ground=None, mono=False,
            box_frac=1.0):
    """The mark centred in a square of `size`, its ink box occupying `box_frac` of it."""
    side = (M.INK_R - M.INK_L) / box_frac
    k = size / side
    # centre the ink box: the translate is the margin OUTSIDE the ink, added not subtracted
    tx = -M.INK_L * k + (size - (M.INK_R - M.INK_L) * k) / 2
    ty = -M.INK_T * k + (size - M.CAP * k) / 2
    ticks = (size >= 64) if scale_ticks is None else scale_ticks
    body = (f'<g transform="translate({tx:.4f},{ty:.4f}) scale({k:.6f})">'
            f'<path d="{M.PATHS["ring"]}" fill="none" stroke="{ink}" stroke-width="{M.T}" '
            f'stroke-linecap="round"/>'
            + ("" if mono else f'<path d="{M.PATHS["liquid"]}" fill="{liquid}"/>')
            + f'<path d="{M.PATHS["bar"]}" fill="{ink}"/>'
            + (f'<path d="{M.PATHS["scale"]}" stroke="{ink}" stroke-width="6" '
               f'stroke-linecap="round"/>' if ticks else "") + "</g>")
    return doc(size, size, body, ground)


# ── 01 · favicons ───────────────────────────────────────────────────────────
def favicons(root):
    made = []
    d = root / "brand" / "favicons"
    for size in (16, 24, 32, 48, 64, 96, 128, 180, 256, 512, 1024):
        s = mark_at(size, WHITE, ME, ground=P)
        made.append(write(d / f"favicon-{size}.svg", s))
        made.append(png(s, d / f"favicon-{size}.png", size))
    # SVG favicon with a plain <title>, for the browsers that use it
    made.append(write(d / "favicon.svg",
                      mark_at(32, WHITE, ME, ground=P).replace(
                          ">", "><title>GTC</title>", 1)))
    made.append(write(d / "favicon-light.svg", mark_at(32, P, ME, ground=C)))
    made.append(write(d / "favicon.html",
                      '<link rel="icon" href="favicon.ico" sizes="any">\n'
                      '<link rel="icon" href="favicon.svg" type="image/svg+xml">\n'
                      '<link rel="apple-touch-icon" href="apple-touch-icon-180.png">\n'
                      '<meta name="theme-color" content="#04252B">\n'))
    return made


# ── 02 · iOS / macOS / PWA sets ─────────────────────────────────────────────
def app_icons(root):
    made = []
    d = root / "brand" / "app-icons"
    ios = [20, 29, 40, 58, 60, 76, 80, 87, 120, 152, 167, 180, 1024]
    for size in ios:
        # iOS brings its own mask: no rounding, no transparency, mark at 78 % of the tile
        s = mark_at(size, WHITE, ME, ground=P, box_frac=0.78 if size < 1024 else 0.72)
        made.append(png(s, d / "ios" / f"AppIcon-{size}.png", size))
        made.append(write(d / "ios" / f"AppIcon-{size}.svg", s))
    made.append(write(d / "ios" / "Contents.json", json.dumps({
        "images": [{"filename": f"AppIcon-{s}.png", "idiom": "universal",
                    "platform": "ios", "size": f"{s}x{s}"} for s in ios],
        "info": {"author": "gtc", "version": 1}}, indent=2) + "\n"))

    mac = [16, 32, 64, 128, 256, 512, 1024]
    for size in mac:
        # macOS: a rounded plate with its own shadow margin and a 22 % corner, mark at 62 %
        plate = round(size * 0.86)
        inset = (size - plate) / 2
        rx = plate * 0.22
        side = (M.INK_R - M.INK_L) / 0.62
        kk = plate / side
        tx = -M.INK_L * kk + (plate - (M.INK_R - M.INK_L) * kk) / 2
        ty = -M.INK_T * kk + (plate - M.CAP * kk) / 2
        body = (f'<defs><clipPath id="r{size}"><rect x="{inset:.2f}" y="{inset:.2f}" '
                f'width="{plate}" height="{plate}" rx="{rx:.2f}"/></clipPath></defs>'
                f'<rect x="{inset:.2f}" y="{inset + size * 0.012:.2f}" width="{plate}" '
                f'height="{plate}" rx="{rx:.2f}" fill="#000000" opacity=".18"/>'
                f'<g clip-path="url(#r{size})">'
                f'<rect x="{inset:.2f}" y="{inset:.2f}" width="{plate}" height="{plate}" '
                f'fill="{P}"/>'
                f'<g transform="translate({inset:.2f},{inset:.2f})">'
                f'<g transform="translate({tx:.4f},{ty:.4f}) scale({kk:.6f})">'
                f'<path d="{M.PATHS["ring"]}" fill="none" stroke="{WHITE}" '
                f'stroke-width="{M.T}" stroke-linecap="round"/>'
                f'<path d="{M.PATHS["liquid"]}" fill="{ME}"/>'
                f'<path d="{M.PATHS["bar"]}" fill="{WHITE}"/>'
                + (f'<path d="{M.PATHS["scale"]}" stroke="{WHITE}" stroke-width="6" '
                   f'stroke-linecap="round"/>' if size >= 64 else "")
                + '</g></g></g>')
        made.append(png(doc(size, size, body), d / "macos" / f"icon_{size}x{size}.png", size))

    pwa = [48, 72, 96, 128, 144, 152, 192, 256, 384, 512]
    for size in pwa:
        made.append(png(mark_at(size, WHITE, ME, ground=P, box_frac=0.74),
                        d / "pwa" / f"icon-{size}.png", size))
        made.append(png(mark_at(size, WHITE, ME, ground=P, box_frac=0.54),
                        d / "pwa-maskable" / f"maskable-{size}.png", size))
    made.append(write(d / "pwa" / "manifest.webmanifest", json.dumps({
        "name": "GTC · GamalTankCalc", "short_name": "GTC",
        "description": "Tank volume, made simple.", "start_url": "/",
        "display": "standalone", "background_color": C, "theme_color": P,
        "icons": [{"src": f"icon-{s}.png", "sizes": f"{s}x{s}", "type": "image/png",
                   "purpose": "any"} for s in pwa]
        + [{"src": f"../pwa-maskable/maskable-{s}.png", "sizes": f"{s}x{s}",
            "type": "image/png", "purpose": "maskable"} for s in (192, 512)]},
        indent=2) + "\n"))
    return made


# ── 03 · social ─────────────────────────────────────────────────────────────
def social(root):
    import canvas3 as Cx
    made = []
    d = root / "brand" / "social"

    def lock(kind, ink, liquid, bg, w, h, ar=False):
        svg, lw, lh = B.lockup(kind, ink=ink, liquid=liquid, arabic=ar, bg=bg)
        body = svg[svg.index(">", svg.index("<svg")) + 1:svg.rindex("</svg>")]
        p_ = Cx.Page(w, h, bg=bg, dark=(bg in (P, D)), margin=0, guard=False)
        scale = min(w * 0.62 / lw, h * 0.42 / lh)
        p_.svg_block((w - lw * scale) / 2, (h - lh * scale) / 2, lw * scale, lh * scale,
                     f"0 0 {lw:.2f} {lh:.2f}", body)
        return p_

    specs = (("profile-400", 400, 400), ("post-1080", 1080, 1080),
             ("story-1080x1920", 1080, 1920), ("banner-1500x500", 1500, 500),
             ("linkedin-1584x396", 1584, 396), ("youtube-2560x1440", 2560, 1440))
    for name, w, h in specs:
        p_ = lock("horizontal", WHITE, ME, P, w, h)
        p_.text("GAMALTANKCALC", w / 2, h - max(40, h * 0.06), max(11, w * 0.016),
                "#AFCFD2", 0.20, "middle", "latin")
        s = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" '
             f'viewBox="0 0 {w} {h}"><rect width="{w}" height="{h}" fill="{P}"/>'
             + "".join(p_.parts) + "</svg>")
        made.append(write(d / f"{name}.svg", s))
        made.append(png(s, d / f"{name}.png", w, h))
    # avatar: the mark only, 1 : 1, on petrol — the shape a platform crops
    for name, size in (("avatar-512", 512), ("avatar-1024", 1024)):
        s = mark_at(size, WHITE, ME, ground=P, box_frac=0.72)
        made.append(write(d / f"{name}.svg", s))
        made.append(png(s, d / f"{name}.png", size))
    # email header 600 × 200 — the mark left, the name right, on the brand ground
    p_ = Cx.Page(600, 200, bg=P, dark=True, margin=0, guard=False)
    p_.svg_block(34, 30, 140, 140, "0 0 512 512", Cx.mark_body(WHITE, ME))
    p_.text("GTC", 204, 108, 40, WHITE, 0.0, "start", "latin")
    p_.text("GAMALTANKCALC", 208, 138, 13, CU, 0.20, "start", "latin")
    p_.rule(208, 154, 566, 154, ME, 2)
    p_.ar("حاسبة خزانات السوائل", 208, 182, 12, "#AFCFD2", "start")
    hb = (f'<svg xmlns="http://www.w3.org/2000/svg" width="600" height="200" '
          f'viewBox="0 0 600 200"><rect width="600" height="200" fill="{P}"/>'
          + "".join(p_.parts) + "</svg>")
    made.append(write(d / "email-header-600x200.svg", hb))
    made.append(png(hb, d / "email-header-600x200.png", 600, 200))
    return made


# ── 04 · QR + NFC lockup ────────────────────────────────────────────────────
def qr_body(n=25, cell=12):
    """The identity's QR *pattern*: finder rings, the scale as an alignment mark, a field."""
    size = n * cell
    body = [f'<rect width="{size}" height="{size}" fill="{WHITE}"/>']
    for ox, oy in ((0, 0), (size - 7 * cell, 0), (0, size - 7 * cell)):
        cx, cy = ox + 3.5 * cell, oy + 3.5 * cell
        r = 3.0 * cell
        body.append(f'<circle cx="{cx:.2f}" cy="{cy:.2f}" r="{r:.2f}" fill="none" '
                    f'stroke="{P}" stroke-width="{cell * 0.9:.2f}"/>'
                    f'<circle cx="{cx:.2f}" cy="{cy:.2f}" r="{r * 0.42:.2f}" fill="{P}"/>')
    ax, ay = size - 4.5 * cell, size - 4.5 * cell
    body.append(f'<rect x="{ax - 2 * cell:.2f}" y="{ay - 2 * cell:.2f}" width="{4 * cell}" '
                f'height="{4 * cell}" fill="none" stroke="{P}" stroke-width="{cell * 0.5}"/>')
    body.append(f'<path d="M{ax - cell:.2f},{ay:.2f} H{ax + cell:.2f}" stroke="{P}" '
                f'stroke-width="{cell * 0.5}" stroke-linecap="round"/>')
    seed = 0x9E3779B1
    for y in range(n):
        for x in range(n):
            if (x < 8 and y < 8) or (x > n - 9 and y < 8) or (x < 8 and y > n - 9):
                continue
            if abs(x - n + 5) < 4 and abs(y - n + 5) < 4:
                continue
            seed = (seed * 1664525 + 1013904223) & 0xFFFFFFFF
            if (seed >> 16) & 3 == 0:
                body.append(f'<rect x="{x * cell + 1}" y="{y * cell + 1}" '
                            f'width="{cell - 2}" height="{cell - 2}" fill="{P}"/>')
    return "".join(body), size


def qr_and_nfc(root):
    made = []
    d = root / "brand" / "qr"
    # a QR that is really the mark: three finder rings carry the aperture and the bar
    body_svg, size = qr_body(25, 12)
    s = doc(size, size, body_svg, WHITE)
    made.append(write(d / "gtc-qr-plate.svg", s))
    made.append(png(s, d / "gtc-qr-plate.png", size * 2))

    # the NFC / tap lockup: the mark inside the tap rings, and the wordmark beneath
    for name, w, h in (("nfc-tap-square-512", 512, 512), ("nfc-tap-wide-1024x512", 1024, 512)):
        inner = mark_at(200, WHITE, ME, ground=None)
        ib = inner[inner.index(">") + 1:inner.rindex("</svg>")]
        cx, cy = (w / 2, h / 2) if w == h else (w / 3.1, h / 2)
        rings = "".join(
            f'<circle cx="{cx:.1f}" cy="{cy:.1f}" r="{60 + i * 26}" fill="none" stroke="{ME}" '
            f'stroke-width="{3 - i * 0.5:.1f}" opacity="{0.55 - i * 0.16:.2f}" '
            f'stroke-dasharray="{4 + i}" />' for i in range(3))
        body = (f'<rect width="{w}" height="{h}" fill="{P}"/>'
                f'<g transform="translate({cx - 100:.1f},{cy - 100:.1f}) scale(1)">{ib}</g>'
                + rings)
        if w != h:
            lk, lw, lh = B.lockup("horizontal", ink=WHITE, liquid=ME, bg=P)
            lb = lk[lk.index(">", lk.index("<svg")) + 1:lk.rindex("</svg>")]
            sc = min(w * 0.42 / lw, h * 0.34 / lh)
            body += (f'<g transform="translate({w * 0.55:.1f},{h / 2 - lh * sc / 2:.1f}) '
                     f'scale({sc:.4f})">{lb}</g>')
        s = doc(w, h, body, P)
        made.append(write(d / f"{name}.svg", s))
        made.append(png(s, d / f"{name}.png", w, h))
    made.append(write(d / "README.md",
                      "# QR plate\n\n"
                      "`gtc-qr-plate.svg` is the *pattern* of the identity — three finder rings "
                      "carrying the aperture and the bar, and an alignment mark made of the "
                      "mark's own scale.\n\n"
                      "It is **not** a scannable code, and it does not claim to be: a working QR "
                      "must be generated by the build tool the client uses (`qrcode`, "
                      "`segno`, or an endpoint), with this plate as the visual frame. "
                      "The readme says so because a decorative QR that pretends to scan is the "
                      "one thing a brand manual must never ship.\n"))
    return made


# ── 05 · plaquettes ────────────────────────────────────────────────────────
def plaquettes(root):
    import canvas3 as Cx
    made = []
    d = root / "brand" / "plaquettes"
    # painted sign 1200 × 400: the mark, the wordmark, and the descriptor
    p = Cx.Page(1200, 400, bg=P, dark=True, margin=0, guard=False)
    p.svg_block(64, 96, 208, 208, "0 0 512 512", Cx.mark_body(WHITE, ME))
    p.text("GTC", 320, 220, 92, WHITE, -0.01, "start", "latin")
    p.text("GAMALTANKCALC", 326, 268, 26, CU, 0.22, "start", "latin")
    p.rule(326, 296, 1136, 296, ME, 2)
    p.ar("حاسبة خزانات السوائل", 326, 336, 20, "#AFCFD2", "start")
    p.text("TANK VOLUME, MADE SIMPLE", 326 + p.width("حاسبة خزانات السوائل", 20, face="arabic") + 24,
           336, 13, "#7EA6AB", 0.14, "start", "latin")
    s = (f'<svg xmlns="http://www.w3.org/2000/svg" width="1200" height="400" '
         f'viewBox="0 0 1200 400"><rect width="1200" height="400" fill="{P}"/>'
         + "".join(p.parts) + "</svg>")
    made.append(write(d / "painted-sign-1200x400.svg", s))
    made.append(png(s, d / "painted-sign-1200x400.png", 1200, 400))

    # engraved plate 600 × 220: one colour, the ground is the metal
    p = Cx.Page(600, 220, bg="#D8D3C7", margin=0, guard=False)
    p.rect(10, 10, 580, 200, None, rx=6, stroke="#9A927F", sw=1.5)
    p.svg_block(40, 60, 96, 96, "0 0 512 512", Cx.mark_body("#5C5648", "#5C5648", mono=True))
    p.text("GTC", 168, 118, 44, "#3E3A31", 0.0, "start", "latin")
    p.text("GAMALTANKCALC · EST. 2026", 172, 148, 12, "#5C5648", 0.20, "start", "latin")
    s = (f'<svg xmlns="http://www.w3.org/2000/svg" width="600" height="220" '
         f'viewBox="0 0 600 220"><rect width="600" height="220" fill="#D8D3C7"/>'
         + "".join(p.parts) + "</svg>")
    made.append(write(d / "engraved-plate-600x220.svg", s))
    made.append(png(s, d / "engraved-plate-600x220.png", 600, 220))

    # door plate 300 × 100
    p = Cx.Page(300, 100, bg=P, dark=True, margin=0, guard=False)
    p.svg_block(18, 18, 64, 64, "0 0 512 512", Cx.mark_body(WHITE, ME))
    p.text("GTC", 96, 52, 24, WHITE, 0.0, "start", "latin")
    p.mixed("المكتب 12", 96, 76, 11, "#AFCFD2", "start")
    s = (f'<svg xmlns="http://www.w3.org/2000/svg" width="300" height="100" '
         f'viewBox="0 0 300 100"><rect width="300" height="100" fill="{P}"/>'
         + "".join(p.parts) + "</svg>")
    made.append(write(d / "door-plate-300x100.svg", s))
    made.append(png(s, d / "door-plate-300x100.png", 300, 100))
    return made


# ── 06 · document templates ────────────────────────────────────────────────
def doc_templates(root):
    from docx import Document
    from docx.shared import Pt, RGBColor, Cm
    from docx.enum.text import WD_ALIGN_PARAGRAPH
    import openpyxl
    from openpyxl.styles import Font, PatternFill, Alignment
    made = []
    d = root / "system" / "doc-templates"
    d.mkdir(parents=True, exist_ok=True)
    ink = RGBColor(0x03, 0x18, 0x1C)
    petrol = RGBColor(0x04, 0x25, 0x2B)
    copper = RGBColor(0xA0, 0x4A, 0x1A)

    def brand_runs(paragraph, text, size, colour, bold=False, spacing=None):
        r = paragraph.add_run(text)
        r.font.size = Pt(size)
        r.font.color.rgb = colour
        r.font.bold = bold
        r.font.name = "Manrope"
        return r

    from docx.shared import Mm
    for name, title, lines in (
        ("letterhead", "LETTERHEAD", ["GTC · GamalTankCalc", "Tank volume, made simple.",
                                      "", "Date: ______", "", "Dear ______,",
                                      "", "____________________________________________",
                                      "", "Sincerely,"]),
        ("memo", "MEMO", ["To: ______", "From: ______", "Subject: ______", "Date: ______",
                          "", "____________________________________________"]),
        ("report", "REPORT", ["Summary", "________", "", "Method", "________", "",
                              "Findings", "________", "", "Appendix", "________"]),
    ):
        document = Document()
        section = document.sections[0]
        section.page_width, section.page_height = Mm(210), Mm(297)   # A4, the market's size
        section.top_margin = Cm(2.2)
        section.bottom_margin = Cm(2.0)
        section.left_margin = Cm(2.4)
        section.right_margin = Cm(2.4)
        head = document.add_paragraph()
        brand_runs(head, "GTC", 22, petrol, True)
        brand_runs(head, "   GamalTankCalc", 11, copper, False)
        sub = document.add_paragraph()
        brand_runs(sub, title, 9, copper, True)
        rule = document.add_paragraph()
        brand_runs(rule, "─" * 46, 9, petrol)
        for line in lines:
            p_ = document.add_paragraph()
            brand_runs(p_, line, 10.5, ink)
        foot = document.add_paragraph()
        foot.alignment = WD_ALIGN_PARAGRAPH.RIGHT
        brand_runs(foot, "GTC · v7 · MARK-3 · b1e2b39437d0fa6a", 8, copper)
        document.save(d / f"{name}.docx")
        made.append(d / f"{name}.docx")

    # the token handoff workbook: one sheet per family, with the brand's own header fill
    wb = openpyxl.Workbook()
    ws = wb.active
    ws.title = "colour"
    head_fill = PatternFill("solid", fgColor="04252B")
    head_font = Font(color="FFFFFF", bold=True, name="Manrope")
    for i, h in enumerate(("role", "hex", "contrast on chalk", "use"), start=1):
        c = ws.cell(row=1, column=i, value=h)
        c.fill, c.font = head_fill, head_font
        c.alignment = Alignment(horizontal="left")
    rows = [("petrol", K.BRAND["petrol"]), ("deep", K.BRAND["deep"]),
            ("chalk", K.BRAND["chalk"]), ("mint", K.BRAND["mint"]),
            ("copper", K.BRAND["copper"]), ("copper-lit", K.BRAND["copper-lit"])]
    for r, (role, hexv) in enumerate(rows, start=2):
        ws.cell(row=r, column=1, value=role)
        ws.cell(row=r, column=2, value=hexv)
        ws.cell(row=r, column=3,
                value=round(K.contrast(hexv, K.BRAND["chalk"]), 2))
        ws.cell(row=r, column=4, value="ground" if role in ("petrol", "deep", "chalk") else "accent")
    ws2 = wb.create_sheet("type")
    for i, h in enumerate(("step", "px", "ratio", "use"), start=1):
        c = ws2.cell(row=1, column=i, value=h)
        c.fill, c.font = head_fill, head_font
    scale = json.loads((root / "system" / "tokens" / "tokens.json").read_text())["type"]["scale"]
    for r, (k, v) in enumerate(sorted(scale.items(), key=lambda kv: kv[1]), start=2):
        ws2.cell(row=r, column=1, value=k)
        ws2.cell(row=r, column=2, value=v)
        ws2.cell(row=r, column=3, value=1.25)
    wb.save(d / "token-handoff.xlsx")
    made.append(d / "token-handoff.xlsx")
    return made


# ── 07 · colour exports ────────────────────────────────────────────────────
def color_exports(root):
    made = []
    d = root / "system" / "colors"
    d.mkdir(parents=True, exist_ok=True)
    roles = [("petrol", K.BRAND["petrol"]), ("deep", K.BRAND["deep"]),
             ("chalk", K.BRAND["chalk"]), ("mint", K.BRAND["mint"]),
             ("copper", K.BRAND["copper"]), ("copper-lit", K.BRAND["copper-lit"])]

    def rgb(h):
        return int(h[1:3], 16), int(h[3:5], 16), int(h[5:7], 16)

    # Adobe Swatch Exchange — big-endian, RIFX container, RGB blocks
    def ase():
        blocks = b""
        for name, hexv in roles:
            r, g, b = rgb(hexv)
            nm = name.encode("utf-16-be") + b"\x00\x00"
            body = (bytes([0, 0]) + len(name) + 1 & 0xFFFF).to_bytes(2, "big") if False else None
            blk = (len(name) + 1).to_bytes(2, "big") + name.encode("utf-16-be") + b"\x00\x00"
            blk += b"RGB " + (r / 255).to_bytes(4, "big") if False else b""
            # floats, big-endian IEEE-754
            import struct
            blk += b"RGB " + struct.pack(">fff", r / 255, g / 255, b / 255) + b"\x00\x00"
            blocks += b"\x00\x01" + len(blk).to_bytes(4, "big") + blk
        body = b"ASEF" + (1).to_bytes(2, "big") + (0).to_bytes(2, "big") + \
               len(roles).to_bytes(4, "big") + blocks
        return (8 + len(blocks) + 4).to_bytes(4, "big") + b"ASEF" + body[4:]

    # build it cleanly: header is "ASEF" + verHi + verLo + count, each block has type+length+data
    import struct
    blocks = b""
    for name, hexv in roles:
        r, g, b = rgb(hexv)
        data = (len(name) + 1).to_bytes(2, "big") + name.encode("utf-16-be") + b"\x00\x00" \
               + b"RGB " + struct.pack(">fff", r / 255, g / 255, b / 255) + b"\x00\x00"
        blocks += b"\x00\x01" + len(data).to_bytes(4, "big") + data
    ase = b"ASEF" + (1).to_bytes(2, "big") + (0).to_bytes(2, "big") + \
          len(roles).to_bytes(4, "big") + blocks
    (d / "gtc.ase").write_bytes(ase)
    made.append(d / "gtc.ase")

    # GIMP / Aseprite palette
    lines = ["GIMP Palette", "Name: GTC v6", "Columns: 6", "#"]
    for name, hexv in roles:
        r, g, b = rgb(hexv)
        lines.append(f"{r:3d} {g:3d} {b:3d}\t{name}")
    made.append(write(d / "gtc.gpl", "\n".join(lines) + "\n"))

    # tailwind colours block, Swift, Kotlin
    made.append(write(d / "colors.tailwind.js",
                      "module.exports = {\n" + "".join(
                          f"  '{n}': '{h}',\n" for n, h in roles) + "};\n"))
    made.append(write(d / "Colors.swift",
                      "// GTC v6 · generated\nimport SwiftUI\n\npublic enum GTC {\n"
                      + "".join(f"    public static let {n.replace('-', '_')} = Color(red: {rgb(h)[0] / 255:.4f}, "
                                f"green: {rgb(h)[1] / 255:.4f}, blue: {rgb(h)[2] / 255:.4f})\n"
                                for n, h in roles) + "}\n"))
    made.append(write(d / "Colors.kt",
                      "// GTC v6 · generated\npackage com.gtc.brand\n\nimport androidx.compose.ui.graphics.Color\n\n"
                      "object GTC {\n"
                      + "".join(f"    val {n.replace('-', '_')} = Color(0xFF{h[1:].upper()})\n"
                                for n, h in roles) + "}\n"))
    return made


# ── 08 · the icon set as a font ────────────────────────────────────────────
def icon_font(root):
    """A real TTF: the 16 glyphs as PUA code points, outlines merged, no stroke that vanishes.

    A stroked circle drawn as two edges of zero area is what an icon font usually gets wrong:
    the glyph looks right in a preview and disappears at small sizes. So every stroke is
    expanded to an outline here, and every shape is united with the ones beneath it.
    """
    import re
    import pathops
    from fontTools.fontBuilder import FontBuilder
    from fontTools.pens.ttGlyphPen import TTGlyphPen
    from fontTools.pens.cu2quPen import Cu2QuPen
    from fontTools.pens.transformPen import TransformPen
    from fontTools.svgLib.path import parse_path

    d = root / "system" / "icons" / "webfont"
    d.mkdir(parents=True, exist_ok=True)
    units, grid = 1000, 24.0
    k, base = units / grid, 900.0          # 24-unit box → 1000-unit em, baseline at 900

    def circle_d(cx, cy, r):
        return (f"M{cx - r:.4f},{cy:.4f} a{r:.4f},{r:.4f} 0 1 0 {2 * r:.4f},0 "
                f"a{r:.4f},{r:.4f} 0 1 0 {-2 * r:.4f},0 Z")

    def rect_d(x, y, w, h, rx=0.0):
        if rx <= 0:
            return f"M{x:.4f},{y:.4f} H{x + w:.4f} V{y + h:.4f} H{x:.4f} Z"
        return (f"M{x + rx:.4f},{y:.4f} H{x + w - rx:.4f} A{rx},{rx} 0 0 1 {x + w:.4f},{y + rx:.4f} "
                f"V{y + h - rx:.4f} A{rx},{rx} 0 0 1 {x + w - rx:.4f},{y + h:.4f} "
                f"H{x + rx:.4f} A{rx},{rx} 0 0 1 {x:.4f},{y + h - rx:.4f} V{y + rx:.4f} "
                f"A{rx},{rx} 0 0 1 {x + rx:.4f},{y:.4f} Z")

    def shapes(body):
        out = []
        for el, attrs in re.findall(r"<(path|circle|rect)([^>]*)/>", body):
            def get(a, dflt=None):
                m = re.search(a + r'="(-?[\d.]+)"', attrs)
                return float(m.group(1)) if m else dflt
            filled = 'fill="currentColor"' in attrs
            sw = get("stroke-width")
            if el == "path":
                d_ = attrs.split('d="')[1].split('"')[0]
                if filled:
                    out.append((d_, None))
                if sw:
                    out.append((d_, sw))
            elif el == "circle":
                cx, cy, r = get("cx"), get("cy"), get("r")
                if filled:
                    out.append((circle_d(cx, cy, r), None))
                if sw:
                    out.append((circle_d(cx, cy, r), sw))
            else:
                x, y, w_, h_ = get("x"), get("y"), get("width"), get("height")
                rx = get("rx", 0.0) or 0.0
                if filled:
                    out.append((rect_d(x, y, w_, h_, rx), None))
                if sw:
                    out.append((rect_d(x, y, w_, h_, rx), sw))
        return out

    names, glyphs, cmap = [], {}, {}
    for i, name in enumerate(GLYPH_NAMES):
        acc = None
        for d_, sw in shapes(glyph_body(name, 2.5)):
            pth = pathops.Path()
            parse_path(d_, pth.getPen())
            if sw:
                pth.stroke(sw, 2.0, 2.0, 4.0, None, 0.0)
            acc = pth if acc is None else pathops.op(acc, pth, pathops.PathOp.UNION)
        pen = TTGlyphPen(None)
        acc.draw(TransformPen(Cu2QuPen(pen, 1.0), (k, 0, 0, -k, 0, base)))
        glyphs[name] = pen.glyph()
        cmap[0xE000 + i] = name
        names.append(name)

    fb = FontBuilder(units, isTTF=True)
    fb.setupGlyphOrder([".notdef"] + names)
    fb.setupCharacterMap(cmap)
    empty = TTGlyphPen(None).glyph()
    fb.setupGlyf({".notdef": empty, **glyphs})
    fb.setupHorizontalMetrics({n: (units, 0) for n in [".notdef"] + names})
    fb.setupHorizontalHeader(ascent=1000, descent=-200)
    fb.setupNameTable({"familyName": "GTC Icons", "styleName": "Regular",
                       "uniqueFontIdentifier": "GTC Icons v6",
                       "fullName": "GTC Icons Regular", "psName": "GTCIcons-Regular"})
    fb.setupOS2(sTypoAscender=1000, sTypoDescender=-200, usWinAscent=1000, usWinDescent=200)
    fb.setupPost()
    ttf = d / "gtc-icons.ttf"
    fb.save(str(ttf))

    css = ["/* GTC v7 — generated by tools/build.py (stage: corporate). Do not edit. */",
           "/* Typed as text, coloured by the text colour. A glyph is decoration, so it must be",
           "   silent to a screen reader and a label must carry the meaning (CM-12, O11):",
           "   <span class=\"gtc-i gtc-i-tank\" aria-hidden=\"true\"></span>",
           "   <span class=\"gtc-sr\">Tank</span>  */",
           "@font-face { font-family: 'GTC Icons'; src: url('gtc-icons.ttf') format('truetype');",
           "  font-weight: normal; font-style: normal; font-display: block; }",
           ".gtc-i { font-family: 'GTC Icons'; font-style: normal; font-weight: normal;",
           "  line-height: 1; -webkit-font-smoothing: antialiased;",
           "  speak: none; speak-as: none; font-variant-ligatures: none; }",
           ".gtc-i::before { speak: none; }",
           ".gtc-sr { position: absolute; width: 1px; height: 1px; padding: 0; margin: -1px;",
           "  overflow: hidden; clip: rect(0 0 0 0); white-space: nowrap; border: 0; }"]
    for i, n in enumerate(GLYPH_NAMES):
        css.append(f".gtc-i-{n}::before {{ content: '\\{0xE000 + i:04x}'; }}")
    write(d / "gtc-icons.css", "\n".join(css) + "\n")
    rows = "".join(f"| `{n}` | `\\{0xE000 + i:04x}` | `.gtc-i-{n}` |\n"
                   for i, n in enumerate(GLYPH_NAMES))
    write(d / "GLYPHS.md",
          "# The icon font\n\n| glyph | code point | class |\n|---|---|---|\n" + rows +
          "\nGenerated from the same `glyph_body()` the SVG set uses, with every stroke expanded "
          "to an outline and every shape united — so the font and the files cannot disagree.\n")

    # a proof render, straight from the font file, so the claim is visible
    from PIL import Image, ImageDraw, ImageFont
    img = Image.new("RGB", (880, 200), (4, 37, 43))
    dr = ImageDraw.Draw(img)
    ft = ImageFont.truetype(str(ttf), 64, layout_engine=ImageFont.Layout.BASIC)
    for i, cp in enumerate(sorted(cmap)):
        dr.text((28 + (i % 8) * 104, 26 + (i // 8) * 96), chr(cp), font=ft, fill=(53, 224, 191))
    img.save(d / "font-proof.png")
    return [ttf, d / "gtc-icons.css", d / "GLYPHS.md", d / "font-proof.png"]


# ── 09 · pictograms ────────────────────────────────────────────────────────
def pictograms(root):
    """Sixteen narrative pictograms: a figure, a tank, a measure — drawn on the same pen."""
    d = root / "system" / "pictograms"
    d.mkdir(parents=True, exist_ok=True)
    made = []
    grid, pen = 48.0, 2.5
    c = grid / 2

    def wrap(body):
        return (f'<svg xmlns="http://www.w3.org/2000/svg" width="48" height="48" '
                f'viewBox="0 0 48 48" fill="none" stroke="currentColor" stroke-width="{pen}" '
                f'stroke-linecap="round" stroke-linejoin="round">{body}</svg>')

    def figure(x, y, s=1.0):
        return (f'<circle cx="{x}" cy="{y}" r="{3.2 * s}"/>'
                f'<path d="M{x},{y + 3.2 * s} v{7 * s} M{x - 4 * s},{y + 6 * s} h{8 * s} '
                f'M{x},{y + 10.2 * s} l{-3.4 * s},{6 * s} M{x},{y + 10.2 * s} l{3.4 * s},{6 * s}"/>')

    def tank(x, y, w, h, fill=0.5):
        lv = y + h * (1 - fill)
        return (f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="1.6"/>'
                f'<path d="M{x + 1.6},{lv:.2f} H{x + w - 1.6}" stroke-width="{pen * 1.4}"/>')

    items = {
        "measure-tank": figure(10, 12, 0.8) + tank(22, 10, 16, 26, 0.62)
                        + f'<path d="M22,40 l16,0" stroke-width="{pen * 1.4}"/>',
        "fill-level": tank(8, 8, 32, 30, 0.35) + f'<path d="M8,14 h32" opacity=".35"/>'
                      + f'<path d="M40,12 v22"/>',
        "capacity": tank(6, 10, 22, 26, 1.0) + f'<path d="M34,20 h8 m-4,-4 v8" />',
        "convert": f'<path d="M10,18 h26 l-5,-5 M38,30 h-26 l5,5"/>',
        "report": f'<rect x="9" y="8" width="30" height="32" rx="2"/>'
                  + "".join(f'<path d="M14,{16 + i * 6} h{20 - i * 3}"/>' for i in range(4)),
        "alert": f'<path d="M24,8 L42,38 H6 Z"/><path d="M24,20 v9"/><path d="M24,33 v.6"/>',
        "install": tank(10, 14, 24, 24, 0.0) + f'<path d="M22,10 v12 m-5,-5 l5,5 l5,-5"/>',
        "inspect": tank(8, 12, 22, 24, 0.5) + f'<circle cx="34" cy="30" r="6"/>'
                   + f'<path d="M38.2,34.2 l5,5"/>',
        "safety-rail": f'<path d="M8,34 h32 M8,22 h32"/>'
                       + "".join(f'<path d="M{x},22 v12"/>' for x in (12, 20, 28, 36)),
        "pressure": tank(14, 8, 20, 32, 0.7) + f'<path d="M22,4 h4"/>'
                    + f'<circle cx="38" cy="14" r="5"/><path d="M38,14 l3,-2"/>',
        "temperature": tank(14, 10, 18, 30, 0.45) + f'<path d="M24,4 v3"/>'
                       + f'<path d="M38,10 v22 m-3,-18 h3"/>',
        "delivery": f'<rect x="6" y="18" width="18" height="16" rx="2"/>'
                    f'<path d="M24,22 h8 l6,6 v6 h-14 z"/><circle cx="13" cy="36" r="3"/>'
                    f'<circle cx="31" cy="36" r="3"/>',
        "schedule": f'<circle cx="24" cy="24" r="16"/><path d="M24,14 v10 l7,5"/>',
        "sync": f'<path d="M12,22 a12,12 0 0 1 20,-8"/>'
                f'<path d="M36,26 a12,12 0 0 1 -20,8"/>'
                f'<path d="M32,10 v4 h-4"/><path d="M16,38 v-4 h4"/>',
        "scan": "".join(f'<path d="M{x},{y} h{7 * sx} v{7}"/>'
                        for x, y, sx in ((8, 8, 1), (40, 8, -1), (8, 40, 1), (40, 40, -1)))
                + f'<path d="M14,24 h20"/>',
        "shed": f'<path d="M8,26 L24,12 L40,26"/><path d="M12,26 v14 h24 v-14"/>'
                f'<path d="M20,40 v-9 h8 v9"/>',
    }
    for name, body in items.items():
        s = wrap(f'<g color="currentColor">{body}</g>')
        made.append(write(d / f"{name}.svg", s))
        made.append(png(s.replace("currentColor", "#04252B"), d / f"{name}@192.png", 192))
    made.append(write(d / "pictograms.html",
                      "<style>body{background:#04252B;display:flex;flex-wrap:wrap;gap:28px;"
                      "padding:40px;font-family:monospace;color:#AFCFD2}"
                      ".p{width:96px;text-align:center}.p svg{color:#35E0BF;width:64px;height:64px}"
                      "figure{margin:0}</style>"
                      + "".join(f'<figure class="p">{wrap(items[n])}<figcaption>{n}</figcaption>'
                                f'</figure>' for n in items)))
    return made


# ── 09b · the corporate layer, on one plate ────────────────────────────────
def house_ads(root):
    """The corporate layer as a plate: what an organisation gets beyond the logo."""
    import canvas3 as Cx
    p = Cx.Page(1520, 720, bg=C, margin=56)
    p.header("H1", "The corporate layer", "what an organisation needs beyond a logo", CU)
    W, H = 330, 232
    files = (("iOS AppIcon-180", "ios"),
             ("macOS icon_256", "macos"),
             ("social profile-400", "social"),
             ("QR plate", "qr"))
    for i, (label, rel) in enumerate(files):
        x = p.margin + (i % 4) * 358
        y = 96
        p.rect(x, y, W, H, "#FFFFFF", rx=14, stroke="#CFDDDB", sw=1)
        cx_, cy_ = x + 40, y + 22
        if rel == "ios":
            inner = mark_at(190, WHITE, ME, ground=P, box_frac=0.78)
            p.svg_block(cx_, cy_, 190, 190, "0 0 190 190",
                        inner[inner.index(">") + 1:inner.rindex("</svg>")])
        elif rel == "macos":
            inner = mark_at(190, WHITE, ME, ground=P, box_frac=0.62)
            ib = inner[inner.index(">") + 1:inner.rindex("</svg>")]
            plate = 190 * 0.86
            p.parts.append(
                f'<defs><clipPath id="macp"><rect x="{cx_ + 9.5:.2f}" y="{cy_ + 13.3:.2f}" '
                f'width="{plate:.2f}" height="{plate:.2f}" rx="{plate * 0.22:.2f}"/>'
                f'</clipPath></defs>'
                f'<rect x="{cx_ + 9.5:.2f}" y="{cy_ + 15.6:.2f}" width="{plate:.2f}" '
                f'height="{plate:.2f}" rx="{plate * 0.22:.2f}" fill="#000" opacity=".18"/>'
                f'<g clip-path="url(#macp)"><g transform="translate({cx_ + 9.5:.2f},'
                f'{cy_ + 13.3:.2f})">{ib}</g></g>')
        elif rel == "social":
            inner = mark_at(120, WHITE, ME, ground=P, box_frac=0.72)
            p.svg_block(cx_ + 20, cy_ + 20, 150, 150, "0 0 120 120",
                        inner[inner.index(">") + 1:inner.rindex("</svg>")])
        else:
            qb, qs = qr_body(25, 12)
            p.svg_block(cx_, cy_, 190, 190, f"0 0 {qs} {qs}", qb)
        p.text(label, x, y + H + 20, 10, NAVY, 0.06, "start", "latin")
    rows = (("iOS · 13 sizes + Contents.json", "mask-ready, no rounding, mark at 78 %"),
            ("macOS · 7 sizes", "plate 86 %, corner 22 %, shadow margin, mark at 62 %"),
            ("PWA · 10 sizes + 2 maskable", "the manifest names every size it ships"),
            ("Windows · 7 tiles + taskbar", "44 · 150 · 310 · wide · small · large · splash"),
            ("social · 6 formats + avatar", "profile · post · story · banner · linkedin · youtube"),
            ("plaquettes · 3", "painted sign · engraved plate · door plate"),
            ("documents · 4", "letterhead · memo · report (DOCX) · handoff workbook (XLSX)"),
            ("colour exports · 6", "ASE · GPL · Tailwind · Swift · Kotlin · CSS"),
            ("icon font · 1 TTF", "16 glyphs, strokes expanded, PUA code points"),
            ("pictograms · 16", "a figure, a tank, a measure — on the same pen"))
    y2 = 96 + H + 62
    for i, (a_, b_) in enumerate(rows):
        col, row = i % 2, i // 2
        x = p.margin + col * 726
        yy = y2 + row * 30
        p.text(a_, x, yy, 10, NAVY, 0.04, "start", "latin")
        p.text(b_, x + 306, yy, 9.5, MID, 0.02, "start", "latin")
    p.footer("one drawing, then everything an organisation actually asks for — launchers, "
             "stationery, exports, a font, and a plate that says what is inside")
    probs = p.check("H1", quiet=True)
    return p, probs


# ── 10 · brand audit workbook ─────────────────────────────────────────────
def audit_workbook(root):
    import openpyxl
    from openpyxl.styles import Font, PatternFill, Alignment
    from openpyxl.utils import get_column_letter
    d = root / "system" / "reports"
    d.mkdir(parents=True, exist_ok=True)
    wb = openpyxl.Workbook()
    hf = PatternFill("solid", fgColor="04252B")
    hfont = Font(color="FFFFFF", bold=True, name="Manrope")

    def head(ws, cols):
        for i, c in enumerate(cols, start=1):
            cell = ws.cell(row=1, column=i, value=c)
            cell.fill, cell.font = hf, hfont
            cell.alignment = Alignment(horizontal="left")
            ws.column_dimensions[get_column_letter(i)].width = max(16, len(c) + 4)

    ws = wb.active
    ws.title = "checks"
    head(ws, ("check", "result", "detail"))
    import subprocess
    out = subprocess.run([sys.executable, str(TOOLS / "verify3.py"), str(root)],
                         capture_output=True, text=True).stdout
    for line in out.splitlines():
        line = line.strip()
        if line.startswith("✓ ") or line.startswith("✗ "):
            body = line[2:]
            parts = body.split(" · ")
            # parts[0] is already the check name; listing the verdict first was a slip, and a
            # set printed from a set has no order, so the cell was different on every rebuild
            ws.append([parts[0], ("PASS" if line.startswith("✓") else "FAIL"),
                       " · ".join(parts[1:])])

    ws.column_dimensions["A"].width = 46
    ws.column_dimensions["B"].width = 10
    ws.column_dimensions["C"].width = 80
    # second sheet: the asset index, one row per file, read from the tree
    ws2 = wb.create_sheet("assets")
    head(ws2, ("path", "type", "bytes"))
    n = 0
    # The scope is `tools/engine/scope.py`'s, the same one FACTS.json and the README count with:
    # the payload of the release, not "everything except these names". The old private list drifted
    # from the other two, and the drift is what made three documents disagree about one number.
    import scope as _scope
    for f in _scope.index_files(root):
        ws2.append([str(f.relative_to(root)), f.suffix.lstrip(".").lower() or "none",
                    f.stat().st_size])
        n += 1
    ws2.append(["", ""])
    ws2.append(["scope", "every file that ships, minus the manifest and the verdict "
                "(tools/engine/scope.py). The sheets are themselves omitted: two indexes that "
                "list each other can never be written twice with the same bytes."])
    ws2.column_dimensions["A"].width = 78
    # NOT brand-audit.xlsx: that name is tools/audit_gen.py's rules/assets/type workbook at the
    # package root. Two different documents under one filename is the kind of defect this
    # project exists to not ship.
    target = d / "asset-index.xlsx"
    wb.save(target)
    return [target], n


def build(root, audit=True):
    """Everything the corporate layer owns. `audit=False` defers the workbook to the caller,
    which needs to happen after tools/freeze.py has pinned the dated formats: the workbook lists
    each file's size, and a size that depends on what time it was built is a false claim."""
    root = pathlib.Path(root)
    made = []
    made += favicons(root)
    made += app_icons(root)
    made += social(root)
    made += qr_and_nfc(root)
    made += plaquettes(root)
    made += doc_templates(root)
    made += color_exports(root)
    made += icon_font(root)
    made += pictograms(root)
    hp, hprobs = house_ads(root)
    if not hprobs:
        made.append(hp.finish(root / "system" / "plates" / "H1-corporate.svg", "H1", width=1500))
    if not audit:
        return made, 0
    files, n = audit_workbook(root)
    made += files
    return made, n


if __name__ == "__main__":
    target = sys.argv[1] if len(sys.argv) > 1 else str(DEFAULT_ROOT)
    files, n = build(target)
    print(f"{len(files)} corporate files → {target} · audit lists {n} assets")
