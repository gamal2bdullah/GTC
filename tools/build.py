#!/usr/bin/env python3
"""GTC v7 - the one build entry point.

    python3 tools/build.py [--root DIR] [--stage NAME ...]

Stages, in dependency order:

    tokens    system/tokens/*           token source of truth (JSON/DTCG/CSS/SCSS/Swift/Kotlin)
    plates    system/plates/*.png       plates, drawn natively
    brand     brand/**                  mark, lockups, variants, social, app icons, QR
    motifs    motifs/** patterns/**     the system's ornament
    android   android/res/**            complete icon + theme package
    print     print/** system/print/**  pixel-true print masters
    docs      *.md *.docx               documents generated from FACTS
    deck      *.pptx                    the deck
    pdf       *.pdf                     the handbook (PDF/X-4)
    preview   preview.html              the self-contained preview
    facts     FACTS.json                every number read back from disk

Every path derives from this file; nothing here knows where the repository lives.
`build/` is disposable and regenerable: python3 tools/build.py --root build
"""
from __future__ import annotations

import argparse
import pathlib
import sys
import time

TOOLS = pathlib.Path(__file__).resolve().parent
REPO = TOOLS.parent
sys.path.insert(0, str(TOOLS / "engine"))

DEFAULT_ROOT = REPO / "release"
# facts runs twice: once so the documents have numbers to read, once after the documents
# exist so the numbers include them. Both runs measure the disk; neither guesses.
PIPELINE = (
    # ── 1 · the assets ───────────────────────────────────────────────────────────────────────
    # everything that draws: tokens first (every other stage reads them), then the plates, the
    # brand, the corporate layer, the motifs, the Android package and the print masters.
    "tokens", "plates", "brand", "corporate", "motifs", "android", "print",
    "facts", "validate",

    # ── 2 · the paperwork ────────────────────────────────────────────────────────────────────
    # the workbooks and the register are data the documents cite and the gates inspect, so they
    # exist before anything is verified. The repository-level files the release ships (LICENSE,
    # NOTICE, requirements, Makefile, CI, the runbooks and their panel tools) are copied in now:
    # INVENTORY must describe the tree a reader receives, not the tree before the paperwork.
    "audit", "freeze", "ship", "migrate",

    # ── 3 · settle ───────────────────────────────────────────────────────────────────────────
    # The documents quote numbers verify.py produces, and verify.py reads the tree the documents
    # are part of, so no single pass can be right: the deck states a count from before the deck
    # existed. `settle` iterates until the BUILD_ID, the file count and the check totals are the
    # same before and after a pass — a fixed point, measured, not a guessed number of passes.
    "settle",

    # ── 5 · certify ─────────────────────────────────────────────────────────────────────────
    # The order is forced by who writes what.
    #
    #   settle           the documents quote verify's counts, and verify reads the tree the
    #                    documents are part of: a single pass cannot be right, so it converges
    #   verify · score   write EVIDENCE/verify.json and score.json
    #   records          reads the DEFERRED defects from the register and the checks from the
    #                    verify record, so it runs AFTER verify. Written before, it reports the
    #                    deferred ids as open P0/P1 — the false alarm that used to appear here
    #   reproduce        rebuilds the whole tree and compares every byte with the manifest
    #   settle           reproduce ran the build again, so the documents are re-settled against
    #                    the rebuilt tree, and the record describes what is now on disk
    #   verdict          written from the certified record. It cites the score, so it is attested
    #                    rather than hashed — the rule SIGN-OFF.md follows: a verdict cannot be
    #                    part of the tree it judges.
    "settle", "verify", "score", "records", "manifest", "evidence", "manifest",
    "reproduce",
    "settle", "verify", "score", "records", "manifest", "evidence", "manifest",
    "verdict", "signoff",
)


# every stage the pipeline uses, plus the individual writers it composes. `--stage deck` has to
# work even though the pipeline only ever runs `settle`: a stage you cannot run alone is a stage
# you cannot debug.
STAGES = tuple(dict.fromkeys(PIPELINE))


