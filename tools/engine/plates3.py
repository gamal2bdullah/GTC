"""GTC v5 · the plates.

Seven sheets, each one a *proof* of a decision rather than a poster:
L1 construction · L2 lockup anatomy · C1 colour · T1 type · I1 icons · D1 data · U1 product.

Everything on them is measured or produced by the same modules the shipped assets use,
and every text box is collision-guarded, so a plate cannot ship with type over type.

    python3 tools/build.py --stage plates
"""
import math
import pathlib
import re
import sys

TOOLS = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(TOOLS))
import canvas3 as C      # noqa: E402
import mark3 as M        # noqa: E402
import tokens3 as K      # noqa: E402
import brand3 as B       # noqa: E402
import type2 as T        # noqa: E402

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

PETROL, DEEP, WHITE = B.PETROL, B.DEEP, "#FFFFFF"
MINT, COPPER, CHALK = B.MINT, B.COPPER, B.CHALK
NAVY, INK, CYAN = PETROL, DEEP, MINT          # aliases: the plate code reads in v5 words
# the mark as an *app bar icon*: at 24 dp the graduations are below a pixel, so the shipped
# 24 dp asset drops them and the plate must show the asset that ships, not an ideal
APP_MARK = C.mark_body(WHITE, CYAN, scale=False)
GLYPHS = ["gauge", "tank", "calc", "chart", "convert", "history", "share", "settings"]
GLYPH_NAMES = GLYPHS + ["search", "filter", "export", "bell", "user", "sync", "add", "lock"]
APP_MARK_INK = C.mark_body(INK, CYAN, scale=False)
TEAL, PAPER = COPPER, CHALK
MIST = "#CFDDDB"
MID = "#4E6A6C"
LOW = "#7EA6AB"
CARDS = dict(bg="#03181C", dark=True, arabic="IBMPlexSansArabic-700.ttf")


def _hdr(p, code, note, accent=CYAN):
    titles = {"L1": "Construction", "L2": "Lockup anatomy", "C1": "Colour system",
              "T1": "Type system", "I1": "Icon system", "D1": "Data visualisation",
              "U1": "Product UI", "A1": "Android icon", "M1": "Motion",
              "K1": "Component kit"}
    p.header(code, titles[code], note, accent)


def _sec(p, n, title, sub, y, dark=False, accent=None, x=None):
    accent = accent or (LOW if not dark else "#35E0BF")
    x = p.margin if x is None else x
    p.text(f"{n:02d}", x, y, 11, accent, 0.14, "start", "latin")
    w = p.text(title, x + 26, y, 11, WHITE if dark else NAVY, 0.14, "start", "latin")
    if sub:
        p.text(sub, x + 26 + w + 16, y, 10, LOW if dark else MID, 0.02)
    return y + 22


# ══════════════════════════════════════════════════════════════════ L1 · construction
def L1():
    p = C.Page(1520, 900, bg=WHITE, margin=56)
    _hdr(p, "L1", "the five laws, dimensioned")
    s = 1.52
    box = M.CAP
    ox, oy = 120, 112
    for i in range(0, 21):
        gx = ox + i * box * s / 20
        p.rule(gx, oy, gx, oy + box * s, "#E6F0ED", 1)
        gy = oy + i * box * s / 20
        p.rule(ox, gy, ox + box * s, gy, "#E6F0ED", 1)
    p.parts.append(f'<g transform="translate({ox - M.INK_L * s:.2f},{oy - M.INK_T * s:.2f}) '
                   f'scale({s:.5f})">{C.mark_body(INK, MINT)}</g>')
    cx, cy = ox + (M.CX - M.INK_L) * s, oy + (M.CY - M.INK_T) * s
    p.circle(cx, cy, M.R * s, stroke=COPPER, sw=1, dash="7 5")
    p.circle(cx, cy, M.RI * s, stroke="#C6D6D4", sw=1)
    # the diameter, extended past the mark: it is the type line as well as the liquid's surface
    p.rule(ox - 16, cy, ox + box * s + 16, cy, COPPER, 1.2, "9 4")
    # dimensions, outside the artwork
    yb = oy + box * s + 26
    p.rule(ox, yb, ox + box * s, yb, COPPER, 1)
    p.rule(ox, yb - 5, ox, yb + 5, COPPER, 1)
    p.rule(ox + box * s, yb - 5, ox + box * s, yb + 5, COPPER, 1)
    p.text(f"{box:.0f}", ox + box * s / 2, yb + 17, 9.5, COPPER, 0.08, "middle")
    p.text("a square: 308 × 308", ox, yb + 34, 9, MID, 0.03)
    xl = ox - 26
    p.rule(xl, oy, xl, oy + box * s, COPPER, 1)
    p.rule(xl - 5, oy, xl + 5, oy, COPPER, 1)
    p.rule(xl - 5, oy + box * s, xl + 5, oy + box * s, COPPER, 1)
    p.text("308", xl - 8, oy + box * s / 2 + 3, 9.5, COPPER, 0.08, "end")

    # pen, terminal and the cut, at the same scale
    py = yb + 66
    p.rect(ox, py, M.T * s, M.T * s, INK)
    p.text(f"pen {M.T:.0f}", ox + M.T * s + 12, py + M.T * s / 2 + 4, 10, INK, 0.04)
    p.circle(ox + 128 + M.TERM * s, py + M.T * s / 2, M.TERM * s, fill=MINT)
    p.text(f"terminal {M.TERM:.0f} = T/2", ox + 128 + M.T * s + 12, py + M.T * s / 2 + 4,
           10, MID, 0.04)
    p.rule(ox + 372, py - 2, ox + 372 + 24.3 * s, py - 2, COPPER, 1)
    p.text("cut 24.3 = T / 1.8", ox + 372, py + 34, 10, MID, 0.04)

    # right column
    rx = ox + box * s + 86
    p.text("THE FIVE LAWS", rx, 112, 11, PETROL, 0.14, "start", "latin")
    laws = [(f"PEN", f"{M.T:.0f}", "every ink in the mark is this stroke"),
            (f"RADIUS", f"{M.R:.0f}", "one centreline: bowl, the C, nothing else"),
            (f"TERMINAL", f"{M.TERM:.0f}", "every open end is r = T/2"),
            (f"LEVEL", "0", "the bar is the diameter — 50.000 % by symmetry"),
            (f"CUT", "1.8", "the nose clears the terminal by T ÷ 1.8")]
    y = 146
    for k, v, note in laws:
        p.text(k, rx, y, 9.5, MID, 0.12)
        p.text(v, rx + 86, y, 13, INK, 0.02, "start", "latin")
        p.text(note, rx + 128, y, 9.5, MID, 0.02)
        y += 30
    p.rule(rx, y - 12, p.w - p.margin, y - 12, "#CFDDDB")
    p.text("Change one and it is a different mark.", rx, y + 12, 10, COPPER, 0.02)
    p.text("The build refuses to render it.", rx, y + 28, 10, COPPER, 0.02)

    y += 78
    p.text("THE SCALE IS THE VOLUME FUNCTION", rx, y, 11, PETROL, 0.14, "start", "latin")
    p.text("Each graduation sits at the height where the counter would be 10, 20, … 90 % full.",
           rx, y + 18, 9, MID, 0.02)
    sy = y + 44
    for i, f in enumerate(M.TICKS):
        h = M.chord(f)
        col, row = i % 4, i // 4
        bx = rx + col * 196
        by = sy + row * 52
        p.text(f"{f:02d} %", bx, by, 10, INK, 0.06, "start", "latin")
        p.text(f"chord {h:.3f}", bx + 52, by, 9.5, MID, 0.02, "start", "latin")
        # the bar under the numbers: its length is the measured chord, at 1 unit = 0.62 px
        p.rect(bx, by + 8, h * 0.62, 4, MINT, rx=2)
        p.text("long tick" if f % 20 == 0 else "short tick", bx + 52, by + 22, 8, MID, 0.02)
    p.text("the length of each bar is the chord it is drawn at · the long ticks fall on every 20 %",
           rx, sy + 112, 9, MID, 0.02)

    # the wordmark
    y += 208
    p.text("THE WORDMARK IS THE MARK, CONTINUED", rx, y, 11, PETROL, 0.14, "start", "latin")
    g, w, h = B.word_group(82, INK, MINT)
    p.parts.append(f'<g transform="translate({rx},{y + 22})">{g}</g>')
    p.text(f"cap 308 = the mark's height · advance {M.wordmark()[1]:.0f} units",
           rx, y + 22 + 82 + 16, 9.5, MID, 0.03)

    p.footer("GTC-MARK-3 · the bar of the G is the liquid's surface: the type line, the "
             "50.000 % level and the instrument's needle are one stroke")
    return p


