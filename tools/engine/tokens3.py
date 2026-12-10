"""GTC · v6 design tokens — one file, every decision.

v5 replaces the v4 palette and the v4 type stack, and derives everything from the mark:
the pen, the radius, the terminal, the level and the pour are geometry; colour, type,
space, radius, stroke, motion, grid and data-viz are tokens. Nothing else is allowed
to invent a value.

    python3 tools/build.py --stage tokens

writes system/tokens/ as one source of truth in seven dialects:
    tokens.json (canonical)  tokens.dtcg.json (W3C DTCG)  figma/variables.json
    css/tokens.css           scss/_tokens.scss             tailwind/tailwind.config.js
    swift/GTCTokens.swift    swift/GTCColor+Hex.swift      kotlin/Tokens.kt
    android/colors.xml       android/dimens.xml
"""
import json
import pathlib
import re
import sys

TOOLS = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(TOOLS))
import mark3 as M  # noqa: E402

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

OUT = TOOLS.parent / "tokens" / "v6"

# ═══════════════════════════════════════════════════════════ 1 · colour
# v6 is a different world from v5 on purpose. Two primaries, no navy, no electric cyan:
#   PETROL  the metal of a vessel and the depth of the liquid — the brand ground
#   MINT    the liquid itself, luminous but not neon (it is a *fluid*, not an LED)
#   COPPER  the scale, the needle, the emphasis — the one warm note, used like a marker pen
#   CHALK   paper, cool grey-green, so the screens feel like instruments and not like ads
BRAND = {
    "petrol":  "#04252B",     # the ground; the mark's body on light
    "deep":    "#03181C",     # the deepest ground
    "chalk":   "#EDF4F1",     # paper
    "mint":    "#35E0BF",     # the liquid
    "copper":  "#A04A1A",     # the scale / emphasis on light (5.39 : 1 on chalk)
    "copper-lit": "#E4834B",  # the same copper, lit, for dark grounds (6.4 : 1 on petrol)
    "white":   "#FFFFFF",
}
ROLES = {
    "ground": BRAND["petrol"],
    "ground-deep": BRAND["deep"],
    "liquid": BRAND["mint"],
    "type-on-light": BRAND["deep"],
    "type-on-dark": BRAND["white"],
    "accent-light": BRAND["copper"],
    "accent-dark": BRAND["copper-lit"],
    "light-ground": BRAND["chalk"],
}

RAMP = {
    "petrol": {900: "#02161A", 800: "#04252B", 700: "#06343C", 600: "#0A4651",
               500: "#11606E", 400: "#2C8091", 300: "#63A6B4", 200: "#A8CCD4", 100: "#D6E7EA"},
    "mint":   {900: "#0B5F52", 800: "#0F7A69", 700: "#149882", 600: "#1DBF9F",
               500: "#35E0BF", 400: "#6BEAD2", 300: "#9CF2E1", 200: "#C9F8EF", 100: "#E8FCF7"},
    "copper": {900: "#5A2911", 800: "#7C3A1A", 700: "#8F4A1C", 600: "#A04A1A",
               500: "#E4834B", 400: "#F0A273", 300: "#F6BE9B", 200: "#FAD9C4", 100: "#FDEEE4"},
    "neutral": {900: "#0A1518", 700: "#33474C", 500: "#64797D", 400: "#8A9B9F",
                300: "#B6C4C6", 200: "#D3DEDE", 100: "#E3ECEB", 50: "#EDF4F1"},
}

# product surfaces — the app is the instrument, so the ground is the brand's petrol
SURFACE = {
    "app-bg": "#03181C", "app-bg-alt": "#04252B", "app-surface": "#0A3540",
    "app-raised": "#0E4551", "app-line": "#175562",
    "on-app-high": "#FFFFFF", "on-app-mid": "#AFCFD2", "on-app-low": "#7EA6AB",
    "on-app-accent": "#35E0BF", "on-app-warm": "#E4834B",
    "light-bg": "#EDF4F1", "light-surface": "#FFFFFF", "light-line": "#CFDDDB",
    "on-light-high": "#03181C", "on-light-mid": "#4E6A6C",
}