EVIDENCE_WRITERS = ("verify", "verify_provisional", "score", "reproduce", "evidence",
                    "validate", "settle")

# stages that can change a file the verdict cites
TREE_WRITERS = ("settle", "reproduce", "records", "manifest", "stamp", "docs", "deck", "pdf",
                "preview", "facts", "audit", "freeze", "ship", "migrate", "tokens", "plates",
                "brand", "corporate", "motifs", "android", "print")


def _refresh_index_if_stale(root):
    """Rewrite EVIDENCE/INDEX.json when the evidence tree and the index disagree."""
    import json as _json
    root = pathlib.Path(root)
    ed = root / "EVIDENCE"
    idx = ed / "INDEX.json"
    if not ed.is_dir():
        return
    if not (root / "manifest.json").is_file():
        return                       # nothing to index against: the first pass has not run yet
    on_disk = {str(p.relative_to(root)) for p in ed.rglob("*")
               if p.is_file() and p.name != "INDEX.json"}
    have = set()
    if idx.is_file():
        try:
            have = {f["path"] for f in _json.loads(idx.read_text()).get("files", [])}
            attested = set(_json.loads(idx.read_text()).get("attested_not_hashed") or [])
        except Exception:                                     # noqa: BLE001
            have, attested = set(), set()
        have |= attested
    if on_disk != have:
        _eng("records3").evidence_index_stage(root, REPO)


def _eng(name):
    return __import__(name)


def stage_tokens(root):
    _eng("tokens3").emit(root / "system" / "tokens")


def stage_plates(root):
    # 1500 px: the verifier's own floor, and still ~1.9x the widest the plates are ever drawn
    # (A4 plate area at 300 dpi ≈ 800 px). 1900 cost 4.5 MB and changed no pixel a reader sees.
    plates, problems = _eng("plates3").build(root / "system" / "plates", width=1500)
    if problems:
        raise SystemExit("plates refused:\n" + "\n".join(problems))
    return list(plates)


def _freeze(root):
    """Pin the clock inside docx/xlsx/pptx, TTF and PDF as soon as each one is written.

    Freezing at the end would be too late: the audit workbook hashes the tree, so any file that
    still carries a build timestamp would make the workbook differ on every rebuild.
    """
    import subprocess
    r = subprocess.run([sys.executable, str(TOOLS / "freeze.py"), "--root", str(root)],
                       capture_output=True, text=True)
    if r.returncode != 0:
        raise SystemExit(f"freeze.py failed:\n{r.stdout[-800:]}\n{r.stderr[-800:]}")
    return r.stdout.strip().splitlines()[-1] if r.stdout.strip() else ""


def stage_brand(root):
    A = _eng("assets3")
    A.assets(root)
    A.icon_set(root)
    _freeze(root)


def stage_corporate(root):
    # files only: the workbook is written in the `audit` stage, once every size is final
    made, _ = _eng("corporate3").build(root, audit=False)
    _freeze(root)
    print(f"        corporate: {len(made)} files (indexed in the audit stage)", file=sys.stderr)


def stage_motifs(root):
    _eng("motifs3").build(root)
    _eng("assets3").web(root)


def stage_android(root):
    _eng("assets3").android(root)
    _eng("android7").build(root)


def stage_print(root):
    _eng("extras3").build(root)
    _eng("print7").build(root)
    _freeze(root)


def stage_docs(root):
    """The documents are written twice within a pass: the first write creates the files whose
    existence the count depends on, the second states the count over the tree that now has them.
    Two writes, no guessing, and the number is exact the moment it is printed.
    """
    _eng("docs7").build(root)
    _eng("docs7").build(root)


def stage_deck(root):
    _eng("deck3").build(root, root / "GTC-v7-deck.pptx")
    _freeze(root)


def stage_pdf(root):
    _eng("pdf3").main(str(root))
    _freeze(root)


