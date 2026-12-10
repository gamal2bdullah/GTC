"""GTC · identity v5 — mark, drawn wordmark and the four lockups, all from `mark2`.

Nothing here is typed by hand: the pen, the radius, the terminal, the level and the pour come
from `mark2`; the colours from `tokens2`; the descriptor and the Arabic line from `type2`
(outlined, so no font can ever fall back).
"""
import pathlib
import sys

TOOLS = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(TOOLS))
import mark3 as M          # noqa: E402
import tokens3 as K        # noqa: E402
from type2 import Face     # noqa: E402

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

PETROL, DEEP, WHITE = K.BRAND["petrol"], K.BRAND["deep"], K.BRAND["white"]
MINT, COPPER, CHALK = K.BRAND["mint"], K.BRAND["copper"], K.BRAND["chalk"]
NAVY, INK, CYAN = PETROL, DEEP, MINT      # kept as aliases so the plate code reads the same
TEAL, PAPER = COPPER, CHALK
MIST = K.RAMP["neutral"][100]
FONTS = REPO / "assets" / "fonts"

F = {"latin": Face(FONT_LB),
     "latin_med": Face(FONT_LM),
     "latin_reg": Face(FONT_L),
     "ar": Face(FONT_ARB),
     "ar_reg": Face(FONT_AR)}

DESC_LATIN = "GAMALTANKCALC"
DESC_AR = "حاسبة خزانات السوائل"
DESC_TRACK = 0.20
CLEAR = M.TERM            # clear space = one terminal, in mark units
SOLVE = M.TERM            # the scale solves the descriptor to the wordmark width
GAP = M.T * 1.7           # mark → wordmark, in mark units (only used by the endorsed form)


# ── pieces ───────────────────────────────────────────────────────────────────
def mark_body(ink=NAVY, liquid=CYAN, mono=False, scale_ink=None, scale=True):
    """The mark, painted. The bar and the graduations are ink: they are the instrument.

    With `mono` the liquid is painted in the ink too, so the mark survives one-colour print;
    the slot between the bar and the wall is then what still reads as the surface."""
    b = (f'<path d="{M.PATHS["ring"]}" fill="none" stroke="{ink}" '
         f'stroke-width="{M.T}" stroke-linecap="round"/>')
    b += (f'<path d="{M.PATHS["lens"]}" fill="{ink}"/>' if mono
          else f'<path d="{M.PATHS["liquid"]}" fill="{liquid}"/>')
    b += f'<path d="{M.PATHS["bar"]}" fill="{scale_ink or ink}"/>'
    if scale:
        b += (f'<path d="{M.PATHS["scale"]}" stroke="{scale_ink or ink}" stroke-width="6" '
              f'stroke-linecap="round"/>')
    return b


def mark_svg(ink=NAVY, liquid=CYAN, mono=False, size=M.SIZE, bg=None, pad=0):
    vb = f"{-pad} {-pad} {M.SIZE + 2 * pad} {M.SIZE + 2 * pad}"
    w = size + 2 * pad * size / M.SIZE
    rect = f'<rect x="{-pad}" y="{-pad}" width="{M.SIZE + 2 * pad}" ' \
           f'height="{M.SIZE + 2 * pad}" fill="{bg}"/>' if bg else ""
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{vb}" width="{w:.2f}" '
            f'height="{w:.2f}"><!-- {M.MARK_REV} · {M.MARK_HASH} -->'
            f'<title>GTC mark</title>{rect}{mark_body(ink, liquid, mono)}</svg>')


def word_parts(ink=NAVY, liquid=CYAN, mono=False):
    parts, adv, box = M.wordmark()
    out = []
    for d, paint in parts:
        if paint == "stroke":
            out.append(f'<path d="{d}" fill="none" stroke="{ink}" '
                       f'stroke-width="{M.T}" stroke-linecap="round"/>')
        elif paint == "scale":
            out.append(f'<path d="{d}" stroke="{ink}" stroke-width="6" stroke-linecap="round"/>')
        elif d == M.PATHS["liquid"]:
            out.append(f'<path d="{d}" fill="{ink if mono else liquid}"/>')
        else:
            out.append(f'<path d="{d}" fill="{ink}"/>')
    return "".join(out), box


def wordmark_svg(ink=NAVY, liquid=CYAN, mono=False, bg=None):
    body, box = word_parts(ink, liquid, mono)
    w, h = box[2] - box[0], box[3] - box[1]
    rect = f'<rect x="{box[0]}" y="{box[1]}" width="{w}" height="{h}" fill="{bg}"/>' if bg else ""
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{box[0]} {box[1]} {w} {h}" '
            f'width="{w:.2f}" height="{h:.2f}"><!-- {M.MARK_REV} · {M.MARK_HASH} -->'
            f'{rect}{body}</svg>')


def word_group(h, ink=NAVY, liquid=CYAN, mono=False, dx=0, dy=0):
    """The drawn GTC at cap = h, ink-box top-left at (dx, dy)."""
    s = h / M.CAP
    body, box = word_parts(ink, liquid, mono)
    w = (box[2] - box[0]) * s
    return (f'<g transform="translate({dx - box[0] * s:.3f},{dy - box[1] * s:.3f}) '
            f'scale({s:.6f})">{body}</g>'), w, h


def descriptor(size=10.0, ink=TEAL, track=DESC_TRACK, arabic=False):
    f = F["ar"] if arabic else F["latin"]
    s = DESC_AR if arabic else DESC_LATIN
    d, w = f.text(s, size, tracking=0.0 if arabic else track)
    return f'<g><path d="{d}" fill="{ink}"/></g>', w


