"""G9 · validation — the competitive and legal corpus is real, sourced, and dated.

The v6 package described its competitors and its legal position in prose. A prose claim is
not evidence. Here the corpus is a directory of real files with a source URL and a pull time
for each, and the checks are measurements over that corpus.
"""
import csv
import hashlib
import json

GATE = "G9"
TITLE = "validation · corpus and facts, sourced"
DEFECTS = ["V2-43", "CM-05", "CM-06", "V2-41", "V1-34"]


def run(c):
    v = c.root / "validation"
    c.check(GATE, "validation/ ships", v.is_dir())
    if not v.is_dir():
        return
    idx = v / "corpus" / "index.csv"
    if not idx.is_file():
        idx = c.root.parent / "validation" / "corpus" / "index.csv"
    c.check(GATE, "corpus index ships", idx.is_file())
    if idx.is_file():
        rows = list(csv.DictReader(idx.open(encoding="utf-8")))
        c.check(GATE, "corpus has at least 40 icons", len(rows) >= 40, f"{len(rows)} rows")
        need = {"id", "store", "app", "url", "image", "pulled"}
        c.check(GATE, "corpus index has the required columns",
                need <= set(rows[0].keys()) if rows else False,
                str(list(rows[0].keys()) if rows else []))
        missing = [r["id"] for r in rows if not all(r.get(k, "").strip() for k in need)]
        c.check(GATE, "every corpus row is fully sourced", not missing, str(missing[:5]))
        # the images it names must exist and be images
        import pathlib
        gone = [r["id"] for r in rows
                if not (idx.parent / r["image"]).is_file() and not (v / r["image"]).is_file()]
        c.check(GATE, "every corpus image ships", not gone, str(gone[:5]))
        # no Google Sheets screenshot smuggled in as an "icon" (V1-34)
        shots = [r for r in rows if "screenshot" in r.get("app", "").lower()]
        c.check(GATE, "no screenshot presented as an app icon", not shots, str(shots[:3]))
    # ── distinctiveness is measured, not declared ──────────────────────────
    dt = v / "data" / "distinctiveness.json"
    c.check(GATE, "distinctiveness data ships", dt.is_file())
    if dt.is_file():
        d = json.loads(dt.read_text())
        c.check(GATE, "distinctiveness is a number", isinstance(d.get("score"), (int, float)),
                str(d)[:120])
        c.check(GATE, "distinctiveness names its nearest competitor",
                bool(d.get("nearest", {}).get("id")), str(d.get("nearest"))[:120])
        c.check(GATE, "distinctiveness is reproducible by a shipped tool",
                (c.root.parent / "tools" / "validation" / "measure.py").is_file())
    # ── the palette of the category, measured over the corpus ──────────────
    ps = v / "data" / "palette_stats.json"
    c.check(GATE, "palette statistics ship", ps.is_file())
    # ── external legal facts: each one carries its URL ─────────────────────
    lf = v / "data" / "external_facts.json"
    if not lf.is_file():
        lf = c.root.parent / "validation" / "data" / "external_facts.json"
    c.check(GATE, "external facts ship", lf.is_file())
    if lf.is_file():
        facts = json.loads(lf.read_text())
        recs = facts if isinstance(facts, list) else facts.get("records", [])
        c.check(GATE, "external facts are records", len(recs) > 0, str(type(facts)))
        bad = [r for r in recs if not str(r.get("url", "")).startswith("http")]
        c.check(GATE, "every external fact carries a URL", not bad, str(bad[:3]))
        bad2 = [r for r in recs if not r.get("pulled")]
        c.check(GATE, "every external fact carries a pull date", not bad2, str(bad2[:3]))
        # honesty: a market that was NOT searched must be recorded as not searched
        c.check(GATE, "unsurveyed markets are declared",
                facts.get("surveyed") is False and bool(facts.get("jurisdictions_NOT_covered")),
                "no record of an unsurveyed market (CM-05 is a DEFERRED defect)")
    # ── human recognition is either measured or explicitly absent ──────────
    rs = v / "data" / "recognition.json"
    if rs.is_file():
        r = json.loads(rs.read_text())
        c.check(GATE, "recognition result states its own method",
                bool(r.get("method")) and bool(r.get("generated")), str(r)[:120])
        c.check(GATE, "recognition result is a measurement, not a placeholder",
                r.get("n", 0) > 0, str(r.get("n")))
    else:
        # no file is acceptable ONLY if the package says so where a reader will look
        rep = c.root / "FINAL_REPORT.md"
        ok = rep.is_file() and "DEFERRED" in rep.read_text(encoding="utf-8")
        c.check(GATE, "absent human test is declared, not implied", ok,
                "no recognition.json and no DEFERRED note")
    # ── the validation kit can be re-run from the repository ───────────────
    vt = c.root.parent / "tools" / "validation"
    c.check(GATE, "validation tools ship with the repo", vt.is_dir(), str(vt))
    if vt.is_dir():
        c.check(GATE, "validation tools are runnable python",
                len(list(vt.glob("*.py"))) >= 2, f"{len(list(vt.glob('*.py')))} tools")