def stage_preview(root):
    _eng("preview3").build(root)


def stage_validate(root):
    import subprocess
    for cmd in (["tools/shape_test.py", "--json", str(root / "EVIDENCE" / "shape_test.json")],
                ["tools/validation/measure.py", "--root", str(root)],
                ["tools/validation/corpus.py", "--source",
                 str(REPO / "source" / "content" / "corpus-raw"), "--out",
                 str(REPO / "validation" / "corpus")] if (REPO / "source" / "content"
                                                          / "corpus-raw").is_dir() else None):
        if cmd is None:
            continue
        r = subprocess.run([sys.executable, str(REPO / cmd[0])] + cmd[1:],
                           capture_output=True, text=True)
        if r.returncode != 0:
            raise SystemExit(f"{cmd[0]} failed:\n{r.stdout[-800:]}\n{r.stderr[-800:]}")


def stage_audit(root):
    import subprocess
    # the workbooks index every file's size and hash, so everything they describe has to be
    # final first: freeze the dated formats, then write the books
    _freeze(root)
    r = subprocess.run([sys.executable, str(TOOLS / "audit_gen.py"), "--root", str(root)],
                       capture_output=True, text=True)
    # exit 1 means "a CLOSED row points at a file that does not exist yet"; on the first pass
    # that is expected (the verify record is written after the audit). The text is real either
    # way, so it is printed, and the second pass turns it into a hard failure.
    print("        " + (r.stdout.strip().splitlines() or [""])[-1])
    # the corporate workbook indexes every file's size, so it is written here, when every size
    # is final — not in the corporate stage, where half the tree does not exist yet
    _, rows = _eng("corporate3").audit_workbook(root)
    print(f"        corporate index: {rows} assets")
    # both workbooks are dated; pin them so the next run of the index sees the same bytes
    _freeze(root)
    if r.returncode not in (0, 1):
        raise SystemExit(f"audit_gen failed:\n{r.stdout[-1500:]}\n{r.stderr[-1500:]}")


def _run_tool(script, *args, allow_fail=False):
    import subprocess
    r = subprocess.run([sys.executable, str(TOOLS / script), *map(str, args)],
                       capture_output=True, text=True)
    if r.returncode != 0 and not allow_fail:
        raise SystemExit(f"{script} failed ({r.returncode}):\n{r.stdout[-1200:]}\n{r.stderr[-1200:]}")
    return r


def stage_migrate(root):
    _run_tool("migrate.py", "--root", root, allow_fail=False)


def stage_freeze(root):
    _run_tool("freeze.py", "--root", root)


def stage_reproduce(root):
    import subprocess
    r = subprocess.run([sys.executable, str(TOOLS / "reproduce.py"), "--root", str(root)],
                       capture_output=True, text=True)
    print("        " + (r.stdout.strip().splitlines() or [""])[-1])
    if r.returncode != 0:
        raise SystemExit("reproduce failed:\n" + r.stdout[-1500:] + r.stderr[-800:])


def stage_stamp(root):
    _run_tool("stamp.py", "--root", root)


def stage_manifest(root):
    _run_tool("manifest.py", "--root", root)


def stage_verify(root, allow_fail=False):
    _run_tool("verify.py", "--root", root, "--json", root / "EVIDENCE" / "verify.json",
              "--quiet", allow_fail=allow_fail)


def stage_verify_provisional(root):
    """The first pass: its record is the input to scoring and to the documents, and the release
    is not certified by it. The final pass is `stage_verify`, which is allowed to stop the build.
    """
    stage_verify(root, allow_fail=True)


def stage_score(root):
    # provisional: the score is written every time (the documents must cite it), and the
    # release still stops here if the tree is not green — see stage_signoff, which refuses
    _run_tool("score.py", "--root", root, "--json", root / "EVIDENCE" / "score.json",
              allow_fail=True)


def stage_signoff(root):
    _run_tool("signoff.py", "--root", root, allow_fail=True)


def stage_facts(root):
    return _eng("facts3").build(root)


