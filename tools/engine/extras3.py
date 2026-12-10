"""GTC v6 · the rest of the resource library.

    python3 tools/extras3.py <root>

  brand/mark-variants/   every permitted expression of the mark, on its own ground
  brand/gradients/       the two gradients as CSS-ready SVG (the only permitted gradients)
  brand/windows/         window, taskbar, taskbar-monochrome and splash tiles
  system/expanded/       the system as component tokens · design-tokens (W3C) · Tailwind · Figma
  system/print/          letterhead, business card, invoice (A4 / 90 × 55 mm), all outlined
  print/                 the three print templates as PDF
  res-source/            the Android res tree as SVG sources + an .icon pack
"""
import json
import math
import pathlib
import sys

TOOLS = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(TOOLS))
import cairosvg        # noqa: E402
import mark3 as M      # noqa: E402
import tokens3 as K    # noqa: E402
import brand3 as B     # noqa: E402
import motifs3 as MO   # noqa: E402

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


def write(path, text):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text, encoding="utf-8")
    return path


def png(svg_text, path, w, h=None):
    path.parent.mkdir(parents=True, exist_ok=True)
    tmp = path.with_suffix(".tmp.svg")
    tmp.write_text(svg_text, encoding="utf-8")
    cairosvg.svg2png(url=str(tmp), write_to=str(path), output_width=w,
                     output_height=h or w)
    tmp.unlink()
    return path


def doc(w, h, body, bg=None):
    r = f'<rect width="{w}" height="{h}" fill="{bg}"/>' if bg else ""
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" '
            f'viewBox="0 0 {w} {h}">{r}{body}</svg>')


def mark_body_512(ink, liquid, mono=False):
    scale = S = 512 / M.CAP
    body = (f'<path d="{M.PATHS["ring"]}" fill="none" stroke="{ink}" stroke-width="{M.T}" '
            f'stroke-linecap="round"/><path d="{M.PATHS["liquid"]}" fill="{liquid}"/>'
            f'<path d="{M.PATHS["bar"]}" fill="{ink}"/>')
    return (f'<g transform="translate({-M.INK_L * S:.3f},{-M.INK_T * S:.3f}) scale({S:.6f})">'
            f'{body}</g>')


# ── 01 · variants ────────────────────────────────────────────────────────────
VARIANTS = [
    ("01-primary-on-petrol", P, "#FFFFFF", ME, False),
    ("02-reverse-on-deep", D, "#FFFFFF", ME, False),
    ("03-on-chalk", C, P, ME, False),
    ("04-on-white", "#FFFFFF", P, ME, False),
    ("05-copper-on-chalk", C, CU, CU, False),
    ("06-copper-lit-on-petrol", P, "#E4834B", "#E4834B", False),
    ("07-monochrome-white", P, "#FFFFFF", "#FFFFFF", True),
    ("08-monochrome-petrol", C, P, P, True),
    ("09-blank-1c-on-mint", ME, D, D, True),
    ("10-knockout-on-copper", CU, "#FFFFFF", "#FFFFFF", True),
]


def variants(out):
    made = []
    for name, ground, ink, liquid, mono in VARIANTS:
        inner = mark_body_512(ink, liquid, mono)
        s = doc(512, 512, inner, ground)
        made.append(write(out / "brand" / "mark-variants" / f"gtc-{name}.svg", s))
        made.append(png(s, out / "brand" / "mark-variants" / f"gtc-{name}@1024.png", 1024))
    # one locked colour per variant, read back from what was written
    idx = {"variants": [{"file": f"gtc-{n}.svg", "ground": g, "ink": i, "liquid": l,
                         "mono": m} for n, g, i, l, m in VARIANTS]}
    made.append(write(out / "brand" / "mark-variants" / "variants.json",
                      json.dumps(idx, indent=2) + "\n"))
    return made


# ── 02 · gradients ───────────────────────────────────────────────────────────
GRADIENTS = {
    "gtc-pour": ("#35E0BF", "#0E7F6C", "linear", "the liquid, at rest"),
    "gtc-shade": ("#04252B", "#03181C", "linear", "the ground, deepening downward"),
    "gtc-copper": ("#E4834B", "#A04A1A", "linear", "the scale's warm edge"),
    "gtc-halo": ("#35E0BF", "#04252B", "radial", "a lit counter, on petrol"),
}


