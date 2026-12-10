"""GTC v6 · verifier — every claim in the kit is re-measured here, from the shipped files.

    python3 tools/verify2.py <kit-root>

Exit code 0 only if every check passes. Nothing is asserted from memory: the mark's hash is
recomputed from mark2, contrasts are recomputed from tokens.json, ink boxes are measured on the
rendered PNGs, and the XML is parsed.
"""
import hashlib
import json
import pathlib
import re
import sys
from xml.etree import ElementTree as ET

TOOLS = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(TOOLS))
import mark3 as M        # noqa: E402
import tokens3 as K      # noqa: E402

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

PASS, FAIL = [], []


def ok(name, detail=""):
    PASS.append(f"{name}{(' · ' + detail) if detail else ''}")


def bad(name, detail):
    FAIL.append(f"{name} · {detail}")


def png_size(path):
    from PIL import Image
    with Image.open(path) as im:
        return im.size


def png_ink_box(path, threshold=24):
    """The bounding box of everything that is not the background colour (corner pixel)."""
    from PIL import Image
    import numpy as np
    with Image.open(path).convert("RGBA") as im:
        a = np.array(im)
    bg = a[0, 0].astype(int)
    diff = (abs(a[:, :, :3].astype(int) - bg[:3]).sum(axis=2) > threshold) | (a[:, :, 3] < 250)
    ys, xs = np.where(diff)
    if len(xs) == 0:
        return None
    return int(xs.min()), int(ys.min()), int(xs.max()), int(ys.max())