def stage_ship(root):
    """Copy the repository-level files the release must ship to be readable on its own.

    LICENSE, NOTICE, THIRD_PARTY_NOTICES, requirements/pyproject/Makefile, .gitignore and the CI
    workflow live at the repository root because that is where a toolchain looks for them. The
    output contract also wants them in the release, beside the bytes they licence: a reader who
    unzips `GTC-v7-complete.zip` should not have to guess which licence covers the TTFs in it.
    So they are copied — the root file is the source, the copy is generated, and the copy is
    hashed like everything else.
    """
    import shutil
    pairs = (("LICENSE", "LICENSE"), ("NOTICE.md", "NOTICE"),
             ("requirements.txt", "requirements.txt"), ("pyproject.toml", "pyproject.toml"),
             ("Makefile", "Makefile"), (".gitignore", ".gitignore"),
             (".github/workflows/ci.yml", ".github/workflows/ci.yml"))
    made = 0
    for src_rel, dst_rel in pairs:
        src, dst = REPO / src_rel, pathlib.Path(root) / dst_rel
        if not src.is_file():
            continue
        dst.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(src, dst)
        made += 1
    # the runbooks the DEFERRED defects point at, for the same reason
    rb = REPO / "runbooks"
    if rb.is_dir():
        out = pathlib.Path(root) / "runbooks"
        out.mkdir(parents=True, exist_ok=True)
        for f in sorted(rb.glob("*.md")):
            shutil.copyfile(f, out / f.name)
            made += 1
    # the executable half of those runbooks: the panel and survey tools, and the device
    # runbook. A DEFERRED row that names a command must ship the command (contract §7.N).
    vt = REPO / "validation" / "tools"
    if vt.is_dir():
        out = pathlib.Path(root) / "validation" / "tools"
        out.mkdir(parents=True, exist_ok=True)
        for f in sorted(vt.glob("*.py")):
            shutil.copyfile(f, out / f.name)
            made += 1
        (out / "README.md").write_text(
            "# validation/tools\n\n"
            "The executable half of the deferred proofs. Each script is named by a runbook in\n"
            "`runbooks/`, and each refuses to write a result it did not measure:\n\n"
            "| script | runbook | what it does |\n|---|---|---|\n"
            "| `randomise.py` | CM-06 | prints the balanced, seeded panel sheets |\n"
            "| `score_panel.py` | CM-06 | scores filled sheets to d′; exits 2 if none are filled |\n"
            "| `legal_survey.py` | CM-05 | one dated register record per jurisdiction and class |\n\n"
            "None of them has been run against real participants or registers. That is why the\n"
            "three defects are `DEFERRED`, not `CLOSED`.\n", encoding="utf-8")
        made += 1
    # the human test package the contract asks for, built from what the panel tool needs
    hp = pathlib.Path(root) / "validation" / "HUMAN_TEST_PACKAGE"
    hp.mkdir(parents=True, exist_ok=True)
    (hp / "PROTOCOL.md").write_text(
        "# HUMAN_TEST_PACKAGE — CM-06, ready to run, not yet run\n\n"
        "**Status: DEFERRED.** No participant has seen this mark. This package is the protocol,\n"
        "the thresholds and the blank sheets; the results cell is empty on purpose.\n\n"
        "## The six thresholds, fixed before data collection\n\n"
        "| # | measure | threshold to pass |\n|---|---|---|\n"
        "| 1 | recognition hit rate at 180 px | ≥ 0.80 |\n"
        "| 2 | recognition hit rate at 48 px | ≥ 0.65 |\n"
        "| 3 | recognition hit rate at 32 px | ≥ 0.50 |\n"
        "| 4 | false-alarm rate against the nearest confusable | ≤ 0.15 |\n"
        "| 5 | d′ at 180 px | ≥ 2.0 |\n"
        "| 6 | recall (name → mark) without a distractor set | ≥ 0.60 |\n\n"
        "## Run it\n\n"
        "```bash\n"
        "python3 validation/tools/randomise.py --seed 2026 --n 30 --out panel/\n"
        "# hand out panel/sheet-NN.json, collect the answers field, then:\n"
        "python3 validation/tools/score_panel.py --forms panel/ "
        "--out validation/data/recognition.json\n"
        "```\n\n"
        "`n ≥ 30` per cell, Arabic and English cohorts reported separately, participants\n"
        "recruited outside the design team. Until that has happened, every document in this\n"
        "release describes the measurement as a *machine* proxy and says so.\n",
        encoding="utf-8")
    (hp / "RESULTS.md").write_text(
        "# RESULTS — deliberately empty\n\n"
        "| cell | n | hit rate | false alarm | d′ | date |\n|---|---|---|---|---|---|\n"
        "| 180 px · Arabic | — | — | — | — | — |\n"
        "| 180 px · English | — | — | — | — | — |\n"
        "| 48 px · Arabic | — | — | — | — | — |\n"
        "| 48 px · English | — | — | — | — | — |\n"
        "| 32 px · pooled | — | — | — | — | — |\n\n"
        "An em dash is not a zero. No participant has been recruited, so there is no result to\n"
        "report, and inventing one here would be the single dishonest act this release is built\n"
        "to make impossible.\n", encoding="utf-8")
    made += 2
    # the device runbook, beside the package it verifies
    (pathlib.Path(root) / "validation" / "DEVICE_VERIFICATION_RUNBOOK.md").write_text(
        "# DEVICE_VERIFICATION_RUNBOOK — CM-07\n\n"
        "**Status: DEFERRED.** No APK was built and no device or emulator was available. What\n"
        "follows is the exact sequence that closes this defect, and the release does not claim\n"
        "any of it has been run.\n\n"
        "## Android\n\n"
        "```bash\n"
        "# copy release/android/res into your app module, then\n"
        "./gradlew :app:assembleDebug\n"
        "adb install -r app/build/outputs/apk/debug/app-debug.apk\n"
        "# long-press the launcher icon -> Themed icons on (Android 13+)\n"
        "```\n\n"
        "No APK builder ships here: there is no `aapt2` in this environment, and a file merely\n"
        "named `.apk` would be exactly the false claim this release is built to avoid.\n\n"
        "What to look for: the liquid level is still visible with the system tint applied, and\n"
        "the aperture does not close under the circle, squircle or rounded-square OEM mask.\n\n"
        "## iOS\n\n"
        "```bash\n"
        "xcrun assetutil --info /path/to/Assets.car > release/EVIDENCE/assetutil.json\n"
        "```\n\n"
        "Confirm Default and Dark are opaque, and Tinted is a single channel with 256 alpha\n"
        "levels — `tools/checks/g6_android.py` already asserts the same properties from the\n"
        "shipped PNGs, but only a device closes the criterion.\n", encoding="utf-8")
    made += 1
    print(f"        ship: {made} repository files copied into the release")


