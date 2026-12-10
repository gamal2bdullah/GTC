"""G1 · identity — the mark is MARK-3, and it has not drifted.

Every check recomputes. The hash is derived from the path data, not read from a comment;
the proportions are derived from the ink box, not from the constants that produced it.
"""
import hashlib

import mark3 as M

GATE = "G1"
TITLE = "identity · MARK-3, frozen"
DEFECTS = ["V2-21"]


def run(c):
    paths = "".join(M.PATHS[k] for k in ("ring", "liquid", "bar", "scale"))
    h = hashlib.sha256(paths.encode()).hexdigest()[:16]
    c.eq(GATE, "geometry hash is the frozen one", h, M.MARK_HASH, f"{h} != {M.MARK_HASH}")
    c.eq(GATE, "mark revision", M.MARK_REV, "GTC-MARK-3")
    # the four shape relationships that make MARK-3 what it is
    c.eq(GATE, "ink box is square", M.INK_R - M.INK_L, M.INK_B - M.INK_T,
         f"{M.INK_R - M.INK_L} x {M.INK_B - M.INK_T}")
    c.eq(GATE, "terminal is half the pen", M.TERM, M.T / 2)
    c.check(GATE, "the level is the diameter", abs(M.LEVEL - M.CY) < 1e-9,
            f"LEVEL {M.LEVEL} CY {M.CY}")
    # the aperture runs from -78 to -30 degrees on the canvas: a 48-degree opening in the
    # lower right quadrant, and the bar points into it
    c.check(GATE, "the aperture is a 48-degree opening in the lower right",
            abs((M.GAP_B - M.GAP_A) - 48) < 1e-9 and M.GAP_A < 0 and M.GAP_B < 0,
            f"{M.GAP_A}deg -> {M.GAP_B}deg")
    # the scale is the real area function: chord(50 %) must be the inner radius itself
    c.check(GATE, "volume scale solved by area", abs(M.chord(50) - M.RI) < 1e-9,
            f"chord(50) = {M.chord(50)} vs RI {M.RI}")
    cs = [M.chord(f) for f in M.TICKS]
    c.check(GATE, "scale is monotonic", all(b > a for a, b in zip(cs, cs[1:])), str(cs))
    # the shipped SVG must carry the same path data it claims
    svg = (c.root / "brand" / "gtc-mark.svg").read_text(encoding="utf-8")
    c.check(GATE, "shipped svg carries the ring path", M.PATHS["ring"] in svg,
            "ring path not found in brand/gtc-mark.svg")
    c.check(GATE, "shipped svg carries the liquid path", M.PATHS["liquid"] in svg,
            "liquid path not found in brand/gtc-mark.svg")
    # FACTS must repeat the same hash — a fact that disagrees with the geometry is a lie
    c.eq(GATE, "FACTS repeats the geometry hash", c.facts.get("mark", {}).get("hash"), h)
    # no second mark: exactly one mark definition module
    eng = c.root.parent / "tools" / "engine"
    if eng.exists():
        marks = [p.name for p in eng.glob("mark*.py")]
        c.eq(GATE, "one mark module", marks, ["mark3.py"])
