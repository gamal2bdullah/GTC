"""GTC · MARK-3 "the instrument" — one drawing, frozen.

The G of a tank gauge. Its horizontal bar *is* the liquid's surface, and because that bar is
the counter's diameter, the liquid is exactly half the counter's AREA by symmetry — no
bisection, no "about half". The graduations on the wall are the volume scale: each tick sits at
the height where the counter would be 10, 20, … 90 % full, so their spacing is the area
function's own curvature, not a designer's rhythm.

Five laws, all measurable:
  PEN        44    every ink is this stroke
  RADIUS    132    one centreline: bowl, the C of the wordmark, nothing else
  TERMINAL   22    every open end is r = T/2
  LEVEL       0    the bar is the diameter: the counter is 50.000 % full, exactly
  SCALE      10    eight graduations at the 10 % area levels, on the wall opposite the outlet
  CUT     1/1.8    the bar's nose clears the wall's terminal by T ÷ 1.8 (24.3 units)
"""
import hashlib
import math
import pathlib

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

SIZE = 512
CX = CY = 256.0
T = 44.0
R = 132.0
RO = R + T / 2          # 154
RI = R - T / 2          # 110
TERM = T / 2            # 22
LEVEL = CY              # the diameter
CAP = 2 * RO            # 308 — the ink box is a perfect square
INK_L, INK_T, INK_R, INK_B = CX - RO, CY - RO, CX + RO, CY + RO   # 102 … 410

GAP_A, GAP_B = -78.0, -30.0      # the aperture: upper right, 48°. With this cut the bar's
                                  # nose clears the wall's terminal by 24.3 units = T/1.8,
                                  # i.e. a little more than one pen: a cut, not a crack
BAR_FROM, BAR_TO = CX, CX + RO - TERM   # the bar: centre → the wall, round cap fuses with it
TICKS = (10, 20, 30, 40, 60, 70, 80, 90)   # 50 is the bar itself, so it is not repeated
TICK_PEN = 6.0                   # the scale's own pen: a quarter of the mark's, deliberately
TICK_SHORT, TICK_LONG = 15.0, 23.0
TICK_GAP = 5.0                   # breathing space between the wall and a graduation


def _pol(a, r=R, cx=CX, cy=CY):
    t = math.radians(a)
    return cx + r * math.cos(t), cy + r * math.sin(t)


def _cap(x0, x1, y):
    """A horizontal capsule of pen T between two spine points."""
    h = T / 2
    return (f"M{x0:.3f},{y - h:.3f} L{x1:.3f},{y - h:.3f} A{h:.3f},{h:.3f} 0 0 1 {x1:.3f},{y + h:.3f} "
            f"L{x0:.3f},{y + h:.3f} A{h:.3f},{h:.3f} 0 0 1 {x0:.3f},{y - h:.3f} Z")


# ── the scale: the chord height that fills `f` % of the circle's area ─────────
def chord(f, r=RI):
    """Height of the chord that puts exactly `f` per cent of the circle's area below it."""
    target = max(0.0, min(100.0, f)) / 100 * math.pi * r * r
    lo, hi = 0.0, 2 * r
    for _ in range(80):
        h = (lo + hi) / 2
        if h <= r:
            a = r * r * math.acos((r - h) / r) - (r - h) * math.sqrt(max(0.0, 2 * r * h - h * h))
        else:
            a = math.pi * r * r - (r * r * math.acos((h - r) / r)
                                   - (h - r) * math.sqrt(max(0.0, 2 * r * h - h * h)))
        if a < target:
            lo = h
        else:
            hi = h
    return (lo + hi) / 2


def tick_points():
    """(x0, y0, x1, y1, major) for each graduation, on the left wall."""
    out = []
    for f in TICKS:
        h = chord(f)
        y = CY + RI - h
        half = math.sqrt(max(0.0, RI * RI - (y - CY) ** 2))
        px, py = CX - half, y
        vx, vy = px - CX, py - CY
        L = math.hypot(vx, vy) or 1.0
        ux, uy = vx / L, vy / L
        r0 = RI - TICK_GAP
        r1 = r0 - (TICK_LONG if f % 20 == 0 else TICK_SHORT)
        out.append((CX + ux * r0, CY + uy * r0, CX + ux * r1, CY + uy * r1, f % 20 == 0))
    return out