# ══════════════════════════════════════════════════════════════════ L2 · lockup
def L2():
    p = C.Page(1520, 940, bg=NAVY, dark=True, margin=56,
               latin="Manrope-700.ttf", arabic="IBMPlexSansArabic-700.ttf")
    _hdr(p, "L2", "four configurations · one drawing")
    # the law this plate exists to state
    p.text("THE ICON IS INSIDE THE WORDMARK", p.margin, 96, 11, CYAN, 0.14, "start", "latin")
    p.text("A lockup never shows the mark twice. The G of GTC is the mark — so the mark "
           "appears either alone (D) or as the endorsement (B, C).",
           p.margin, 116, 9.5, "#AFCFD2", 0.02)

    # A — horizontal, at 108 px cap, with its measurements underneath
    y = 156
    g, w, h = B.word_group(96, WHITE, CYAN)
    p.parts.append(f'<g transform="translate({p.margin},{y})">{g}</g>')
    desc, _ = B.descriptor(11.4, "#35E0BF")
    p.parts.append(f'<g transform="translate({p.margin},{y + 96 + 26})">{desc}</g>')
    ar, _ = B.descriptor(13.0, "#35E0BF", arabic=True)
    p.parts.append(f'<g transform="translate({p.margin},{y + 96 + 62})">{ar}</g>')
    # clear space, drawn
    c = M.TERM * (96 / M.CAP)
    p.rect(p.margin - c, y - c, w + 2 * c, 96 + 88 + 2 * c, stroke="#35E0BF", sw=1, dash="6 5")
    p.text(f"clear space = {M.TERM:.0f} units (one terminal)", p.margin - c, y - c - 12,
           9, "#35E0BF", 0.05)
    p.rule(p.margin, y + 216, p.margin + w, y + 216, "#175562", 1)
    p.text(f"A · horizontal · cap 96 · length {w:.0f} · descriptor solved to {w:.0f}",
           p.margin, y + 234, 9, "#AFCFD2", 0.03)

    # variants: one drawing, four colourways — each with its measured contrast
    vx, vy = 760, 146
    p.text("VARIANTS · SAME DRAWING", vx, vy, 11, CYAN, 0.14, "start", "latin")
    ways = [("full colour on paper", NAVY, CYAN, PAPER),
            ("reverse on petrol", WHITE, CYAN, NAVY),
            ("one colour on paper", NAVY, NAVY, PAPER),
            ("on mint", INK, INK, CYAN)]
    for i, (name, mk, liq, ground) in enumerate(ways):
        cx = vx + i * 190
        p.rect(cx, vy + 18, 176, 104, ground, rx=10,
               stroke=MIST if ground in (WHITE, PAPER) else None)
        p.svg_block(cx + 50, vy + 30, 76, 76, "0 0 512 512", C.mark_body(mk, liq))
        p.text(name, cx + 2, vy + 142, 8.5, "#AFCFD2", 0.02)
        p.text(f"ink {K.contrast(mk, ground):.2f} · liquid {K.contrast(liq, ground):.2f}",
               cx + 2, vy + 156, 8, "#35E0BF", 0.02)
    p.text("one-colour approval: the mark survives with the liquid painted in the ink — "
           "print, stamps, embroidery, engraving.",
           vx, vy + 184, 9, "#AFCFD2", 0.02)
    p.text(f"on mint the liquid must be the ink, never white: white on mint measures "
           f"{K.contrast(WHITE, CYAN):.2f} : 1.", vx, vy + 200, 9, "#AFCFD2", 0.02)
    p.text("a logo is exempt from AA — the ink pair is what carries recognition, and it is never "
           "below 9 : 1 in any approved variant.", vx, vy + 216, 9, "#AFCFD2", 0.02)

    # the four configurations, one row
    ky = 470
    cells = [("A", "horizontal", 40, True), ("B", "endorsed", 0, True),
             ("C", "square", 0, True), ("D", "mark", 0, False)]
    for i, (code, kind, cap, ar_line) in enumerate(cells):
        bx = p.margin + i * 360
        p.rect(bx, ky, 336, 300, "#063139", rx=14)
        if kind == "mark":
            p.svg_block(bx + 88, ky + 30, 160, 160, "0 0 512 512", C.mark_body(WHITE, CYAN))
            p.text("D · mark", bx + 18, ky + 214, 9.5, WHITE, 0.06)
            p.text("favicon, notification, stamp", bx + 18, ky + 230, 8.5, "#AFCFD2", 0.02)
        else:
            svg, lw, lh = B.lockup(kind, ink=WHITE, liquid=CYAN, arabic=ar_line, bg="#063139")
            p.fit(svg, lw, lh, bx, ky + 22, 336, 172)
            p.text(f"{code} · {kind}", bx + 18, ky + 214, 9.5, WHITE, 0.06)
            note = {"horizontal": "default · web, print, header",
                    "endorsed": "app bar · tight space",
                    "square": "splash · avatar · tile"}[kind]
            p.text(note, bx + 18, ky + 230, 8.5, "#AFCFD2", 0.02)
            p.text(f"{lw:.0f} × {lh:.0f} units", bx + 18, ky + 246, 8.5, "#35E0BF", 0.02)

    p.text("WHAT IS FIXED", p.margin, ky + 330, 11, CYAN, 0.14, "start", "latin")
    facts = [("mark", "pen 44 · radius 132 · level exactly 50.000 %"),
             ("G T C", "drawn — the G is the icon's own paths"),
             ("descriptor", "Manrope 700 · +20 % tracking · width solved, never typed"),
             ("Arabic line", "IBM Plex Sans Arabic 700 · never tracked"),
             ("clear space", f"one terminal ({M.TERM:.0f}) on every side, all four configurations")]
    for i, (k_, v_) in enumerate(facts):
        col, row = i // 3, i % 3
        x = p.margin + col * 720
        p.text(k_, x, ky + 360 + row * 26, 9, "#35E0BF", 0.06)
        p.text(v_, x + 96, ky + 360 + row * 26, 9, "#AFCFD2", 0.02)
    p.footer("the drawing and the rule are the same code: tools/mark3.py + tools/brand3.py")
    return p



