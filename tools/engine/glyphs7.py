"""GTC v7 · real outlines, in millimetres, on a CMYK page.

Print never depends on a font being installed and never embeds a font it cannot licence at the
printer's end: the type is decomposed to paths at build time, exactly as the PDF/X-4 spec
expects for a document that must render identically anywhere.

Two entry points:
    run(text, face, size_mm)  → list of contours, each a list of ("m"|"l"|"c", *coords)
    svg_path_to_ops(d)        → the same ops from an SVG path string (the brand's own data)

Coordinates: millimetres, y **up**, origin on the baseline at the left edge of the run.
`print7.Page.text()` flips them into the page's y-down space.
"""
from __future__ import annotations

import pathlib
import re

from fontTools.pens.recordingPen import RecordingPen
from fontTools.pens.transformPen import TransformPen
from fontTools.pens.qu2cuPen import Qu2CuPen
from fontTools.ttLib import TTFont

REPO = pathlib.Path(__file__).resolve().parents[2]
FONTS = REPO / "assets" / "fonts"
FACES = {"latin": "Manrope-400.ttf", "latin-medium": "Manrope-500.ttf",
         "latin-bold": "Manrope-700.ttf", "arabic": "IBMPlexSansArabic-400.ttf",
         "arabic-semi": "IBMPlexSansArabic-600.ttf", "arabic-bold": "IBMPlexSansArabic-700.ttf"}
_CACHE = {}


def tt(face: str) -> TTFont:
    if face not in _CACHE:
        _CACHE[face] = TTFont(str(FONTS / FACES[face]))
    return _CACHE[face]


def _hb(face: str):
    import uharfbuzz as hb
    key = ("hb", face)
    if key not in _CACHE:
        blob = hb.Blob.from_file_path(str(FONTS / FACES[face]))
        _CACHE[key] = hb.Font(hb.Face(blob))
    return _CACHE[key]


def _shape(text: str, face: str, tracking_em: float = 0.0):
    import uharfbuzz as hb
    if not text:
        return [], tt(face)["head"].unitsPerEm
    buf = hb.Buffer()
    buf.add_str(text)
    buf.guess_segment_properties()
    hb.shape(_hb(face), buf, {"kern": True, "liga": True})
    upem = tt(face)["head"].unitsPerEm
    out = []
    for info, pos in zip(buf.glyph_infos, buf.glyph_positions):
        out.append((info.codepoint, pos.x_offset, pos.y_offset,
                    pos.x_advance + (tracking_em * upem if buf.direction == "ltr" else 0)))
    return out, upem


def _pt(args, i):
    """RecordingPen gives ("curveTo", points) in this fontTools; older builds flatten the
    points into args. Accept both, so the module does not depend on a fontTools micro-version."""
    if len(args) == 1 and isinstance(args[0], (list, tuple)):
        return args[0][i]
    return args[i]


def _recording_to_contours(rec):
    contours, cur = [], None
    for op, args in rec.value:
        if op == "moveTo":
            if cur:
                contours.append(cur)
            cur = [("m", args[0][0], args[0][1])]
        elif op == "lineTo":
            if cur is None:
                cur = [("m", args[0][0], args[0][1])]
            else:
                cur.append(("l", args[0][0], args[0][1]))
        elif op == "curveTo":
            pts = args[0] if (len(args) == 1 and isinstance(args[0], (list, tuple))) else args
            if cur is None:
                cur = [("m", pts[0][0], pts[0][1])]
            cur.append(("c", pts[0][0], pts[0][1], pts[1][0], pts[1][1],
                        pts[2][0], pts[2][1]))
        elif op == "qCurveTo":
            pts = list(args[0] if (len(args) == 1 and isinstance(args[0], (list, tuple))) else args)
            if pts and pts[-1] is None:
                pts.pop()
            if cur is None and pts:
                cur = [("m", pts[0][0], pts[0][1])]
            for q in pts[1:]:
                cur.append(("l", q[0], q[1]))
        elif op == "closePath":
            if cur:
                contours.append(cur)
                cur = None
    if cur:
        contours.append(cur)
    return contours