# ── paths ────────────────────────────────────────────────────────────────────
def _ring():
    x1, y1 = _pol(GAP_A)
    x2, y2 = _pol(GAP_B)
    return f"M{x1:.3f},{y1:.3f} A{R:.3f},{R:.3f} 0 1 0 {x2:.3f},{y2:.3f}"


def _liquid():
    """The lower half of the counter, closed on the diameter — exactly 50.000 % of its area."""
    return (f"M{CX - RI:.3f},{CY:.3f} A{RI:.3f},{RI:.3f} 0 0 0 {CX + RI:.3f},{CY:.3f} Z")


def _bar():
    return _cap(BAR_FROM, BAR_TO, CY)


def _scale():
    d = []
    for x0, y0, x1, y1, _major in tick_points():
        d.append(f"M{x0:.3f},{y0:.3f} L{x1:.3f},{y1:.3f}")
    return " ".join(d)


PATHS = {"ring": _ring(), "liquid": _liquid(), "bar": _bar(), "scale": _scale(),
         "lens": _liquid()}
MARK_REV = "GTC-MARK-3"
MARK_HASH = hashlib.sha256("".join(PATHS[k] for k in ("ring", "liquid", "bar", "scale"))
                           .encode()).hexdigest()[:16]


# ── the wordmark: the G is these paths; T and C are the same pen and radius ──
def wordmark(gap_ratio=0.30):
    bl = INK_B
    top = bl - CAP
    gap = R * gap_ratio
    parts = [(PATHS["ring"], "stroke"), (PATHS["liquid"], "fill"), (PATHS["bar"], "fill"),
             (PATHS["scale"], "scale")]
    x = INK_R + gap
    bar = 2 * R - T                     # 220, the T's crossbar
    # T — a capsule crossbar and a capsule stem, both on the mark's pen and round-capped,
    # so the wordmark has no square corner anywhere
    parts.append((_cap(x, x + bar, top + T / 2), "fill"))
    parts.append((f"M{x + bar / 2:.3f},{top + T / 2:.3f} "
                  f"L{x + bar / 2:.3f},{bl - T / 2:.3f}", "stroke"))
    x += bar + gap
    cx_, cy_ = x + R + TERM, CY
    half = (GAP_B - GAP_A) / 2
    a0, a1 = half, 360 - half
    x0, y0 = cx_ + R * math.cos(math.radians(a0)), cy_ + R * math.sin(math.radians(a0))
    x1, y1 = cx_ + R * math.cos(math.radians(a1)), cy_ + R * math.sin(math.radians(a1))
    parts.append((f"M{x0:.3f},{y0:.3f} A{R:.3f},{R:.3f} 0 1 1 {x1:.3f},{y1:.3f}", "stroke"))
    right = cx_ + R + TERM
    return parts, right - INK_L, (INK_L, top, right, bl)


def svg(ink="#04161C", liquid="#2EE6C8", bg=None, scale=True):
    body = [f'<path d="{PATHS["ring"]}" fill="none" stroke="{ink}" stroke-width="{T}" '
            f'stroke-linecap="round"/>',
            f'<path d="{PATHS["liquid"]}" fill="{liquid}"/>',
            f'<path d="{PATHS["bar"]}" fill="{ink}"/>']
    if scale:
        body.append(f'<path d="{PATHS["scale"]}" stroke="{ink}" stroke-width="6" '
                    f'stroke-linecap="round"/>')
    rect = f'<rect width="512" height="512" fill="{bg}"/>' if bg else ""
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512" '
            f'viewBox="0 0 512 512">{rect}{"".join(body)}</svg>')


if __name__ == "__main__":
    print(f"{MARK_REV} · {MARK_HASH}")
    print(f"  pen {T} · radius {R} · terminal {TERM} · outer {RO} · counter {RI}")
    print(f"  ink box x {INK_L}…{INK_R} · y {INK_T}…{INK_B}  ({CAP} square, ratio 1.000)")
    print(f"  aperture {GAP_A}→{GAP_B} · level = the diameter = 50.000 % by symmetry")
    for f in (10, 25, 50, 75, 90):
        print(f"    {f:3d} % area → chord {chord(f):7.3f} from the bottom "
              f"(height {RI - chord(f):7.3f} above centre)")
    print("  ticks:", ", ".join(f"{f}%" for f in TICKS))
    for k, v in PATHS.items():
        print(f"  {k:7s} {len(v):4d} chars")