# data series — five that survive on both grounds, checked below
SERIES = {"s1": "#35E0BF", "s2": "#8FD3FF", "s3": "#F2C14E", "s4": "#F0A273", "s5": "#C6B4F5"}
SERIES_LIGHT = {"s1": "#0F7A69", "s2": "#1C5F94", "s3": "#7E5A00", "s4": "#A4501F", "s5": "#5B45A8"}
STATE = {"ok": "#4FD98A", "warn": "#F5C142", "error": "#FF7A7A",
         "ok-light": "#14684A", "warn-light": "#7C5300", "error-light": "#B32B2B"}

# ═══════════════════════════════════════════════════════════ 2 · type
TYPE = {
    "latin": {"family": "Manrope", "role": "UI · data · Latin display",
              "weights": {"regular": 400, "medium": 500, "bold": 700},
              "files": {"400": "Manrope-400.ttf", "500": "Manrope-500.ttf", "700": "Manrope-700.ttf"}},
    "arabic": {"family": "IBM Plex Sans Arabic", "role": "Arabic UI · Arabic display",
               "weights": {"regular": 400, "semi": 600, "bold": 700},
               "files": {"400": "IBMPlexSansArabic-400.ttf",
                         "600": "IBMPlexSansArabic-600.ttf",
                         "700": "IBMPlexSansArabic-700.ttf"}},
}
RATIO, BASE = 1.25, 16.0
def scale(base=BASE, ratio=RATIO, lo=-2, hi=6):
    return {f"t{i:+d}": round(base * ratio ** i, 2) for i in range(lo, hi + 1)}
SCALE = scale()
TRACKING = {"display": -0.02, "headline": -0.011, "body": 0, "label": 0.14,
            "data": 0.0, "arabic": 0.0, "descriptor": 0.20}
LINE_HEIGHT = {"display": 1.04, "headline": 1.14, "body": 1.55, "label": 1.18, "data": 1.1,
               "arabic": 1.45}

# ═══════════════════════════════════════════════════════════ 3 · geometry
# a 4-pt rhythm with an 8-pt spine: the seven steps a UI actually needs, as integers
SPACE = {"s0": 4, "s1": 6, "s2": 8, "s3": 12, "s4": 16, "s5": 24, "s6": 32, "s7": 48, "s8": 64}
RADIUS = {"none": 0, "xs": 4, "sm": 8, "md": 12, "lg": 20, "pill": 999,
          "mark": round(M.T / 2, 2)}                 # the mark's terminal is the radius system's seed
STROKE = {"hair": 1, "thin": 1.5, "regular": 2, "mark": M.T}
# an optical ladder, not one ratio: at 16 the exact 2.4 px of the mark's proportion vanishes,
# so the pen is set per size and then the drawn glyph is snapped to the pixel grid at that size
ICON = {"grid": 24, "pen": {16: 2.5, 20: 2.5, 24: 2.5, 32: 2.7},
        "cap": "round", "join": "round", "snap": {16: 0.5, 20: 0.5, 24: 0.5, 32: 1.0}}
ELEVATION = {"e1": "0 1px 2px rgba(4,16,31,.28)", "e2": "0 6px 18px rgba(4,16,31,.32)",
             "e3": "0 20px 48px rgba(4,16,31,.40)"}
MOTION = {"fast": {"ms": 120, "ease": "cubic-bezier(.2,.7,.3,1)"},
          "base": {"ms": 220, "ease": "cubic-bezier(.2,.7,.3,1)"},
          "slow": {"ms": 400, "ease": "cubic-bezier(.16,.84,.24,1)"},
          "pour": {"ms": 640, "ease": "cubic-bezier(.22,.9,.16,1)"}}
GRID = {"unit": 8, "columns": 12, "gutter": 24, "max": 1120}
BREAKPOINTS = {"sm": 480, "md": 768, "lg": 1024, "xl": 1280}


# ═══════════════════════════════════════════════════════════ 4 · contrast (computed)
def _lin(c):
    c /= 255
    return c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4


def luminance(h):
    h = h.lstrip("#")
    r, g, b = (int(h[i:i + 2], 16) for i in (0, 2, 4))
    return 0.2126 * _lin(r) + 0.7152 * _lin(g) + 0.0722 * _lin(b)