def run(text: str, face: str = "latin-bold", size_mm: float = 10.0,
        tracking_em: float = 0.0):
    """Outline a string. `size_mm` is the em size in millimetres."""
    font = tt(face)
    glyphset = font.getGlyphSet()
    order = font.getGlyphOrder()
    shaped, upem = _shape(text, face, tracking_em)
    scale = size_mm / upem
    out, x = [], 0.0
    for gid, xo, yo, xa in shaped:
        name = order[gid]
        rec = RecordingPen()
        qu2cu = Qu2CuPen(rec, max_err=0.08, all_cubic=True)
        pen = TransformPen(qu2cu,
                           (scale, 0.0, 0.0, scale, x + xo * scale, yo * scale))
        try:
            glyphset[name].draw(pen)
        except KeyError:
            pass                      # a .notdef is drawn as nothing, never as a box
        # A ligature glyph ('fi') often has *no outline of its own*: it is a composite whose
        # components are the letters. fontTools does not decompose for a plain draw(), so the
        # components are drawn here, at the same advance. Skipping this silently deletes every
        # ligature the face ships — which is how "This file" prints as "This  le".
        try:
            glyf = font["glyf"]
            g = glyf[name]
            if g.isComposite():
                for comp_name, xf in _components(g, glyf):
                    comp_pen = TransformPen(qu2cu, (scale, 0.0, 0.0, scale,
                                                    x + xo * scale, yo * scale))
                    glyphset[comp_name].draw(_OffsetPen(comp_pen, xf))
        except Exception:                              # noqa: BLE001 - a CFF face has no glyf
            pass
        out.extend(_recording_to_contours(rec))
        x += xa * scale
    return out


def measure(text: str, face: str = "latin-bold", size_mm: float = 10.0) -> float:
    shaped, upem = _shape(text, face)
    return sum(s[3] for s in shaped) * size_mm / upem


_NUM = r"[-+]?(?:\d*\.\d+|\d+\.?)(?:[eE][-+]?\d+)?"


def svg_path_to_ops(d: str):
    """Only absolute M/L/C/H/V/Z, which is the dialect mark3 emits."""
    toks = re.findall(r"[MLCHVZAAmlchvza]|" + _NUM, d)
    ops, i, cur, start = [], 0, (0.0, 0.0), (0.0, 0.0)
    cmd = None
    while i < len(toks):
        t = toks[i]
        if t.isalpha():
            cmd = t
            i += 1
            if cmd in "Zz":
                ops.append(("h",))
                cur = start
            continue
        if cmd in "Aa":
            # Arcs are not in the CMYK dialect: an arc on a print master is a run of short
            # cubics, and it is expanded here rather than left to the RIP.
            rx, ry, _rot, laf, sf, ax, ay = (float(v) for v in toks[i:i + 7])
            i += 7
            ops.extend(_arc_to_cubics(cur, rx, ry, int(laf), int(sf), (ax, ay)))
            cur = (ax, ay)
            continue
        if cmd in "Mm":
            cur = (float(toks[i]), float(toks[i + 1]))
            start = cur
            ops.append(("m", *cur))
            cmd = "L" if cmd == "M" else "l"
            i += 2
        elif cmd in "Ll":
            cur = (float(toks[i]), float(toks[i + 1]))
            ops.append(("l", *cur))
            i += 2
        elif cmd in "Hh":
            cur = (float(toks[i]), cur[1])
            ops.append(("l", *cur))
            i += 1
        elif cmd in "Vv":
            cur = (cur[0], float(toks[i]))
            ops.append(("l", *cur))
            i += 1
        elif cmd in "Cc":
            pts = [float(v) for v in toks[i:i + 6]]
            ops.append(("c", *pts))
            cur = (pts[4], pts[5])
            i += 6
        else:
            raise ValueError(f"unsupported command {cmd!r} near token {i}")
    return ops


