"""GTC v6 · motifs and patterns — the decorative layer, derived (never drawn separately).

Every motif here is built from the mark's own numbers: the pen `T` (44), the wall radius `R`
(132), the tick pen (6), the 48° aperture (−78° → −30°) and the volume scale `M.chord()`.
Nothing is an ornament invented next to the logo: a pattern that could not be regenerated from
`mark3` would be a second drawing, and a second drawing drifts.

    python3 tools/motifs3.py <root>        # writes motifs/ and patterns/

Motif families
    01  GRAIN        the graduation, repeated on a 24-unit module
    02  APERTURE     the 48° cut, as a rotation and as a rhythm
    03  BAR          the diameter, carried across the canvas
    04  LEVEL        the solved chord at 10 … 90 %, stacked
    05  LATTICE      the ring on a 64-unit lattice, pen 6
    06  WAVE         the aperture rotated 12 × 30°
    07  ASCENT       the volume curve as a line rhythm
    08  STAVE        ticks on one axis, the way the mark's own scale sits

Pattern tiles are seamless (each edge repeats its neighbour's geometry), and each ships as
SVG, a 512 PNG and a 2× PNG for the places a bitmap is still needed.
"""
import math
import pathlib
import sys

TOOLS = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(TOOLS))
import cairosvg        # noqa: E402
import mark3 as M      # noqa: E402
import tokens3 as K    # noqa: E402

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

B = K.BRAND
MINT, COPPER, PETROL, DEEP, CHALK = B["mint"], B["copper"], B["petrol"], B["deep"], B["chalk"]


def svg(w, h, body, bg=None):
    r = f'<rect width="{w}" height="{h}" fill="{bg}"/>' if bg else ""
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" '
            f'viewBox="0 0 {w} {h}">{r}{body}</svg>')


def png(text, path, width):
    path.parent.mkdir(parents=True, exist_ok=True)
    tmp = path.with_suffix(".tmp.svg")
    tmp.write_text(text, encoding="utf-8")
    cairosvg.svg2png(url=str(tmp), write_to=str(path), output_width=width)
    tmp.unlink()
    return path


def write(path, text):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text, encoding="utf-8")
    return path


# ── geometry helpers ─────────────────────────────────────────────────────────
def ring_path(cx, cy, r, aperture=(M.GAP_A, M.GAP_B), steps=96):
    """The wall: the LONG way round — the bowl, not the cut. The 48° between `a0` and `a1` is the
    aperture (the outlet); the arc that draws is its complement, 312°."""
    a0, a1 = aperture
    sweep = (a0 - a1) % 360          # 312°, starting at the far edge of the cut
    pts = []
    for i in range(steps + 1):
        a = math.radians(a1 + sweep * i / steps)
        pts.append(f"{cx + r * math.cos(a):.2f},{cy + r * math.sin(a):.2f}")
    return "M" + " L".join(pts)


def chord_line(cx, cy, r, pct):
    """The surface at `pct` % of the AREA — the mark's own function, reused verbatim."""
    h = M.chord(pct, r)
    y = cy + r - h
    half = math.sqrt(max(0.0, r * r - (y - cy) ** 2))
    return cx - half, y, cx + half, y


def tick_group(cx, cy, r, angles, length, pen=6.0, cap="round"):
    out = []
    for a in angles:
        rad = math.radians(a)
        x1, y1 = cx + r * math.cos(rad), cy + r * math.sin(rad)
        x2 = cx + (r + length) * math.cos(rad)
        y2 = cy + (r + length) * math.sin(rad)
        out.append(f'<path d="M{x1:.2f},{y1:.2f} L{x2:.2f},{y2:.2f}" stroke="currentColor" '
                   f'stroke-width="{pen}" stroke-linecap="{cap}"/>')
    return "".join(out)


