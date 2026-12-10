"""GTC v5 · preview — one self-contained page: no web fonts, no CDN, nothing that can fail.

Type specimens are outlined with type2, the mark is inline SVG, and the plates are linked
relative to the kit so the downloaded folder shows them at full resolution.
"""
import base64
import pathlib
import sys

TOOLS = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(TOOLS))
import mark3 as M      # noqa: E402
import tokens3 as K    # noqa: E402
import brand3 as B     # noqa: E402
from plates3 import glyph_body, tank_gauge  # noqa: E402
import canvas3 as C    # noqa: E402

NAVY, INK, WHITE, CYAN = B.NAVY, B.INK, B.WHITE, B.CYAN
TEAL, PAPER = B.TEAL, B.PAPER
MIST = "#D3E0EC"
MID = "#5A6B82"
from plates3 import GLYPH_NAMES, GLYPH_NAMES as GLYPHS  # noqa: E402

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


def datauri(path, max_px=820):
    """A data URI, thumbnailed if the source is larger than the page will ever draw it.

    Self-contained must not mean 4 MB of PNG for a 380 px figure: the preview is a document,
    and its weight is a design decision like any other.
    """
    path = pathlib.Path(path)
    if path.suffix.lower() == ".png" and max_px:
        from PIL import Image
        import io
        with Image.open(path) as im:
            if im.width > max_px:
                h = round(im.height * max_px / im.width)
                buf = io.BytesIO()
                im.convert("RGBA").resize((max_px, h), Image.LANCZOS).save(buf, "PNG", optimize=True)
                return "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode()
    mime = {"png": "image/png", "jpg": "image/jpeg", "jpeg": "image/jpeg", "svg": "image/svg+xml",
            "ttf": "font/ttf", "woff2": "font/woff2", "webp": "image/webp"}.get(
                path.suffix.lstrip(".").lower(), "application/octet-stream")
    return f"data:{mime};base64," + base64.b64encode(path.read_bytes()).decode()


def img(path, alt="", style="", cls="", lazy=True):
    """Inline an asset as a data URI: a sandboxed iframe has no network, so a relative src is
    a broken image. This is the V2-07 fix, applied at one place."""
    path = pathlib.Path(path)
    if not path.is_file():
        return ""
    return (f'<img src="{datauri(path)}" alt="{alt}" '
            f'{"loading=\"lazy\" " if lazy else ""}'
            f'{"class=\"" + cls + "\" " if cls else ""}'
            f'{"style=\"" + style + "\" " if style else ""}>')


def specimen(text, face, size, colour, track=0.0, rtl=False):
    f = B.F[face]
    d, w = f.text(text, size, tracking=track, rtl=rtl)
    return (f'<svg viewBox="0 -{size} {w:.1f} {size * 1.45:.1f}" height="{size * 1.45:.0f}" '
            f'width="{w:.0f}" role="img"><path d="{d}" fill="{colour}"/></svg>')


def mark_svg(ink=WHITE, liquid=CYAN, size=200, bg=None):
    rect = f'<rect width="512" height="512" fill="{bg}"/>' if bg else ""
    return (f'<svg viewBox="0 0 512 512" width="{size}" height="{size}" role="img">'
            f'<title>GTC mark</title>{rect}'
            f'<path d="{M.PATHS["ring"]}" fill="none" stroke="{ink}" stroke-width="{M.T}" '
            f'stroke-linecap="round"/><path d="{M.PATHS["liquid"]}" fill="{liquid}"/></svg>')


def gauge_svg(pct, r=54, ring="#1B4470"):
    p = C.Page(140, 140, bg="none", dark=True, margin=0)
    tank_gauge(p, 70, 70, r, pct, track=ring)
    return (f'<svg viewBox="0 0 140 140" width="140" height="140" role="img">'
            f'{"".join(p.parts)}</svg>')


def icons_row(colour=WHITE, size=30):
    out = []
    for i, n in enumerate(GLYPHS):
        out.append(f'<svg viewBox="0 0 24 24" width="{size}" height="{size}" '
                   f'style="color:{colour};overflow:visible" role="img" '
                   f'aria-label="{n}">{glyph_body(n, 2.5)}</svg>')
    return "".join(out)