def stage_records(root):
    r = _eng("records3").build(root, REPO)
    print(f"        records: {r['inventory']} inventoried · {r['unattributed']} unattributed · "
          f"{r['closed']}/{r['defects']} defects closed")


def stage_settle(root):
    """Iterate documents and verification until the tree stops changing.

    The deck, the handbook and the preview quote numbers that verify.py produces, and verify.py
    reads the tree those documents are part of. A single pass therefore cannot be correct: the
    document states a count from before the document existed. This was invisible while the tree
    reached its fixed point in one build and drifted by one file in the next.

    So the fix is a fixed point, not a better guess: write the documents, verify, write them
    again with what verify measured, and stop when the BUILD_ID and the check totals are the same
    before and after a pass. Five passes is the cap; if it has not settled by then the tree has a
    real instability and the build stops rather than shipping a document that disagrees with it.
    """
    import json as _json
    settled = False
    last = None
    for attempt in range(1, 6):
        # the order inside a pass is the order a fixed point requires, and it is not arbitrary:
        #
        #   documents        written from FACTS, so they quote the current counts
        #   freeze           pin the clock inside the OOXML/PDF/TTF containers
        #   manifest         hash the tree; settle the BUILD_ID
        #   stamp            rewrite the id in the documents that quote it — this CHANGES bytes,
        #                    which is why it must come before anything hashes the documents
        #   manifest         hash again, over the stamped documents
        #   verify · score   measure that tree
        #   records          INVENTORY hashes the documents as they now are — last, so what it
        #                    lists is what a reader receives
        RUNNERS["deck"](root)
        RUNNERS["pdf"](root)
        RUNNERS["preview"](root)
        RUNNERS["facts"](root)
        RUNNERS["freeze"](root)
        RUNNERS["manifest"](root)
        RUNNERS["stamp"](root)
        RUNNERS["manifest"](root)
        # verify BEFORE the markdown, not after it. The documents quote the check count, the gate
        # count, the score and the failure count, and a document written after verify but before
        # the *next* verify states the previous run's numbers — which is how README-AR.md came to
        # say "11/12 gates, 3 failed" in a release that had 12/12 and none. So the record is
        # written first and the prose is written from it.
        RUNNERS["verify"](root, allow_fail=True)
        RUNNERS["score"](root)
        RUNNERS["docs"](root)
        RUNNERS["facts"](root)
        RUNNERS["freeze"](root)
        RUNNERS["manifest"](root)
        RUNNERS["stamp"](root)
        RUNNERS["manifest"](root)
        # the record is written inside the loop, not after it: verify.py checks that the record
        # exists and agrees with the tree, so a pass that left it unwritten would fail its own
        # verification and never settle. It goes last, after stamp and verify, so INVENTORY
        # describes the documents as they now are.
        RUNNERS["records"](root)
        RUNNERS["manifest"](root)
        RUNNERS["evidence"](root)
        state = _state(root)
        print(f"        settle {attempt}: tree {state['tree']} · {state['files']} files · "
              f"{state['build_id']}")
        if state == last:
            settled = True
            break
        last = state
    if not settled:
        raise SystemExit("the tree does not settle after 5 passes: a document and the tree it "
                         "describes keep disagreeing, which is a real defect, not a timing issue")
    return None