# ══════════════════════════════════════════════════════════════════ C1 · colour
def C1():
    p = C.Page(1520, 1280, bg=WHITE, margin=56)
    _hdr(p, "C1", "frozen roles + derived ramps", TEAL)
    x0, sw = p.margin, 104
    y = _sec(p, 1, "BRAND ROLES — FROZEN", "six colours · no gradients", 96)
    n_roles = len(K.BRAND)
    cw = (p.w - 2 * p.margin - (n_roles - 1) * 14) / n_roles
    for i, (name, col) in enumerate(K.BRAND.items()):
        x = x0 + i * (cw + 14)
        p.rect(x, y + 8, cw, 84, col, rx=10, stroke=MIST if col in (WHITE, PAPER) else None)
        dark = K.luminance(col) > 0.4
        p.text(name.upper(), x + 12, y + 70, 10, INK if dark else WHITE, 0.10)
        p.text(col, x + 12, y + 84, 9, (MID if dark else "#AFCFD2"), 0.02, "start", "latin")
    p.text("PETROL ground · MINT liquid · COPPER the scale and the emphasis · CHALK paper. "
           "Two primaries only: everything else is a tint of one of them.",
           x0, y + 106, 9.5, MID, 0.02)
    y += 150
    y = _sec(p, 2, "RAMPS — surfaces, lines, states", "never inside the logo", y)
    for ramp, steps in K.RAMP.items():
        x = x0
        for step, col in sorted(steps.items(), reverse=True):
            p.rect(x, y + 10, sw, 50, col, stroke=MIST if K.luminance(col) > 0.8 else None)
            p.text(str(step), x + 6, y + 52, 8.5,
                   INK if K.luminance(col) > 0.45 else WHITE, 0.02, "start", "latin")
            x += sw + 2
        p.text(ramp.upper(), x + 12, y + 42, 9, MID, 0.14)
        y += 64
    y += 24
    y = _sec(p, 3, "DATA SERIES — TWO SETS", "a screen and a page are different jobs", y)
    x = x0
    for setname, series, ground in (("screen", K.SERIES, K.SURFACE["app-surface"]),
                                    ("paper", K.SERIES_LIGHT, PAPER)):
        for k_, col in series.items():
            p.rect(x, y + 10, sw, 50, col)
            p.text(f"{k_} · {setname}", x + 6, y + 36, 8.5, INK, 0.02)
            p.text(f"{K.contrast(col, ground):.2f}", x + 6, y + 50, 8, INK, 0.02)
            x += sw + 2
        x += 22
    y += 92
    y = _sec(p, 4, "CONTRAST — MEASURED ON THESE SWATCHES", "computed, not estimated", y)
    rows = sorted(((k, v) for k, v in K.T["contrast"].items() if v["text"]),
                  key=lambda kv: kv[1]["ratio"])
    colw, per = (p.w - 2 * p.margin - 2 * 24) / 3, -(-len(rows) // 3)
    for i, (pair, v) in enumerate(rows):
        col, row = i // per, i % per
        x = x0 + col * (colw + 24)
        yy = y + 26 + row * 22
        ok = v["ratio"] >= 4.5
        p.rule(x, yy + 5, x + colw, yy + 5, "#E3ECEB", 1)
        p.text(pair, x + 2, yy + 1, 9, MID, 0.02)
        p.text(f"{v['ratio']:.2f}", x + colw - 46, yy + 1, 9, INK, 0.02, "end", "latin")
        p.text("AA" if ok else "FAIL", x + colw - 2, yy + 1, 8,
               "#14684A" if ok else "#B32B2B", 0.08, "end", "latin")
    fy = y + 26 + per * 22 + 18
    p.text(f"AA body text = 4.50 : 1 · the lowest text pair measures {rows[0][1]['ratio']:.2f} : 1 "
           f"({rows[0][0]})", x0, fy, 9.5, MID, 0.02)
    # the one pair the system forbids, drawn at full width
    by = fy + 26
    for j, (label, fg, bgc, verdict, col) in enumerate((
            ("FORBIDDEN", WHITE, CYAN, f"{K.contrast(WHITE, CYAN):.2f} : 1", "#B32B2B"),
            ("ALLOWED", NAVY, CYAN, f"{K.contrast(NAVY, CYAN):.2f} : 1", "#14684A"))):
        bx = x0 + j * 700
        p.rect(bx, by, 300, 44, bgc, rx=8)
        p.text(label, bx + 14, by + 28, 11, fg, 0.14)
        p.text(verdict, bx + 316, by + 28, 10, col, 0.02)
        p.text("white on cyan is a fill, never type" if j == 0 else "navy on cyan is the accent pair",
               bx + 316, by + 44, 8.5, MID, 0.02)
    p.footer("six roles are frozen; ramps, series and every ratio are derived and re-checked on "
             "each build by tools/tokens3.py")
    return p


# ══════════════════════════════════════════════════════════════════ T1 · type
def T1():
    p = C.Page(1520, 1060, bg=WHITE, margin=56,
               arabic="IBMPlexSansArabic-700.ttf")
    _hdr(p, "T1", "one ladder, two scripts", TEAL)
    x0 = p.margin
    y = _sec(p, 1, "MODULAR SCALE", f"ratio {K.RATIO} · base {K.BASE:.0f} px · Manrope", 96)
    y += 30
    for key in ("t+4", "t+3", "t+2", "t+1", "t+0", "t-1", "t-2"):
        size = K.SCALE[key]
        cap = K.LINE_HEIGHT["display" if size > 26 else "body"] * size
        p.text("Volume made simple", x0, y, size, INK,
               K.TRACKING["display"] if size > 26 else 0, "start", "latin")
        p.text(f"{key}   {size:.1f} px", 452, y - size * 0.18, 8.5, MID, 0.06)
        y += cap * 0.92

    # the two largest, as display, in the right column
    rx = 620
    p.text("DISPLAY · 61 / 49", rx, 116, 9, MID, 0.12)
    p.text("Volume", rx, 172, 61, NAVY, -0.02)
    p.text("made simple", rx, 232, 49, NAVY, -0.02)
    p.rule(rx, 268, rx + 340, 268, "#CFDDDB")
    p.text("ARABIC · IBM PLEX SANS ARABIC", rx, 296, 9, MID, 0.12)
    for i, (txt, size) in enumerate((("حاسبة خزانات السوائل", 38),
                                     ("سعة 12 500 لتر", 28),
                                     ("12 خزان · آخر مزامنة 09:41", 16))):
        p.mixed(txt, rx, 344 + i * 58, size, INK)

    # 02 pairing, matched on the cap
    py = 524
    y2 = _sec(p, 2, "PAIRING", "matched on the cap, not on the em", py)
    p.rect(x0, y2 + 12, p.w - 2 * p.margin, 148, PAPER, rx=14)
    f, a = p.f["latin"], p.f["arabic"]
    size = 40
    d, w = f.text("Capacity 12 500 L", size, tracking=-0.01)
    ix0, iy0, ix1, iy1 = f.ink_box("Capacity 12 500 L", size, tracking=-0.01)
    p.parts.append(f'<g transform="translate({x0 + 30 - ix0:.2f},{y2 + 112})">'
                   f'<path d="{d}" fill="{INK}"/></g>')
    p.rule(x0 + 30, y2 + 112 - f.cap_height() * size, x0 + 30 + (ix1 - ix0),
           y2 + 112 - f.cap_height() * size, TEAL, 1, "5 4")
    p.text(f"cap line · Manrope {f.cap_height():.3f} em", x0 + 30, y2 + 138, 9, MID, 0.03)

    dm, wm = a.rtl_mixed("سعة 12 500 لتر", size)
    ai0 = a.ink_box("سعة", size, rtl=True)[1]
    p.parts.append(f'<g transform="translate({x0 + 780:.2f},{y2 + 112})" fill="{INK}">{dm}</g>')
    p.rule(x0 + 780, y2 + 112 - f.cap_height() * size, x0 + 780 + wm,
           y2 + 112 - f.cap_height() * size, TEAL, 1, "5 4")
    p.text(f"same cap line · the Arabic ascender rides above it, as it must",
           x0 + 780, y2 + 138, 9, MID, 0.03)

    # 03 the table of shipped cuts
    ty = y2 + 200
    ty = _sec(p, 3, "WHAT THE KIT SETS", "and with which cut", ty)
    heads = [("ROLE", 0), ("FACE", 170), ("SIZE", 420), ("TRACKING", 540), ("LINE-HEIGHT", 680)]
    for h, dx in heads:
        p.text(h, x0 + dx, ty + 20, 8.5, MID, 0.14)
    rows = [("display", "Manrope 700", "48.8 – 61.0", "−2 %", "1.04"),
            ("headline", "Manrope 700", "31.3 – 39.1", "−1.1 %", "1.14"),
            ("body", "Manrope 400", "16.0 – 25.0", "0", "1.55"),
            ("label", "Manrope 500", "12.8 – 16.0", "+14 %", "1.18"),
            ("data", "Manrope 500 / 700", "16.0 – 34.0", "0 · tabular", "1.10"),
            ("Arabic UI", "IBM Plex Arabic 400 / 600", "13 – 30", "never tracked", "1.45"),
            ("Arabic display", "IBM Plex Arabic 700", "40 +", "never tracked", "1.35")]
    for i, row in enumerate(rows):
        yy = ty + 46 + i * 26
        if i % 2 == 0:
            p.rect(x0 - 8, yy - 14, p.w - 2 * p.margin + 16, 24, "#F2F8F6")
        for (h, dx), v in zip(heads, row):
            p.text(v, x0 + dx, yy + 2, 9.5, NAVY if dx == 0 else INK, 0.02, "start", "latin",
                   measure=False)
    p.text("Both faces are OFL and are outlined in every asset — the logo contains no live text, "
           "so no font can ever fall back and no licence is embedded in the artwork.",
           x0, ty + 46 + len(rows) * 26 + 22, 9.5, MID, 0.02)
    p.footer("chosen by audition on the real lockup, then measured: Manrope's circled G mirrors "
             "the ring, and IBM Plex Arabic keeps the flat-pen rhythm of the Latin")
    return p


# ══════════════════════════════════════════════════════════════════ I1 · icons
def I1():
    p = C.Page(1520, 1080, bg=WHITE, margin=56,
               arabic="IBMPlexSansArabic-700.ttf")
    _hdr(p, "I1", "one pen, sixteen glyphs", TEAL)
    y = _sec(p, 1, "THE SET", "24-unit grid · 2.5-unit pen · round caps · no overlapping shapes",
             96)
    for i, name in enumerate(GLYPH_NAMES):
        col, row = i % 8, i // 8
        x = p.margin + col * 168
        yy = y + 14 + row * 176
        p.rect(x, yy, 128, 128, PAPER, rx=12)
        for g in (32, 64, 96):
            p.rule(x + g, yy, x + g, yy + 128, "#DCE8E6", 1)
            p.rule(x, yy + g, x + 128, yy + g, "#DCE8E6", 1)
        p.svg_block(x + 16, yy + 16, 96, 96, "0 0 24 24", glyph_body(name, 2.5), color=INK)
        p.text(name, x + 2, yy + 150, 9.5, MID, 0.06)

    # ── the ladder at true size
    y2 = y + 380
    y2 = _sec(p, 2, "TRUE SIZE, INSIDE THIS PLATE",
              "16 / 24 / 32 px at 1:1 in the 1520 grid — and this PNG ships at 1.25×", y2)
    # eight per row at each size, so the ladder is read as three sentences, not one long line
    p.rect(p.margin, y2 + 12, 30 + 16 * 32 + 15 * 24 + 18, 150, DEEP, rx=16)
    for r, size in enumerate((16, 24, 32)):
        # drawn at its own pixel size in the design grid: the point is the comparison, not the dpi
        x = p.margin + 30
        for name in GLYPH_NAMES:
            p.svg_block(x, y2 + 20 + r * 48 + (44 - size) / 2, size, size, "0 0 24 24",
                        glyph_body(name, K.ICON["pen"][size], simple=size < 20), color=WHITE)
            x += size + 24
    p.text("16", p.margin + 6, y2 + 34, 8, "#7EA6AB", 0.06, "start", "latin")
    p.text("24", p.margin + 6, y2 + 82, 8, "#7EA6AB", 0.06, "start", "latin")
    p.text("32", p.margin + 6, y2 + 130, 8, "#7EA6AB", 0.06, "start", "latin")
    p.text(" · ".join(f"{k}px → {v}px pen" for k, v in K.ICON["pen"].items())
           + " — an optical ladder, not the mark's ratio: at 16 px 2.4 px of pen disappears",
           p.margin, y2 + 182, 9.5, MID, 0.02)
    p.text("a graduation is 6 units of a 308-unit mark = 0.47 units on this grid: 0.31 px at 16, "
           "0.47 at 24, 0.62 at 32 — it never reaches one pixel",
           p.margin, y2 + 198, 9.5, MID, 0.02)
    p.text("so the glyph set never draws one: the gauge is the mark's idea (ring, half counter), "
           "not its detail. below 20 px three glyphs also drop a feature",
           p.margin, y2 + 214, 9.5, MID, 0.02)

    # ── rules
    y3 = _sec(p, 3, "RULES THE BUILD ENFORCES", "each one is a line of code, not a preference",
              y2 + 262)
    rules = ["SVG only, currentColor — the app tints from tokens, never from a PNG",
             "no shape is drawn on another: a rail is split where its knob sits, so a glyph is "
             "correct on any ground",
             "gauge is the mark's own idea at icon size: ring, and half the counter filled",
             "nothing is painted out with the background colour, so mono and colour agree",
             "the mark follows the same law: below 64 px its graduations are dropped — at 48 px a "
             "tick is 0.94 px, at 64 it is 1.25 px, and 1.25 px is a tick"]
    for i, line in enumerate(rules):
        p.text("·  " + line, p.margin, y3 + 22 + i * 21, 9.5, MID, 0.02)
    p.footer("sixteen glyphs, one pen, one grid — and the same resolution law the mark obeys")
    return p


def glyph_body(name, pen, box=24, simple=False):
    """The 24-unit set, on one pen.

    Law: every shape is closed on its own and no two shapes overlap — a rail is *split* where a
    knob sits on it, the way a proper icon is drawn. Nothing is painted out with the background
    colour, so a glyph is correct on any ground.
    """
    c = box / 2
    if name == "gauge":
        r, ri = 7.6, 7.6 - pen / 2
        return (f'<circle cx="{c}" cy="{c}" r="{r}" fill="none" stroke="currentColor" '
                f'stroke-width="{pen:.2f}"/>'
                f'<path d="M{c - ri:.2f},{c} A{ri:.2f},{ri:.2f} 0 0 0 {c + ri:.2f},{c} Z" '
                f'fill="currentColor"/>')
    if name == "tank":
        bx, by, bw, bh, r = 7.4, 4.6, 9.2, 14.8, 3.4
        inset, ri = pen / 2, r - pen / 2
        liq = (f'M{bx + inset:.2f},{c} V{by + bh - r - inset:.2f} '
               f'A{ri:.2f},{ri:.2f} 0 0 0 {bx + r:.2f},{by + bh - inset:.2f} '
               f'H{bx + bw - r:.2f} A{ri:.2f},{ri:.2f} 0 0 0 {bx + bw - inset:.2f},'
               f'{by + bh - r - inset:.2f} V{c} Z')
        return (f'<rect x="{bx}" y="{by}" width="{bw}" height="{bh}" rx="{r}" fill="none" '
                f'stroke="currentColor" stroke-width="{pen:.2f}"/>'
                f'<path d="{liq}" fill="currentColor"/>')
    if name == "calc" and simple:        # 16 px: one row of three keys, not two
        out = [f'<rect x="{c - 6.6}" y="{c - 8.4}" width="13.2" height="16.8" rx="3.4" '
               f'fill="none" stroke="currentColor" stroke-width="{pen:.2f}"/>',
               f'<path d="M{c - 3.4},{c - 5.2} h6.8" stroke="currentColor" '
               f'stroke-width="{pen:.2f}" stroke-linecap="round"/>']
        out += [f'<path d="M{c - 3.4 + j * 3.4},{c + 2.2} h0.01" stroke="currentColor" '
                f'stroke-width="{pen * 1.15:.2f}" stroke-linecap="round"/>' for j in range(3)]
        return "".join(out)
    if name == "calc":
        out = [f'<rect x="{c - 6.6}" y="{c - 8.4}" width="13.2" height="16.8" rx="3.4" '
               f'fill="none" stroke="currentColor" stroke-width="{pen:.2f}"/>',
               f'<path d="M{c - 3.4},{c - 5.2} h6.8" stroke="currentColor" '
               f'stroke-width="{pen:.2f}" stroke-linecap="round"/>']
        for row in (0, 1):
            out += [f'<path d="M{c - 3.4 + j * 3.4},{c - 0.4 + row * 4.4} h0.01" '
                    f'stroke="currentColor" stroke-width="{pen * 1.15:.2f}" '
                    f'stroke-linecap="round"/>' for j in range(3)]
        return "".join(out)
    if name == "chart":
        out = [f'<path d="M{c - 7},{c + 7.6} h14" stroke="currentColor" '
               f'stroke-width="{pen:.2f}" stroke-linecap="round"/>']
        for i, h in enumerate((4.8, 10.2, 7.2)):
            out.append(f'<path d="M{c - 4.8 + i * 4.8},{c + 5.2} V{c + 5.2 - h}" '
                       f'stroke="currentColor" stroke-width="{pen:.2f}" stroke-linecap="round"/>')
        return "".join(out)
    if name == "convert":
        return (f'<path d="M{c - 6.6},{c - 3.6} H{c + 4.6}" fill="none" stroke="currentColor" '
                f'stroke-width="{pen:.2f}" stroke-linecap="round"/>'
                f'<path d="M{c + 1.8},{c - 6.2} L{c + 5.4},{c - 3.6} L{c + 1.8},{c - 1.0}" '
                f'fill="none" stroke="currentColor" stroke-width="{pen:.2f}" '
                f'stroke-linecap="round" stroke-linejoin="round"/>'
                f'<path d="M{c + 6.6},{c + 3.8} H{c - 4.6}" fill="none" stroke="currentColor" '
                f'stroke-width="{pen:.2f}" stroke-linecap="round"/>'
                f'<path d="M{c - 1.8},{c + 1.2} L{c - 5.4},{c + 3.8} L{c - 1.8},{c + 6.4}" '
                f'fill="none" stroke="currentColor" stroke-width="{pen:.2f}" '
                f'stroke-linecap="round" stroke-linejoin="round"/>')
    if name == "history":
        return (f'<circle cx="{c}" cy="{c}" r="7.7" fill="none" stroke="currentColor" '
                f'stroke-width="{pen:.2f}"/>'
                f'<path d="M{c},{c - 3.6} V{c} l2.6,1.8" fill="none" stroke="currentColor" '
                f'stroke-width="{pen:.2f}" stroke-linecap="round"/>')
    if name == "share":
        ax, ay = c - 4.6, c - 4.8
        bx_, by_ = c - 4.6, c + 4.8
        dx_, dy_ = c + 4.8, c
        kr = 2.5
        if simple:                       # 16 px: bigger knobs, shorter links
            ax, ay, bx_, by_, dx_, dy_, kr = c - 4.0, c - 4.4, c - 4.0, c + 4.4, c + 4.4, c, 2.9
        # the links stop at the knobs' edges instead of running under them
        def seg(p0, p1, r0, r1):
            import math
            vx, vy = p1[0] - p0[0], p1[1] - p0[1]
            L = math.hypot(vx, vy)
            ux, uy = vx / L, vy / L
            return (f'M{p0[0] + ux * r0:.2f},{p0[1] + uy * r0:.2f} '
                    f'L{p1[0] - ux * r1:.2f},{p1[1] - uy * r1:.2f}')
        return (f'<path d="{seg((ax, ay), (dx_, dy_), kr, kr)}" stroke="currentColor" '
                f'stroke-width="{pen:.2f}" stroke-linecap="round" fill="none"/>'
                f'<path d="{seg((bx_, by_), (dx_, dy_), kr, kr)}" stroke="currentColor" '
                f'stroke-width="{pen:.2f}" stroke-linecap="round" fill="none"/>'
                f'<circle cx="{ax}" cy="{ay}" r="{kr}" fill="none" stroke="currentColor" '
                f'stroke-width="{pen:.2f}"/>'
                f'<circle cx="{bx_}" cy="{by_}" r="{kr}" fill="none" stroke="currentColor" '
                f'stroke-width="{pen:.2f}"/>'
                f'<circle cx="{dx_}" cy="{dy_}" r="{kr}" fill="none" stroke="currentColor" '
                f'stroke-width="{pen:.2f}"/>')
    if name == "settings":
        out = []
        rows = ((c - 5.4, c + 2.6), (c, c - 2.6), (c + 5.4, c + 3.4))
        if simple:                       # at 16 px three rails are a texture, not a glyph:
            rows = ((c - 4.8, c + 2.2), (c + 4.8, c - 2.2))   # two rails, filled knobs
        for yy, hx in rows:
            kr = 2.9 if simple else 2.6
            out.append(f'<path d="M{c - 7.6},{yy} H{hx - kr:.2f}" stroke="currentColor" '
                       f'stroke-width="{pen:.2f}" stroke-linecap="round"/>')
            out.append(f'<path d="M{hx + kr:.2f},{yy} H{c + 7.6}" stroke="currentColor" '
                       f'stroke-width="{pen:.2f}" stroke-linecap="round"/>')
            if simple:
                out.append(f'<circle cx="{hx}" cy="{yy}" r="{kr - pen / 2:.2f}" fill="currentColor"/>')
            else:
                out.append(f'<circle cx="{hx}" cy="{yy}" r="{kr}" fill="none" '
                           f'stroke="currentColor" stroke-width="{pen:.2f}"/>')
        return "".join(out)
    if name == "search":
        # a lens and a handle: the handle starts exactly on the lens, never under it
        r = 6.4
        import math as _m
        hx, hy = c + r * _m.cos(_m.radians(45)), c + r * _m.sin(_m.radians(45))
        return (f'<circle cx="{c - 1.0}" cy="{c - 1.0}" r="{r}" fill="none" stroke="currentColor" '
                f'stroke-width="{pen:.2f}"/>'
                f'<path d="M{hx - 0.4:.2f},{hy - 0.4:.2f} L{c + 7.4:.2f},{c + 7.4:.2f}" '
                f'stroke="currentColor" stroke-width="{pen:.2f}" stroke-linecap="round"/>')
    if name == "filter":
        # three rails of decreasing length, centred — a funnel read as a list
        out = []
        for i, w in enumerate((14.0, 9.6, 5.2)):
            yy = c - 4.6 + i * 4.6
            out.append(f'<path d="M{c - w / 2:.2f},{yy} h{w:.2f}" stroke="currentColor" '
                       f'stroke-width="{pen:.2f}" stroke-linecap="round"/>')
        return "".join(out)
    if name == "export":
        # a tray and an arrow leaving it: the arrow's tail starts above the tray's rim
        return (f'<path d="M{c - 6.6},{c + 2.6} v3.4 a1.6,1.6 0 0 0 1.6,1.6 h10 a1.6,1.6 0 0 0 '
                f'1.6,-1.6 v-3.4" fill="none" stroke="currentColor" stroke-width="{pen:.2f}" '
                f'stroke-linecap="round"/>'
                f'<path d="M{c},{c + 1.6} V{c - 6.6}" stroke="currentColor" '
                f'stroke-width="{pen:.2f}" stroke-linecap="round"/>'
                f'<path d="M{c - 3.0},{c - 3.6} L{c},{c - 6.8} L{c + 3.0},{c - 3.6}" '
                f'fill="none" stroke="currentColor" stroke-width="{pen:.2f}" '
                f'stroke-linecap="round" stroke-linejoin="round"/>')
    if name == "bell":
        return (f'<path d="M{c - 5.6},{c + 4.0} a5.6,5.6 0 0 1 5.6,-9.6 a5.6,5.6 0 0 1 5.6,9.6 Z" '
                f'fill="none" stroke="currentColor" stroke-width="{pen:.2f}" '
                f'stroke-linejoin="round"/>'
                f'<path d="M{c - 1.8},{c + 5.8} a1.8,1.8 0 0 0 3.6,0" fill="none" '
                f'stroke="currentColor" stroke-width="{pen:.2f}" stroke-linecap="round"/>')
    if name == "user":
        return (f'<circle cx="{c}" cy="{c - 3.4}" r="3.6" fill="none" stroke="currentColor" '
                f'stroke-width="{pen:.2f}"/>'
                f'<path d="M{c - 6.2},{c + 7.4} a6.2,6.2 0 0 1 12.4,0" fill="none" '
                f'stroke="currentColor" stroke-width="{pen:.2f}" stroke-linecap="round"/>')
    if name == "sync":
        # two arcs with arrowheads, ends stopping short of each other's heads
        return (f'<path d="M{c - 7.0},{c - 1.2} a7,7 0 0 1 12.0,-3.6" fill="none" '
                f'stroke="currentColor" stroke-width="{pen:.2f}" stroke-linecap="round"/>'
                f'<path d="M{c + 4.2},{c - 6.6} L{c + 6.4},{c - 3.4} L{c + 3.0},{c - 2.8}" '
                f'fill="none" stroke="currentColor" stroke-width="{pen:.2f}" '
                f'stroke-linecap="round" stroke-linejoin="round"/>'
                f'<path d="M{c + 7.0},{c + 1.2} a7,7 0 0 1 -12.0,3.6" fill="none" '
                f'stroke="currentColor" stroke-width="{pen:.2f}" stroke-linecap="round"/>'
                f'<path d="M{c - 4.2},{c + 6.6} L{c - 6.4},{c + 3.4} L{c - 3.0},{c + 2.8}" '
                f'fill="none" stroke="currentColor" stroke-width="{pen:.2f}" '
                f'stroke-linecap="round" stroke-linejoin="round"/>')
    if name == "add":
        return (f'<path d="M{c - 7},{c} h14 M{c},{c - 7} v14" stroke="currentColor" '
                f'stroke-width="{pen:.2f}" stroke-linecap="round"/>')
    if name == "lock":
        return (f'<rect x="{c - 5.4}" y="{c - 1.2}" width="10.8" height="8.6" rx="2.2" '
                f'fill="none" stroke="currentColor" stroke-width="{pen:.2f}"/>'
                f'<path d="M{c - 3.0},{c - 1.6} v-2.6 a3.0,3.0 0 0 1 6.0,0 v2.6" fill="none" '
                f'stroke="currentColor" stroke-width="{pen:.2f}" stroke-linecap="round"/>')
    raise KeyError(name)


def snap_svg(body, px, tol=0.5):
    """Render at `px` and snap to the *rendered* pixel grid — sub-pixel pen widths are what makes
    an icon set look soft at 16 px. Coordinates are scaled to the device grid, then binarised."""
    k = px / 24.0
    def fix(m):
        v = float(m.group(1)) * k
        return m.group(0)[:m.group(0).index("=") + 2] + f"{round(v / tol) * tol:g}"
    head, _, rest = body.partition(">")
    out = [head + ">"]
    for tag in rest.split(">"):
        if not tag:
            continue
        out.append(re.sub(r'(?:x|y|cx|cy|x1|y1|x2|y2|width|height|r|d)="[^"]*"', fix, tag) + ">")
    return "".join(out)


# ══════════════════════════════════════════════════════════════════ D1 · data
def level_height(pct, R):
    """The chord height that puts `pct` % of the circle's AREA below it (bisection)."""
    target = max(0.0, min(1.0, pct / 100)) * math.pi * R * R
    lo, hi = 0.0, 2 * R
    for _ in range(60):
        h = (lo + hi) / 2
        if h <= R:
            area = R * R * math.acos((R - h) / R) - (R - h) * math.sqrt(max(0, 2 * R * h - h * h))
        else:
            area = math.pi * R * R - (R * R * math.acos((h - R) / R)
                                      - (h - R) * math.sqrt(max(0, 2 * R * h - h * h)))
        if area < target:
            lo = h
        else:
            hi = h
    return (lo + hi) / 2


def tank_gauge(p, cx, cy, r, pct, track="#0E4551", liquid=CYAN, pen=None, label=None):
    """The mark's geometry as a data display: the counter filled to `pct` % of its AREA."""
    pen = pen if pen is not None else r * 0.16
    ri = r - pen / 2
    p.circle(cx, cy, ri, stroke=track, sw=pen)
    if pct >= 100:
        p.circle(cx, cy, ri, fill=liquid)
        return 0
    if pct <= 0:
        return 0
    h = level_height(pct, ri)
    y = cy + ri - h
    half = math.sqrt(max(0.0, ri * ri - (y - cy) ** 2))
    a0 = math.atan2(y - cy, -half)
    a1 = math.atan2(y - cy, half)
    sweep = (a1 - a0) % (2 * math.pi)
    if math.sin(a0 + sweep / 2) < 1 - 1e-9:      # the liquid is below the chord
        sweep = -((a0 - a1) % (2 * math.pi))
    steps = 128
    pts = [(cx + ri * math.cos(a0 + sweep * i / steps), cy + ri * math.sin(a0 + sweep * i / steps))
           for i in range(steps + 1)]
    p.path("M" + " L".join(f"{x:.2f},{yy:.2f}" for x, yy in pts) + " Z", fill=liquid)
    return h


def D1():
    p = C.Page(1520, 880, bg="#03181C", dark=True, margin=56,
               arabic="IBMPlexSansArabic-700.ttf")
    _hdr(p, "D1", "the product's own language")
    x0 = p.margin
    y = _sec(p, 1, "THE GAUGE IS THE MARK", "ring + liquid · area solved", 96, dark=True)
    for i, (pct, fuel) in enumerate(((62, "ديزل"), (86, "ماء"), (34, "زيت"))):
        cx, cy = x0 + 92 + i * 212, y + 104
        tank_gauge(p, cx, cy, 74, pct)
        p.text(f"{pct}.000 %", cx, cy + 104, 14, WHITE, 0, "middle")
        p.ar(fuel, cx, cy + 124, 10, LOW, "middle")
    p.text("the gauge is not a chart of the mark — it is the mark, with a number attached",
           x0, y + 254, 9.5, "#AFCFD2", 0.02)

    # 02 · capacity bar
    rx = x0 + 742
    bw = p.w - rx - p.margin
    yy = _sec(p, 2, "CAPACITY BAR", "one value, one axis", 96, dark=True, x=rx)
    p.rect(rx, yy + 30, bw, 10, "#0E4551", rx=5)
    p.rect(rx, yy + 30, bw * 0.62, 10, CYAN, rx=5)
    p.circle(rx + bw * 0.62, yy + 35, 7, fill="#03181C", stroke=WHITE, sw=2)
    p.text("62.000 %", rx + bw * 0.62 + 16, yy + 40, 10, WHITE, 0.02)
    p.text("0", rx, yy + 60, 8.5, LOW, 0.02)
    p.text("100 %", rx + bw, yy + 60, 8.5, LOW, 0.02, "end")

    # 03 · trend, taller: the space is used, not left empty
    y3 = _sec(p, 3, "TREND", "eight readings · one line", yy + 92, dark=True, x=rx)
    px, py, pw_, ph_ = rx, y3 + 26, bw, 196
    vals = [0.34, 0.41, 0.38, 0.52, 0.49, 0.63, 0.71, 0.66]
    for i in range(4):
        p.rule(px, py + i * ph_ / 3, px + pw_, py + i * ph_ / 3, "#12414C", 1)
    path = " ".join(f'{"M" if i == 0 else "L"}{px + i * pw_ / 7:.1f},{py + ph_ - v * ph_:.1f}'
                    for i, v in enumerate(vals))
    p.path(path + f" L{px + pw_},{py + ph_} L{px},{py + ph_} Z", fill=CYAN, opacity=0.10)
    p.path(path, stroke=CYAN, sw=2.4)
    for i, v in enumerate(vals):
        p.circle(px + i * pw_ / 7, py + ph_ - v * ph_, 3.2, fill="#03181C", stroke=CYAN, sw=2)
    p.text("weeks 01–08", px, py + ph_ + 18, 9, LOW, 0.04)
    p.text("max 71 %", px + pw_, py - 6, 8.5, LOW, 0.04, "end")

    # 04 · the five levels, bigger, under the gauges
    y4 = _sec(p, 4, "FIVE LEVELS", "the same geometry at 12 · 25 · 50 · 75 · 100 %",
              y + 300, dark=True)
    for i, pct in enumerate((12, 25, 50, 75, 100)):
        cx = x0 + 74 + i * 130
        tank_gauge(p, cx, y4 + 66, 52, pct)
        p.text(f"{pct} %", cx, y4 + 144, 10.5, WHITE, 0.02, "middle")
    p.text("at 50 % the chord is exactly the centre — the mark's own level",
           x0, y4 + 172, 9.5, LOW, 0.02)

    # 05 · states: the three colours, on real rows
    y5 = _sec(p, 5, "STATE", "colour carries meaning, never decoration", py + ph_ + 56,
              dark=True, x=rx)
    for i, (state, label, lo, hi) in enumerate((("ok", "سليم", "15 %", "100 %"),
                                                ("warn", "تحذير", "5 %", "15 %"),
                                                ("error", "تجاوز", "0 %", "5 %"))):
        ry = y5 + 24 + i * 40
        col = K.STATE[state]
        p.rect(rx, ry - 14, 4, 28, col, rx=2)
        p.ar(label, rx + 18, ry + 3, 11, WHITE, "start")
        p.text(f"{lo} – {hi}", rx + 130, ry + 3, 9.5, col, 0.02)
        p.rule(rx + 190, ry - 4, rx + bw, ry - 4, "#12414C", 1)
        p.text("liquid, badge and row tint together" if i == 0 else "", rx + 190, ry + 3, 8.5,
               "#AFCFD2", 0.02)

    # 06 · the rules
    y6 = _sec(p, 6, "RULES THE KIT ENFORCES", "", y4 + 202, dark=True, x=x0)
    for i, line in enumerate((
            "one value per chart · one axis · never a dual axis",
            "series colours from tokens; on paper the light set is used (all ≥ 4.5 : 1)",
            "numbers are tabular; the unit sits in the label, not on every row",
            "no 3-D, no shadow, no gradient on data")):
        p.text("·  " + line, x0, y6 + 20 + i * 21, 9, "#AFCFD2", 0.02)
    p.footer("a tank calculator draws rings, bars and lines — the ring is the mark, and the level "
             "is the same solved geometry, to the last decimal", accent=LOW)
    return p


# ══════════════════════════════════════════════════════════════════ U1 · product
def phone(p, x, y, w, h, body=None):
    p.rect(x, y, w, h, "#04252B", rx=30)
    p.text("9:41", x + 20, y + 26, 9.5, WHITE, 0.02)
    for i in range(3):
        p.rect(x + w - 34 + i * 7, y + 20 - i * 1.6, 4, 5 + i * 1.6, WHITE, rx=1)
    p.svg_block(x + 18, y + 44, 24, 24, "0 0 512 512", APP_MARK)
    p.ar("حاسبة الخزانات", x + w - 18, y + 64, 15, WHITE, "end")
    if body:
        body(p, x, y, w, h)
    p.rect(x, y + h - 52, w, 52, "#03181C")
    p.rule(x, y + h - 52, x + w, y + h - 52, "#0E4551")
    ix = x + 26
    for i, name in enumerate(("gauge", "chart", "history", "settings")):
        p.svg_block(ix, y + h - 38, 20, 20, "0 0 24 24",
                    glyph_body(name, K.ICON["pen"][20], simple=True),
                    color=CYAN if i == 0 else LOW)
        ix += (w - 52) / 3
    p.rect(x + w / 2 - 40, y + h - 8, 80, 3, WHITE, rx=2, opacity=0.4)


def screen_calc(p, x, y, w, h):
    p.text("شكل الخزان", x + w - 18, y + 86, 9.5, LOW, 0.02, "end", "arabic")
    cx = x + w - 18
    for label, active in (("أسطواني", True), ("مستطيل", False), ("كروي", False)):
        bw = p.width(label, 10, 0, "arabic") + 20
        cx -= bw
        p.rect(cx, y + 96, bw, 26, CYAN if active else "#0E4551", rx=13)
        p.ar(label, cx + bw - 10, y + 114, 10, NAVY if active else WHITE, "end")
        cx -= 5
    fy = y + 134
    for label, value, unit in (("القطر", "1 200", "mm"), ("الارتفاع", "2 400", "mm"),
                               ("السائل", "ديزل", "")):
        p.rect(x + 14, fy, w - 28, 42, "#0A3540", rx=11)
        p.ar(label, x + w - 26, fy + 15, 9, LOW, "end")
        if unit:
            wv = p.text(value, x + 24, fy + 34, 14, WHITE, 0, "start", "latin")
            p.text(unit, x + 28 + wv, fy + 33, 8.5, LOW, 0.02)
        else:
            p.ar(value, x + w - 26, fy + 34, 12, WHITE, "end")
        fy += 48
    top = fy + 6
    p.rect(x + 14, top, w - 28, 172, "#0A3540", rx=14)
    cy = top + 66
    tank_gauge(p, x + w / 2, cy, 40, 62, track="#0E4551", pen=9)
    p.text("62.000 %", x + w / 2, cy + 6, 16, WHITE, 0, "middle")
    p.ar("نسبة الامتلاء", x + w / 2, cy + 56, 8.5, LOW, "middle")
    ny = top + 138
    colw = (w - 52) / 3
    ix = x + w - 26
    for label, value in (("الحجم", "2 034 720"), ("المتبقي", "775 000"), ("الوزن", "1 728")):
        cxx = ix - colw * 0.5
        p.ar(label, cxx, ny, 8, LOW, "middle")
        p.text(value, cxx, ny + 16, 9, WHITE, 0, "middle")
        ix -= colw
    p.rect(x + 14, y + h - 104, w - 28, 38, CYAN, rx=12)
    p.ar("احسب الآن", x + w / 2, y + h - 80, 11, NAVY, "middle")


def screen_result(p, x, y, w, h):
    p.rect(x + 14, y + 80, w - 28, 194, "#0A3540", rx=14)
    tank_gauge(p, x + w / 2, y + 152, 52, 62, track="#0E4551", pen=12)
    p.text("62.000 %", x + w / 2, y + 160, 18, WHITE, 0, "middle")
    p.mixed("سعة الخزان 12 500 لتر", x + w / 2, y + 252, 9, "#AFCFD2", "middle")
    ry = y + 288
    for label, value in (("الحجم الكلي", "12 500 L"), ("الحجم الحالي", "7 750 L"),
                         ("الفراغ", "4 750 L"), ("الوزن", "6 550 kg")):
        p.rect(x + 14, ry, w - 28, 38, "#0A3540", rx=10)
        p.ar(label, x + w - 26, ry + 22, 9, "#AFCFD2", "end")
        p.text(value, x + 24, ry + 23, 10, WHITE, 0, "start", "latin")
        ry += 44
    p.rect(x + 14, y + h - 104, (w - 34) / 2, 38, "#0E4551", rx=12)
    p.ar("مشاركة", x + 14 + (w - 34) / 4, y + h - 80, 10, WHITE, "middle")
    p.rect(x + 24 + (w - 34) / 2, y + h - 104, (w - 34) / 2, 38, CYAN, rx=12)
    p.ar("حفظ", x + 24 + (w - 34) * 0.75, y + h - 80, 10, NAVY, "middle")


def screen_chart(p, x, y, w, h):
    p.mixed("التقارير · 8 أسابيع", x + w - 18, y + 86, 9.5, LOW, "end")
    p.rect(x + 14, y + 96, w - 28, 150, "#0A3540", rx=14)
    pts = [0.34, 0.41, 0.38, 0.52, 0.49, 0.63, 0.71, 0.66]
    px, py, pw_, ph_ = x + 34, y + 120, w - 68, 100
    for i in range(4):
        p.rule(px, py + i * ph_ / 3, px + pw_, py + i * ph_ / 3, "#0E4551", 1)
    path = " ".join(f'{"M" if i == 0 else "L"}{px + i * pw_ / 7:.1f},{py + ph_ - v * ph_:.1f}'
                    for i, v in enumerate(pts))
    p.path(path + f" L{px + pw_},{py + ph_} L{px},{py + ph_} Z", fill=CYAN, opacity=0.10)
    p.path(path, stroke=CYAN, sw=2.2)
    ry = y + 262
    for name, pct, state in (("T-01", 62, "ok"), ("T-02", 14, "warn"), ("T-03", 98, "error")):
        p.rect(x + 14, ry, w - 28, 52, "#0A3540", rx=11)
        p.text(name, x + 26, ry + 21, 9.5, WHITE, 0.04)
        p.mixed(f"{pct}.000 %", x + w - 26, ry + 21, 9.5, "#AFCFD2", "end")
        p.rect(x + 26, ry + 32, w - 52, 5, "#0E4551", rx=2.5)
        col = K.STATE[state]
        p.rect(x + 26, ry + 32, (w - 52) * pct / 100, 5, col, rx=2.5)
        ry += 58
    p.rect(x + 14, ry + 6, w - 28, 82, "#0A3540", rx=12)
    p.ar("ملخّص الحالة", x + w - 26, ry + 28, 9, LOW, "end")
    for i, (label, value, col) in enumerate((("سليم", "9", K.STATE["ok"]),
                                            ("قريب من الحد", "2", K.STATE["warn"]),
                                            ("تجاوز", "1", K.STATE["error"]))):
        bx = x + w - 26 - i * 84
        p.text(value, bx, ry + 58, 14, col, 0, "end", "latin")
        p.ar(label, bx, ry + 76, 8, "#AFCFD2", "end")


def U1():
    p = C.Page(1600, 1180, bg=PAPER, margin=56,
               arabic="IBMPlexSansArabic-700.ttf")
    _hdr(p, "U1", "the identity, in use", TEAL)
    pw, ph = 292, 600
    y = 92
    for i, (fn, label) in enumerate(((screen_calc, "الحاسبة · الحالة الأساسية"),
                                     (screen_result, "النتيجة · كل الأرقام"),
                                     (screen_chart, "التقارير · اتجاه وحالات"))):
        x = 56 + i * (pw + 40)
        phone(p, x, y, pw, ph, body=fn)
        p.ar(label, x, y + ph + 24, 10, MID, "start")
    dy = y + ph + 68
    dx, dw, dh = 56, p.w - 112, 330
    p.text("DESKTOP · the same system at 1440, on the 12-column grid", dx, dy - 8, 11, NAVY, 0.14)
    dy += 8
    p.rect(dx, dy, dw, dh, "#04252B", rx=16)
    p.rect(dx, dy, 176, dh, "#03181C", rx=16)
    p.rule(dx + 176, dy, dx + 176, dy + dh, "#0E4551")
    p.svg_block(dx + 20, dy + 18, 26, 26, "0 0 512 512", APP_MARK)
    p.text("GTC", dx + 54, dy + 38, 11, WHITE, 0.14)
    ny = dy + 82
    for i, (name, label) in enumerate((("gauge", "الحاسبة"), ("chart", "التقارير"),
                                       ("history", "السجل"), ("settings", "الإعدادات"))):
        if i == 0:
            p.rect(dx + 10, ny - 15, 156, 32, CYAN, rx=9, opacity=0.16)
        p.svg_block(dx + 22, ny - 9, 18, 18, "0 0 24 24",
                    glyph_body(name, K.ICON["pen"][16], simple=True),
                    color=CYAN if i == 0 else LOW)
        p.ar(label, dx + 160, ny + 5, 10, WHITE if i == 0 else "#AFCFD2", "end")
        ny += 44
    wx, iw = dx + 204, dw - 232
    p.ar("حاسبة الخزانات", dx + dw - 26, dy + 40, 17, WHITE, "end")
    p.text("12 tanks · last sync 09:41", wx, dy + 40, 9.5, LOW, 0.02)
    cw = (iw - 3 * 12) / 4
    for i, (name, value, label) in enumerate((("gauge", "62.000 %", "الامتلاء"),
                                              ("chart", "12 500 L", "السعة"),
                                              ("history", "7 750 L", "الحالي"),
                                              ("settings", "4 750 L", "الفراغ"))):
        cx = wx + i * (cw + 12)
        p.rect(cx, dy + 58, cw, 78, "#0A3540", rx=11)
        p.svg_block(cx + 12, dy + 70, 16, 16, "0 0 24 24",
                    glyph_body(name, K.ICON["pen"][16], simple=True), color=CYAN)
        p.text(value, cx + 12, dy + 112, 13, WHITE, 0, "start", "latin")
        p.ar(label, cx + 12, dy + 128, 9, LOW, "start")
    ttop, th = dy + 152, 162
    p.rect(wx, ttop, iw, th, "#0A3540", rx=11)
    c_name, c_cur, c_pct = wx + 18, wx + iw * 0.40, wx + iw * 0.63
    c_state = wx + iw - 24
    for head, cx, anc in (("الخزان", c_name, "start"), ("الحالي", c_cur, "start"),
                          ("النسبة", c_pct, "start"), ("الحالة", c_state, "end")):
        p.ar(head, cx, ttop + 26, 9, LOW, anc)
    rows = [("T-01", "12 500 L", "7 750 L", "62.000 %", "ok"),
            ("T-02", "8 000 L", "1 120 L", "14.000 %", "warn"),
            ("T-03", "20 000 L", "19 600 L", "98.000 %", "error"),
            ("T-04", "5 000 L", "4 100 L", "82.000 %", "ok")]
    for i, row in enumerate(rows):
        ry = ttop + 52 + i * 28
        p.rule(wx + 12, ry - 14, wx + iw - 12, ry - 14, "#0E4551")
        p.text(row[0], c_name, ry + 3, 9.5, WHITE, 0.02)
        p.text(row[1], c_name + 62, ry + 3, 9.5, "#AFCFD2", 0.01)
        p.text(row[2], c_cur, ry + 3, 9.5, WHITE, 0.01)
        p.text(row[3], c_pct, ry + 3, 9.5, WHITE, 0.01)
        col = K.STATE[row[4]]
        p.rect(c_state - 46, ry - 7, 46, 14, col, rx=7, opacity=0.20)
        p.circle(c_state - 39, ry, 3.6, fill=col)
        p.ar({"ok": "سليم", "warn": "تحذير", "error": "تجاوز"}[row[4]],
             c_state - 8, ry + 3, 8.5, col, "end")
    p.text("tokens only · 8-pt rhythm · radius 11–16 · Manrope 9–17 · IBM Plex Arabic 9–17",
           dx, dy + dh + 26, 9.5, MID, 0.03)
    p.footer("three phone states and one desktop view, drawn from the tokens the app consumes — "
             "not a mock-up with invented values")
    return p


# ══════════════════════════════════════════════════════════════════ A1 · android
def _mask_defs(ids, shape, size=108, r_top=0):
    """clipPath definitions on the 108 dp adaptive canvas."""
    out = []
    for pid, kind in zip(ids, shape):
        if kind == "circle":
            d = "M54,0 A54,54 0 1 1 54,108 A54,54 0 1 1 54,0 Z"
        elif kind == "squircle":
            # Android's squircle: a superellipse approximation, 4-arc rounded square
            d = ("M54,0 C84,0 108,24 108,54 C108,84 84,108 54,108 "
                 "C24,108 0,84 0,54 C0,24 24,0 54,0 Z")
        elif kind == "rounded":
            d = ("M27,0 H81 A27,27 0 0 1 108,27 V81 A27,27 0 0 1 81,108 "
                 "H27 A27,27 0 0 1 0,81 V27 A27,27 0 0 1 27,0 Z")
        else:                      # teardrop / "bottom-right rounded"
            d = ("M0,27 A27,27 0 0 1 27,0 H108 V81 A27,27 0 0 1 81,108 "
                 "H27 A27,27 0 0 1 0,81 Z")
        out.append(f'<clipPath id="{pid}"><path d="{d}"/></clipPath>')
    return "".join(out)


def A1():
    p = C.Page(1520, 762, bg=WHITE, margin=56)
    _hdr(p, "A1", "the adaptive icon, and the four masks that cut it")
    # ── 01 · the canvas, dimensioned
    y = _sec(p, 1, "THE 108 DP CANVAS", "66 dp safe · 72 dp bound", 96)
    k = 2.3
    ox, oy = p.margin, y + 20
    p.rect(ox, oy, 108 * k, 108 * k, DEEP, rx=6)
    p.rect(ox + 18 * k, oy + 18 * k, 72 * k, 72 * k, stroke=COPPER, sw=1.2, dash="6 4")
    p.circle(ox + 54 * k, oy + 54 * k, 33 * k, stroke=MINT, sw=1.2, dash="6 4")
    # the artwork sits in the 108 dp space, so it is drawn at 108 → k
    p.svg_block(ox, oy, 108 * k, 108 * k, "0 0 108 108", _adaptive_body(108, 108))
    p.text("66 dp safe", ox + 54 * k, oy + 108 * k - 12, 9, "#0B5F52", 0.06, "middle")
    p.text("72 dp mask bound", ox + 18 * k, oy + 18 * k - 9, 9, COPPER, 0.06)
    p.text("the artwork is one group on this canvas: scale 0.214286, translate −0.857 dp",
           p.margin, oy + 108 * k + 22, 9.5, MID, 0.02)
    p.text("measured ink inset 20.9 dp — the promise was 18 dp", p.margin,
           oy + 108 * k + 38, 9.5, MID, 0.02)

    # ── 02 · the four masks, each sample a real render
    rx = ox + 108 * k + 84
    y2 = _sec(p, 2, "EVERY MASK CUTS STOCK", "one vector, four launchers · paper = what is cut", 96, x=rx)
    for i, (fn, label) in enumerate((("mask-circle", "circle"), ("mask-squircle", "squircle"),
                                     ("mask-rounded", "rounded"), ("mask-tear", "tear"))):
        cw = 150
        cx = rx + i * (cw + 24)
        cy = y2 + 22
        p.rect(cx, cy, cw, cw, "#E6EBEA", rx=4)
        p.svg_block(cx, cy, cw, cw, "0 0 108 108", _adaptive_body(108, 108, mask=label))
        p.text(label, cx, cy + cw + 18, 9, MID, 0.06)
        p.text(f"{18 * cw / 108:.0f} px of air", cx, cy + cw + 32, 8.5, "#12604F", 0.02)

    # ── 03 · monochrome, notification, densities
    y3 = _sec(p, 3, "ONE COLOUR, AND THE SMALL SIZES",
              "the launcher may tint it; the surface still reads", y2 + 340)
    def at(x, y, px, body):
        p.parts.append(f'<g transform="translate({x:.2f},{y:.2f}) scale({px / 108:.6f})">'
                       f'{body}</g>')

    cells = [(p.margin, DEEP, WHITE, True, True, "monochrome on petrol"),
             (p.margin + 214, "#E3ECEB", INK, True, True, "monochrome on light"),
             (p.margin + 428, DEEP, WHITE, True, False, "notification 24 dp"),
             (p.margin + 606, "#E3ECEB", INK, True, False, "…and on light")]
    for x, bg, fg, mono, scale, label in cells:
        w = 190 if scale else 164
        p.rect(x, y3 + 14, w, 118, bg, rx=12)
        size = 96 if scale else 56
        at(x + (w - size) / 2, y3 + 14 + (118 - size) / 2, size,
           _adaptive_body(108, 108, mono=True, fg=fg, scale=scale, ground=False))
        p.text(label, x + 2, y3 + 150, 8.5, MID, 0.02)

    # densities, each at its real size, bottom-aligned
    dx = p.margin + 800
    x = dx
    for dens, px in (("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)):
        at(x, y3 + 14 + (150 - px), px, _adaptive_body(108, 108, scale=px >= 64))
        p.text(dens, x, y3 + 182, 8, MID, 0.02)
        p.text(f"{px} px", x, y3 + 194, 8, MID, 0.04, "start", "latin")
        x += px + 18
    p.text("a 6-unit tick is 1.29 dp on this canvas: 0.57 px at mdpi, 0.86 at hdpi, 1.14 at xhdpi",
           dx, y3 + 216, 8.5, MID, 0.02)
    p.text("so the scale returns at 96 px — the first density on which a tick is a pixel",
           dx, y3 + 230, 8.5, MID, 0.02)

    p.footer("one vector · four masks · five densities · two monochrome cuts — and the scale only "
             "where it can be seen")
    return p


def _adaptive_body(size=108, out=108, mask=None, scale=False, mono=False, fg=None,
                   ground=True):
    """The mark in Android's own 108 dp space — the text of the shipped vector, verbatim."""
    k = (108 - 2 * 18) / (M.INK_R - M.INK_L)
    tx = 54 - ((M.INK_L + M.INK_R) / 2) * k
    ty = 54 - (M.INK_T + M.CAP / 2) * k
    ink = fg or "#FFFFFF"
    liquid = ink if mono else MINT
    body = (f'<g transform="translate({tx:.4f},{ty:.4f}) scale({k:.6f})">'
            f'<path d="{M.PATHS["ring"]}" fill="none" stroke="{ink}" stroke-width="{M.T}" '
            f'stroke-linecap="round"/><path d="{M.PATHS["liquid"]}" fill="{liquid}"/>'
            f'<path d="{M.PATHS["bar"]}" fill="{ink}"/>'
            + (f'<path d="{M.PATHS["scale"]}" stroke="{ink}" stroke-width="6" '
               f'stroke-linecap="round"/>' if scale else '') + '</g>')
    if not ground:
        return body
    if mask == "circle":
        clip = "M54,0 A54,54 0 1 1 54,108 A54,54 0 1 1 54,0 Z"
    elif mask == "squircle":
        clip = ("M54,0 C84,0 108,24 108,54 C108,84 84,108 54,108 "
                "C24,108 0,84 0,54 C0,24 24,0 54,0 Z")
    elif mask == "rounded":
        clip = ("M27,0 H81 A27,27 0 0 1 108,27 V81 A27,27 0 0 1 81,108 "
                "H27 A27,27 0 0 1 0,81 V27 A27,27 0 0 1 27,0 Z")
    elif mask == "tear":
        clip = "M0,27 A27,27 0 0 1 27,0 H108 V81 A27,27 0 0 1 81,108 H27 A27,27 0 0 1 0,81 Z"
    else:
        clip = None
    if clip:
        return (f'<clipPath id="a1clip"><path d="{clip}"/></clipPath>'
                f'<g clip-path="url(#a1clip)"><rect width="108" height="108" fill="{DEEP}"/>'
                f'{body}</g>')
    return f'<rect width="108" height="108" fill="{DEEP}"/>{body}'


# ══════════════════════════════════════════════════════════════════ M1 · motion
def M1():
    p = C.Page(1520, 840, bg="#03181C", dark=True, margin=56,
               arabic="IBMPlexSansArabic-700.ttf")
    _hdr(p, "M1", "the pour, as a curve you can compute")
    x0 = p.margin
    y = _sec(p, 1, "FILLING BY VOLUME, NOT BY HEIGHT",
             "a linear fill in volume makes the surface accelerate", 96, dark=True)
    # the height curve: h(t) = chord(100·t) — the inverse of the area function
    px, py, pw, ph = x0 + 40, y + 60, 420, 240
    for i in range(5):
        p.rule(px, py + i * ph / 4, px + pw, py + i * ph / 4, "#12414C", 1)
    pts = []
    for i in range(101):
        t = i / 100
        h = M.chord(t * 100) / (2 * M.RI)    # 0 … 1 of the full diameter
        pts.append((px + t * pw, py + ph - h * ph))
    p.path("M" + " L".join(f"{a:.1f},{b:.1f}" for a, b in pts), stroke=MINT, sw=2.4)
    # the "obvious but wrong" linear height
    p.rule(px, py + ph, px + pw, py, COPPER, 1.2, "7 5")
    p.text("surface height ↑", px - 10, py - 10, 8.5, "#7EA6AB", 0.06)
    p.text("the solved area function, sampled every 1 %", px + pw - 260, py + ph - 26, 9, MINT, 0.02)
    p.text("the naive 'linear height' — off by up to 5.8 points of area",
           px, py + ph + 44, 9, COPPER, 0.02)
    p.text("volume → 0 … 100 %", px + 8, py + ph + 22, 8.5, "#7EA6AB", 0.06)
    p.text("640 ms at the pour easing", px + pw, py + ph + 22, 8.5, "#7EA6AB", 0.06, "end")
    p.text("the curve is the mark's own geometry, sampled", px, py + ph + 60, 9, "#AFCFD2", 0.02)

    # ── the strip: four moments of the pour, each a real gauge at that volume
    y2 = _sec(p, 2, "FOUR MOMENTS", "each gauge is the solved geometry at that volume",
              py + ph + 96, dark=True, x=x0)
    for i, t in enumerate((0.0, 0.25, 0.5, 1.0)):
        cx = x0 + 90 + i * 210
        conf, w = tank_gauge_dark(p, cx, y2 + 90, 68, t * 100)
        p.text(f"{t * 100:.0f} % volume", cx, y2 + 186, 10.5, WHITE, 0.02, "middle")
        p.text(f"surface at {M.chord(t * 100) / (2 * M.RI) * 100:.0f} % of the height",
               cx, y2 + 202, 8.5, "#7EA6AB", 0.02, "middle")

    # ── the tokens
    rx = x0 + 900
    y3 = _sec(p, 3, "TOKENS", "durations and easings, from tokens.json", 96, dark=True, x=rx)
    for i, (name, ms, ease) in enumerate((("fast", 120, "cubic-bezier(.2,.7,.3,1)"),
                                          ("base", 220, "cubic-bezier(.2,.7,.3,1)"),
                                          ("slow", 400, "cubic-bezier(.16,.84,.24,1)"),
                                          ("pour", 640, "cubic-bezier(.22,.9,.16,1)"))):
        yy = y3 + 24 + i * 40
        p.text(name, rx, yy, 10, WHITE, 0.06, "start", "latin")
        p.text(f"{ms} ms", rx + 76, yy, 10, MINT, 0.02, "start", "latin")
        p.rect(rx + 150, yy - 3, ms / 640 * 240, 4, MINT, rx=2, opacity=0.35 + i * 0.16)
        p.text(ease, rx + 404, yy, 8.5, "#7EA6AB", 0.02, "start", "latin")
    p.text("the gauge may animate its level; it never animates its ring, its pen or its scale.",
           rx, y3 + 200, 9.5, "#AFCFD2", 0.02)
    p.text("a mark that moves its own structure stops being measurable.", rx, y3 + 216, 9.5,
           "#AFCFD2", 0.02)
    p.footer("one motion, derived from the mark: volume rises linearly, so the surface follows the "
             "area function — the animation is the geometry", accent=LOW)
    return p


def tank_gauge_dark(p, cx, cy, r, pct):
    """The gauge, drawn on the dark ground: ring in the surface line, liquid in mint."""
    pen = r * 0.16
    ri = r - pen / 2
    p.circle(cx, cy, ri, stroke="#175562", sw=pen)
    if pct >= 100:
        p.circle(cx, cy, ri, fill=MINT)
        return None, 0
    if pct <= 0:
        return None, 0
    h = M.chord(pct, ri)
    y = cy + ri - h
    half = math.sqrt(max(0.0, ri * ri - (y - cy) ** 2))
    a0 = math.atan2(y - cy, -half)
    a1 = math.atan2(y - cy, half)
    sweep = (a1 - a0) % (2 * math.pi)
    if math.sin(a0 + sweep / 2) < 1 - 1e-9:
        sweep = -((a0 - a1) % (2 * math.pi))
    steps = 128
    pts = [(cx + ri * math.cos(a0 + sweep * i / steps), cy + ri * math.sin(a0 + sweep * i / steps))
           for i in range(steps + 1)]
    p.path("M" + " L".join(f"{x:.2f},{yy:.2f}" for x, yy in pts) + " Z", fill=MINT)
    return None, h


# ══════════════════════════════════════════════════════════════════ K1 · components
def K1():
    """The component kit — and the gauge component, which is the mark with a value."""
    p = C.Page(1520, 990, bg=PAPER, margin=56,
               arabic="IBMPlexSansArabic-700.ttf")
    _hdr(p, "K1", "the components, and the gauge that is the mark with a value", TEAL)

    AP, LN = "#0A3540", "#175562"
    ONM, ONL = "#AFCFD2", "#7EA6AB"

    # ── 01 · buttons: 3 variants × 5 states, and one real focus ring
    y = _sec(p, 1, "BUTTONS", "radius 8 · the 8-pt rhythm · one primary per view", 96)
    by = y + 22
    for row, name in enumerate(("primary", "secondary", "ghost")):
        yy = by + row * 46
        p.text(name, p.margin, yy + 16, 9, ONL, 0.10, "start", "latin")
        for col, state in enumerate(("rest", "hover", "press", "focus", "disabled")):
            x, wdt = p.margin + 96 + col * 132, 112
            fill = stroke = None
            if name == "primary":
                fill = {"rest": CYAN, "hover": "#5CEAD0", "press": "#1DBFA2",
                        "disabled": "#C9D8D6"}.get(state, CYAN)
                fg = "#03181C" if state != "disabled" else ONL
            elif name == "secondary":
                stroke = {"rest": CYAN, "hover": "#5CEAD0", "press": "#1DBFA2",
                          "disabled": "#0E4551"}.get(state, CYAN)
                fill = None
                fg = {"rest": CYAN, "hover": "#1DBFA2", "press": "#13836F",
                      "disabled": ONL}.get(state, CYAN)
            else:
                stroke = "#5CEAD0" if state == "hover" else None
                fg = {"rest": ONM, "hover": CYAN, "press": "#5CEAD0",
                      "disabled": ONL}.get(state, ONM)
            p.rect(x, yy, wdt, 38, fill, rx=8, stroke=stroke, sw=1.5)
            if name == "secondary" and state == "hover":
                p.rect(x, yy, wdt, 38, CYAN, rx=8, opacity=0.10)
            if state == "focus":
                p.rect(x - 4, yy - 4, wdt + 8, 46, None, rx=11, stroke=MINT, sw=1.5, dash="3 3")
            p.ar("حساب", x + wdt / 2, yy + 25, 12, fg, "middle")
    p.text("height 38 · pad 16 · radius 8 · label 12 · focus = 1.5 dashed mint, 4 px outside the box",
           p.margin, by + 3 * 46 + 16, 9.5, MID, 0.02)

    # ── 02 · the gauge, computed
    gx = p.margin + 764
    y2 = _sec(p, 2, "THE GAUGE IS THE MARK WITH A VALUE", "solved by area, not by height", 96,
              x=gx)
    for i, pct in enumerate((0, 25, 50, 62, 100)):
        cx = gx + 52 + i * 112
        tank_gauge_dark(p, cx, y2 + 76, 40, pct)
        p.text(f"{pct}", cx, y2 + 138, 9.5, NAVY, 0.04, "middle", "latin")
        p.text(f"{M.chord(pct) / (2 * M.RI) * 100:.1f}", cx, y2 + 152, 8, MID, 0.02,
               "middle", "latin")
    p.text("first line: volume %   ·   second line: the surface height % it solves to",
           gx, y2 + 174, 8.5, ONM, 0.02)
    p.text("ring 40 · pen 6.4 = 16 % of the radius — the mark's own ratio, at component size",
           gx, y2 + 196, 9, MID, 0.02)
    p.text("62 % fills 62.000 % of the capacity: the same bisection that places the mark's bar",
           gx, y2 + 212, 9, MID, 0.02)

    # ── 03 · fields, chips, toggle, slider, badges
    y3 = _sec(p, 3, "FIELDS, CHIPS, STATE", "every control is a token, not a picture",
              by + 3 * 46 + 40, x=p.margin)
    fy = y3 + 10
    fx = p.margin
    p.text("FIELD · rest", fx, fy, 8.5, ONL, 0.10, "start", "latin")
    p.rect(fx, fy + 8, 250, 40, WHITE, rx=8, stroke="#CFDDDB", sw=1)
    p.ar("المقاس بالسنتيمتر", fx + 14, fy + 36, 11.5, "#8FA3A2")
    p.text("FIELD · focus", fx + 286, fy, 8.5, ONL, 0.10, "start", "latin")
    p.rect(fx + 286, fy + 8, 250, 40, WHITE, rx=8, stroke=MINT, sw=2)
    p.mixed("سعة 12 500 لتر", fx + 300, fy + 36, 11.5, "#03181C")
    p.text("FIELD · error", fx + 572, fy, 8.5, ONL, 0.10, "start", "latin")
    p.rect(fx + 572, fy + 8, 250, 40, WHITE, rx=8, stroke=K.STATE["error"], sw=2)
    p.text("0", fx + 586, fy + 36, 11.5, "#03181C", 0.02, "start", "latin")
    p.ar("القيمة يجب أن تكون أكبر من صفر", fx + 586, fy + 64, 9, K.STATE["error"], "start")

    cy2 = fy + 96
    p.text("CHIPS", fx, cy2, 8.5, ONL, 0.10, "start", "latin")
    for i, (label, on) in enumerate((("أفقي", False), ("رأسي", True), ("بيضاوي", False))):
        cxx = fx + i * 84
        p.rect(cxx, cy2 + 8, 74, 30, CYAN if on else WHITE, rx=15,
               stroke=None if on else "#CFDDDB", sw=1)
        p.ar(label, cxx + 37, cy2 + 28, 10.5, "#03181C" if on else MID, "middle")
    p.text("TOGGLE", fx + 290, cy2, 8.5, ONL, 0.10, "start", "latin")
    for i, on in enumerate((False, True)):
        tx = fx + 290 + i * 62
        p.rect(tx, cy2 + 10, 48, 26, CYAN if on else "#CFDDDB", rx=13)
        p.circle(tx + (34 if on else 14), cy2 + 23, 10, fill=WHITE)
    p.text("SLIDER · 62 %", fx + 430, cy2, 8.5, ONL, 0.10, "start", "latin")
    sx, sw2 = fx + 430, 210
    p.rect(sx, cy2 + 20, sw2, 4, "#CFDDDB", rx=2)
    p.rect(sx, cy2 + 20, sw2 * 0.62, 4, CYAN, rx=2)
    p.circle(sx + sw2 * 0.62, cy2 + 22, 9, fill=WHITE, stroke=CYAN, sw=2)
    p.text("STATE BADGES", fx + 680, cy2, 8.5, ONL, 0.10, "start", "latin")
    for i, (key, label) in enumerate((("ok", "سليم"), ("warn", "تحذير"), ("error", "تجاوز"))):
        bxx = fx + 680 + i * 84
        col = K.STATE[key]
        p.rect(bxx, cy2 + 8, 76, 24, col, rx=12, opacity=0.18)
        p.circle(bxx + 12, cy2 + 20, 3.4, fill=col)
        p.ar(label, bxx + 66, cy2 + 23, 9.5, col, "end")

    # ── 04 · card + table row, on the 8-pt rhythm
    pX = _sec(p, 4, "CARD AND ROW", "pad 16 · gap 12 · radius 16 · the 8-pt rhythm",
              cy2 + 74)
    ky = pX + 14
    p.rect(p.margin, ky, 420, 156, AP, rx=16)
    p.svg_block(p.margin + 18, ky + 18, 22, 22, "0 0 24 24",
                glyph_body("tank", K.ICON["pen"][24]), color=CYAN)
    p.mixed("الخزان T-01", p.margin + 396, ky + 36, 12.5, WHITE, "end")
    p.text("12 500 L", p.margin + 18, ky + 74, 22, WHITE, 0.0, "start", "latin")
    p.mixed("الحالي 7 750 لتر", p.margin + 18, ky + 98, 10, ONM, "start")
    p.rect(p.margin + 18, ky + 112, 384, 4, LN, rx=2)
    p.rect(p.margin + 18, ky + 112, 384 * 0.62, 4, CYAN, rx=2)
    p.text("62.000 %", p.margin + 396, ky + 140, 11, CYAN, 0.0, "end", "latin")
    p.text("pad 16 · radius 16 · title 12.5 · number 22 · bar 4 · gap 12",
           p.margin, ky + 176, 9, MID, 0.02)

    tw, tx = 640, p.margin + 470
    p.rect(tx, ky, tw, 156, WHITE, rx=16, stroke="#CFDDDB", sw=1)
    for head, cx2, anc in (("الخزان", tx + 20, "start"), ("السعة", tx + 150, "start"),
                           ("النسبة", tx + 290, "start"), ("الحالة", tx + tw - 20, "end")):
        p.ar(head, cx2, ky + 26, 9, ONL, anc)
    for i, (nm, cap, pct, st) in enumerate((("T-01", "12 500 L", "62.000 %", "ok"),
                                            ("T-02", "8 000 L", "14.000 %", "warn"),
                                            ("T-03", "20 000 L", "98.000 %", "error"))):
        ry = ky + 56 + i * 32
        p.rule(tx + 12, ry - 16, tx + tw - 12, ry - 16, "#E5EEEC", 1)
        p.text(nm, tx + 20, ry + 4, 10, "#03181C", 0.02, "start", "latin")
        p.text(cap, tx + 150, ry + 4, 10, MID, 0.01, "start", "latin")
        p.text(pct, tx + 290, ry + 4, 10, "#03181C", 0.01, "start", "latin")
        col = K.STATE[st]
        p.circle(tx + tw - 62, ry + 1, 3.4, fill=col)
        p.ar({"ok": "سليم", "warn": "تحذير", "error": "تجاوز"}[st], tx + tw - 20, ry + 4, 9.5,
             col, "end")
    p.text("row 32 · hairline 1 · state = a dot and a word, never colour alone",
           tx, ky + 176, 9, MID, 0.02)

    # ── 05 · the rules the kit enforces
    y5 = _sec(p, 5, "WHAT THE KIT DOES NOT DO", "each line is a constraint in the build",
              pX + 236)
    for i, line in enumerate((
            "one primary button per view — the second accent is a link, not a button",
            "state is never colour alone: every badge carries a word",
            "the gauge solves its surface by area; a linear fill is not the same component",
            "focus is visible on every ground: 1.5 mint at 4 px, on light and dark alike",
            "radius comes from three steps (8 · 12 · 16) — an arbitrary radius is a tell")):
        p.text("·  " + line, p.margin, y5 + 20 + i * 20, 9.5, MID, 0.02)

    p.footer("sixteen glyphs, one gauge, five controls — every one drawn from tokens, and the "
             "gauge is the mark itself carrying a number")
    return p


PLATES = [("L1-logotype-construction", L1),
          ("L2-lockup-anatomy", L2),
          ("C1-colour-system", C1),
          ("T1-type-system", T1),
          ("I1-icon-system", I1),
          ("D1-data-visualisation", D1),
          ("U1-product-ui", U1),
          ("A1-android-icon", A1),
          ("M1-motion", M1),
          ("K1-component-kit", K1)]


def build(out, width=1900):
    out = pathlib.Path(out)
    out.mkdir(parents=True, exist_ok=True)
    made, problems = [], []
    for name, fn in PLATES:
        page = fn()
        probs = page.check(name, quiet=True)
        problems += [f"{name}: {x}" for x in probs]
        if probs:
            continue
        made.append(page.finish(out / f"{name}.svg", name, width=width))
    return made, problems


if __name__ == "__main__":
    target = sys.argv[1] if len(sys.argv) > 1 else str(DEFAULT_ROOT)
    files, probs = build(target)
    print(f"{len(files)} plates → {target}")
    from PIL import Image
    for f in files:
        print("  ", f.name, Image.open(f).size)
    if probs:
        print("PROBLEMS:")
        for x in probs:
            print("  ", x)