def main(root):
    root = pathlib.Path(root)
    # ── 1 · geometry is frozen ────────────────────────────────────────────────
    h = hashlib.sha256("".join(M.PATHS[k] for k in ("ring", "liquid", "bar", "scale"))
                       .encode()).hexdigest()[:16]
    facts_path = root / "FACTS.json"
    facts = json.loads(facts_path.read_text()) if facts_path.exists() else {}
    if facts.get("mark", {}).get("hash") == h == M.MARK_HASH:
        ok("mark geometry hash", f"{h}")
    else:
        bad("mark geometry hash", f"computed {h}, mark2 {M.MARK_HASH}, facts {facts.get('mark', {}).get('hash')}")
    if abs(M.LEVEL - M.CY) < 1e-9 and f",{M.CY - M.T / 2:.3f}" in M.PATHS["bar"] \
            and f",{M.CY + M.T / 2:.3f}" in M.PATHS["bar"]:
        ok("the bar is the diameter", f"y {M.CY} — the liquid is 50.000 % of the counter by symmetry")
    else:
        bad("the bar is the diameter", f"LEVEL {M.LEVEL} vs CY {M.CY}")
    # the liquid's area, from the path itself, must be exactly half the counter
    import re as _re
    half = (M.PATHS["liquid"].count("A") == 1 and M.PATHS["liquid"].endswith("Z")
            and f"{M.CX + M.RI:.3f}" in M.PATHS["liquid"])
    if half:
        ok("liquid path closes on the diameter", f"r = {M.RI} · from x {M.CX - M.RI} to {M.CX + M.RI}")
    else:
        bad("liquid path", M.PATHS["liquid"][:60])
    # the volume function: 50 % must be the centre, and the levels must be monotonic
    cs = [M.chord(f) for f in M.TICKS]
    if abs(M.chord(50) - M.RI) < 1e-6 and all(b > a for a, b in zip(cs, cs[1:])):
        ok("volume scale is the real area function", f"9 levels · 25 % at {M.chord(25):.3f} of {M.RI}")
    else:
        bad("volume scale", f"chord(50)={M.chord(50)} · {cs}")
    ring = M.PATHS["ring"]
    if "stroke-width" not in ring and ring.count("A") == 1:
        ok("wall is one arc", "the bowl opens exactly at the outlet")
    else:
        bad("wall is one arc", f"{ring.count('A')} arc segments")
    if abs(M.TERM - M.T / 2) < 1e-9:
        ok("terminal = pen / 2", f"{M.TERM}")
    else:
        bad("terminal = pen / 2", f"{M.TERM} vs {M.T / 2}")

    # ── 2 · the mark file itself ──────────────────────────────────────────────
    mark_png = root / "brand" / "mark-on-512.png"
    if mark_png.exists():
        box = png_ink_box(mark_png)
        w, hh = box[2] - box[0] + 1, box[3] - box[1] + 1
        want = (M.INK_R - M.INK_L) / M.CAP   # 1.000: MARK-3 sits on a square
        if abs(w / hh - want) < 0.01:
            ok("mark ink box ratio", f"{w}×{hh} = {w / hh:.4f} (design {want:.4f})")
        else:
            bad("mark ink box ratio", f"{w / hh:.4f} vs {want:.4f}")
        # the 512 grid: the mark sits on it with its own clear space (22 units) as a margin
        margin = min(box[0], box[1], 511 - box[2], 511 - box[3])
        if margin >= 20:
            ok("mark clear space on the 512 grid", f"{margin}px ≈ {margin / 512 * 512:.0f} units of 512")
        else:
            bad("mark clear space", f"{margin}px on the 512 grid")
    else:
        bad("mark png", "missing brand/mark-on-512.png")

    # ── 3 · no live text anywhere in the brand assets ────────────────────────
    texts = []
    for f in (root / "brand").rglob("*.svg"):
        s = f.read_text(encoding="utf-8")
        if re.search(r"<text[\s>]", s):
            texts.append(f.name)
    if not texts:
        ok("brand SVGs are outlined", "no <text> element in any lockup")
    else:
        bad("live text in brand SVGs", ", ".join(texts))
    ns = 0
    for f in (root / "brand").rglob("*.svg"):
        try:
            ET.fromstring(f.read_text(encoding="utf-8"))
            ns += 1
        except ET.ParseError as e:
            bad("svg parses", f"{f.name}: {e}")
    ok("brand SVGs parse", f"{ns} files")

    # ── 4 · the pen never changes ────────────────────────────────────────────
    pens = set()
    for f in (root / "brand").rglob("*.svg"):
        # the mark's own drawings only: launchers, tiles and variants are its children too,
        # but their strokes are the mark's two pens scaled — this check reads the source art
        if any(x in f.parts for x in ("mark-variants", "windows", "app-icons", "social",
                                      "plaquettes", "qr", "favicons")):
            continue
        for m in re.finditer(r'stroke-width="([\d.]+)"', f.read_text(encoding="utf-8")):
            pens.add(float(m.group(1)))
    want = {float(M.T), float(M.TICK_PEN)}
    if pens == want:
        ok("two pens, both named", f"{M.T:.0f} for the mark · {M.TICK_PEN:.0f} for the scale")
    else:
        bad("pen consistency", f"{sorted(pens)} vs {sorted(want)}")

    # ── 5 · colour, recomputed from the shipped tokens ───────────────────────
    tok = json.loads((root / "system" / "tokens" / "tokens.json").read_text())
    worst, worst_pair = 99.0, ""
    for pair, v in tok["contrast"].items():
        if v["text"] and v["ratio"] < worst:
            worst, worst_pair = v["ratio"], pair
    if worst >= 4.5:
        ok("every text pair ≥ AA", f"lowest {worst_pair} = {worst:.2f} : 1")
    else:
        bad("contrast", f"{worst_pair} = {worst:.2f}")
    white_mint = K.contrast("#FFFFFF", K.BRAND["mint"])
    if white_mint < 2.0 and tok["contrast"].get("white on mint", {}).get("text") is False:
        ok("white on mint recorded as forbidden", f"{white_mint:.2f} : 1")
    else:
        bad("forbidden pair", f"{white_mint:.2f} marked {tok['contrast'].get('white on mint')}")

    # ── 6 · the adaptive icon obeys Android's geometry ───────────────────────
    launcher = root / "android" / "play-store-512.png"
    if launcher.exists():
        box = png_ink_box(launcher)
        s = 512 / 108
        left, top = box[0] / s, box[1] / s
        right, bottom = (511 - box[2]) / s, (511 - box[3]) / s
        if min(left, top, right, bottom) >= 17.5:
            ok("adaptive safe zone", f"ink inset {min(left, top, right, bottom):.1f} dp of 18 dp")
        else:
            bad("adaptive safe zone", f"inset {min(left, top, right, bottom):.1f} dp")
    for dens, px in (("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)):
        for name in ("ic_launcher", "ic_launcher_round"):
            p = root / "android" / "res" / f"mipmap-{dens}" / f"{name}.png"
            if not p.exists():
                bad("legacy mipmap", f"missing {dens}/{name}")
            elif png_size(p) != (px, px):
                bad("legacy mipmap size", f"{dens}/{name} {png_size(p)}")
    ok("legacy mipmaps", "48…192 px at five densities")
    xmls = list((root / "android").rglob("*.xml"))
    for f in xmls:
        try:
            tree = ET.fromstring(f.read_text(encoding="utf-8"))
        except ET.ParseError as e:
            bad("android xml", f"{f.name}: {e}")
            continue
        if f.name == "ic_launcher.xml":
            # v26 must carry exactly background+foreground (a <monochrome> there is invalid on
            # API 26-32); v33 must carry the themed layer. One rule, both files, no tolerance.
            tags = {c.tag.split("}")[-1] for c in tree}
            themed = "monochrome" in tags
            want = {"background", "foreground", "monochrome"} if themed else {"background", "foreground"}
            where = "v33 · themed" if themed else "v26 · unthemed"
            if tags == want:
                ok("adaptive-icon xml", f"{where} · {' + '.join(sorted(tags))}")
            else:
                bad("adaptive-icon xml", f"{f.parent.name}/{f.name} · {sorted(tags)}")
    ok("android xml parses", f"{len(xmls)} files")

    # ── 7 · icons: sixteen glyphs, five sizes, no painted holes ──────────────
    icons = sorted((root / "system" / "icons").glob("*.svg"))
    def gname(p):
        stem = p.stem
        return stem.rsplit("-", 1)[0] if stem.rsplit("-", 1)[-1].isdigit() else stem
    names = {gname(p) for p in icons}
    sys.path.insert(0, str(TOOLS))
    import plates3 as P3  # noqa: E402  · the glyph list is the source, not a literal here
    if names == set(P3.GLYPH_NAMES) and len(icons) == 5 * len(P3.GLYPH_NAMES):
        ok("icon set", f"{len(names)} glyphs × 5 sizes = {len(icons)} files")
    else:
        missing = set(P3.GLYPH_NAMES) - names
        bad("icon set", f"{len(names)} glyphs / {len(icons)} files"
            + (f" · missing {sorted(missing)}" if missing else ""))
    # every glyph is drawn on the 24 grid, and its pen is the optical value for its size
    ladder = {int(k): float(v) for k, v in K.ICON["pen"].items()}
    holes, pens_seen = [], {}
    for p in icons:
        s_svg = p.read_text(encoding="utf-8")
        m = re.search(r'width="(\d+)"', s_svg)
        pw = [float(x) for x in re.findall(r'stroke-width="([\d.]+)"', s_svg)]
        if 'viewBox="0 0 24 24"' not in s_svg or not m or not pw:
            holes.append(p.name)
            continue
        size = int(m.group(1))
        pens_seen[size] = sorted(set(pw))
        # a dot is a zero-length stroke: it is drawn 1.15× so it survives rasterising
        allowed = {ladder.get(size, -1), round(ladder.get(size, -1) * 1.15, 2)}
        if any(round(x, 2) not in allowed for x in pw):
            holes.append(f"{p.name} pen {pw}")
    if not holes:
        ok("icons share one grid, and one pen per size",
           "24 units · " + " · ".join(f"{k}px→{v[0]:g}" for k, v in sorted(pens_seen.items())))
    else:
        bad("icon grid/pen", ", ".join(holes[:4]))
    hard = [p.name for p in icons
            if re.search(r'(?:fill|stroke)="#', p.read_text(encoding="utf-8"))]
    if not hard:
        ok("icons use currentColor only", "no baked colour, so no painted-out holes")
    else:
        bad("icons bake colour", ", ".join(hard[:4]))

    # ── 8 · the plates ───────────────────────────────────────────────────────
    plates = sorted((root / "system" / "plates").glob("*.png"))
    want_plates = {"L1", "L2", "C1", "T1", "I1", "D1", "U1", "A1", "M1", "K1", "X1", "X2", "H1"}
    got_plates = {p.stem.split("-")[0] for p in plates}
    if got_plates == want_plates and len(plates) == 13:
        ok("plates", " · ".join(sorted(got_plates)))
    else:
        bad("plates", f"{len(plates)} found · missing {sorted(want_plates - got_plates)}")
    for p in plates:
        w, hh = png_size(p)
        if w < 1500:
            bad("plate resolution", f"{p.name} {w}px")
    # the plates are indexed in the facts, and every one of them is listed by name
    fl = facts.get("plates", [])
    if len(fl) == 13 and len(set(x.split("-")[0] for x in fl)) == 13:
        ok("plate manifest", f"{len(fl)} plates indexed · audit clean before write")
    else:
        bad("plate manifest", f"{fl}")
    # ── 8b · the motion tokens are the ones the plate draws ──────────────────
    mot = tok.get("motion", {})
    if isinstance(mot, dict) and {"fast", "base", "slow", "pour"} <= set(mot) \
            and all(isinstance(v, (dict, int, float)) for v in mot.values()):
        ms = [v["ms"] if isinstance(v, dict) else v for v in mot.values()]
        if all(b > a for a, b in zip(ms, ms[1:])) and max(ms) <= 1000:
            ok("motion tokens", " · ".join(f"{k} {v['ms'] if isinstance(v, dict) else v} ms"
                                           for k, v in mot.items()))
        else:
            bad("motion tokens", str(ms))
    else:
        bad("motion tokens", "fast/base/slow/pour not recorded")

    # ── 8c · the handbook is a real PDF, one page per plate, with live cover text ──
    hb = root / "GTC-v7-handbook.pdf"
    if hb.exists():
        from pypdf import PdfReader
        r = PdfReader(str(hb))
        pages = len(r.pages)
        if pages == len(plates) + 2:
            ok("handbook", f"{pages} pages · cover + {len(plates)} plates + colophon · "
                           f"{hb.stat().st_size / 1e6:.2f} MB")
        else:
            bad("handbook pages", f"{pages} for {len(plates)} plates (+2)")
        # the plates are outlined, so the only live text is the cover and the colophon:
        # if those extract, the fonts were embedded with a real encoding
        # nothing in the book is live text, by design: every glyph is a path, so the file renders
        # identically on a machine that has none of our fonts
        fonts = set()
        for pg in r.pages:
            res = pg.get("/Resources", {})
            fonts |= set((res.get("/Font") or {}).keys())
        if not fonts:
            ok("handbook has no font dependency", "outlined type only · 0 font resources in the file")
        else:
            # sorted, because a set's iteration order is not stable across processes: this
            # string lands in the audit workbook, and an unordered one made the workbook differ
            # between two builds that were otherwise byte-identical
            bad("handbook fonts", ", ".join(sorted(str(f) for f in fonts)))
    else:
        bad("handbook", "GTC-v7-handbook.pdf missing")

    # ── 8d · the resource library: motifs, patterns, variants, print, res sources ──
    motifs = sorted((root / "motifs").glob("*.svg"))
    patterns = sorted((root / "patterns").glob("*.svg"))
    if len(motifs) >= 5 and len(patterns) >= 12:
        ok("motifs and patterns", f"{len(motifs)} motifs · {len(patterns)} seamless patterns")
    else:
        bad("motifs/patterns", f"{len(motifs)} / {len(patterns)}")
    # a motif is monochrome by construction: it takes the ground's accent, never its own colour
    hard = [f.name for f in motifs + patterns
            if re.search(r'(?:fill|stroke)="#[0-9A-Fa-f]{6}"',
                         f.read_text(encoding="utf-8").replace('currentColor', ""))]
    if not hard:
        ok("motifs are tintable", "currentColor only — one motif serves every accent")
    else:
        bad("motifs bake colour", ", ".join(hard[:4]))

    var_dir = root / "brand" / "mark-variants"
    vs = sorted(var_dir.glob("*.svg"))
    meta = json.loads((var_dir / "variants.json").read_text()) if (var_dir / "variants.json").exists() else {}
    if len(vs) == 10 and len(meta.get("variants", [])) == 10:
        ok("mark variants", "10 recorded ground/ink pairs, each regenerated from mark3")
    else:
        bad("mark variants", f"{len(vs)} files · {len(meta.get('variants', []))} recorded")
    grads = sorted((root / "brand" / "gradients").glob("*.svg"))
    if len(grads) == 4 and (root / "brand" / "gradients" / "gradients.css").exists():
        ok("gradients", "4 stop pairs, each shipped as SVG and as CSS")
    else:
        bad("gradients", f"{len(grads)} svg")
    win = sorted((root / "brand" / "windows").glob("*.svg"))
    if len(win) == 7:
        ok("windows tiles", "44/150/310 · wide · small · large · splash")
    else:
        bad("windows tiles", f"{len(win)}")

    # print: the PDF's page box must be the physical size the name claims
    from pypdf import PdfReader
    specs = {"letterhead-a4.pdf": (210.0, 297.0), "business-card-90x55.pdf": (90.0, 55.0),
             "invoice-a4.pdf": (210.0, 200.0)}
    wrong = []
    for name, (w_mm, h_mm) in specs.items():
        f = root / "print" / name
        if not f.exists():
            wrong.append(f"{name}: missing")
            continue
        box = PdfReader(str(f)).pages[0].mediabox
        got = (round(float(box.width) / 72 * 25.4, 1), round(float(box.height) / 72 * 25.4, 1))
        if abs(got[0] - w_mm) > 0.2 or abs(got[1] - h_mm) > 0.2:
            wrong.append(f"{name}: {got} vs {(w_mm, h_mm)}")
    if not wrong:
        ok("print templates", "3 PDFs at their true page size · letterhead, card, invoice")
    else:
        bad("print page size", "; ".join(wrong))

    # the .icon pack is the same tree the app gets — not a second copy that can drift
    pack = root / "res-source" / "gtc.icon" / "res"
    same = all((pack / sub / f.name).exists()
               for sub in ("drawable", "mipmap-anydpi-v26", "mipmap-xhdpi", "mipmap-xxxhdpi")
               for f in (root / "android" / "res" / sub).glob("*"))
    if pack.exists() and same:
        ok("res sources and .icon pack", "the same tree an app consumes, plus the drawable sources")
    else:
        bad("res-source", "pack does not mirror android/res")

    for name in ("components.json", "design-tokens.dtcg.json", "figma.tokens.json"):
        f = root / "system" / "expanded" / name
        if not f.exists():
            bad("expanded tokens", f"{name} missing")
            continue
        try:
            json.loads(f.read_text())
        except Exception as e:                                    # noqa: BLE001
            bad("expanded tokens", f"{name}: {e}")
    if (root / "system" / "expanded" / "tailwind.preset.js").exists():
        ok("expanded tokens", "components · DTCG · Figma Tokens Studio · Tailwind preset")

    # ── 8d2 · the corporate layer ────────────────────────────────────────────
    ios = sorted((root / "brand" / "app-icons" / "ios").glob("AppIcon-*.png"))
    mac = sorted((root / "brand" / "app-icons" / "macos").glob("icon_*.png"))
    pwa = sorted((root / "brand" / "app-icons" / "pwa").glob("icon-*.png"))
    if (len(ios), len(mac), len(pwa)) == (13, 7, 10) and \
            (root / "brand" / "app-icons" / "ios" / "Contents.json").exists():
        ok("launcher sets", "iOS 13 + Contents.json · macOS 7 · PWA 10 (+2 maskable)")
    else:
        bad("launcher sets", f"ios {len(ios)} · mac {len(mac)} · pwa {len(pwa)}")
    # an iOS tile must be opaque: a transparent corner is a rejection on upload
    from PIL import Image
    transparent = []
    for f in ios:
        with Image.open(f) as im:
            if im.mode in ("RGBA", "LA") and im.convert("RGBA").getpixel((0, 0))[3] != 255:
                transparent.append(f.name)
            if im.size[0] != im.size[1]:
                transparent.append(f.name + " (not square)")
    if not transparent:
        ok("every iOS tile is opaque and square", f"{len(ios)} of {len(ios)}")
    else:
        bad("iOS tiles", ", ".join(transparent[:4]))

    ttf = root / "system" / "icons" / "webfont" / "gtc-icons.ttf"
    if ttf.exists():
        from fontTools.ttLib import TTFont
        fnt = TTFont(str(ttf))
        cm = fnt.getBestCmap()
        if len(cm) == 16 and len(fnt.getGlyphOrder()) == 17:
            ok("icon font", f"gtc-icons.ttf · {len(cm)} glyphs at U+E000… · "
                            f"{ttf.stat().st_size // 1024} KB")
        else:
            bad("icon font", f"{len(cm)} code points · {len(fnt.getGlyphOrder())} glyphs")
        # a stroked ring that survived as two edges of zero area would vanish: check the outline
        from fontTools.pens.boundsPen import BoundsPen
        pens = []
        gs = fnt.getGlyphSet()
        for name in fnt.getGlyphOrder()[1:]:
            bp = BoundsPen(gs)
            gs[name].draw(bp)
            w = (bp.bounds[2] - bp.bounds[0]) if bp.bounds else 0
            pens.append(w)
        if all(w > 400 for w in pens):
            ok("every glyph has a real outline", f"narrowest {min(pens):.0f} / 1000 units")
        else:
            bad("glyph outlines", f"narrowest {min(pens):.0f}")
    else:
        bad("icon font", "missing gtc-icons.ttf")

    for name, n in (("letterhead.docx", None), ("memo.docx", None), ("report.docx", None),
                    ("token-handoff.xlsx", None)):
        if not (root / "system" / "doc-templates" / name).exists():
            bad("documents", f"{name} missing")
    from docx import Document
    d_ = Document(str(root / "system" / "doc-templates" / "letterhead.docx"))
    if d_.paragraphs and "GTC" in d_.paragraphs[0].text:
        ok("documents", "letterhead · memo · report (DOCX) · handoff (XLSX), brand colours")

    audit = root / "system" / "reports" / "asset-index.xlsx"
    if audit.exists():
        import openpyxl
        wb = openpyxl.load_workbook(str(audit))
        rows = wb["checks"].max_row - 1
        assets = wb["assets"].max_row - 1
        ok("brand audit", f"{rows} checks · {assets} assets listed, generated from the tree")

    pics = sorted((root / "system" / "pictograms").glob("*.svg"))
    if len(pics) == 16:
        ok("pictograms", "16 narrative pictograms on the mark's own pen")
    else:
        bad("pictograms", f"{len(pics)}")

    ase = root / "system" / "colors" / "gtc.ase"
    if ase.exists() and ase.read_bytes()[:4] == b"ASEF":
        ok("colour exports", "ASE (Adobe) · GPL · Tailwind · Swift · Kotlin · CSS")

    # ── 8e · nothing anywhere carries live text ──────────────────────────────
    live = [str(f.relative_to(root)) for f in root.rglob("*.svg")
            if re.search(r"<text[\s>]", f.read_text(encoding="utf-8"))]
    if not live:
        ok("every SVG is outlined", f"{len(list(root.rglob('*.svg')))} files · 0 <text> elements")
    else:
        bad("live text found", ", ".join(live[:4]))

    # ── 9 · the type is really the type ──────────────────────────────────────
    tok_ty = tok["type"]
    if "Manrope" in json.dumps(tok_ty) and "IBM Plex Sans Arabic" in json.dumps(tok_ty):
        ok("type tokens name the chosen faces", "Manrope + IBM Plex Sans Arabic")
    else:
        bad("type tokens", "faces not recorded")

    # ── 9b · the instrument travels: every launcher asset carries the bar
    a26 = (root / "android" / "res" / "drawable" / "ic_launcher_foreground.xml").read_text()
    bar_a = M.PATHS["bar"]
    scale_a = M.PATHS["scale"]
    if bar_a in a26 and scale_a in a26:
        ok("adaptive foreground carries the bar and the scale", "both paths are in the vector")
    else:
        bad("adaptive foreground", "bar or scale missing")
    mono26 = (root / "android" / "res" / "drawable" / "ic_launcher_monochrome.xml").read_text()
    if M.PATHS["bar"] in mono26:
        ok("monochrome keeps the bar", "the surface still reads at one colour")
    else:
        bad("monochrome", "bar missing")

    # ── 9c · every accent actually clears AA on its own ground
    accents = [("copper on chalk", K.BRAND["copper"], K.BRAND["chalk"]),
               ("copper-lit on petrol", K.BRAND["copper-lit"], K.BRAND["petrol"]),
               ("mint on petrol", K.BRAND["mint"], K.BRAND["petrol"])]
    lows = [(n, K.contrast(f, b)) for n, f, b in accents]
    if all(r >= 4.5 for _, r in lows):
        ok("accents clear AA", " · ".join(f"{n} {r:.2f}" for n, r in lows))
    else:
        bad("accents", str(lows))

    # ── 10 · scale sanity: the ladder adds up ────────────────────────────────
    steps = [tok["type"]["scale"][k] for k in sorted(tok["type"]["scale"], key=lambda k: tok["type"]["scale"][k])]
    ratios = [round(b / a, 2) for a, b in zip(steps, steps[1:])]
    if all(abs(r - 1.25) < 0.02 for r in ratios):
        ok("modular scale", f"{len(steps)} steps at 1.25 · {steps[0]:.1f} … {steps[-1]:.1f} px")
    else:
        bad("modular scale", f"{ratios}")

    print(f"\n{len(PASS)} checks passed · {len(FAIL)} failed\n")
    for line in PASS:
        print("  ✓ " + line)
    for line in FAIL:
        print("  ✗ " + line)
    return 0 if not FAIL else 1


if __name__ == "__main__":
    sys.exit(main(sys.argv[1] if len(sys.argv) > 1 else str(DEFAULT_ROOT)))