def contrast(a, b):
    la, lb = sorted((luminance(a), luminance(b)), reverse=True)
    return round((la + 0.05) / (lb + 0.05), 2)


def contrast_matrix():
    out = {}
    text_pairs = [("white on petrol", BRAND["white"], BRAND["petrol"]),
                  ("mint on petrol", BRAND["mint"], BRAND["petrol"]),
                  ("petrol on mint", BRAND["petrol"], BRAND["mint"]),
                  ("deep on chalk", BRAND["deep"], BRAND["chalk"]),
                  ("petrol on chalk", BRAND["petrol"], BRAND["chalk"]),
                  ("copper on chalk", BRAND["copper"], BRAND["chalk"]),
                  ("copper-lit on petrol", BRAND["copper-lit"], BRAND["petrol"]),
                  ("copper on white", BRAND["copper"], BRAND["white"]),
                  ("deep on white", BRAND["deep"], BRAND["white"]),
                  ("on-app-high/app-bg", SURFACE["on-app-high"], SURFACE["app-bg"]),
                  ("on-app-mid/app-surface", SURFACE["on-app-mid"], SURFACE["app-surface"]),
                  ("on-app-low/app-surface", SURFACE["on-app-low"], SURFACE["app-surface"]),
                  ("on-light-mid/light-bg", SURFACE["on-light-mid"], SURFACE["light-bg"])]
    for name, fg, bg in text_pairs:
        out[name] = {"ratio": contrast(fg, bg), "text": True}
    for k, c in SERIES.items():
        out[f"{k}@app"] = {"ratio": contrast(c, SURFACE["app-surface"]), "text": True}
    for k, c in SERIES_LIGHT.items():
        out[f"{k}@chalk"] = {"ratio": contrast(c, BRAND["chalk"]), "text": True}
    for k in ("ok", "warn", "error"):
        out[f"{k}@app-surface"] = {"ratio": contrast(STATE[k], SURFACE["app-surface"]), "text": True}
    # the one forbidden pair, kept as a measurement
    out["white on mint"] = {"ratio": contrast(BRAND["white"], BRAND["mint"]), "text": False}
    return out


def tokens():
    return {
        "name": "GTC · GamalTankCalc",
        "version": "7.0.0.0",
        "mark": {"revision": M.MARK_REV, "hash": M.MARK_HASH, "pen": M.T, "radius": M.R,
                 "terminal": M.TERM, "level": "the diameter — 50.000 % of the counter by symmetry",
                 "aperture": [M.GAP_A, M.GAP_B], "cut": "T/1.8",
                 "cap": M.CAP, "ink_square": M.CAP,
                 "ink_box": [M.INK_L, M.INK_T, M.INK_R, M.INK_B],
                 "scale_levels": list(M.TICKS)},
        "colour": {"brand": BRAND, "roles": ROLES, "ramps": RAMP, "surface": SURFACE,
                   "series": SERIES, "series-light": SERIES_LIGHT, "state": STATE},
        "type": {"faces": TYPE, "scale": SCALE, "ratio": RATIO, "base": BASE,
                 "tracking": TRACKING, "line-height": LINE_HEIGHT},
        "space": SPACE, "radius": RADIUS, "stroke": STROKE, "icon": ICON,
        "elevation": ELEVATION, "motion": MOTION, "grid": GRID, "breakpoints": BREAKPOINTS,
        "contrast": contrast_matrix(),
    }


T = tokens()


# ═══════════════════════════════════════════════════════════ 5 · emit
# ═══════════════════════════════════════════════════════════ 5 · emit
# One source, seven dialects, one identifier rule. Every identifier below is a member of
# [A-Za-z_][A-Za-z0-9_]* — nothing is emitted that a compiler would reject. Dashed token
# names are camelised once, in `ident()`, and every emitter calls it.

