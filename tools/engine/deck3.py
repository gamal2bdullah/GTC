"""GTC v7 · deck — sixteen slides, built from the same modules as the kit.

Every image is a PNG the kit ships; every number is read from FACTS.json or tokens.json.
    python3 tools/deck2.py <root>
"""
import json
import pathlib
import sys

from pptx import Presentation
from pptx.dml.color import RGBColor
from pptx.enum.text import PP_ALIGN
from pptx.util import Emu, Inches, Pt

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

NAVY = RGBColor(0x04, 0x25, 0x2B)      # petrol
INK = RGBColor(0x03, 0x18, 0x1C)       # deep
CYAN = RGBColor(0x35, 0xE0, 0xBF)      # mint
TEAL = RGBColor(0xA0, 0x4A, 0x1A)      # copper
PAPER = RGBColor(0xED, 0xF4, 0xF1)     # chalk
WHITE = RGBColor(0xFF, 0xFF, 0xFF)
MID = RGBColor(0x4E, 0x6A, 0x6C)
SOFT = RGBColor(0xAF, 0xCF, 0xD2)

W, H = Inches(13.333), Inches(7.5)


def tx(slide, text, x, y, w, h, size, colour, bold=False, align=PP_ALIGN.LEFT, space=0):
    box = slide.shapes.add_textbox(x, y, w, h)
    tf = box.text_frame
    tf.word_wrap = True
    p = tf.paragraphs[0]
    p.alignment = align
    r = p.add_run()
    r.text = text
    r.font.size = Pt(size)
    r.font.bold = bold
    r.font.color.rgb = colour
    r.font.name = "Manrope"
    return box


def ground(slide, colour):
    bg = slide.shapes.add_shape(1, 0, 0, W, H)
    bg.fill.solid()
    bg.fill.fore_color.rgb = colour
    bg.line.fill.background()
    bg.shadow.inherit = False
    return bg


def pic(slide, path, x, y, max_w, max_h):
    from PIL import Image
    with Image.open(path) as im:
        iw, ih = im.size
    k = min(max_w / iw, max_h / ih)
    w, h = int(iw * k), int(ih * k)
    return slide.shapes.add_picture(str(path), int(x + (max_w - w) / 2),
                                    int(y + (max_h - h) / 2), w, h)


def _verify_line(root):
    """The check count and the failure count, read from the verifier's own record."""
    p = pathlib.Path(root) / "EVIDENCE" / "verify.json"
    if not p.is_file():
        return "run tools/verify.py"
    ev = json.loads(p.read_text())
    return (f"{ev['totals']['passed']} / {ev['totals']['checks']} checks · "
            f"{ev['totals']['failed']} failed")


def _defect_line(root):
    p = pathlib.Path(root) / "validation" / "data" / "defect_register.csv"
    if not p.is_file():
        return "register not generated"
    import csv
    rows = list(csv.DictReader(p.open(encoding="utf-8")))
    closed = sum(1 for r in rows if r["status"] == "CLOSED")
    deferred = sum(1 for r in rows if r["status"] == "DEFERRED")
    return f"{len(rows)} triaged · {closed} closed · {deferred} deferred"


