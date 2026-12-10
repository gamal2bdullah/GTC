"""GTC v5 · measured plate canvas.

The v4 canvas could only measure the four fonts it was born with, and its guard caught
page overflow but **not** text-on-text collisions — the defect that kept coming back.

This one fixes both:

  * text is measured through `type2.Face`, so any face works and the width is real;
  * every text call registers its ink box, and `collisions()` reports overlapping boxes.

    p = Page(1520, 900, bg="#FFFFFF")
    p.text("hello", 40, 60, 12, INK)
    p.check("L1")        # raises on overflow OR on two texts over each other
"""
import pathlib

import cairosvg

from type2 import Face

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


def _strip_comments(s):
    while "<!--" in s:
        a = s.index("<!--")
        b = s.index("-->", a) + 3
        s = s[:a] + s[b:]
    return s


class Page:
    def __init__(self, w, h, bg="#FFFFFF", dark=False, margin=56,
                 latin="Manrope-700.ttf", latin_regular="Manrope-400.ttf",
                 arabic="IBMPlexSansArabic-600.ttf",
                 fonts=None, guard=True):
        self.w, self.h = w, h
        self.bg = bg
        self.dark = dark
        self.margin = margin
        self.parts = []
        self.boxes = []      # (x, y, w, h, tag) for every text
        self.shapes = []     # (x, y, w, h, tag) for every drawn block
        fonts = fonts or FONTS
        self.fonts = pathlib.Path(fonts)
        self.f = {k: Face(self.fonts / v) for k, v in
                  {"latin": latin, "latin_r": latin_regular, "arabic": arabic}.items()}
        self.guard = guard
        self._cache = {}

    # ── primitives ────────────────────────────────────────────────────────────
    def rect(self, x, y, w, h, fill=None, rx=0, stroke=None, sw=1, opacity=None, tag=None,
             dash=None):
        a = f'<rect x="{x:.2f}" y="{y:.2f}" width="{w:.2f}" height="{h:.2f}"'
        if rx:
            a += f' rx="{rx:.2f}"'
        a += f' fill="{fill}"' if fill else ' fill="none"'
        if stroke:
            a += f' stroke="{stroke}" stroke-width="{sw}"'
        if opacity is not None:
            a += f' opacity="{opacity}"'
        if dash:
            a += f' stroke-dasharray="{dash}"'
        self.parts.append(a + "/>")
        if tag:
            self.shapes.append((x, y, w, h, tag))
        return self

    def rule(self, x1, y1, x2, y2, colour="#D3E0EC", sw=1, dash=None):
        d = f' stroke-dasharray="{dash}"' if dash else ""
        self.parts.append(f'<line x1="{x1:.2f}" y1="{y1:.2f}" x2="{x2:.2f}" y2="{y2:.2f}" '
                          f'stroke="{colour}" stroke-width="{sw}"{d}/>')
        return self

    def circle(self, cx, cy, r, fill="none", stroke=None, sw=1, dash=None, opacity=None):
        d = f' stroke-dasharray="{dash}"' if dash else ""
        o = f' opacity="{opacity}"' if opacity is not None else ""
        s = f' stroke="{stroke}" stroke-width="{sw}"' if stroke else ""
        self.parts.append(f'<circle cx="{cx:.2f}" cy="{cy:.2f}" r="{r:.2f}" fill="{fill}"{s}{d}{o}/>')
        return self

    def path(self, d, fill="none", stroke=None, sw=1, cap="round", join="round", opacity=None,
             rule=None, color=None):
        a = f'<path d="{d}" fill="{fill}"'
        if rule:
            a += f' fill-rule="{rule}"'
        if stroke:
            a += f' stroke="{stroke}" stroke-width="{sw}" stroke-linecap="{cap}" stroke-linejoin="{join}"'
        if opacity is not None:
            a += f' opacity="{opacity}"'
        if color:
            a += f' color="{color}"'
        self.parts.append(a + "/>")
        return self

    def fit(self, svg, w, h, x, y, max_w, max_h, align="centre"):
        """Place a whole SVG (as returned by brand2) fitted inside a box, and return its size."""
        k = min(max_w / w, max_h / h)
        ww, hh = w * k, h * k
        tx = x + (max_w - ww) / 2 if align == "centre" else x
        ty = y + (max_h - hh) / 2
        body = svg[svg.index("<svg"):]
        body = body[body.index(">") + 1:body.rindex("</svg>")]
        body = _strip_comments(body)
        self.parts.append(f'<g transform="translate({tx:.2f},{ty:.2f}) scale({k:.6f})">'
                          f'{body}</g>')
        return ww, hh

    def mark_at(self, px, py, k, ink="#03181C", liquid="#35E0BF", mono=False):
        """Place the mark so its own centre lands on (px, py), at `k` × mark units."""
        import mark3 as M
        body = (f'<path d="{M.PATHS["ring"]}" fill="none" stroke="{ink}" '
                f'stroke-width="{M.T}" stroke-linecap="round"/>')
        body += (f'<path d="{M.PATHS["lens"]}" fill="{ink}"/>' if mono
                 else f'<path d="{M.PATHS["liquid"]}" fill="{liquid}"/>')
        body += f'<path d="{M.PATHS["bar"]}" fill="{ink}"/>'
        body += (f'<path d="{M.PATHS["scale"]}" stroke="{ink}" stroke-width="6" '
                 f'stroke-linecap="round"/>')
        self.parts.append(f'<g transform="translate({px - M.CX * k:.3f},{py - M.CY * k:.3f}) '
                          f'scale({k:.5f})">{body}</g>')
        return self

    def svg_block(self, x, y, w, h, viewbox, body, color=None):
        c = f' color="{color}"' if color else ""
        self.parts.append(f'<svg x="{x:.2f}" y="{y:.2f}" width="{w:.2f}" height="{h:.2f}" '
                          f'viewBox="{viewbox}"{c}>{body}</svg>')
        return self

    # ── type ──────────────────────────────────────────────────────────────────
    def text(self, s, x, y, size=12, colour=None, track=0.06, anchor="start",
             face="latin", tag=None, measure=True):
        """Draw a line. `anchor` is start | middle | end on the ADVANCE width."""
        if not s:                       # an empty string has no glyphs to shape
            return 0.0
        f = self.f[face]
        key = (s, round(size, 3), round(track, 4), face)
        if key not in self._cache:
            rtl = face == "arabic"
            d, w = f.text(s, size, tracking=track, rtl=rtl)
            self._cache[key] = (d, w, f.ink_box(s, size, tracking=track, rtl=rtl))
        d, w, (ix0, iy0, ix1, iy1) = self._cache[key]
        # anchored on the INK, not the advance: side bearings are not space you can see
        if anchor == "end":
            dx = x - ix1
        elif anchor == "middle":
            dx = x - (ix0 + ix1) / 2
        else:
            dx = x - ix0
        c = colour or ("#FFFFFF" if self.dark else "#03181C")
        self.parts.append(f'<g transform="translate({dx:.2f},{y:.2f})"><path d="{d}" fill="{c}"/></g>')
        if measure and ix1 > ix0:
            self.boxes.append((dx + ix0, y + iy0, ix1 - ix0, iy1 - iy0, tag or s[:18]))
        return w

    def mixed(self, s, x, y, size=14, colour=None, anchor="start", tag=None):
        """An RTL line that contains numbers (`سعة 12 500 لتر`) — shaped by type2.rtl_mixed."""
        if not s:
            return 0.0
        f = self.f["arabic"]
        key = ("mixed", s, round(size, 3))
        if key not in self._cache:
            self._cache[key] = f.rtl_mixed(s, size)
        body, w = self._cache[key]
        dx = x - (w if anchor == "end" else w / 2 if anchor == "middle" else 0)
        c = colour or ("#FFFFFF" if self.dark else "#03181C")
        self.parts.append(f'<g transform="translate({dx:.2f},{y:.2f})" fill="{c}">{body}</g>')
        # every text run is registered for the collision guard, tagged or not: an untagged
        # run is exactly the one that would collide unnoticed
        if True:
            cap = f.cap_height() * size
            self.boxes.append((dx, y - cap, w, cap * 1.4, tag or s[:18]))
        return w

    def ar(self, s, x, y, size=14, colour=None, anchor="start", face="arabic", tag=None,
           track=0.0):
        return self.text(s, x, y, size, colour, track, anchor, face, tag)

    def width(self, s, size, track=0.0, face="latin", mixed=False):
        if not s:
            return 0.0
        if mixed:
            return self.f["arabic"].rtl_mixed(s, size)[1]
        key = ("w", s, round(size, 3), round(track, 4), face)   # never the paint cache
        if key not in self._cache:
            f = self.f[face]
            self._cache[key] = (None, f.text(s, size, tracking=track)[1],
                                f.ink_box(s, size, tracking=track))
        return self._cache[key][1]

    def cap(self, size, face="latin"):
        return self.f[face].cap_height() * size

    # ── furniture ─────────────────────────────────────────────────────────────
    def header(self, code, title, note, accent):
        # the header is always the deep ground, on light pages too: the mark needs its navy
        self.rect(0, 0, self.w, 62, "#03181C")
        self.rect(0, 0, 6, 62, accent)
        self.svg_block(28, 16, 30, 30, "0 0 512 512", mark_body("#FFFFFF", accent))
        self.text(title, 74, 39, 15, "#FFFFFF", 0.14, "start", "latin")
        self.text(f"{code} · {note}", self.w - 34, 37, 10.5, accent, 0.10, "end")

    def footer(self, note, accent="#5A6B82"):
        self.rule(self.margin, self.h - 40, self.w - self.margin, self.h - 40,
                  "#175562" if self.dark else "#CFDDDB")
        self.text(note, self.margin, self.h - 20, 9.5, accent, 0.05)

    # ── the guard ─────────────────────────────────────────────────────────────
    def overflow(self):
        out = []
        for (x, y, w, h, tag) in self.boxes + self.shapes:
            if x < -1 or y < -1 or x + w > self.w + 1 or y + h > self.h + 1:
                out.append(f"{tag}: outside page ({x:.0f},{y:.0f},{w:.0f},{h:.0f})")
        return out

    def collisions(self, tol=0.8):
        """Two pieces of type over each other is the defect; this is the detector."""
        out = []
        b = self.boxes
        for i in range(len(b)):
            for j in range(i + 1, len(b)):
                ax, ay, aw, ah, at = b[i]
                bx, by, bw, bh, bt = b[j]
                ox = min(ax + aw, bx + bw) - max(ax, bx)
                oy = min(ay + ah, by + bh) - max(ay, by)
                if ox > tol and oy > tol:
                    out.append(f"text overlap: '{at}' × '{bt}' ({ox:.0f}×{oy:.0f})")
        return out

    def check(self, name="plate", quiet=False):
        problems = self.overflow() + self.collisions()
        if problems and not quiet:
            raise AssertionError(f"{name}:\n  " + "\n  ".join(problems))
        return problems

    def finish(self, svg_path, title="plate", width=1900):
        svg_path = pathlib.Path(svg_path)
        svg_path.parent.mkdir(parents=True, exist_ok=True)
        head = (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {self.w} {self.h}" '
                f'width="{self.w}" height="{self.h}"><title>GTC · {title}</title>'
                f'<rect width="{self.w}" height="{self.h}" fill="{self.bg}"/>')
        svg_path.write_text(head + _compact("".join(self.parts)) + "</svg>", encoding="utf-8")
        png = svg_path.with_suffix(".png")
        # render from the file: cairosvg's bytestring path mis-handles long path data
        cairosvg.svg2png(url=str(svg_path), write_to=str(png), output_width=width)
        return png