HEX_FN = '''// GTC · Color(hex:) — the one extension Tokens.swift depends on.
// Generated by tools/build.py --stage tokens. Do not edit.
import SwiftUI

public extension Color {
    /// `Color(hex: "#04252B")` — 6- or 8-digit hex, `#` optional, never throws.
    init(hex: String) {
        let s = hex.hasPrefix("#") ? String(hex.dropFirst()) : hex
        var v: UInt64 = 0
        Scanner(string: s).scanHexInt64(&v)
        let r, g, b, a: Double
        switch s.count {
        case 8:
            r = Double((v >> 24) & 0xFF) / 255
            g = Double((v >> 16) & 0xFF) / 255
            b = Double((v >> 8) & 0xFF) / 255
            a = Double(v & 0xFF) / 255
        default:
            r = Double((v >> 16) & 0xFF) / 255
            g = Double((v >> 8) & 0xFF) / 255
            b = Double(v & 0xFF) / 255
            a = 1
        }
        self.init(.sRGB, red: r, green: g, blue: b, opacity: a)
    }
}
'''

PY_HEADER = ("// GTC v7 · generated by tools/build.py (stage: tokens). Do not edit.\n"
             "// Package: com.gtc.tokens · Compose dependency: androidx.compose.ui:ui-graphics\n")


def ident(name: str) -> str:
    """One rule, every dialect: a token name becomes a legal identifier.

        "copper-lit"  -> "copperLit"      kebab becomes camel
        "app-bg-alt"  -> "appBgAlt"
        "t+2"         -> "t2"             a size step
        "t-2"         -> "tm2"            a size step below the base (m = minus)

    The type scale is the case that broke v6: `t-2` is not an identifier in Swift, Kotlin or
    CSS, and the sign had to become part of the name rather than a character in it.
    """
    s = name
    if re.fullmatch(r"t[+-]\d+", s):                 # type-scale steps, the only signed names
        return "t" + ("m" if "-" in s else "") + s.lstrip("t+-")
    parts = [p for p in re.split(r"[-/ .]+", s) if p]
    out = parts[0] if parts else s
    for p in parts[1:]:
        out += p[:1].upper() + p[1:]
    out = re.sub(r"[^0-9A-Za-z_]", "", out)
    if out and out[0].isdigit():
        out = "n" + out
    return out


def res_name(group: str, name: str) -> str:
    """The Android resource name: lowercase snake, the only form aapt2 accepts.

        copper-lit -> gtc_brand_copper_lit        app-bg    -> gtc_surface_app_bg
        app-bg-alt -> gtc_surface_app_bg_alt      on-app-hi -> gtc_surface_on_app_hi

    This is a second naming rule on purpose. Camel-case is right for Swift, Kotlin and CSS
    custom properties; it is illegal in an Android resource name, where the contract is
    `^[a-z][a-z0-9_]*$` and a capital letter is a build error, not a warning. v6 shipped
    `gtc_brand_copperLit` and nothing caught it because no gate parsed the names it emitted.
    """
    a = ident(name)                                   # kebab/camel/spaces -> one camel word
    a = re.sub(r"(?<!^)(?=[A-Z])", "_", a).lower()    # camel -> snake
    a = re.sub(r"[^a-z0-9_]", "_", a)
    return f"gtc_{group}_{a}"


def _vals(t):
    """(group, name, value, kind) — the flattened leaf list every emitter walks."""
    c = t["colour"]
    for k, v in c["brand"].items():
        yield "brand", k, v, "color"
    for k, v in c["surface"].items():
        yield "surface", k, v, "color"
    for k, v in c["series"].items():
        yield "series", k, v, "color"
    for k, v in c["state"].items():
        yield "state", k, v, "color"
    for k, v in t["space"].items():
        yield "space", k, v, "dim"
    for k, v in t["radius"].items():
        yield "radius", k, v, "dim"
    for k, v in t["stroke"].items():
        yield "stroke", k, v, "dim"
    for k, v in t["type"]["scale"].items():
        yield "text", k, v, "size"
    for k, v in t["motion"].items():
        yield "motion", k, v["ms"], "ms"


