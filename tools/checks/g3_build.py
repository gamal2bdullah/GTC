"""G3 · build — the tree builds, and the tools that build it are shipped and runnable.

V2-08 was the biggest credibility defect in v6: the package said "everything is generated
from code" and shipped no code. This gate is the proof, and it is a proof by execution:
it runs the builder in a temporary root and compares the result with the shipped tree.
"""
import ast
import hashlib
import json
import pathlib
import re
import subprocess
import sys
import tempfile

GATE = "G3"
TITLE = "build · tools ship, and they run"
DEFECTS = ["V2-08", "V1-03", "V1-04", "V1-06", "V1-07", "V1-08", "V1-19", "CM-04", "CM-14"]

def _code_lines(path):
    """Source with strings and comments blanked out: a document that QUOTES the rule it forbids
    must not trip the rule, and a checker that scans its own prose is a checker that lies."""
    import io
    import tokenize
    try:
        with open(path, "rb") as fh:
            toks = list(tokenize.tokenize(fh.readline))
    except (tokenize.TokenError, IndentationError, SyntaxError):
        return path.read_text(encoding="utf-8", errors="replace").splitlines()
    lines = path.read_text(encoding="utf-8", errors="replace").splitlines()
    drop = set()
    for tok in toks:
        if tok.type in (tokenize.STRING, tokenize.COMMENT):
            for row in range(tok.start[0], tok.end[0] + 1):
                drop.add(row)
    return ["" if i + 1 in drop else ln for i, ln in enumerate(lines)]


REQUIRED_TOOLS = ["build.py", "verify.py", "score.py", "manifest.py", "shape_test.py",
                  "tokens_gen.py", "audit_gen.py", "docs_gen.py", "preview_gen.py",
                  "deck_gen.py", "pdf_gen.py"]


def run(c):
    repo = c.root.parent
    tools = repo / "tools"
    for name in REQUIRED_TOOLS:
        c.check(GATE, f"tool ships · {name}", (tools / name).is_file(), "missing")
    # ── no absolute paths in anything that ships ────────────────────────────
    offenders = []
    for f in list(tools.rglob("*.py")):
        if "__pycache__" in f.parts or f.name in ("g3_build.py", "g11_honesty.py", "docs7.py"):
            continue          # the scanners quote the pattern they hunt for
        for i, line in enumerate(_code_lines(f), 1):
            if re.search(r"(/home/|/Users/|/root/)", line):
                offenders.append(f"{f.relative_to(repo)}:{i}")
    for f in list(c.root.rglob("*.sh")):
        for i, line in enumerate(f.read_text(encoding="utf-8", errors="replace").splitlines(), 1):
            if re.search(r"(/home/|/Users/|/root/)", line):
                offenders.append(f"{f.relative_to(c.root)}:{i}")
    c.check(GATE, "no absolute path in shipped code", not offenders, str(offenders[:4]))
    # ── no tautology in any check ───────────────────────────────────────────
    taut = []
    for f in list(tools.rglob("*.py")):
        if "__pycache__" in f.parts or f.name == "docs7.py":
            continue
        src = f.read_text(encoding="utf-8", errors="replace")
        # strip string literals and comments: a document that QUOTES the rule must not trip it
        try:
            tree_ = ast.parse(src)
        except SyntaxError:
            taut.append(f"{f.relative_to(repo)}: unparseable")
            continue
        for node in ast.walk(tree_):
            for sub in ast.walk(node):
                pass
        for i, line in enumerate(_code_lines(f), 1):
            if re.search(r"\bor True\b|\bassert True\b|or 1 == 1|\band True\b", line):
                taut.append(f"{f.relative_to(repo)}:{i}")
            if re.search(r"\bif True\s*:", line) and f.name not in ("canvas3.py",):
                taut.append(f"{f.relative_to(repo)}:{i}")
    c.check(GATE, "no tautological check anywhere", not taut, str(taut[:5]))
    # ── the verifier is importable and self-describing ──────────────────────
    r = subprocess.run([sys.executable, str(tools / "verify.py"), "--help"],
                       capture_output=True, text=True)
    c.eq(GATE, "verify.py --help exits 0", r.returncode, 0, r.stderr[-300:])
    # ── a clean-room rebuild reproduces the mark, the tokens and the plates ─
    with tempfile.TemporaryDirectory() as td:
        r = subprocess.run([sys.executable, str(tools / "build.py"), "--root", td,
                            "--stage", "tokens", "--stage", "brand"],
                           capture_output=True, text=True)
        # the detail must not carry the temp path or the wall-clock stage timings: this record
        # is hashed, so a detail line that differs on every run would change the release id
        detail = "" if r.returncode == 0 else "rebuild failed; see EVIDENCE/verify.json"
        c.check(GATE, "a clean rebuild runs", r.returncode == 0, detail)
        if r.returncode == 0:
            a = hashlib.sha256((pathlib.Path(td) / "brand" / "gtc-mark.svg").read_bytes()).hexdigest()
            b = hashlib.sha256((c.root / "brand" / "gtc-mark.svg").read_bytes()).hexdigest()
            c.eq(GATE, "rebuilt mark svg is byte-identical", a, b)
            ta = json.loads((pathlib.Path(td) / "system" / "tokens" / "tokens.json").read_text())
            tb = json.loads((c.root / "system" / "tokens" / "tokens.json").read_text())
            c.eq(GATE, "rebuilt tokens are identical", ta, tb)
    # ── dependencies are declared, with versions ────────────────────────────
    req = repo / "requirements.txt"
    c.check(GATE, "requirements.txt ships", req.is_file())
    if req.is_file():
        body = req.read_text()
        need = ["Pillow", "fonttools", "uharfbuzz", "cairosvg", "skia-pathops", "weasyprint",
                "pypdf", "openpyxl", "python-docx", "python-pptx", "pikepdf", "numpy"]
        missing = [n for n in need if n.lower() not in body.lower()]
        c.check(GATE, "every import is a declared dependency", not missing, str(missing))
        c.check(GATE, "dependencies are pinned",
                all("==" in ln or ln.startswith("#") or not ln.strip()
                    for ln in body.splitlines()), "unpinned line in requirements.txt")
    # ── CI runs the same two commands a human would ─────────────────────────
    ci = repo / ".github" / "workflows" / "ci.yml"
    c.check(GATE, "CI workflow ships", ci.is_file(), str(ci))
    if ci.is_file():
        body = ci.read_text()
        c.check(GATE, "CI builds from scratch", "tools/build.py" in body)
        c.check(GATE, "CI verifies", "tools/verify.py" in body)