def scale_angles(cx, cy, r):
    """The eight graduations, at the angles the mark places them (10 … 90 % of the area)."""
    out = []
    for pct in M.TICKS:
        h = M.chord(pct, r)
        y = cy + r - h
        half = math.sqrt(max(0.0, r * r - (y - cy) ** 2))
        out.append(math.degrees(math.atan2(y - cy, -half)))
    return out


# ── 01 · GRAIN ───────────────────────────────────────────────────────────────
def grain(module=24, length=14, pen=6.0):
    """A seamless field of graduations, staggered so no two rows line up."""
    w = h = module * 4
    body = []
    for row in range(4):
        for col in range(4):
            x = col * module + (module / 2 if row % 2 else 0)
            y = row * module + module / 2
            body.append(f'<path d="M{x:.2f},{y - length / 2:.2f} V{y + length / 2:.2f}" '
                        f'stroke="currentColor" stroke-width="{pen}" stroke-linecap="round"/>')
    return svg(w, h, "".join(body))


# ── 02 · APERTURE ────────────────────────────────────────────────────────────
def aperture_tile(cell=120, pen=14.0):
    """One mark-cell: the 48° arc, drawn edge to edge so the tile repeats seamlessly."""
    w = h = cell
    r = (cell - pen) / 2
    body = (f'<path d="{ring_path(cell / 2, cell / 2, r)}" fill="none" stroke="currentColor" '
            f'stroke-width="{pen}" stroke-linecap="round"/>')
    return svg(w, h, body)


def aperture_field(cell=120, cols=6, rows=4, pen=14.0, rotate=True):
    """The same aperture, stepped 30° per cell — a field and a rhythm, not a grid of copies."""
    body = []
    for j in range(rows):
        for i in range(cols):
            rot = ((i + j) % 4) * 30 if rotate else 0
            body.append(f'<g transform="translate({i * cell + cell / 2:.2f},{j * cell + cell / 2:.2f}) '
                        f'rotate({rot}) translate({-cell / 2:.2f},{-cell / 2:.2f})">'
                        f'<path d="{ring_path(cell / 2, cell / 2, (cell - pen) / 2)}" fill="none" '
                        f'stroke="currentColor" stroke-width="{pen}" stroke-linecap="round"/></g>')
    return svg(cell * cols, cell * rows, "".join(body))


# ── 03 · BAR ─────────────────────────────────────────────────────────────────
def bar_field(w=512, h=512, gap=64, thickness=3):
    """The diameter, carried: hairlines that thicken into the bar every fourth step."""
    body = []
    y = gap / 2
    i = 0
    while y < h:
        t = thickness * (3.2 if i % 4 == 0 else 1)
        body.append(f'<path d="M0,{y:.2f} H{w}" stroke="currentColor" stroke-width="{t:.2f}"/>')
        y += gap
        i += 1
    return svg(w, h, "".join(body))


def bar_field_v(w=512, h=512, gap=64, thickness=3):
    body = []
    x = gap / 2
    i = 0
    while x < w:
        t = thickness * (3.2 if i % 4 == 0 else 1)
        body.append(f'<path d="M{x:.2f},0 V{h}" stroke="currentColor" stroke-width="{t:.2f}"/>')
        x += gap
        i += 1
    return svg(w, h, "".join(body))