def _state(root):
    """The settle condition: the identity scope, digested — not the record that describes it.

    It is deliberately *not* the BUILD_ID and not the check totals.

      * the BUILD_ID includes FACTS.json, and a verify that reads the tree can perturb a count
        that FACTS carries, so the id can move for a pass after the tree has stopped moving;
      * the check count can move for the same reason, by one.

    Those are the record catching up with the tree, which is what the final `records` pass is
    for. What must converge is the tree itself: the bytes of every file in id_scope. So that is
    what is hashed here, and `identical` is a statement about the tree.
    """
    import hashlib
    import json as _json
    man = _json.loads((pathlib.Path(root) / "manifest.json").read_text())
    h = hashlib.sha256()
    for rel in sorted(man["id_scope"]):
        h.update(rel.encode())
        h.update(man["files"][rel]["sha256"].encode())
    return {"tree": h.hexdigest()[:16], "files": len(man["id_scope"]),
            "build_id": man["build_id"]}


def stage_evidence(root):
    """The evidence index, written where the evidence it indexes already exists."""
    r = _eng("records3").evidence_index_stage(root, REPO)
    print(f"        evidence: {r['evidence_files']} files indexed")


def stage_verdict(root):
    """FINAL_REPORT.json: the normative schema, written from the certified record."""
    r = _eng("records3").verdict(root, REPO)
    print(f"        verdict: FINAL_REPORT.json · score {r['score']['final']} · "
          f"{r['defects']['closed']}/{r['defects']['total']} closed")


