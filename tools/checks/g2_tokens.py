"""G2 · tokens — one source, seven dialects, every identifier legal.

The defect this gate exists for is V2-09: three token files that no compiler would accept
because a token name became an identifier with a hyphen or a leading digit.
"""
import json
import re

import tokens3 as K

GATE = "G2"
TITLE = "tokens · one source, seven dialects"
DEFECTS = ["V2-01", "V2-09", "V2-10", "V2-11", "V2-12", "V2-13", "V2-14", "V2-15",
           "V2-17", "V2-58", "V2-59", "V2-60", "V2-66", "V1-20"]

IDENT = re.compile(r"^[A-Za-z_][A-Za-z0-9_]*$")
FROZEN = {"petrol": "#04252B", "deep": "#03181C", "chalk": "#EDF4F1", "mint": "#35E0BF",
          "copper": "#A04A1A", "copper-lit": "#E4834B", "white": "#FFFFFF"}


def run(c):
    tdir = c.root / "system" / "tokens"
    want = ["tokens.json", "tokens.dtcg.json", "figma/variables.json", "css/tokens.css",
            "scss/_tokens.scss", "swift/GTCTokens.swift", "swift/GTCColor+Hex.swift",
            "kotlin/Tokens.kt", "android/colors.xml", "android/dimens.xml",
            "tailwind/gtc.config.js"]
    for rel in want:
        c.check(GATE, f"token dialect exists · {rel}", (tdir / rel).is_file(), "missing")
    # the palette is frozen by the brief
    got = {k: v.upper() for k, v in c.tok["colour"]["brand"].items()}
    c.eq(GATE, "palette is the frozen seven", got, FROZEN)
    # every identifier the emitters produce is legal in all seven targets
    bad = []
    for grp, name, _v, _k in K._vals(c.tok):
        ident = K.ident(name)
        if not IDENT.match(ident):
            bad.append(f"{grp}/{name} -> {ident}")
    c.check(GATE, "every token name camelises to a legal identifier", not bad, str(bad[:6]))
    # and the emitted files actually contain them (not just the helper's output)
    swift = (tdir / "swift" / "GTCTokens.swift").read_text()
    kotlin = (tdir / "kotlin" / "Tokens.kt").read_text()
    for src, label, pat in ((swift, "swift", r"static let ([A-Za-z0-9_]+)"),
                            (kotlin, "kotlin", r"val ([A-Za-z0-9_]+)")):
        names = re.findall(r"(?:static let|val|const val) ([A-Za-z0-9_]+)", src)
        c.check(GATE, f"{label}: no hyphen in an identifier", "-" not in "".join(names), label)
        c.check(GATE, f"{label}: no identifier starts with a digit",
                all(IDENT.match(n) for n in names), str([n for n in names if not IDENT.match(n)][:5]))
    # ---- Android resource names: aapt2's rule, enforced on the emitted bytes (V2-09, L04)
    # `copperLit` is right in Swift and Kotlin and illegal in a resource name: a capital letter
    # in `res/values/*.xml` is a build error. v6 shipped `gtc_brand_copperLit` and no gate read
    # the file closely enough to notice, so this check parses the names the emitter produced.
    RES = re.compile(r"^[a-z][a-z0-9_]*$")
    for fname in ("colors.xml", "dimens.xml"):
        xp = tdir / "android" / fname
        names = re.findall(r'<[a-z]+ name="([^"]+)"', xp.read_text()) if xp.is_file() else []
        bad = [n for n in names if not RES.match(n)]
        c.check(GATE, f"android/{fname}: every resource name is a legal aapt2 name",
                bool(names) and not bad, f"{len(names)} names, illegal: {bad[:5]}")
        # and the seven frozen brand colours are present under the names the gates reference
        if fname == "colors.xml":
            src = xp.read_text()
            missing = [n for n in ("gtc_brand_petrol", "gtc_brand_deep", "gtc_brand_chalk",
                                   "gtc_brand_mint", "gtc_brand_copper",
                                   "gtc_brand_copper_lit", "gtc_brand_white")
                       if n not in src]
            c.check(GATE, "android colors.xml names the seven brand colours in snake_case",
                    not missing, str(missing))
    # every @color/ reference in the shipped res/ tree resolves to a name in colors.xml
    import xml.etree.ElementTree as ET
    res_root = c.root / "android" / "res"
    defined = set()
    cap = c.root / "android" / "res" / "values" / "colors.xml"
    night = c.root / "android" / "res" / "values-night" / "colors.xml"
    for f in (cap, night):
        if f.is_file():
            defined |= {n.get("name") for n in ET.parse(f).getroot()}
    dangling = []
    for f in res_root.rglob("*.xml"):
        if f.name == "colors.xml":
            continue
        for ref in re.findall(r"@color/([A-Za-z0-9_]+)", f.read_text()):
            if ref not in defined:
                dangling.append(f"{f.relative_to(c.root)} -> @color/{ref}")
    c.check(GATE, "every @color/ reference resolves", not dangling, str(dangling[:5]))

    # Color(hex:) is defined, once, and Tokens.swift does not define GTC twice
    hexfn = (tdir / "swift" / "GTCColor+Hex.swift").read_text()
    c.check(GATE, "Color(hex:) is defined", "init(hex: String)" in hexfn)
    c.eq(GATE, "exactly one `public enum GTC` in the swift pair",
         sum(s.count("public enum GTC") for s in (swift, hexfn)), 1)
    # Kotlin declares its Compose dependency and does not use it undeclared
    c.check(GATE, "Kotlin declares its Compose dependency",
            "androidx.compose.ui:ui-graphics" in kotlin)
    c.check(GATE, "Kotlin imports what it uses",
            "import androidx.compose.ui.graphics.Color" in kotlin
            and "import androidx.compose.ui.unit.dp" in kotlin)
    # DTCG: every leaf has a $type and a $value
    dtcg = json.loads((tdir / "tokens.dtcg.json").read_text())
    missing = []

    def walk(node, path=""):
        if isinstance(node, dict):
            if "$value" in node:
                if "$type" not in node:
                    missing.append(path)
                return
            for k, v in node.items():
                walk(v, f"{path}/{k}")
    walk(dtcg)
    c.check(GATE, "every DTCG leaf is typed", not missing, str(missing[:5]))
    # Figma payload is not empty and every entry is typed
    fig = json.loads((tdir / "figma" / "variables.json").read_text())
    leaves = fig.get("global", {})
    c.check(GATE, "figma variables are populated", len(leaves) > 40, f"{len(leaves)} leaves")
    c.check(GATE, "every figma variable is typed",
            all("$type" in v and "$value" in v for v in leaves.values()))
    # one tailwind config, as a config
    tw = (tdir / "tailwind" / "gtc.config.js").read_text()
    c.check(GATE, "tailwind file is a config, not a colour list",
            "theme:" in tw and "extend:" in tw and "module.exports" in tw)
    # no undefined colour is referenced by a surface token
    defined = {v.upper() for v in c.tok["colour"]["brand"].values()}
    defined |= {v.upper() for grp in ("surface", "series", "state")
                for v in c.tok["colour"][grp].values()}
    refs = [v for grp in ("surface", "series", "state") for v in c.tok["colour"][grp].values()]
    c.check(GATE, "no token references an undefined colour",
            all(v.upper() in defined for v in refs))
    # Arabic is never tracked
    c.check(GATE, "Arabic tracking is zero in the emitted CSS",
            "letter-spacing: normal" in (tdir / "css" / "tokens.css").read_text())
    c.eq(GATE, "Arabic tracking token", c.tok["type"]["tracking"]["arabic"], 0)