def swatch(name, hexcode, ground=None, textcol=None):
    lum = K.luminance(hexcode)
    fg = textcol or (INK if lum > 0.4 else WHITE)
    ratio = K.contrast(hexcode, ground) if ground else None
    note = f"{ratio:.2f} : 1 on {ground}" if ratio else ""
    return (f'<div class="sw" style="background:{hexcode}">'
            f'<span style="color:{fg}">{name}</span>'
            f'<code style="color:{fg};opacity:.72">{hexcode}</code>'
            f'{"<em style=color:" + fg + ">" + note + "</em>" if note else ""}</div>')


def icon_cell(size):
    """One favicon-sized render of the mark, drawn the way the shipped asset is drawn."""
    scale = size >= 64
    return (f'<div style="text-align:center;color:#4E6A6C;font-size:11px">'
            f'<svg viewBox="0 0 512 512" width="{size}" height="{size}" '
            f'style="border-radius:{max(2, size * 0.22):.0f}px;display:block;margin:0 auto 8px">'
            f'<rect width="512" height="512" fill="#04252B"/>'
            f'<path d="{M.PATHS["ring"]}" fill="none" stroke="#FFFFFF" stroke-width="{M.T}" '
            f'stroke-linecap="round"/><path d="{M.PATHS["liquid"]}" fill="#35E0BF"/>'
            f'<path d="{M.PATHS["bar"]}" fill="#FFFFFF"/>'
            + (f'<path d="{M.PATHS["scale"]}" stroke="#FFFFFF" stroke-width="6" '
               f'stroke-linecap="round"/>' if scale else '')
            + f'</svg>{size} px</div>')