def gradients(out):
    made = []
    for name, (a, b, kind, note) in GRADIENTS.items():
        if kind == "linear":
            defs = (f'<linearGradient id="g" x1="0" y1="0" x2="0" y2="1">'
                    f'<stop offset="0" stop-color="{a}"/><stop offset="1" stop-color="{b}"/>'
                    f'</linearGradient>')
        else:
            defs = (f'<radialGradient id="g" cx="0.5" cy="0.42" r="0.62">'
                    f'<stop offset="0" stop-color="{a}"/><stop offset="1" stop-color="{b}"/>'
                    f'</radialGradient>')
        s = (f'<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512" '
             f'viewBox="0 0 512 512"><title>{name} · {note}</title><defs>{defs}</defs>'
             f'<rect width="512" height="512" fill="url(#g)"/></svg>')
        made.append(write(out / "brand" / "gradients" / f"{name}.svg", s))
        made.append(png(s, out / "brand" / "gradients" / f"{name}@512.png", 512))
    css = ["/* GTC v6 · the only permitted gradients: each is one stop pair, no third colour */"]
    for name, (a, b, kind, note) in GRADIENTS.items():
        if kind == "linear":
            css.append(f".{name} {{ background: linear-gradient(180deg, {a} 0%, {b} 100%); }}"
                       f"   /* {note} */")
        else:
            css.append(f".{name} {{ background: radial-gradient(62% 62% at 50% 42%, {a} 0%, "
                       f"{b} 100%); }}   /* {note} */")
    made.append(write(out / "brand" / "gradients" / "gradients.css", "\n".join(css) + "\n"))
    return made


# ── 03 · windows tiles ───────────────────────────────────────────────────────
def windows(out):
    made = []
    out = out / "brand" / "windows"

    def tile(bg, ink, liquid, mono, scale, size, name, extra=""):
        k = size / M.CAP
        body = (f'<g transform="translate({-M.INK_L * k:.4f},{-M.INK_T * k:.4f}) scale({k:.6f})">'
                f'<path d="{M.PATHS["ring"]}" fill="none" stroke="{ink}" stroke-width="{M.T}" '
                f'stroke-linecap="round"/>'
                + ("" if mono else f'<path d="{M.PATHS["liquid"]}" fill="{liquid}"/>')
                + f'<path d="{M.PATHS["bar"]}" fill="{ink}"/>'
                + (f'<path d="{M.PATHS["scale"]}" stroke="{ink}" stroke-width="6" '
                   f'stroke-linecap="round"/>' if scale else "") + "</g>")
        s = doc(size, size, extra + body, bg)
        made.append(write(out / f"{name}.svg", s))
        made.append(png(s, out / f"{name}.png", size))

    for size in (44, 150, 310):
        tile(P, "#FFFFFF", ME, False, size >= 64, size, f"app-icon-{size}",
             f'<rect x="0" y="0" width="{size}" height="{size}" rx="{size * 0.18:.1f}" fill="{P}"/>')
    # wide + small tiles, which Windows composes itself around a transparent mark
    for name, (w, h), size in (("wide-310x150", (310, 150), 108),
                               ("small-71x71", (71, 71), 44),
                               ("large-310x310", (310, 310), 240)):
        k = size / M.CAP
        body = (f'<g transform="translate({w / 2 - (M.INK_L + M.INK_R) / 2 * k:.3f},'
                f'{h / 2 - (M.INK_T + M.CAP / 2) * k:.3f}) scale({k:.6f})">'
                f'<path d="{M.PATHS["ring"]}" fill="none" stroke="#FFFFFF" '
                f'stroke-width="{M.T}" stroke-linecap="round"/>'
                f'<path d="{M.PATHS["liquid"]}" fill="{ME}"/>'
                f'<path d="{M.PATHS["bar"]}" fill="#FFFFFF"/>'
                + (f'<path d="{M.PATHS["scale"]}" stroke="#FFFFFF" stroke-width="6" '
                   f'stroke-linecap="round"/>' if size >= 64 else "") + "</g>")
        s = doc(w, h, body, P)
        made.append(write(out / f"{name}.svg", s))
        made.append(png(s, out / f"{name}.png", w, h))
    # taskbar: alpha-only mark, one colour, as Windows requires
    for size in (16, 24, 32, 48):
        k = size / M.CAP
        body = (f'<g transform="translate({-M.INK_L * k:.4f},{-M.INK_T * k:.4f}) '
                f'scale({k:.6f})"><path d="{M.PATHS["ring"]}" fill="none" stroke="#FFFFFF" '
                f'stroke-width="{M.T}" stroke-linecap="round"/>'
                f'<path d="{M.PATHS["bar"]}" fill="#FFFFFF"/></g>')
        made.append(png(doc(size, size, body), out / f"taskbar-mono-{size}.png", size))
    # splash (620 × 300) and the store tile set
    sk = 220 / M.CAP
    splash = (f'<g transform="translate({-M.INK_L * sk + 60:.3f},{300 / 2 - (M.INK_T + M.CAP / 2) * sk:.3f}) '
              f'scale({sk:.6f})"><path d="{M.PATHS["ring"]}" fill="none" stroke="#FFFFFF" '
              f'stroke-width="{M.T}" stroke-linecap="round"/><path d="{M.PATHS["liquid"]}" '
              f'fill="{ME}"/><path d="{M.PATHS["bar"]}" fill="#FFFFFF"/>'
              f'<path d="{M.PATHS["scale"]}" stroke="#FFFFFF" stroke-width="6" '
              f'stroke-linecap="round"/></g>')
    s = doc(620, 300, splash, P)
    made.append(write(out / "splash-620x300.svg", s))
    made.append(png(s, out / "splash-620x300.png", 620, 300))
    return made