# ── lockups ──────────────────────────────────────────────────────────────────
def _solve(face, txt, target_w, rtl=False, base=100.0, track=0.0):
    """The size at which `txt` measures exactly `target_w`."""
    _, w0 = face.text(txt, base, tracking=track, rtl=rtl)
    size = base * target_w / w0
    return size


def lockup(kind="horizontal", ink=NAVY, liquid=CYAN, mono=False, descriptor_line=True,
           arabic=False, bg=None):
    """One configuration, returned as (svg, w, h) in the mark's own units.

    The rule that decides these: the wordmark's G *is* the icon, so a lockup never repeats the
    mark beside the wordmark. The icon appears alone (D) or as the endorsement in C.

    A horizontal   GTC + descriptor + Arabic line, left-aligned — the default
    B endorsed     mark + descriptor lines — app bars, long product names, tight space
    C square       mark over the centred descriptor lines — splash, tiles, social avatar
    D mark         the mark alone on its clear-space box
    """
    pad = CLEAR * 1.4
    W, H = M.INK_R - M.INK_L, M.CAP          # 330 × 308
    if kind == "mark":
        w, h = M.SIZE + 2 * pad, M.SIZE + 2 * pad
        rect = f'<rect width="{w}" height="{h}" fill="{bg}"/>' if bg else ""
        return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{-pad} {-pad} {w} {h}" '
                f'width="{w:.1f}" height="{h:.1f}"><!-- {M.MARK_REV} · {M.MARK_HASH} -->'
                f'{rect}{mark_body(ink, liquid, mono)}</svg>'), w, h

    wm_body, wm_box = word_parts(ink, liquid, mono)
    wm_w = wm_box[2] - wm_box[0]
    wm = (f'<g transform="translate({{dx}},{{dy}}) translate({-M.INK_L:.3f},{-M.INK_T:.3f})">'
          f'{wm_body}</g>')
    mk = f'<g transform="translate({{dx}},{{dy}}) translate({-M.INK_L:.3f},{-M.INK_T:.3f})">' \
         f'{mark_body(ink, liquid, mono)}</g>'
    # the descriptor takes the copper that clears AA on the ground it is actually placed on
    def accent_for(ground):
        for c in (K.BRAND["copper"], K.BRAND["copper-lit"]):
            if K.contrast(c, ground) >= 4.5:
                return c
        return ink
    textink = ink if mono else accent_for(bg or "#FFFFFF")

    def text_block(x, y, target_w, align="left", lead=None):
        """Descriptor (+ Arabic) solved to exactly `target_w`. Returns (markup, height)."""
        out, yy = [], y
        rows = []
        if descriptor_line:
            size = _solve(F["latin"], DESC_LATIN, target_w, track=DESC_TRACK)
            d, w = F["latin"].text(DESC_LATIN, size, tracking=DESC_TRACK)
            rows.append((d, w, F["latin"].cap_height() * size, "#cap"))
        if arabic:
            size = _solve(F["ar"], DESC_AR, target_w * (0.94 if descriptor_line else 1.0),
                          rtl=True)
            d, w = F["ar"].text(DESC_AR, size, rtl=True)
            rows.append((d, w, F["ar"].cap_height() * size, "#ar"))
        top = y
        for i, (d, w, cap, tag) in enumerate(rows):
            yy += cap if i == 0 else cap + (rows[i - 1][2] * 0.62)
            dx = x + (target_w - w) / 2 if align == "centre" else x
            out.append(f'<g transform="translate({dx:.3f},{yy:.3f})">'
                       f'<path d="{d}" fill="{textink}"/></g>')
        return "".join(out), yy - top + (rows[-1][2] * 0.06 if rows else 0)

    lead = M.TERM * 1.6
    if kind == "horizontal":
        body = [wm.format(dx=0, dy=0)]
        text, th = text_block(0, H + lead, wm_w)
        body.append(text)
        total_w, total_h = wm_w, H + lead + th
    elif kind == "endorsed":
        # mark at the left, the text block optically centred on the mark's cap
        text_w = wm_w * 0.62
        th = text_block(0, 0, text_w)[1]
        block_h = max(H, th)
        body = [mk.format(dx=0, dy=(block_h - H) / 2),
                text_block(W + lead * 1.4, (block_h - th) / 2, text_w)[0]]
        total_w = W + lead * 1.4 + text_w
        total_h = block_h
    elif kind == "square":
        # the mark, then the same two lines centred under it — 1 : 1.05, made for a tile
        text_w = W * 0.92
        th = text_block(0, 0, text_w, align="centre")[1]
        body = [mk.format(dx=(text_w - W) / 2, dy=0),
                text_block(0, H + lead, text_w, align="centre")[0]]
        total_w = text_w
        total_h = H + lead + th
    else:
        raise KeyError(kind)

    x0, y0 = -pad, -pad
    rect = (f'<rect x="{x0}" y="{y0}" width="{total_w + 2 * pad:.3f}" '
            f'height="{total_h + 2 * pad:.3f}" fill="{bg}"/>' if bg else "")
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{x0} {y0} '
           f'{total_w + 2 * pad:.1f} {total_h + 2 * pad:.1f}" '
           f'width="{total_w + 2 * pad:.1f}" height="{total_h + 2 * pad:.1f}">'
           f'<!-- {M.MARK_REV} · {M.MARK_HASH} -->{rect}{"".join(body)}</svg>')
    return svg, total_w + 2 * pad, total_h + 2 * pad


if __name__ == "__main__":
    for kind in ("horizontal", "endorsed", "square", "mark"):
        for ar in (False, True):
            s, w, h = lockup(kind, arabic=ar)
            print(f"{kind:11s} ar={ar!s:5s} {w:7.1f} × {h:6.1f}  ratio {w / h:.2f}")