def css(t=None):
    t = t or T
    L = ["/* GTC v7 — generated by tools/build.py (stage: tokens). Do not edit. */",
         "/* Arabic is shaped by the platform: never apply letter-spacing to [lang=ar], [dir=rtl]. */",
         ":root {"]
    for g, k, v, kind in _vals(t):
        if kind == "color":
            L.append(f"  --gtc-{g}-{ident(k)}: {v};")
        elif kind == "dim":
            L.append(f"  --gtc-{g}-{ident(k)}: {v}px;")
        elif kind == "size":
            L.append(f"  --gtc-{g}-{ident(k)}: {v}px;")
        else:
            L.append(f"  --gtc-{g}-{ident(k)}: {v}ms;")
    for k, v in t["colour"]["ramps"].items():
        for step, hexv in v.items():
            L.append(f"  --gtc-ramp-{k}-{step}: {hexv};")
    L += ["}", "", ":where([lang='ar'], [dir='rtl']) {", "  letter-spacing: normal;", "}"]
    return "\n".join(L) + "\n"


def scss(t=None):
    t = t or T
    L = ["// GTC v7 — generated by tools/build.py (stage: tokens). Do not edit."]
    for g, k, v, kind in _vals(t):
        unit = "px" if kind in ("dim", "size") else ("ms" if kind == "ms" else "")
        L.append(f"$gtc-{g}-{ident(k)}: {v}{unit};")
    L += ["", "$gtc-typography: (", "  latin: 'Manrope, system-ui, sans-serif',",
          "  arabic: 'IBM Plex Sans Arabic, system-ui, sans-serif',", ");"]
    return "\n".join(L) + "\n"


def swift(t=None):
    """GTCTokens.swift — one type, no duplicate `GTC`, every identifier valid."""
    t = t or T
    L = ["// GTC v7 — generated by tools/build.py (stage: tokens). Do not edit.",
         "// Requires GTCColor+Hex.swift (same directory) for Color(hex:).",
         "import SwiftUI", "",
         "public enum GTC {",
         "    public enum Version { public static let value = \"" + t["version"] + "\" }",
         "    public enum Mark {",
         f"        public static let revision = \"{t['mark']['revision']}\"",
         f"        public static let hash = \"{t['mark']['hash']}\"",
         f"        public static let pen: CGFloat = {t['mark']['pen']}",
         f"        public static let radius: CGFloat = {t['mark']['radius']}",
         f"        public static let terminal: CGFloat = {t['mark']['terminal']}",
         f"        public static let cap: CGFloat = {t['mark']['cap']}",
         "    }"]
    groups = {}
    for g, k, v, kind in _vals(t):
        groups.setdefault(g, []).append((k, v, kind))
    for g in ("brand", "surface", "series", "state"):
        L.append(f"    public enum {g.capitalize()} {{")
        for k, v, _ in groups.get(g, []):
            L.append(f'        public static let {ident(k)} = Color(hex: "{v}")')
        L.append("    }")
    for g, typ in (("space", "CGFloat"), ("radius", "CGFloat"), ("stroke", "CGFloat"),
                   ("text", "CGFloat"), ("motion", "Int")):
        L.append(f"    public enum {g.capitalize()} {{")
        for k, v, _ in groups.get(g, []):
            val = int(v) if typ == "Int" else v
            L.append(f"        public static let {ident(k)}: {typ} = {val}")
        L.append("    }")
    L += ["    public enum TypeFace {",
          '        public static let latin = "Manrope"',
          '        public static let arabic = "IBM Plex Sans Arabic"',
          "        /// Arabic is shaped, never tracked.",
          "        public static func tracking(language: String, value: CGFloat) -> CGFloat {",
          '            language.hasPrefix("ar") ? 0 : value',
          "        }",
          "    }",
          "}", ""]
    return "\n".join(L) + "\n"


def kotlin(t=None):
    """Tokens.kt — one object, Compose dependency declared in the header, valid identifiers."""
    t = t or T
    L = [PY_HEADER, "package com.gtc.tokens", "",
         "import androidx.compose.ui.graphics.Color", "import androidx.compose.ui.unit.dp",
         "import androidx.compose.ui.unit.sp", "",
         "@Suppress(\"MagicNumber\")",
         "object GTCTokens {"]
    for g, k, v, kind in _vals(t):
        n = ident(k)
        if kind == "color":
            L.append(f'    val {g}{n[:1].upper() + n[1:]} = Color(0xFF{v.lstrip("#")})')
        elif kind == "dim":
            L.append(f"    val {g}{n[:1].upper() + n[1:]} = {v}.dp")
        elif kind == "size":
            L.append(f"    val {g}{n[:1].upper() + n[1:]} = {v}.sp")
        else:
            L.append(f"    const val {g}{n[:1].upper() + n[1:]}: Int = {v}")
    L += ["    object TypeFace {",
          '        const val Latin = "Manrope"',
          '        const val Arabic = "IBM Plex Sans Arabic"',
          "        /** Arabic is shaped, never tracked. */",
          "        fun tracking(language: String, value: Float): Float =",
          '            if (language.startsWith("ar")) 0f else value',
          "    }",
          "}", ""]
    return "\n".join(L) + "\n"