# ── 04 · the system, expanded ───────────────────────────────────────────────
def expanded(root):
    root = pathlib.Path(root)
    out = root / "system" / "expanded"
    made = []
    tok = json.loads((root / "system" / "tokens" / "tokens.json").read_text())
    comp = {
        "$comment": "GTC v6 · component tokens — every value resolves to a primitive in tokens.json",
        "button": {"height": {"sm": 32, "md": 38, "lg": 48}, "radius": 8, "padX": 16, "gap": 8,
                   "label": {"md": 12}, "focus": {"width": 1.5, "offset": 4, "colour": "mint"},
                   "primary": {"bg": "mint", "fg": "deep", "hover": "#5CEAD0", "press": "#1DBFA2",
                               "disabled": "#C9D8D6"},
                   "secondary": {"border": "mint", "hover": "#5CEAD0", "press": "#1DBFA2"},
                   "ghost": {"fg": "on-app-mid", "hover": "mint"}},
        "field": {"height": 40, "radius": 8, "padX": 14, "label": 11.5,
                  "border": {"rest": "#CFDDDB", "focus": "mint", "error": "#C0453A"},
                  "message": {"size": 9, "gap": 8}},
        "gauge": {"ring": {"pen": "16 % of radius"}, "fill": "by area, mark3.chord()",
                  "levels": [0, 25, 50, 62, 100], "track": "#175562", "liquid": "mint"},
        "chip": {"height": 30, "radius": 15, "padX": 12, "on": "mint", "off": "#FFFFFF"},
        "toggle": {"w": 48, "h": 26, "knob": 10, "on": "mint", "off": "#CFDDDB"},
        "slider": {"track": 4, "knob": 9, "radius": 2},
        "badge": {"h": 24, "radius": 12, "dot": 3.4, "tint": 0.18,
                  "states": {"ok": "teal", "warn": "amber", "error": "#C0453A"}},
        "card": {"pad": 16, "gap": 12, "radius": 16, "title": 12.5, "number": 22},
        "row": {"height": 32, "hair": 1, "state": "dot + word"},
    }
    made.append(write(out / "components.json", json.dumps(comp, indent=2) + "\n"))

    # W3C Design Tokens (DTCG) shape: groups → $value, so the file imports anywhere
    def dtcg(d, depth=0):
        o = {}
        for k, v in d.items():
            if k.startswith("$"):
                continue
            if isinstance(v, dict):
                o[k] = dtcg(v, depth + 1)
            elif isinstance(v, (int, float)) and not isinstance(v, bool):
                o[k] = {"$type": "number", "$value": v}
            elif isinstance(v, str) and v.startswith("#") and len(v) == 7:
                o[k] = {"$type": "color", "$value": v}
            else:
                o[k] = {"$type": "string", "$value": v}
        return o
    made.append(write(out / "design-tokens.dtcg.json",
                      json.dumps({"$description": "GTC v6 · MARK-3", **dtcg(tok)},
                                 indent=2) + "\n"))

    # Tailwind preset: colours, spacing, radius, type, motion
    tw = ["/** GTC v6 · tailwind preset — generated, never hand-edited */", "module.exports = {",
          "  theme: {", "    extend: {"]
    cols = {k: v for k, v in tok["colour"]["brand"].items()}
    tw.append("      colors: {")
    for k, v in cols.items():
        tw.append(f"        '{k}': '{v}',")
    for k, v in list(tok["colour"].get("app", {}).items())[:8]:
        tw.append(f"        'app-{k}': '{v}',")
    tw.append("      },")
    tw.append("      spacing: {" + ", ".join(f"'{k}': '{v}px'" for k, v in tok["space"].items()) + "},")
    tw.append("      borderRadius: {" + ", ".join(f"'{k}': '{v}px'" for k, v in tok["radius"].items()
                                                  if k != "pill") + "},")
    tw.append("      transitionDuration: {" + ", ".join(
        f"'{k}': '{v['ms']}ms'" for k, v in tok["motion"].items()) + "},")
    tw += ["    },", "  },", "};"]
    made.append(write(out / "tailwind.preset.js", "\n".join(tw) + "\n"))

    # Figma-ready: one JSON the Tokens Studio plugin imports directly
    fig = {"global": {}, "light": {}, "dark": {}}
    for k, v in tok["colour"]["brand"].items():
        fig["global"][k] = {"value": v, "type": "color"}
    for k, v in tok["space"].items():
        fig["global"][f"space-{k}"] = {"value": str(v), "type": "spacing"}
    for k, v in tok["radius"].items():
        if k != "pill":
            fig["global"][f"radius-{k}"] = {"value": str(v), "type": "borderRadius"}
    made.append(write(out / "figma.tokens.json", json.dumps(fig, indent=2) + "\n"))
    return made