def _compact(parts: str, decimals: int = 2) -> str:
    """Trim coordinate precision to what the medium can resolve.

    A plate is drawn at 1500 px from a ~900-unit space, so one SVG unit is 1.67 px and two
    decimals is already below a quarter of a pixel. The engines emit every coordinate at full
    float precision, which cost 6 MB across eleven plates and changed nothing a reader can see.
    Only numbers inside path data are touched, and labels other than the path `d=` are skipped,
    so no colour, opacity or transform is altered.
    """
    import re as _re

    def trim(m):
        return _re.sub(r"-?\d+\.\d{3,}", lambda n: f"{float(n.group(0)):.{decimals}f}"
                                                  .rstrip("0").rstrip("."), m.group(0))

    return _re.sub(r'\sd="[^"]*"', trim, parts)


def mark_body(ink="#FFFFFF", liquid="#35E0BF", mono=False, scale=True, scale_ink=None):
    import mark3 as M
    b = (f'<path d="{M.PATHS["ring"]}" fill="none" stroke="{ink}" stroke-width="{M.T}" '
         f'stroke-linecap="round"/>')
    b += (f'<path d="{M.PATHS["lens"]}" fill="{ink}"/>' if mono
          else f'<path d="{M.PATHS["liquid"]}" fill="{liquid}"/>')
    if mono:
        b += f'<path d="{M.PATHS["bar"]}" fill="{ink}"/>'
    else:
        b += f'<path d="{M.PATHS["bar"]}" fill="{scale_ink or ink}"/>'
    if scale:
        b += (f'<path d="{M.PATHS["scale"]}" stroke="{scale_ink or ink}" stroke-width="6" '
              f'stroke-linecap="round"/>')
    return b
    return b