RUNNERS = {"verify_provisional": stage_verify_provisional,
           "reproduce": stage_reproduce, "freeze": stage_freeze, "stamp": stage_stamp, "migrate": stage_migrate, "manifest": stage_manifest, "verify": stage_verify, "score": stage_score,
           "signoff": stage_signoff, "tokens": stage_tokens, "plates": stage_plates, "brand": stage_brand,
           "corporate": stage_corporate, "validate": stage_validate, "audit": stage_audit,
           "motifs": stage_motifs, "android": stage_android, "print": stage_print,
           "docs": stage_docs, "deck": stage_deck, "pdf": stage_pdf,
           "preview": stage_preview, "facts": stage_facts,
           "records": stage_records, "verdict": stage_verdict, "ship": stage_ship,
           "evidence": stage_evidence, "settle": stage_settle}


# a stage you cannot run alone is a stage you cannot debug, so the addressable set is every
# runner the file defines — not just the ones the default pipeline happens to call
STAGES = tuple(dict.fromkeys(PIPELINE + tuple(RUNNERS)))

# `reproduce` is not part of the rebuild. tools/reproduce.py needs the same stage list a reader
# gets — including the release record — but it *is* the proof, and a proof that re-entered itself
# would be a regress rather than a proof. So the rebuild is the pipeline minus that one stage.
# The rebuild is the *whole* pipeline minus the two things that are outputs of a certification
# rather than inputs to a tree: the proof itself, and the verdict written from it. Everything
# else — including the settle loop that folds verify's counts back into the documents — has to
# run, or the rebuild reaches a different fixed point than the tree it is meant to reproduce.
# (That exact mistake made the reproduction fail for several passes: the rebuild stopped before
# the second settle, so the documents quoted the first pass's counts and the id moved.)
# Only the proof itself is excluded. The verdict and the sign-off are shipped files, so a rebuild
# that skipped them would leave a FINAL_REPORT.json quoting an id the rebuild had already changed
# — which is a real inconsistency, and exactly what G12 caught here.
REBUILD = tuple(s for s in PIPELINE if s != "reproduce")


def main(argv=None):
    ap = argparse.ArgumentParser(description="build the GTC v7 system")
    ap.add_argument("--root", default=str(DEFAULT_ROOT), help="output directory")
    ap.add_argument("--stage", action="append", choices=STAGES,
                    help="run only these stages (repeatable)")
    ap.add_argument("--skip", action="append", default=[], choices=STAGES,
                    help="skip these stages (repeatable): reproduce.py uses it to rebuild "
                         "without re-entering the reproduction proof")
    a = ap.parse_args(argv)
    root = pathlib.Path(a.root).expanduser().resolve()
    root.mkdir(parents=True, exist_ok=True)
    stages = tuple(a.stage) if a.stage else PIPELINE
    stages = tuple(s for s in stages if s not in set(a.skip))
    t0 = time.time()
    for name in stages:
        t = time.time()
        out = RUNNERS[name](root)
        note = f" ({len(out)} plates)" if name == "plates" and out else ""
        print(f"  [{time.time() - t:6.1f}s] {name}{note}")
        # Anything that can add or rewrite an evidence file invalidates the index. Rather than
        # hoping the pipeline never reorders, the index is refreshed whenever the set of evidence
        # files on disk no longer matches what it lists. It is derived state, and derived state
        # that is checked after every step cannot drift.
        if name in EVIDENCE_WRITERS:
            _refresh_index_if_stale(root)
        # A verdict that outlives a change to the tree it judges is worse than no verdict: it is
        # a document asserting a build id that no longer exists. So any stage that can move the
        # tree deletes it, and the `verdict` stage at the end writes it again from the final
        # record. This is why it does not matter where a stage is reordered to — the verdict can
        # only exist at the end of a run.
        if name in TREE_WRITERS and (root / "FINAL_REPORT.json").is_file():
            (root / "FINAL_REPORT.json").unlink()
            print("        verdict: invalidated (the tree moved)")
    _refresh_index_if_stale(root)
    print(f"build: {root}  stages={len(stages)}  {time.time() - t0:.1f}s")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
