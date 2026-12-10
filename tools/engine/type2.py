"""GTC · v5 type engine — any face, real shaping, outlines only.

The old pipeline hard-coded four faces. This one takes a *font file* and returns outlines,
so auditioning a face is a one-line change and shipping a face is the same code path.

    f = Face("fonts2/xxx.ttf")
    d, w = f.text("GAMALTANKCALC", 40, tracking=0.16)      # Latin, centred shaping
    d, w = f.text("حاسبة خزانات السوائل", 40, rtl=True)     # Arabic, HarfBuzz-shaped

Everything is converted to SVG path data in the caller's em box: y grows **down**, the
baseline is y = 0, and `cap_height()` / `x_height()` are measured from the font, never
assumed — so two faces can be matched on their caps instead of their ems.
"""
import pathlib
import re

import uharfbuzz as hb
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from fontTools.ttLib import TTFont
from fontTools.misc.transform import Transform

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


class Face:
    def __init__(self, path, index=0):
        self.path = pathlib.Path(path)
        self.blob = hb.Blob.from_file_path(str(self.path))
        self.face = hb.Face(self.blob, index)
        self.font = hb.Font(self.face)
        self.upem = self.face.upem
        self._tt = TTFont(str(self.path), lazy=True)
        self._gs = self._tt.getGlyphSet()
        self._order = self._tt.getGlyphOrder()
        self._cache = {}

    # ── metrics ──────────────────────────────────────────────────────────────
    def cap_height(self):
        os2 = self._tt["OS/2"]
        if getattr(os2, "sCapHeight", None):
            return os2.sCapHeight / self.upem
        return 0.7

    def x_height(self):
        os2 = self._tt["OS/2"]
        if getattr(os2, "sxHeight", None):
            return os2.sxHeight / self.upem
        return 0.5

    def ascender(self):
        return self._tt["hhea"].ascender / self.upem

    def descender(self):
        return -self._tt["hhea"].descender / self.upem

    # ── shaping ──────────────────────────────────────────────────────────────
    def _shape(self, text, tracking=0.0, rtl=False):
        """Glyphs in font units (+ advances in font units): [(name, gx, gy, adv)]."""
        key = (text, round(tracking, 5), rtl)
        if key in self._cache:
            return self._cache[key]
        buf = hb.Buffer()
        buf.add_str(text)
        buf.guess_segment_properties()
        if rtl:
            buf.direction = "rtl"
        buf.script = "Arab" if rtl else "Latn"
        hb.shape(self.font, buf, {"kern": True, "liga": True, "calt": True})
        tr = tracking * self.upem          # tracking is a fraction of the em, in font units
        x = 0.0
        out = []
        for info, pos in zip(buf.glyph_infos, buf.glyph_positions):
            name = self._order[info.codepoint]
            out.append((name, x + pos.x_offset, -pos.y_offset, pos.x_advance))
            x += pos.x_advance + tr
        if rtl:
            out.reverse()
        if out:
            x -= tr
        self._cache[key] = (out, x)
        return out, x

    def _run(self, text, size, tracking=0.0, rtl=False):
        glyphs, width = self._shape(text, tracking, rtl)
        sc = size / self.upem
        return [(n, gx * sc, gy * sc) for n, gx, gy, _ in glyphs], width * sc

    def text(self, text, size, tracking=0.0, rtl=False):
        """Return (path_d, advance_width) — baseline at y = 0, ink below, y grows down."""
        key = ("text", text, round(size, 3), round(tracking, 4), rtl)
        if key in self._cache:
            return self._cache[key]
        glyphs, width = self._shape(text, tracking, rtl)
        pen = SVGPathPen(self._gs)
        t = Transform(size / self.upem, 0, 0, -size / self.upem, 0, 0)
        tpen = TransformPen(pen, t)
        for name, gx, gy, _ in glyphs:
            tpen.addComponent(name, (1, 0, 0, 1, gx, gy))
        d = pen.getCommands()
        self._cache[key] = (d, width * size / self.upem)
        return d, width * size / self.upem

    def track_ink(self, text, size, tracking=0.0, rtl=False):
        """Tight ink width, ignoring side bearings — what a solved lockup needs."""
        d, w = self.text(text, size, tracking, rtl)
        from fontTools.pens.boundsPen import BoundsPen
        bp = BoundsPen(self._gs)
        t = Transform(size / self.upem, 0, 0, -size / self.upem, 0, 0)
        tp = TransformPen(bp, t)
        glyphs, _ = self._shape(text, tracking, rtl)
        for name, gx, gy, _ in glyphs:
            tp.addComponent(name, (1, 0, 0, 1, gx, gy))
        if bp.bounds is None:
            return 0.0, w
        x0, y0, x1, y1 = bp.bounds
        return x1 - x0, w


    AR = r"\u0600-\u06FF\u0750-\u077F\u08A0-\u08FF\uFB50-\uFDFF\uFE70-\uFEFF"

    def rtl_mixed(self, text, size, tracking=0.0):
        """A paragraph whose base direction is RTL, holding Arabic and LTR numbers.

        HarfBuzz shapes one run at a time, so handing it `سعة 12 500 لتر` reverses the digits.
        The line is split at every space into words (and the spaces themselves into their own
        gaps), each word is shaped in the direction its first letter demands, and everything is
        laid out right-to-left in logical order. Spaces never end up on the wrong side, so a
        leading space of an LTR number can no longer swallow the gap before an Arabic word.
        """
        toks, last = [], 0
        for m in re.finditer(r"\s+", text):
            if m.start() > last:
                toks.append(("word", text[last:m.start()]))
            toks.append(("space", m.group(0)))
            last = m.end()
        if last < len(text):
            toks.append(("word", text[last:]))

        sp = self.text(" ", size)[1]
        shaped = []
        for kind, chunk in toks:
            if kind == "space":
                shaped.append(("sp", "", sp * len(chunk)))
            else:
                rtl = not re.match(r"[0-9A-Za-z\u0660-\u0669]", chunk)
                d, w = self.text(chunk, size, tracking=0.0, rtl=rtl)
                shaped.append(("rtl" if rtl else "ltr", d, w))
        total = sum(w for _, _, w in shaped) + tracking * size * max(0, len(shaped) - 1)
        x, out = total, []
        for kind, d, w in shaped:
            x -= w
            if d:
                out.append(f'<g transform="translate({x:.4f},0)"><path d="{d}"/></g>')
            x -= tracking * size
        return "".join(out), total

    def ink_box(self, text, size, tracking=0.0, rtl=False):
        """(x0, y0, x1, y1) of the run's ink, baseline at y = 0, y down. Arabic needs this:
        its ascent is not its cap, so a centred line must be centred on this, not on metrics."""
        from fontTools.pens.boundsPen import BoundsPen
        bp = BoundsPen(self._gs)
        t = Transform(size / self.upem, 0, 0, -size / self.upem, 0, 0)
        tp = TransformPen(bp, t)
        glyphs, _ = self._shape(text, tracking, rtl)
        for name, gx, gy, _ in glyphs:
            tp.addComponent(name, (1, 0, 0, 1, gx, gy))
        return bp.bounds if bp.bounds else (0, 0, 0, 0)


if __name__ == "__main__":
    f = Face("tools/fonts2/Inter-Bold.ttf") if pathlib.Path("tools/fonts2/Inter-Bold.ttf").exists() else None
    print("type2 ok", f.cap_height() if f else "")