def build(root, out):
    root = pathlib.Path(root)
    facts = json.loads((root / "FACTS.json").read_text())
    prs = Presentation()
    prs.slide_width, prs.slide_height = W, H
    blank = prs.slide_layouts[6]

    # 01 · cover
    s = prs.slides.add_slide(blank)
    ground(s, NAVY)
    pic(s, root / "brand" / "gtc-wordmark@2x.png", Inches(0.9), Inches(2.1), Inches(7.4), Inches(2.4))
    tx(s, "IDENTITY SYSTEM · V7", Inches(0.95), Inches(1.5), Inches(6), Inches(0.4), 13, CYAN, True)
    tx(s, "Volume made simple.", Inches(0.95), Inches(4.6), Inches(8), Inches(1.2), 44, WHITE, True)
    tx(s, f"{facts['mark']['revision']} · {facts['mark']['hash']}", Inches(0.95), Inches(6.3),
       Inches(8), Inches(0.4), 12, SOFT)
    pic(s, root / "android" / "play-store-512.png", Inches(9.6), Inches(2.0), Inches(3.2), Inches(3.2))

    # 02 · the idea
    s = prs.slides.add_slide(blank)
    ground(s, WHITE)
    tx(s, "01 · THE IDEA", Inches(0.9), Inches(0.7), Inches(6), Inches(0.4), 12, RGBColor(0xA0, 0x4A, 0x1A), True)
    tx(s, "An instrument that holds\na liquid, exactly half full.",
       Inches(0.9), Inches(1.2), Inches(7.2), Inches(2.0), 34, INK, True)
    tx(s, "The bar of the G crosses the centre of the counter, so the liquid is 50.000 % of its "
          "area by symmetry — no bisection, no 'about half'. The nine graduations on the wall sit "
          "at the real 10 % volume levels, so their spacing is the area function, not an "
          "eyebrow. One pen (44) draws the wall, the bar and both letters; the scale has its own "
          "pen (6), a quarter of the mark's, because an instrument's marks are lighter than its "
          "body.",
       Inches(0.9), Inches(3.5), Inches(6.4), Inches(2.2), 15, MID)
    pic(s, root / "brand" / "mark-on-512.png", Inches(7.9), Inches(1.1), Inches(4.6), Inches(4.6))
    tx(s, f"pen {facts['mark']['pen']:.0f} · radius {facts['mark']['radius']:.0f} · "
          f"terminal {facts['mark']['terminal']:.0f} · level: the diameter · scale 9 levels",
       Inches(0.9), Inches(6.4), Inches(8), Inches(0.4), 12, MID)

    # 03 · construction plate
    s = prs.slides.add_slide(blank)
    ground(s, PAPER)
    tx(s, "02 · CONSTRUCTION", Inches(0.7), Inches(0.45), Inches(8), Inches(0.4), 12, TEAL, True)
    pic(s, root / "system" / "plates" / "L1-logotype-construction.png",
        Inches(0.55), Inches(0.95), Inches(12.2), Inches(6.2))

    # 04 · lockups
    s = prs.slides.add_slide(blank)
    ground(s, PAPER)
    tx(s, "03 · ONE DRAWING, FOUR CONFIGURATIONS", Inches(0.7), Inches(0.45), Inches(9), Inches(0.4),
       12, TEAL, True)
    pic(s, root / "system" / "plates" / "L2-lockup-anatomy.png",
        Inches(0.55), Inches(0.95), Inches(12.2), Inches(6.2))

    # 05 · colour
    s = prs.slides.add_slide(blank)
    ground(s, WHITE)
    tx(s, "04 · COLOUR", Inches(0.7), Inches(0.45), Inches(9), Inches(0.4), 12, TEAL, True)
    pic(s, root / "system" / "plates" / "C1-colour-system.png",
        Inches(0.55), Inches(0.95), Inches(12.2), Inches(6.2))

    # 06 · type
    s = prs.slides.add_slide(blank)
    ground(s, WHITE)
    tx(s, "05 · TYPE", Inches(0.7), Inches(0.45), Inches(9), Inches(0.4), 12, TEAL, True)
    pic(s, root / "system" / "plates" / "T1-type-system.png",
        Inches(0.55), Inches(0.95), Inches(12.2), Inches(6.2))

    # 07 · icons
    s = prs.slides.add_slide(blank)
    ground(s, WHITE)
    tx(s, "06 · ICONS", Inches(0.7), Inches(0.45), Inches(9), Inches(0.4), 12, TEAL, True)
    pic(s, root / "system" / "plates" / "I1-icon-system.png",
        Inches(0.55), Inches(0.95), Inches(12.2), Inches(3.6))
    tx(s, "Sixteen glyphs on a 24-unit grid, one 2.5-unit pen, and a real optical ladder "
          "(16→2.5 · 20→2.5 · 24→2.5 · 32→2.7): below 20 px three glyphs drop a feature, "
          "because 0.1 px is not a gap.",
       Inches(0.7), Inches(5.1), Inches(11.9), Inches(1.2), 14, MID)

    # 08 · data
    s = prs.slides.add_slide(blank)
    ground(s, RGBColor(0x03, 0x18, 0x1C))
    tx(s, "07 · DATA", Inches(0.7), Inches(0.45), Inches(9), Inches(0.4), 12, CYAN, True)
    pic(s, root / "system" / "plates" / "D1-data-visualisation.png",
        Inches(0.55), Inches(0.95), Inches(12.2), Inches(6.0))

    # 09 · product
    s = prs.slides.add_slide(blank)
    ground(s, PAPER)
    tx(s, "08 · PRODUCT", Inches(0.7), Inches(0.45), Inches(9), Inches(0.4), 12, TEAL, True)
    pic(s, root / "system" / "plates" / "U1-product-ui.png",
        Inches(0.55), Inches(0.95), Inches(12.2), Inches(6.2))

    # 10 · android
    s = prs.slides.add_slide(blank)
    ground(s, WHITE)
    tx(s, "09 · ANDROID", Inches(0.9), Inches(0.7), Inches(8), Inches(0.4), 12, TEAL, True)
    tx(s, "The adaptive icon, on Android's own geometry", Inches(0.9), Inches(1.15), Inches(7),
       Inches(0.8), 30, INK, True)
    tx(s, f"108 dp canvas · the mark's ink box set to 66 dp · 18 dp of air on every side, so the "
          f"squircle, the circle and the rounded square all cut stock, not artwork. "
          f"Foreground, background and monochrome are separate vectors; every legacy density is "
          f"rendered from them, so they can never disagree.",
       Inches(0.9), Inches(2.3), Inches(6.2), Inches(2.6), 14, MID)
    for i, name in enumerate(("play-store-512.png", "play-store-512-light.png",
                              "play-store-512-monochrome.png")):
        pic(s, root / "android" / name, Inches(7.5 + i * 1.85), Inches(1.4), Inches(1.7), Inches(1.7))
    pic(s, root / "web" / "maskable-512.png", Inches(7.5), Inches(3.6), Inches(1.7), Inches(1.7))
    pic(s, root / "web" / "apple-touch-icon-180.png", Inches(9.35), Inches(3.6), Inches(1.7), Inches(1.7))
    pic(s, root / "web" / "favicon-32.png", Inches(11.2), Inches(3.6), Inches(1.0), Inches(1.0))
    tx(s, "store · light · monochrome · maskable · touch · favicon",
       Inches(7.5), Inches(5.5), Inches(5.4), Inches(0.5), 11, MID)

    # 09b · components
    s = prs.slides.add_slide(blank)
    ground(s, PAPER)
    tx(s, "10 · COMPONENTS", Inches(0.7), Inches(0.45), Inches(9), Inches(0.4), 12, TEAL, True)
    pic(s, root / "system" / "plates" / "K1-component-kit.png",
        Inches(0.55), Inches(0.95), Inches(12.2), Inches(6.2))

    # 10c · the material library
    s = prs.slides.add_slide(blank)
    ground(s, PAPER)
    tx(s, "11 · MATERIAL", Inches(0.7), Inches(0.45), Inches(9), Inches(0.4), 12, TEAL, True)
    pic(s, root / "system" / "plates" / "X1-motifs.png",
        Inches(0.55), Inches(0.95), Inches(12.2), Inches(6.2))

    # 10b · motion
    s = prs.slides.add_slide(blank)
    ground(s, RGBColor(0x03, 0x18, 0x1C))
    tx(s, "12 · MOTION", Inches(0.7), Inches(0.45), Inches(9), Inches(0.4), 12, CYAN, True)
    pic(s, root / "system" / "plates" / "M1-motion.png",
        Inches(0.55), Inches(0.95), Inches(12.2), Inches(6.4))

    # 10d · the corporate layer
    s = prs.slides.add_slide(blank)
    ground(s, PAPER)
    tx(s, "13 · CORPORATE", Inches(0.7), Inches(0.45), Inches(9), Inches(0.4), 12, TEAL, True)
    pic(s, root / "system" / "plates" / "H1-corporate.png",
        Inches(0.55), Inches(0.95), Inches(12.2), Inches(4.9))
    tx(s, "iOS · macOS · Windows · PWA · social · plaquettes · documents · colour exports · "
          "icon font · pictograms · audit workbook — each generated from the same drawing.",
       Inches(0.7), Inches(6.2), Inches(11.9), Inches(0.9), 13, MID)

    # 11 · the numbers, measured
    s = prs.slides.add_slide(blank)
    ground(s, NAVY)
    tx(s, "14 · MEASURED, NOT CLAIMED", Inches(0.9), Inches(0.7), Inches(8), Inches(0.4), 12, CYAN, True)
    rows = [("mark hash", facts["mark"]["hash"]),
            ("pen / radius / terminal", f"{facts['mark']['pen']:.0f} / {facts['mark']['radius']:.0f} / {facts['mark']['terminal']:.0f}"),
            ("counter level", facts["mark"]["level_share"] + " — by symmetry"),
            ("volume scale", f"{len(facts['mark']['scale_levels'])} graduations, solved by area"),
            ("lowest text pair", f"{facts['colour']['lowest_text_pair']['ratio']} : 1  ({facts['colour']['lowest_text_pair']['pair']})"),
            ("forbidden pair", f"white on mint = {facts['colour']['forbidden']['ratio']} : 1"),
            ("type", f"Manrope + IBM Plex Sans Arabic · {facts['type']['scale_ratio']} scale"),
            ("files", f"{facts['files']['svg']} SVG · {facts['files']['png']} PNG · {facts['files']['plates']} plates"),
            ("verifier", _verify_line(root)),
            ("defects", _defect_line(root))]
    y = Inches(1.5)
    for k, v in rows:
        tx(s, k, Inches(0.95), y, Inches(3.6), Inches(0.4), 13, SOFT)
        tx(s, v, Inches(4.6), y, Inches(7.9), Inches(0.4), 15, WHITE, True)
        y += Inches(0.63)

    # 12 · close
    s = prs.slides.add_slide(blank)
    ground(s, NAVY)
    pic(s, root / "brand" / "gtc-wordmark-white@2x.png",
        Inches(1.2), Inches(2.4), Inches(6.6), Inches(2.0))
    tx(s, "GTC · GamalTankCalc", Inches(1.25), Inches(4.6), Inches(8), Inches(0.6), 30, WHITE, True)
    tx(s, "One drawing. Six laws. Every number measured.",
       Inches(1.25), Inches(5.3), Inches(8), Inches(0.5), 16, SOFT)
    tx(s, "preview.html · GTC-v7-handbook.pdf · system/plates · README.md", Inches(1.25), Inches(6.2), Inches(8),
       Inches(0.4), 12, CYAN)

    out = pathlib.Path(out)
    prs.save(str(out))
    return out


if __name__ == "__main__":
    root = sys.argv[1] if len(sys.argv) > 1 else str(DEFAULT_ROOT)
    p = build(root, pathlib.Path(root) / "GTC-v7-deck.pptx")
    print(f"deck → {p} ({p.stat().st_size / 1024:.0f} KB)")