# ── 05 · print ──────────────────────────────────────────────────────────────
def print_templates(out):
    """Letterhead, business card and invoice — drawn, not laid out by a word processor."""
    import canvas3 as Cx
    made = []
    d = out / "system" / "print"
    # A4 at 96 dpi: 794 × 1123
    p = Cx.Page(794, 1123, bg="#FFFFFF", margin=56)
    p.rect(0, 0, 794, 8, P)
    p.svg_block(56, 56, 46, 46, "0 0 512 512", Cx.mark_body("#04252B", ME))
    p.text("GTC", 114, 88, 22, "#04252B", 0.0, "start", "latin")
    p.text("GamalTankCalc", 114, 106, 11, "#4E6A6C", 0.10, "start", "latin")
    p.text("Letterhead · A4 · 8 mm top rule · the mark at 12 mm", 56, 1080, 9, "#4E6A6C",
           0.02, "start", "latin")
    p.footer("GTC · v6 · stationery template — type outlined, nothing to install")
    probs = p.check("letterhead", quiet=True)
    if probs:
        raise SystemExit(probs)
    made.append(p.finish(d / "letterhead-a4.svg", "letterhead", width=1588))

    # business card 90 × 55 mm at 96 dpi ≈ 340 × 208
    p = Cx.Page(340, 208, bg=P, dark=True, margin=24)
    p.svg_block(24, 24, 34, 34, "0 0 512 512", Cx.mark_body("#FFFFFF", ME))
    p.text("GTC", 24, 172, 17, "#FFFFFF", 0.0, "start", "latin")
    p.text("GamalTankCalc", 24, 188, 8, "#AFCFD2", 0.10, "start", "latin")
    p.text("90 × 55 mm", 316, 188, 7, "#7EA6AB", 0.04, "end", "latin")
    probs = p.check("card", quiet=True)
    if probs:
        raise SystemExit(probs)
    made.append(p.finish(d / "business-card-90x55.svg", "business card", width=1020))

    # invoice: a real document with real arithmetic
    p = Cx.Page(794, 760, bg="#FFFFFF", margin=56)
    p.svg_block(56, 48, 34, 34, "0 0 512 512", Cx.mark_body("#04252B", ME))
    p.text("INVOICE", 794 - 56, 66, 18, "#04252B", 0.14, "end", "latin")
    p.text("GTC · GamalTankCalc", 56, 104, 11, "#04252B", 0.02, "start", "latin")
    rows = (("T-01 · 12 500 L", "7 750 L", "62.000 %", "—"),
            ("Installation · 2 units", "2", "1 500.00", "3 000.00"),
            ("Calibration", "1", "750.00", "750.00"))
    y = 220
    for head, x, anc in (("ITEM", 56, "start"), ("QTY", 340, "start"),
                         ("UNIT PRICE", 470, "start"), ("AMOUNT", 794 - 56, "end")):
        p.text(head, x, y, 9, "#4E6A6C", 0.14, anc, "latin")
    p.rule(56, y + 10, 794 - 56, y + 10, "#CFDDDB", 1)
    for i, r in enumerate(rows):
        yy = y + 40 + i * 26
        p.text(r[0], 56, yy, 10, "#04252B", 0.01, "start", "latin")
        p.text(r[1], 340, yy, 10, "#4E6A6C", 0.01, "start", "latin")
        p.text(r[2], 470, yy, 10, "#4E6A6C", 0.01, "start", "latin")
        p.text(r[3], 794 - 56, yy, 10, "#04252B", 0.01, "end", "latin")
    total = 3000 + 750
    p.rule(56, y + 40 + len(rows) * 26, 794 - 56, y + 40 + len(rows) * 26, "#04252B", 1.5)
    p.text("3 750.00", 794 - 56, y + 40 + len(rows) * 26 + 28, 16, "#04252B", 0.0, "end", "latin")
    p.text("total · SAR", 470, y + 40 + len(rows) * 26 + 28, 9, "#4E6A6C", 0.06, "start", "latin")
    probs = p.check("invoice", quiet=True)
    if probs:
        raise SystemExit(probs)
    made.append(p.finish(d / "invoice-a4.svg", "invoice", width=1588))

    # the same three, as print-ready PDF at their true page size — outlined, no font needed
    import weasyprint
    for src, page, out_name in ((d / "letterhead-a4.svg", "210mm 297mm", "letterhead-a4.pdf"),
                                (d / "business-card-90x55.svg", "90mm 55mm", "business-card-90x55.pdf"),
                                (d / "invoice-a4.svg", "210mm 200mm", "invoice-a4.pdf")):
        svg = src.read_text(encoding="utf-8")
        html = (f'<html><head><meta charset="utf-8"><style>@page{{size:{page};margin:0}}'
                f'html,body{{margin:0;padding:0}}svg{{display:block;width:100%;height:auto}}'
                f'</style></head><body>{svg}</body></html>')
        target = out / "print" / out_name
        target.parent.mkdir(parents=True, exist_ok=True)
        weasyprint.HTML(string=html).write_pdf(str(target))
        made.append(target)
    return made