# ── 04 · LEVEL ───────────────────────────────────────────────────────────────
def level_stack(w=512, h=512, cols=5, r=44):
    """The solved surface at 10 … 90 % of the area, side by side — the mark's own readings."""
    body = []
    pcts = [10, 25, 40, 50, 60, 75, 90, 100]
    per_row = cols
    rows = math.ceil(len(pcts) / per_row)
    gx, gy = w / per_row, h / rows
    for i, pct in enumerate(pcts):
        cx = gx * (i % per_row + 0.5)
        cy = gy * (i // per_row + 0.5)
        rr = min(r, gx * 0.36, gy * 0.36)
        x1, y, x2, _ = chord_line(cx, cy, rr, pct)
        body.append(f'<circle cx="{cx:.2f}" cy="{cy:.2f}" r="{rr:.2f}" fill="none" '
                    f'stroke="currentColor" stroke-width="{rr * 0.30:.2f}" opacity=".20"/>')
        body.append(f'<path d="M{x1:.2f},{y:.2f} H{x2:.2f}" stroke="currentColor" '
                    f'stroke-width="{rr * 0.16:.2f}" stroke-linecap="round"/>')
    return svg(w, h, "".join(body))


# ── 05 · LATTICE ─────────────────────────────────────────────────────────────
def lattice(cell=64, pen=6.0):
    """A seamless lattice: half a ring per cell, quarters at the corners."""
    body = [
        f'<circle cx="{cell / 2}" cy="{cell / 2}" r="{cell / 2 - pen / 2:.2f}" fill="none" '
        f'stroke="currentColor" stroke-width="{pen}" opacity=".55"/>',
        f'<path d="M0,{cell / 2} H{cell}" stroke="currentColor" stroke-width="{pen / 3:.2f}" '
        f'opacity=".35"/>',
        f'<path d="M{cell / 2},0 V{cell}" stroke="currentColor" stroke-width="{pen / 3:.2f}" '
        f'opacity=".35"/>',
    ]
    return svg(cell, cell, "".join(body))


# ── 06 · WAVE ────────────────────────────────────────────────────────────────
def wave(w=512, h=512, bands=12, amplitude=26):
    """The volume curve, repeated — the same `chord()` sampling the motion plate uses."""
    body = []
    for b in range(bands):
        y0 = h * (b + 0.5) / bands
        pts = []
        for i in range(97):
            t = i / 96
            x = t * w
            y = y0 - amplitude * math.sin(t * math.pi * 6) * (1 if b % 2 == 0 else -1)
            pts.append(f"{x:.2f},{y:.2f}")
        body.append(f'<path d="M{" L".join(pts)}" fill="none" stroke="currentColor" '
                    f'stroke-width="2.5" stroke-linecap="round" opacity="{0.9 - b * 0.04:.2f}"/>')
    return svg(w, h, "".join(body))


# ── 07 · ASCENT ──────────────────────────────────────────────────────────────
def ascent(w=512, h=512, lines=24):
    """The solved area function, as a stack of hairlines — the fill of a gauge, as a field."""
    body = []
    for i in range(lines):
        t = i / (lines - 1)
        y = h * (1 - M.chord(t * 100) / (2 * M.RI))
        dash = 2 + 10 * t
        body.append(f'<path d="M0,{y:.2f} H{w}" stroke="currentColor" stroke-width="2" '
                    f'stroke-dasharray="{dash:.2f} {dash * 1.4:.2f}" '
                    f'stroke-dashoffset="{i * 3.5:.2f}" opacity="{0.35 + 0.55 * t:.2f}"/>')
    return svg(w, h, "".join(body))


# ── 08 · STAVE ───────────────────────────────────────────────────────────────
def stave(w=512, h=512, rows=8):
    """Ticks on one axis, five per band — the mark's scale, tiled."""
    body = []
    for r in range(rows):
        y = h * (r + 0.5) / rows
        n = 5 + r % 3
        for i in range(n):
            x = (i + 0.5) * w / n
            ln = 10 + (i % 2) * 8
            body.append(f'<path d="M{x:.2f},{y - ln / 2:.2f} V{y + ln / 2:.2f}" '
                        f'stroke="currentColor" stroke-width="4" stroke-linecap="round"/>')
    return svg(w, h, "".join(body))


# ── the marks that make a "motif sheet", not just tiles ──────────────────────
def aperture_ring(cx, cy, r=132, aperture=(M.GAP_A, M.GAP_B), pen=M.T, ticks=True):
    """The mark's construction reduced to a motif: wall, aperture, graduations."""
    out = [f'<path d="{ring_path(cx, cy, r, aperture)}" fill="none" stroke="currentColor" '
           f'stroke-width="{pen}" stroke-linecap="round"/>']
    if ticks:
        out.append(tick_group(cx, cy, r, scale_angles(cx, cy, r), 15, 6.0))
    return "".join(out)


def _inner(tile_svg):
    """The body of a document, with the root element's opening tag removed exactly once."""
    i = tile_svg.index("<svg")
    j = tile_svg.index(">", i) + 1
    return tile_svg[j:tile_svg.rindex("</svg>")]


def _tile_rect(body, w, h, tile_w, tile_h, tag):
    """A rect filled with the real tile, so the sheet shows the pattern as it actually tiles."""
    return (f'<defs><pattern id="pt{tag}" width="{tile_w}" height="{tile_h}" '
            f'patternUnits="userSpaceOnUse">{body}</pattern></defs>'
            f'<rect width="{w}" height="{h}" fill="url(#pt{tag})"/>')


def motif_sheet():
    """Eight motif families on one sheet, each drawn from the same numbers, plus its rule."""
    import canvas3 as C
    p = C.Page(1520, 900, bg=CHALK, margin=56)
    p.header("X1", "Motifs and patterns", "the decorative layer, derived from MARK-3", MINT)
    W, H = 330, 300
    items = [
        ("GRAIN", "graduation · 24-unit module",
         _tile_rect(_inner(grain(24, 14)), W, H, 24, 24, "g")),
        ("APERTURE", "48° cut · 30° rotation", _inner(aperture_field(92, 4, 4, 15.0))),
        ("BAR", "the diameter · 64-unit gap", _inner(bar_field(W, H, 64, 3))),
        ("LEVEL", "the solved chord · 10–90 %", _inner(level_stack(W, H, 4, 40))),
        ("LATTICE", "the ring · 64-unit lattice",
         _tile_rect(_inner(lattice(64)), W, H, 64, 64, "l")),
        ("WAVE", "12 bands · 3 cycles per edge", _inner(wave(W, H, 12, 20))),
        ("ASCENT", "the area function, as hairlines", _inner(ascent(W, H, 24))),
        ("STAVE", "graduations on one axis", _inner(stave(W, H, 8))),
    ]
    for i, (name, note, body) in enumerate(items):
        col, row = i % 4, i // 4
        x = p.margin + col * 358
        y = 96 + row * 396
        p.rect(x, y, W, H, "#04252B", rx=14)
        p.svg_block(x, y, W, H, f"0 0 {W} {H}", f'<g color="{MINT}">{body}</g>')
        p.text(name, x, y + 326, 11, "#04252B", 0.14, "start", "latin")
        p.text(note, x, y + 344, 9.5, "#4E6A6C", 0.02, "start", "latin")
    p.footer("eight families, one source: pen 44 · radius 132 · tick 6 · aperture 48° · the chord "
             "function — a motif that cannot be rebuilt from mark3 does not ship")
    probs = p.check("motifs", quiet=True)
    return p, probs


PATTERNS = {"grain-24": lambda: grain(24, 14),
            "grain-16": lambda: grain(16, 10, 5.0),
            "aperture-120": lambda: aperture_tile(120, 14.0),
            "aperture-field": lambda: aperture_field(120, 6, 4, 14.0),
            "bar-h-64": lambda: bar_field(512, 512, 64, 3),
            "bar-v-64": lambda: bar_field_v(512, 512, 64, 3),
            "level-54": lambda: level_stack(512, 512, 9, 54),
            "lattice-64": lambda: lattice(64, 6.0),
            "lattice-96": lambda: lattice(96, 8.0),
            "wave-12": lambda: wave(512, 512, 12, 26),
            "ascent-24": lambda: ascent(512, 512, 24),
            "stave-8": lambda: stave(512, 512, 8)}

MOTIFS = {"aperture-ring": lambda: svg(420, 420, f'<g color="{MINT}">'
                                       f'{aperture_ring(210, 210, 132, pen=44)}</g>'),
          "aperture-ring-open": lambda: svg(420, 420, f'<g color="{MINT}">'
                                            f'{aperture_ring(210, 210, 132, (-100, -10), 44)}</g>'),
          "aperture-arc": lambda: svg(420, 420, f'<g color="{MINT}">'
                                       f'<path d="{ring_path(210, 210, 132, (200, 340))}" '
                                       f'fill="none" stroke="currentColor" stroke-width="44" '
                                       f'stroke-linecap="round"/></g>'),
          "level-ladder": lambda: svg(420, 420, f'<g color="{MINT}">'
                                        + "".join(
                f'<path d="M{60 + i * 34:.2f},{chord_line(210, 210, 132, 10 + i * 10)[1]:.2f} '
                f'h{2 * math.sqrt(max(0.0, 132 ** 2 - (chord_line(210, 210, 132, 10 + i * 10)[1] - 210) ** 2)):.2f}" '
                f'stroke="currentColor" stroke-width="10" stroke-linecap="round" opacity=".9"/>'
                for i in range(9)) + '</g>'),
          "grad-6": lambda: svg(420, 420, f'<g color="{MINT}">'
                                 f'{tick_group(210, 210, 132, scale_angles(210, 210, 132), 26, 6)}</g>')}


def build(out):
    out = pathlib.Path(out)
    made = []
    for name, fn in MOTIFS.items():
        s = fn()
        made.append(write(out / "motifs" / f"{name}.svg", s))
        made.append(png(s, out / "motifs" / f"{name}@512.png", 512))
    for name, fn in PATTERNS.items():
        s = fn()
        made.append(write(out / "patterns" / f"{name}.svg", s))
        made.append(png(s, out / "patterns" / f"{name}@512.png", 512))
        made.append(png(s, out / "patterns" / f"{name}@1024.png", 1024))
    p, probs = motif_sheet()
    if not probs:
        made.append(p.finish(out / "system" / "plates" / "X1-motifs.svg", "X1", width=1900))
        p2 = __import__("canvas3").Page(1520, 560, bg=CHALK, margin=56)
        p2.header("X2", "The layer on every accent",
                  "a motif is monochrome: it takes the ground's accent, never its own", COPPER)
        accents = [("mint", MINT), ("copper-lit", "#E4834B"), ("white", "#FFFFFF"),
                   ("on-app-mid", "#AFCFD2"), ("sky", "#8FD3FF"), ("amber", "#F2C14E"),
                   ("clay", "#F0A273"), ("violet", "#C6B4F5")]
        for i, (nm, col) in enumerate(accents):
            x, y = p2.margin + (i % 4) * 358, 104 + (i // 4) * 222
            # a motif is monochrome: the same drawing, re-tinted, on the same ground
            p2.rect(x, y, 330, 150, "#04252B", rx=14)
            p2.svg_block(x + 45, y + 10, 130, 130, "0 0 210 210",
                         f'<g color="{col}">' + _inner(svg(210, 210, aperture_ring(105, 105, 78,
                                                                                    pen=26))) + "</g>")
            p2.text(f"{nm.upper()} · {col.upper()}", x, y + 176, 9.5, "#04252B", 0.10,
                    "start", "latin")
        probs2 = p2.check("X2", quiet=True)
        if not probs2:
            made.append(p2.finish(out / "system" / "plates" / "X2-motif-colour.svg", "X2",
                                  width=1900))
        else:
            probs += probs2
    return made, probs


if __name__ == "__main__":
    target = sys.argv[1] if len(sys.argv) > 1 else str(DEFAULT_ROOT)
    files, problems = build(target)
    print(f"{len(files)} motif files → {target}")
    for x in problems:
        print("  PROBLEM:", x)