def _arc_to_cubics(p0, rx, ry, large_arc, sweep, p1, steps=None):
    """SVG elliptical arc (endpoint parameterisation) → cubic Béziers, in the same space."""
    import math
    (x0, y0), (x1, y1) = p0, p1
    if rx == 0 or ry == 0:
        return [("l", x1, y1)]
    phi = 0.0
    dx, dy = (x0 - x1) / 2, (y0 - y1) / 2
    lam = dx * dx / (rx * rx) + dy * dy / (ry * ry)
    if lam > 1:
        rx, ry = rx * math.sqrt(lam), ry * math.sqrt(lam)
    num = rx * rx * ry * ry - rx * rx * dy * dy - ry * ry * dx * dx
    den = rx * rx * dy * dy + ry * ry * dx * dx
    coef = math.sqrt(max(0.0, num / den)) if den else 0.0
    if large_arc == sweep:
        coef = -coef
    cxp, cyp = coef * rx * dy / ry, -coef * ry * dx / rx
    cx = cxp + (x0 + x1) / 2
    cy = cyp + (y0 + y1) / 2
    th1 = math.atan2((dy - cyp) / ry, (dx - cxp) / rx)
    th2 = math.atan2((-dy - cyp) / ry, (-dx - cxp) / rx)
    dth = th2 - th1
    if sweep and dth < 0:
        dth += 2 * math.pi
    elif not sweep and dth > 0:
        dth -= 2 * math.pi
    n = steps or max(2, int(abs(dth) / (math.pi / 8)) + 1)
    out = []
    for k in range(n):
        a0 = th1 + dth * k / n
        a1 = th1 + dth * (k + 1) / n
        t = 4 / 3 * math.tan((a1 - a0) / 4)
        p_0 = (cx + rx * math.cos(a0), cy + ry * math.sin(a0))
        p_3 = (cx + rx * math.cos(a1), cy + ry * math.sin(a1))
        c1 = (p_0[0] - t * rx * math.sin(a0), p_0[1] + t * ry * math.cos(a0))
        c2 = (p_3[0] + t * rx * math.sin(a1), p_3[1] - t * ry * math.cos(a1))
        out.append(("c", c1[0], c1[1], c2[0], c2[1], p_3[0], p_3[1]))
    return out


def _components(glyph, glyf):
    """(name, (dx, dy)) for every component of a composite glyph, in font units."""
    out = []
    for comp in glyph.components:
        dx, dy = 0.0, 0.0
        if hasattr(comp, "x") and hasattr(comp, "y"):
            dx, dy = comp.x, comp.y
        elif getattr(comp, "firstPt", None) is None:
            dx = getattr(comp, "transform", [[1, 0, 0], [0, 1, 0]])[2][0] if hasattr(comp, "transform") else 0
            dy = getattr(comp, "transform", [[1, 0, 0], [0, 1, 0]])[2][1] if hasattr(comp, "transform") else 0
        out.append((comp.glyphName, (dx, dy)))
    return out


class _OffsetPen:
    """Pass-through pen that shifts a component by its own offset, in font units."""

    def __init__(self, pen, offset):
        self.pen, self.dx, self.dy = pen, offset[0], offset[1]

    def moveTo(self, p):
        self.pen.moveTo((p[0] + self.dx, p[1] + self.dy))

    def lineTo(self, p):
        self.pen.lineTo((p[0] + self.dx, p[1] + self.dy))

    def curveTo(self, *pts):
        self.pen.curveTo(*[(p[0] + self.dx, p[1] + self.dy) for p in pts])

    def qCurveTo(self, *pts):
        self.pen.qCurveTo(*[(p[0] + self.dx, p[1] + self.dy) if p else None for p in pts])

    def closePath(self):
        self.pen.closePath()

    def endPath(self):
        self.pen.endPath()