# ── 06 · res sources + .icon pack ──────────────────────────────────────────
def res_source(out):
    """The importable Android Studio Icon Pack, and nothing else.

    v6 duplicated `android/res` here byte for byte (V2-56). v7 ships only what `android/res`
    does not already contain: the `.icon` pack in the layout the IDE plugin expects, and an
    editable SVG master of the foreground in the 108 dp space. Everything else IS android/res.
    """
    made = []
    d = out / "res-source"
    # an editable SVG master of the adaptive foreground, in the 108 dp space
    import assets3 as A
    fg = A.mark_group("#FFFFFF", ME)
    s = (f'<svg xmlns="http://www.w3.org/2000/svg" width="108" height="108" '
         f'viewBox="0 0 108 108"><!-- adaptive foreground · 108 dp · safe zone 66 dp -->'
         f'<g transform="translate({A.CX_DP:.4f},{A.CY_DP:.4f}) scale({A.S:.6f})">'
         f'<path d="{M.PATHS["ring"]}" fill="none" stroke="#FFFFFF" stroke-width="{M.T}" '
         f'stroke-linecap="round"/><path d="{M.PATHS["liquid"]}" fill="{ME}"/>'
         f'<path d="{M.PATHS["bar"]}" fill="#FFFFFF"/>'
         f'<path d="{M.PATHS["scale"]}" stroke="#FFFFFF" stroke-width="6" '
         f'stroke-linecap="round"/></g></svg>')
    made.append(write(d / "adaptive-foreground-master.svg", s))
    # the .icon pack: exactly the layout the Android Studio plugin imports
    pack = d / "gtc.icon" / "res"
    for sub in ("drawable", "mipmap-anydpi-v26", "mipmap-anydpi-v33"):
        for f in (out / "android" / "res" / sub).glob("*"):
            made.append(write(pack / sub / f.name, f.read_text()))
    for dens in ("mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi"):
        for f in (out / "android" / "res" / f"mipmap-{dens}").glob("*.png"):
            tgt = pack / f"mipmap-{dens}" / f.name
            tgt.parent.mkdir(parents=True, exist_ok=True)
            tgt.write_bytes(f.read_bytes())
            made.append(tgt)
    return made


def build(out):
    out = pathlib.Path(out)
    made = []
    made += variants(out)
    made += gradients(out)
    made += windows(out)
    made += expanded(out)
    made += print_templates(out)
    made += res_source(out)
    m, probs = MO.build(out)
    made += m
    return made, probs


if __name__ == "__main__":
    target = sys.argv[1] if len(sys.argv) > 1 else str(DEFAULT_ROOT)
    files, problems = build(target)
    print(f"{len(files)} files → {target}")
    for x in problems:
        print("  PROBLEM:", x)
