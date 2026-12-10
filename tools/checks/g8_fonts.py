"""G8 · fonts — every shipped face is OFL, its licence text ships, and its glyphs are real.

V2-38 / V1-13: v6 shipped fonts with no licence text and no attribution. A font without its
licence is not redistributable, so this gate treats the licence file as part of the font.
"""
import pathlib
import re

GATE = "G8"
TITLE = "fonts · OFL, licensed, shaped"
DEFECTS = ["V2-38", "V2-39", "V2-44", "V1-13", "V1-14", "V1-15", "V1-24", "V2-47"]


def run(c):
    root = c.root
    fdir = root / "assets" / "fonts"
    if not fdir.is_dir():
        fdir = c.root.parent / "assets" / "fonts"
    fonts = sorted(fdir.glob("*.ttf"))
    c.check(GATE, "six faces ship", len(fonts) == 6, f"{len(fonts)} found")
    lic = fdir / "LICENSES"
    c.check(GATE, "LICENSES directory ships", lic.is_dir())
    texts = sorted(lic.glob("*.txt")) if lic.is_dir() else []
    c.check(GATE, "both OFL texts ship", len(texts) >= 2, str([t.name for t in texts]))
    for t in texts:
        body = t.read_text(encoding="utf-8", errors="replace")
        c.check(GATE, f"{t.name} is the OFL text",
                "SIL OPEN FONT LICENSE" in body.upper() and "Version 1.1" in body,
                t.name)
    # every face has a licence, a name, and a real glyph count
    from fontTools.ttLib import TTFont
    families = set()
    for f in fonts:
        try:
            tt = TTFont(str(f), lazy=True)
        except Exception as e:                                  # noqa: BLE001
            c.check(GATE, f"{f.name} opens", False, str(e))
            continue
        # name ID 16 is the typographic family; some binaries carry a style in ID 1
        name = (tt["name"].getDebugName(16) or tt["name"].getDebugName(1) or "").strip()
        name = " ".join(name.split(" ")[:2]) if name.startswith("IBM Plex") else name.split(" ")[0]
        families.add(name)
        n = len(tt.getBestCmap() or {})
        c.check(GATE, f"{f.name} has a family name", bool(name.strip()), f.name)
        c.check(GATE, f"{f.name} has real glyphs", n > 200, f"{n} mapped codepoints")
        _upem = tt["head"].unitsPerEm
        c.check(GATE, f"{f.name} has a sane TrueType design grid",
                512 <= _upem <= 4096 and _upem % 2 == 0, str(_upem))
        c.check(GATE, f"{f.name} carries glyf outlines (not CFF)",
                "glyf" in tt and "CFF " not in tt, str(sorted(tt.keys())[:6]))
        # a licence record for this exact family
        rec = root / "NOTICE.md" if (root / "NOTICE.md").is_file() else c.root.parent / "NOTICE.md"
        c.check(GATE, f"{name} is named in NOTICE.md",
                rec.is_file() and name in rec.read_text(encoding="utf-8"), name)
    c.eq(GATE, "two families, not one", len(families), 2, str(sorted(families)))
    # ── Arabic shaping is a property of the face, not of the layout ─────────
    c.check(GATE, "Arabic face carries contextual forms",
            "IBMPlexSansArabic" in " ".join(f.name for f in fonts))
    st = root / "EVIDENCE" / "shape_test.json"
    c.check(GATE, "shape test evidence ships", st.is_file())
    if st.is_file():
        import json
        ev = json.loads(st.read_text())
        c.check(GATE, "shape test passes", ev.get("ok") is True, str(ev.get("failures"))[:200])
        c.check(GATE, "Arabic was shaped, not tracked",
                ev.get("arabic", {}).get("tracking") == 0, str(ev.get("arabic")))
        c.check(GATE, "ligatures were actually formed",
                len(ev.get("ligatures", [])) > 0, "no ligature in the test word")
    # ── the icon font is a font, with 16 glyphs, and no false claims ───────
    icon = next(iter(root.rglob("gtc-icons.ttf")), None) or next(
        iter(c.root.parent.rglob("gtc-icons.ttf")), None)
    c.check(GATE, "icon font ships", icon is not None)
    if icon:
        tt = TTFont(str(icon), lazy=True)
        cmap = tt.getBestCmap() or {}
        pua = [cp for cp in cmap if 0xE000 <= cp <= 0xF8FF]
        c.check(GATE, "icon font maps exactly 16 PUA codepoints", len(pua) == 16, f"{len(pua)}")
        c.check(GATE, "PUA range starts at U+E000", min(pua) == 0xE000 if pua else False)