def dtcg(t=None):
    """W3C Design Tokens Community Group format; $type is legal per group."""
    t = t or T
    root = {"$description": "GTC v7 design tokens — canonical: tokens.json", "$type": "color"}
    for g in ("brand", "surface", "series", "state"):
        root[g] = {"$type": "color",
                   "$value": {ident(k): {"$value": v, "$type": "color"}
                              for k, v, _ in ((k, v, kd) for gg, k, v, kd in _vals(t) if gg == g)}}
    dim = {}
    for g, unit in (("space", "px"), ("radius", "px"), ("stroke", "px"), ("text", "px")):
        dim[g] = {"$type": "dimension",
                  "$value": {ident(k): {"$value": {"value": v, "unit": unit}, "$type": "dimension"}
                             for gg, k, v, _ in _vals(t) if gg == g}}
    root["dimension"] = dim
    root["motion"] = {"$type": "duration",
                      "$value": {ident(k): {"$value": f"{v}ms", "$type": "duration"}
                                 for gg, k, v, _ in _vals(t) if gg == "motion"}}
    root["typography"] = {
        "$type": "fontFamily",
        "$value": {"latin": {"$value": "Manrope", "$type": "fontFamily"},
                   "arabic": {"$value": "IBM Plex Sans Arabic", "$type": "fontFamily"}}}
    return root


def figma(t=None):
    """Figma / Tokens Studio import payload — every variable named, no empty theme."""
    t = t or T
    out = {}
    for g, k, v, kind in _vals(t):
        key = f"gtc/{g}/{ident(k)}"
        if kind == "color":
            out[key] = {"$type": "color", "$value": v,
                        "$extensions": {"com.figma": {"scopes": ["ALL_FILLS"]}}}
        elif kind in ("dim", "size"):
            out[key] = {"$type": "dimension", "$value": f"{v}px"}
        else:
            out[key] = {"$type": "duration", "$value": f"{v}ms"}
    return {"global": out}


def tailwind(t=None):
    t = t or T
    colors = {f"gtc-{g}-{ident(k)}": v for g, k, v, kind in _vals(t) if kind == "color"}
    spacing = {f"gtc-{ident(k)}": f"{v}px" for g, k, v, kind in _vals(t) if g == "space"}
    radius = {f"gtc-{ident(k)}": f"{v}px" for g, k, v, kind in _vals(t) if g == "radius"}
    L = ["// GTC v7 — generated by tools/build.py (stage: tokens). Do not edit.",
         "// Usage: const gtc = require('./tailwind/gtc.config.js'); module.exports = { ... }"]
    L.append("module.exports = {")
    L.append("  theme: {")
    L.append("    extend: {")
    L.append("      colors: {")
    for k, v in colors.items():
        L.append(f'        "{k}": "{v}",')
    L += ["      },", "      spacing: {"]
    for k, v in spacing.items():
        L.append(f'        "{k}": "{v}",')
    L += ["      },", "      borderRadius: {"]
    for k, v in radius.items():
        L.append(f'        "{k}": "{v}",')
    L += ["      },", "      fontFamily: {",
          '        "gtc-latin": ["Manrope", "system-ui", "sans-serif"],',
          '        "gtc-arabic": ["IBM Plex Sans Arabic", "system-ui", "sans-serif"],',
          "      },", "    },", "  },", "};", ""]
    return "\n".join(L)