def build(root):
    root = pathlib.Path(root)
    plates = sorted((root / "system" / "plates").glob("*.png"))
    store = root / "android" / "play-store-512.png"
    icon180 = root / "web" / "apple-touch-icon-180.png"

    lockups = []
    for kind, tag, note in (("horizontal", "A", "the default — web, print, header"),
                            ("endorsed", "B", "app bar · tight space"),
                            ("square", "C", "splash · avatar · tile"),
                            ("mark", "D", "favicon · notification · stamp")):
        svg, w, h = B.lockup(kind, ink=NAVY, liquid=CYAN, arabic=(kind in ("horizontal", "endorsed", "square")))
        body = svg[svg.index(">", svg.index("<svg")) + 1:svg.rindex("</svg>")]
        lockups.append(f'<figure class="lk"><div class="lkin">'
                       f'<svg viewBox="0 0 {w:.1f} {h:.1f}" style="width:min(100%,{w:.0f}px);'
                       f'height:auto">{body}</svg></div>'
                       f'<figcaption><b>{tag}</b> {kind} · {note}</figcaption></figure>')

    dark_lock = B.lockup("horizontal", ink=WHITE, liquid=CYAN, arabic=True)[0]
    dark_body = dark_lock[dark_lock.index(">", dark_lock.index("<svg")) + 1:dark_lock.rindex("</svg>")]

    facts = __import__("json").loads((root / "FACTS.json").read_text())
    # the footer quotes the verifier and the defect register, read from their own files
    _ev_path = root / "EVIDENCE" / "verify.json"
    _ev = __import__("json").loads(_ev_path.read_text()) if _ev_path.is_file() else {"totals": {}}
    verify_n = _ev.get("totals", {}).get("checks", 0)
    verify_failed = _ev.get("totals", {}).get("failed", 0)
    _reg = root / "validation" / "data" / "defect_register.csv"
    if _reg.is_file():
        import csv as _csv
        _rows = list(_csv.DictReader(_reg.open(encoding="utf-8")))
        defects_closed = sum(1 for r in _rows if r["status"] == "CLOSED")
        defects_deferred = sum(1 for r in _rows if r["status"] == "DEFERRED")
    else:
        defects_closed = defects_deferred = 0
    _wf = next(iter((root / "brand" / "app-icons").rglob("gtc-icons.ttf")), None)
    _icon_font_uri = datauri(_wf) if _wf else "data:font/ttf;base64,"

    # ── the corporate layer, built here so the preview needs no f-string gymnastics
    IOS_ROW = "".join(
        f'<div class="iccell">{img(root / "brand" / "app-icons" / "ios" / f"AppIcon-{sz}.png", f"iOS {sz}", cls="launcher", lazy=False)}'
        f'style="width:{min(sz, 76)}px;height:{min(sz, 76)}px"><span>iOS {sz}</span></div>'
        for sz in (20, 40, 60, 120, 180))
    MAC_ROW = "".join(
        f'<div class="iccell">{img(root / "brand" / "app-icons" / "macos" / f"icon_{sz}x{sz}.png", f"macOS {sz}", cls="launcher", lazy=False)}'
        f'alt="macOS {sz}" style="width:{min(sz, 76)}px;height:{min(sz, 76)}px">'
        f'<span>macOS {sz}</span></div>' for sz in (16, 32, 128))
    FONT_ROW = "".join(
        f'<div class="iccell"><span style="font-family:\'GTC Icons\';font-size:30px;'
        f'color:{INK}">{chr(0xE000 + i)}</span><span>{n}</span></div>'
        for i, n in enumerate(GLYPH_NAMES))
    PICTO_ROW = "".join(
        f'<div class="iccell">{img(root / "system" / "pictograms" / f"{q.stem}@192.png", q.stem, cls="picto")}'
        f'style="width:44px;height:44px;filter:brightness(0) invert(1)"><span>{q.stem}</span></div>'
        for q in sorted((root / "system" / "pictograms").glob("*.svg")))

    html = f"""<!doctype html>
<html lang="en" dir="ltr">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>GTC · identity system v7 · {M.MARK_REV}</title>
<style>
  :root{{--navy:{NAVY};--ink:{INK};--cyan:{CYAN};--teal:{TEAL};--paper:{PAPER};--mist:{MIST};
        --mid:{MID};--low:#84A2BF;--s2:#B9CDE3}}
  *{{box-sizing:border-box}}
  html{{scroll-behavior:smooth}}
  body{{margin:0;background:var(--paper);color:var(--ink);
       font:400 16px/1.6 ui-sans-serif,system-ui,"Segoe UI",Helvetica,Arial,sans-serif;
       -webkit-font-smoothing:antialiased}}
  @font-face{{font-family:'GTC Icons';src:url('{_icon_font_uri}') format('truetype');font-display:block}}
  h1,h2,h3{{margin:0;line-height:1.08;letter-spacing:-.02em;font-weight:700}}
  a{{color:var(--teal)}}
  .wrap{{max-width:1140px;margin:0 auto;padding:0 28px}}
  header.hero{{background:var(--navy);color:#fff;padding:64px 0 72px}}
  .hero .top{{display:flex;align-items:center;gap:14px;font-size:12px;letter-spacing:.16em;
              color:#9FC7E8;text-transform:uppercase}}
  .hero .top b{{color:#fff;letter-spacing:.16em}}
  .hero .markline{{display:flex;flex-wrap:wrap;align-items:center;gap:36px;margin:44px 0 30px}}
  .hero p{{max-width:52ch;color:var(--s2);font-size:17px;margin:0}}
  .chips{{display:flex;flex-wrap:wrap;gap:8px;margin-top:28px}}
  .chip{{border:1px solid rgba(255,255,255,.22);border-radius:999px;padding:6px 13px;font-size:12px;
         letter-spacing:.06em;color:#CFE3F3}}
  .chip b{{color:var(--cyan)}}
  section{{padding:64px 0;border-bottom:1px solid var(--mist)}}
  section.dark{{background:#071A2E;color:#fff;border:0}}
  section.dark h2{{color:#fff}}
  section.dark p,section.dark li{{color:var(--s2)}}
  .eyebrow{{font-size:11px;letter-spacing:.2em;text-transform:uppercase;color:var(--teal);
            margin-bottom:10px}}
  section.dark .eyebrow{{color:#7ADCEF}}
  h2{{font-size:30px;margin-bottom:12px}}
  .lead{{color:var(--mid);max-width:64ch;margin:0 0 30px}}
  .grid{{display:grid;gap:18px}}
  .g4{{grid-template-columns:repeat(4,1fr)}}
  .g8{{grid-template-columns:repeat(8,1fr)}}
  .g3{{grid-template-columns:repeat(3,1fr)}}
  .g2{{grid-template-columns:repeat(2,1fr)}}
  .lk{{margin:0;background:#fff;border:1px solid var(--mist);border-radius:14px;padding:22px}}
  .lkin{{display:flex;align-items:center;justify-content:center;min-height:150px}}
  .lk figcaption{{font-size:12px;color:var(--mid);margin-top:14px;line-height:1.45}}
  .lk figcaption b{{color:var(--ink)}}
  .sw{{border-radius:12px;padding:14px;min-height:104px;display:flex;flex-direction:column;
       justify-content:flex-end;gap:2px;font-size:12px}}
  .sw span{{font-weight:700;letter-spacing:.08em;text-transform:uppercase;font-size:11px}}
  .sw code{{font:500 11px/1.2 ui-monospace,Menlo,monospace}}
  .sw em{{font-style:normal;font-size:10.5px;opacity:.9}}
  .ratios{{display:grid;grid-template-columns:repeat(3,1fr);gap:6px 22px;font-size:12.5px;
           color:var(--mid);margin-top:22px}}
  .ratios div{{display:flex;justify-content:space-between;border-bottom:1px solid #EAF1F8;
               padding-bottom:3px}}
  .ratios b{{color:var(--ink);font-weight:600}}
  .ok{{color:#0E7C4A}} .no{{color:#B42318}}
  .spec{{background:#fff;border:1px solid var(--mist);border-radius:14px;padding:26px 28px}}
  .spec .row{{display:flex;align-items:baseline;gap:16px;flex-wrap:wrap}}
  .spec .lab{{font-size:11px;letter-spacing:.14em;text-transform:uppercase;color:var(--mid);
              width:100%}}
  .ar{{direction:rtl;text-align:right}}
  .gaugecell{{text-align:center;color:var(--s2);font-size:12px}}
  .gaugecell b{{display:block;color:#fff;font-size:14px;margin-top:6px;letter-spacing:.02em}}
  .grid3{{display:grid;grid-template-columns:repeat(4,1fr);gap:16px}}
  .motif img{{width:100%;border-radius:12px;display:block;background:#04252B}}
  .motif figcaption{{font-size:11px;color:var(--mid);margin-top:7px;letter-spacing:.02em}}
  .plates img{{width:100%;border:1px solid var(--mist);border-radius:12px;background:#fff;
               display:block}}
  .plates figure{{margin:0 0 22px}}
  .plates figcaption{{font-size:12px;color:var(--mid);margin-top:8px}}
  .icrow{{display:flex;flex-wrap:wrap;gap:26px;align-items:center}}
  .iccell{{text-align:center;font-size:11px;color:var(--mid)}}
  .iccell svg{{display:block;margin:0 auto 8px}}
  footer{{background:var(--navy);color:var(--s2);padding:44px 0;font-size:13px}}
  footer b{{color:#fff}}
  .kv{{display:grid;grid-template-columns:repeat(2,1fr);gap:4px 30px;font-size:13px;
       color:var(--s2);margin-top:18px}}
  .kv span{{display:flex;justify-content:space-between;border-bottom:1px solid rgba(255,255,255,.1);
            padding:4px 0}}
  .kv i{{font-style:normal;color:#fff}}
  @media (max-width:860px){{.g4,.g8,.g3,.g2,.ratios{{grid-template-columns:repeat(2,1fr)}}}}
</style>
</head>
<body>
<header class="hero">
  <div class="wrap">
    <div class="top"><b>GTC</b><span>·</span><span>identity system v7</span><span>·</span>
      <span>{M.MARK_REV}</span></div>
    <div class="markline">
      {mark_svg(WHITE, CYAN, 168)}
      <div>
        <h1 style="font-size:44px;letter-spacing:-.03em">An instrument that holds a liquid.</h1>
        <p style="margin-top:14px">The bar of the G is the liquid's surface — and because it
        crosses the centre, the vessel is exactly half full, by symmetry rather than by
        approximation. The graduations on the wall are the real volume scale. The G of the
        wordmark is this same drawing.</p>
      </div>
    </div>
    <div class="chips">
      <span class="chip">pen <b>{M.T:.0f}</b></span>
      <span class="chip">radius <b>{M.R:.0f}</b></span>
      <span class="chip">terminal <b>{M.TERM:.0f}</b></span>
      <span class="chip">level <b>50.000 % by symmetry</b></span>
      <span class="chip">scale <b>9 levels</b></span>
      <span class="chip">cut <b>T ÷ 1.8</b></span>
      <span class="chip">hash <b>{M.MARK_HASH[:8]}</b></span>
    </div>
  </div>
</header>

<section>
  <div class="wrap">
    <div class="eyebrow">01 · the mark</div>
    <h2>One drawing, four configurations</h2>
    <p class="lead">Every lockup below is generated from <code>mark2.py</code>. The descriptor
    and the Arabic line are outlined at the width the wordmark measures, so nothing can drift
    between a favicon and a banner.</p>
    <div class="grid g2">{''.join(lockups)}</div>
  </div>
</section>

<section class="dark">
  <div class="wrap">
    <div class="eyebrow">02 · on the brand ground</div>
    <h2>The reverse, with the Arabic line</h2>
    <p class="lead">White ring, mint liquid, copper descriptor. The Arabic is IBM Plex Sans
    Arabic, outlined, and never tracked — tracking breaks Arabic joining.</p>
    <div style="max-width:760px">
      <svg viewBox="0 0 {B.lockup('horizontal', ink=WHITE, liquid=CYAN, arabic=True)[1]:.0f} {B.lockup('horizontal', ink=WHITE, liquid=CYAN, arabic=True)[2]:.0f}"
           style="width:100%;height:auto" role="img"><title>GTC lockup, reverse, bilingual</title>
        {dark_body}</svg>
    </div>
    <div class="grid g4" style="margin-top:44px">
      <div class="gaugecell">{gauge_svg(62)}<b>62.000 %</b>diesel</div>
      <div class="gaugecell">{gauge_svg(86)}<b>86.000 %</b>water</div>
      <div class="gaugecell">{gauge_svg(34)}<b>34.000 %</b>oil</div>
      <div class="gaugecell">{gauge_svg(12)}<b>12.000 %</b>below warning</div>
    </div>
    <p class="lead" style="margin-top:26px">The gauge is the mark with a number attached: the
    liquid is solved by area, so 62 % is 62 % of the counter, not 62 % of the height.</p>
  </div>
</section>

<section>
  <div class="wrap">
    <div class="eyebrow">03 · colour</div>
    <h2>Six frozen roles, every ratio measured</h2>
    <p class="lead">Two primaries — petrol and mint — plus copper and chalk. The lowest text pair
    in the system is <b>{facts['colour']['lowest_text_pair']['pair']}</b> at
    <b>{facts['colour']['lowest_text_pair']['ratio']} : 1</b>. White on mint is
    {facts['colour']['forbidden']['ratio']} : 1 and is recorded as forbidden.</p>
    <div class="grid g3" style="grid-template-columns:repeat(6,1fr)">
      {''.join(swatch(k, v) for k, v in K.BRAND.items())}
    </div>
    <div class="ratios">
      {''.join(f'<div><span>{k}</span><b>{v["ratio"]:.2f}</b></div>'
               for k, v in sorted(K.T['contrast'].items(), key=lambda kv: kv[1]['ratio'])
               if v['text'])[:0]}
      {''.join(f'<div><span>{k}</span><b>{v["ratio"]:.2f}</b></div>'
               for k, v in sorted(((k, v) for k, v in K.T['contrast'].items() if v['text']),
                                  key=lambda kv: kv[1]['ratio']))}
    </div>
  </div>
</section>

<section>
  <div class="wrap">
    <div class="eyebrow">04 · type</div>
    <h2>Manrope · IBM Plex Sans Arabic</h2>
    <p class="lead">Chosen by audition on the real lockup, then measured: Manrope's circled G
    mirrors the ring, and IBM Plex Arabic keeps the flat-pen rhythm of the Latin. Both are
    outlined in every asset.</p>
    <div class="spec">
      <div class="row"><span class="lab">display · Manrope 700 · −2 %</span>
        {specimen("Volume made simple", "latin", 54, INK, -0.02)}</div>
      <div class="row" style="margin-top:18px"><span class="lab">body · Manrope 400</span>
        {specimen("Capacity 12 500 L · 62.000 % full · diesel", "latin_reg", 20, INK)}</div>
      <div class="row ar" style="margin-top:22px;direction:rtl">
        <span class="lab">Arabic display · IBM Plex Sans Arabic 700</span>
        {specimen("حاسبة خزانات السوائل", "ar", 44, INK, rtl=True)}</div>
      <div class="row ar" style="margin-top:14px;direction:rtl">
        <span class="lab">Arabic UI · numbers through bidi, not reversal</span>
        {specimen("سعة 12 500 لتر · 62.000 %", "ar_reg", 22, INK, rtl=True)}</div>
    </div>
  </div>
</section>

<section>
  <div class="wrap">
    <div class="eyebrow">05 · icons</div>
    <h2>One pen, sixteen glyphs</h2>
    <p class="lead">24-unit grid, one 2.5-unit pen at 16 / 20 / 24 px and 2.7 at 32 px, round caps.
    Below 20 px three glyphs drop a feature — and below 64 px the mark itself drops its
    graduations, because at 16 px a graduation is 0.31 px: a smudge, not a scale.</p>
    <div class="icrow" style="background:var(--navy);border-radius:14px;padding:26px 30px">
      {''.join(f'<div class="iccell" style="color:#B9CDE3"><svg viewBox="0 0 24 24" width="30" height="30" style="color:#fff">{glyph_body(n, 2.5)}</svg>{n}</div>' for n in GLYPHS)}
    </div>
    <div class="icrow" style="margin-top:26px;background:#fff;border:1px solid var(--mist);border-radius:14px;padding:26px 30px">
      {''.join(f'<div class="iccell"><svg viewBox="0 0 24 24" width="16" height="16" style="color:{INK}">{glyph_body(n, 2.5, simple=True)}</svg>{n}</div>' for n in GLYPHS)}
      <div class="iccell" style="margin-left:auto;max-width:34ch;text-align:left">
        the same sixteen at 16 px — the size a tab bar actually uses</div>
    </div>
  </div>
</section>

<section>
  <div class="wrap">
    <div class="eyebrow">06 · the icon at true size</div>
    <h2>The instrument has a resolution limit</h2>
    <p class="lead">A graduation is 6 units of a 308-unit mark: 0.31 px at a 16 px favicon, 0.62 px
    at 32, 0.94 px at 48. The shipped assets therefore draw the scale only from <b>64 px</b>, where
    a tick is <b>1.25 px</b> — the first size on which a tick is a tick — and keep the bar, which is
    the part that still reads as a surface. It is a rule in the build, not a retouch.</p>
    <div style="display:flex;gap:26px;align-items:flex-end;flex-wrap:wrap;background:#fff;
                border:1px solid var(--mist);border-radius:14px;padding:26px 30px">
      {''.join(icon_cell(sz) for sz in (16, 24, 32, 48, 64, 96, 128, 512))}
    </div>
  </div>
</section>

<section>
  <div class="wrap">
    <div class="eyebrow">07 · the material library</div>
    <h2>Motifs, patterns, variants — all from one drawing</h2>
    <p class="lead">A motif that could not be rebuilt from <code>mark3</code> is a second drawing, and
    a second drawing drifts. So every pattern below is generated from the mark's own numbers:
    pen 44 · radius 132 · tick 6 · aperture 48° · the chord function. They are monochrome —
    they take the accent of the ground they sit on.</p>
    <div class="grid3">
      {''.join(f'<figure class="motif">{img(p, p.stem)}<figcaption>{p.stem}</figcaption></figure>' for p in sorted((root / "patterns").glob("*@512.png"))[:8])}
    </div>
    <div class="icrow" style="margin-top:26px;background:var(--navy);border-radius:14px;padding:26px 30px">
      {''.join(f'<div class="iccell">{img(p, p.stem, style="width:64px;height:64px")}</div>' for p in sorted((root / "motifs").glob("*@512.png")))}
    </div>
    <p class="lead" style="margin-top:18px">Mark variants ship as ten recorded ground/ink pairs
    (<code>brand/mark-variants/variants.json</code>), the four permitted gradients as SVG and CSS,
    and the Windows tiles at 44 · 150 · 310 plus wide, small, large and splash.</p>
  </div>
</section>

<section>
  <div class="wrap">
    <div class="eyebrow">08 · the corporate layer</div>
    <h2>What an organisation actually asks for</h2>
    <p class="lead">Launchers for iOS, macOS, Windows and the PWA — each on its own safe margin
    (iOS at 78 %, macOS at 62 %, maskable at 54 %); six social formats; three plaquettes;
    four documents; six colour exports; a TTF of the sixteen glyphs with every stroke expanded
    to an outline; sixteen pictograms; and a brand-audit workbook generated from the tree.</p>
    <div class="icrow" style="background:var(--navy);border-radius:14px;padding:26px 30px">
      {IOS_ROW}
      {MAC_ROW}
    </div>
    <div class="icrow" style="margin-top:20px;background:#fff;border:1px solid var(--mist);border-radius:14px;padding:26px 30px">
      {FONT_ROW}
    </div>
    <p class="lead" style="margin-top:14px">The row above is not SVG: it is <code>gtc-icons.ttf</code>
    typed as text, in the colour of the text — 16 glyphs at U+E000…, strokes expanded so nothing
    disappears at 12 px.</p>
    <div class="icrow" style="margin-top:20px;background:#04252B;border-radius:14px;padding:26px 30px">
      {PICTO_ROW}
    </div>
  </div>
</section>

<section>
  <div class="wrap">
    <div class="eyebrow">09 · the plates</div>
    <h2>Thirteen proofs</h2>
    <p class="lead">Each plate measures something. They are in <code>system/plates/</code> as
    SVG and PNG — and all thirteen also ship as a vector handbook,
    <code>GTC-v7-handbook.pdf</code>, with no font dependency at all.</p>
    <div class="plates">
      {''.join(f'<figure>{img(p, p.stem)}<figcaption>{p.stem}</figcaption></figure>' for p in plates)}
    </div>
  </div>
</section>

<footer>
  <div class="wrap">
    <b>GTC · GamalTankCalc</b> — identity system v7. Generated by the shipped tools:
    <code>mark3</code> (geometry) · <code>type2</code> (HarfBuzz outlines + bidi) ·
    <code>tokens3</code> (measured tokens) · <code>brand3</code> (lockups) ·
    <code>canvas3</code> (plates, collision-guarded) · <code>assets3</code> (every shipped file) ·
    <code>android7</code> (the icon package) · <code>print7</code> (PDF/X-4, CMYK).
    <div class="kv">
      <span>mark hash <i>{M.MARK_HASH}</i></span>
      <span>files <i>{facts['files']['svg']} svg · {facts['files']['png']} png</i></span>
      <span>lowest text pair <i>{facts['colour']['lowest_text_pair']['ratio']} : 1</i></span>
      <span>verifier <i>{verify_n} checks · {verify_failed} failed</i></span>
      <span>defects <i>{defects_closed} closed · {defects_deferred} deferred</i></span>
    </div>
  </div>
</footer>
</body>
</html>
"""
    out = root / "preview.html"
    out.write_text(html, encoding="utf-8")
    return out


if __name__ == "__main__":
    p = build(sys.argv[1] if len(sys.argv) > 1 else str(DEFAULT_ROOT))
    print(f"preview → {p} ({p.stat().st_size / 1024:.0f} KB)")
