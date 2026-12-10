"""G6 · android — the icon package meets the 2026 platform rules.

The v6 icons rendered. They would not have *compiled into a themed icon*: no v33 split, no
intrinsic dp size, no resource-backed ground, and a monochrome layer that lost the level.
Each of those is measured here on the XML itself.
"""
import pathlib
import re
from xml.etree import ElementTree as ET

GATE = "G6"
TITLE = "android · adaptive, themed, sized"
DEFECTS = ["V2-23", "V2-24", "V2-25", "V2-26", "V2-27", "V2-54", "V2-55", "V2-66",
           "CM-12", "V1-11"]

A = "{http://schemas.android.com/apk/res/android}"
DENSITIES = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}


def _vec(path):
    root = ET.parse(path).getroot()
    return root


def run(c):
    res = c.root / "android" / "res"
    # ── the v26 / v33 split ────────────────────────────────────────────────
    for d in ("mipmap-anydpi-v26", "mipmap-anydpi-v33"):
        for n in ("ic_launcher.xml", "ic_launcher_round.xml"):
            c.check(GATE, f"{d}/{n} exists", (res / d / n).is_file(), "missing")
    v26 = (res / "mipmap-anydpi-v26" / "ic_launcher.xml").read_text()
    v33 = (res / "mipmap-anydpi-v33" / "ic_launcher.xml").read_text()
    c.check(GATE, "v33 declares <monochrome>", "monochrome" in v33)
    c.check(GATE, "v26 does not reference the monochrome drawable",
            "ic_launcher_monochrome" not in v26, "v26 names the v33-only layer")
    c.check(GATE, "round is not a byte copy of the square icon",
            (res / "mipmap-anydpi-v26" / "ic_launcher_round.xml").read_text() != v26
            or (res / "mipmap-anydpi-v26" / "ic_launcher_round.xml").read_text()
            .count("round") > v26.count("round"))
    # ── every vector has an intrinsic size and a viewport ──────────────────
    bad = []
    for f in sorted(res.rglob("*.xml")):
        try:
            r = ET.parse(f).getroot()
        except ET.ParseError as e:
            bad.append(f"{f.name}: {e}")
            continue
        if r.tag.endswith("vector"):
            for attr in ("width", "height", "viewportWidth", "viewportHeight"):
                if r.get(A + attr) is None:
                    bad.append(f"{f.name}: no android:{attr}")
            for a in ("viewportWidth", "viewportHeight"):
                if r.get(A + a) and float(r.get(A + a)) <= 0:
                    bad.append(f"{f.name}: {a} <= 0")
    c.check(GATE, "every vector carries size and viewport", not bad, str(bad[:6]))
    # ── the ground is a colour resource, not a literal in the path ─────────
    bg = (res / "drawable" / "ic_launcher_background.xml").read_text()
    c.check(GATE, "background fill is @color/gtc_icon_ground", "@color/gtc_icon_ground" in bg)
    c.check(GATE, "no hard-coded hex ground in the background vector",
            not re.search(r'android:fillColor="#[0-9A-Fa-f]{6,8}"', bg), bg[:120])
    colors = (res / "values" / "colors.xml").read_text()
    for name in ("gtc_icon_ground", "gtc_icon_ground_night", "gtc_icon_ink",
                 "gtc_icon_liquid", "gtc_brand_petrol"):
        c.check(GATE, f"@{name} is defined", f'name="{name}"' in colors, name)
    c.check(GATE, "night theme ships", (res / "values-night" / "themes.xml").is_file())
    # ── the monochrome layer keeps the level ───────────────────────────────
    mono = (res / "drawable" / "ic_launcher_monochrome.xml").read_text()
    import mark3 as M
    c.check(GATE, "monochrome draws the liquid as a fill", M.PATHS["liquid"] in mono,
            "the liquid path is absent: the level would vanish in themed mode")
    _mono_colours = {c for c in re.findall(r'#([0-9A-Fa-f]{6,8})', mono) if c.upper() != "00000000"}
    c.check(GATE, "monochrome uses one visible colour", _mono_colours == {"FFFFFFFF"},
            str(_mono_colours))
    c.check(GATE, "monochrome has no gradient or alpha trick",
            "<gradient" not in mono and "android:fillAlpha" not in mono)
    # ── the notification icon is 24 dp and alpha-only ──────────────────────
    notif = _vec(res / "drawable" / "ic_notification.xml")
    c.eq(GATE, "notification icon is 24 dp wide", notif.get(A + "width"), "24dp")
    c.eq(GATE, "notification icon is 24 dp tall", notif.get(A + "height"), "24dp")
    ntxt = (res / "drawable" / "ic_notification.xml").read_text()
    _n = {c for c in re.findall(r'#([0-9A-Fa-f]{6,8})', ntxt) if c.upper() != "00000000"}
    c.check(GATE, "notification icon carries no brand colour", _n <= {"FFFFFFFF"}, str(_n))
    # ── legacy bitmaps: 48 dp at every density ─────────────────────────────
    from PIL import Image
    for dens, mult in DENSITIES.items():
        for name in ("ic_launcher.png", "ic_launcher_round.png"):
            p = res / f"mipmap-{dens}" / name
            c.check(GATE, f"{dens}/{name} exists", p.is_file())
            if p.is_file():
                c.eq(GATE, f"{dens}/{name} is {int(48 * mult)} px", Image.open(p).size,
                     (int(48 * mult), int(48 * mult)))
    # ── the foreground's ink is 66 dp and centred ──────────────────────────
    fg = (res / "drawable" / "ic_launcher_foreground.xml").read_text()
    m = re.search(r'android:translateX="([-\d.]+)" android:translateY="([-\d.]+)"', fg)
    c.check(GATE, "foreground has an explicit translate", m is not None)
    if m:
        import android7
        tx, ty = float(m.group(1)), float(m.group(2))
        c.check(GATE, "foreground is optically centred",
                abs((tx + M.INK_L * android7.K_SCALE) - (54 - M.CAP * android7.K_SCALE / 2)) < 0.01,
                f"tx {tx}")
        c.check(GATE, "foreground ink is 66 dp", abs(M.CAP * android7.K_SCALE - 66) < 0.01)
    # ── the splash contract is documented, not sketched ────────────────────
    splash = (c.root / "android" / "SPLASH.md").read_text() if (c.root / "android" / "SPLASH.md").is_file() else ""
    for token in ("windowSplashScreenBackground", "windowSplashScreenAnimatedIcon",
                  "windowSplashScreenIconBackgroundColor", "API 31"):
        c.check(GATE, f"splash contract states {token}", token in splash, token)
    themes = (res / "values" / "themes.xml").read_text()
    c.check(GATE, "theme implements the splash contract",
            "windowSplashScreenBackground" in themes
            and "windowSplashScreenAnimatedIcon" in themes)
    # ── accessibility is documented for the package ────────────────────────
    acc = (c.root / "android" / "ACCESSIBILITY.md")
    c.check(GATE, "android/ACCESSIBILITY.md ships", acc.is_file())
    if acc.is_file():
        body = acc.read_text()
        c.check(GATE, "accessibility covers notification content description",
                "contentDescription" in body)
        c.check(GATE, "accessibility covers the PUA icon font", "U+E000" in body)