def colors_xml(t=None):
    """android/colors.xml — every colour as a real resource, so themes can override it."""
    t = t or T
    L = ['<?xml version="1.0" encoding="utf-8"?>',
         "<!-- GTC v7 — generated by tools/build.py (stage: tokens). Do not edit. -->",
         "<resources>"]
    for g, k, v, kind in _vals(t):
        if kind == "color":
            L.append(f'    <color name="{res_name(g, k)}">{v.upper()}</color>')
    L.append('    <!-- the icon grounds, referenced by ic_launcher_background.xml -->')
    L.append(f'    <color name="gtc_icon_ground">{t["colour"]["brand"]["petrol"].upper()}</color>')
    L.append(f'    <color name="gtc_icon_ground_night">{t["colour"]["brand"]["deep"].upper()}</color>')
    L.append(f'    <color name="gtc_icon_ink">{t["colour"]["brand"]["white"].upper()}</color>')
    L.append(f'    <color name="gtc_icon_liquid">{t["colour"]["brand"]["mint"].upper()}</color>')
    L.append("</resources>")
    return "\n".join(L) + "\n"


def dimens_xml(t=None):
    t = t or T
    L = ['<?xml version="1.0" encoding="utf-8"?>',
         "<!-- GTC v7 — generated by tools/build.py (stage: tokens). Do not edit. -->",
         "<resources>"]
    for g, k, v, kind in _vals(t):
        n = res_name(g, k)
        if kind == "dim":
            L.append(f'    <dimen name="{n}">{v}dp</dimen>')
        elif kind == "size":
            L.append(f'    <dimen name="{n}">{v}sp</dimen>')
    L.append('    <dimen name="gtc_icon_canvas">108dp</dimen>')
    L.append('    <dimen name="gtc_icon_ink">66.2dp</dimen>')
    L.append('    <dimen name="gtc_notification_icon">24dp</dimen>')
    L.append("</resources>")
    return "\n".join(L) + "\n"


def emit(out):
    out = pathlib.Path(out)
    for sub in ("css", "scss", "swift", "kotlin", "android", "tailwind", "figma"):
        (out / sub).mkdir(parents=True, exist_ok=True)
    (out / "tokens.json").write_text(json.dumps(T, indent=1, ensure_ascii=False) + "\n",
                                     encoding="utf-8")
    (out / "tokens.dtcg.json").write_text(json.dumps(dtcg(), indent=1, ensure_ascii=False) + "\n",
                                          encoding="utf-8")
    (out / "figma" / "variables.json").write_text(json.dumps(figma(), indent=1) + "\n",
                                                  encoding="utf-8")
    (out / "css" / "tokens.css").write_text(css(), encoding="utf-8")
    (out / "scss" / "_tokens.scss").write_text(scss(), encoding="utf-8")
    (out / "swift" / "GTCTokens.swift").write_text(swift(), encoding="utf-8")
    (out / "swift" / "GTCColor+Hex.swift").write_text(HEX_FN, encoding="utf-8")
    (out / "kotlin" / "Tokens.kt").write_text(kotlin(), encoding="utf-8")
    (out / "android" / "colors.xml").write_text(colors_xml(), encoding="utf-8")
    (out / "android" / "dimens.xml").write_text(dimens_xml(), encoding="utf-8")
    (out / "tailwind" / "gtc.config.js").write_text(tailwind(), encoding="utf-8")
    (out / "README.md").write_text(
        "# system/tokens\n\nGenerated by `python3 tools/build.py --stage tokens`. "
        "`tokens.json` is canonical; every other file here is derived from it, in the same run.\n\n"
        "| file | consumer |\n|---|---|\n"
        "| `tokens.json` | the canonical source |\n"
        "| `tokens.dtcg.json` | W3C DTCG tooling |\n"
        "| `figma/variables.json` | Figma / Tokens Studio |\n"
        "| `css/tokens.css` | web |\n| `scss/_tokens.scss` | legacy SCSS |\n"
        "| `tailwind/gtc.config.js` | Tailwind (`theme.extend`) |\n"
        "| `swift/GTCTokens.swift` + `swift/GTCColor+Hex.swift` | iOS / macOS |\n"
        "| `kotlin/Tokens.kt` | Android / Compose |\n"
        "| `android/colors.xml` + `android/dimens.xml` | Android resources |\n\n"
        "Counting unit: **one token** = one leaf value in `tokens.json` (a colour, a step, a "
        "duration). See `docs/UNITS.md`.\n", encoding="utf-8")
    return out
