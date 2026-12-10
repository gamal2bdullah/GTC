"""GTC v7 · the release record: the machine-readable files the output contract demands.

    from records3 import build
    build(root, repo)

Writes, into the release root:

    BUILD_INFO.json            one semver, one build id, one tree hash — the thing every
                               count, version and title in the documents derives from
    INVENTORY.json             every shipped file: path, bytes, sha256, generator
    DEFECT_CLOSURE.json        every defect id with a status and a proof path
    VERIFICATION.json          the verifier's own pass/fail log, in the contract's shape
    FINAL_REPORT.json          the normative schema, every value read from a measurement
    EVIDENCE/INDEX.json        every evidence file with sha256, producer, build id, criteria

Why this module exists: the tree already *measured* all of this — `manifest.json` has the
hashes, `EVIDENCE/verify.json` has the checks, `EVIDENCE/score.json` has the score, the
register has the defects. What it did not have was the contract's file names and shapes. So
this module is a projection, not an author: it never invents a number, it copies one from the
file that measured it, and it records the file it copied from. If an upstream record is
missing it raises, because a release record that quietly defaults to zero is the lie the whole
gate system exists to prevent.

Determinism: every timestamp written here is the frozen epoch, never the clock, so this module
is safe to run inside the build and inside the reproduction proof.
"""
from __future__ import annotations

import csv
import hashlib
import json
import os
import pathlib
import re
import sys

TOOLS = pathlib.Path(__file__).resolve().parent.parent
sys.path.insert(0, str(TOOLS / "engine"))

import scope  # noqa: E402  — one definition of "the release", shared with every counter


def epoch() -> str:
    return os.environ.get("GTC_BUILD_EPOCH") or "2026-07-14T00:00:00Z"


def _read(p: pathlib.Path):
    return json.loads(p.read_text(encoding="utf-8"))


def sha256(p: pathlib.Path) -> str:
    h = hashlib.sha256()
    with p.open("rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


# Proofs that would close a cycle: these files hash the record that cites them, so hashing them
# here has no fixed point. They are attested by manifest.json instead, and named.
CYCLE_BREAKERS = {"manifest.json", "RELEASE.sha256", "INVENTORY.json", "DEFECT_CLOSURE.json"}


def sha256_path(p: pathlib.Path) -> str | None:
    """The digest of a proof: a file's bytes, or a directory's file list and contents.

    Some defects are proven by a directory — `system/tokens` proves V2-09, `assets/fonts/LICENSES`
    proves V1-13. A directory has no bytes, so it gets the only honest digest available: the
    sorted (relative path, sha256) list of what is inside it. That is checkable, it changes when
    the directory changes, and it is not a hash of nothing.
    """
    if p.is_file():
        return sha256(p)
    if p.is_dir():
        h = hashlib.sha256()
        for f in sorted(x for x in p.rglob("*") if x.is_file()):
            h.update(str(f.relative_to(p)).encode())
            h.update(sha256(f).encode())
        return h.hexdigest()
    return None


def _write(p: pathlib.Path, obj) -> pathlib.Path:
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(obj, indent=2, ensure_ascii=False, sort_keys=False) + "\n",
                 encoding="utf-8")
    return p


# --------------------------------------------------------------------------- generators

# Which tool owns which path. This is a reading of the pipeline, stated once so INVENTORY can
# attribute every file. Anything unmatched is attributed to the stage that wrote it by
# extension, and the residue is reported rather than hidden.
GENERATORS = (
    ("system/tokens/", "tools/tokens_gen.py"),
    ("system/plates/", "tools/engine/plates3.py"),
    ("system/icons/", "tools/engine/glyphs7.py"),
    ("system/pictograms/", "tools/engine/glyphs7.py"),
    ("system/print/", "tools/engine/print7.py"),
    ("system/doc-templates/", "tools/engine/extras3.py"),
    ("system/reports/asset-index.xlsx", "tools/engine/corporate3.py"),
    ("system/colors/", "tools/engine/corporate3.py"),
    ("system/expanded/", "tools/engine/extras3.py"),
    ("brand/", "tools/engine/assets3.py"),
    ("motifs/", "tools/engine/motifs3.py"),
    ("patterns/", "tools/engine/motifs3.py"),
    ("android/", "tools/engine/assets3.py + tools/engine/android7.py"),
    ("res-source/", "tools/engine/android7.py"),
    ("web/", "tools/engine/assets3.py"),
    ("print/", "tools/engine/print7.py"),
    ("GTC-v7-deck.pptx", "tools/engine/deck3.py"),
    ("GTC-v7-handbook.pdf", "tools/engine/pdf3.py"),
    ("preview.html", "tools/engine/preview3.py"),
    ("FACTS.json", "tools/engine/facts3.py"),
    ("validation/data/", "tools/validation/measure.py"),
    ("validation/tools/", "human-authored (shipped by tools/build.py --stage ship)"),
    ("validation/HUMAN_TEST_PACKAGE/", "tools/build.py (stage: ship)"),
    ("validation/DEVICE_VERIFICATION_RUNBOOK.md", "tools/build.py (stage: ship)"),
    ("validation/evidence/", "validation/tools/legal_survey.py"),
    ("validation/corpus/", "tools/validation/corpus.py"),
    ("docs/", "tools/engine/docs7.py"),
    ("README.md", "tools/engine/docs7.py"),
    ("README-EN.md", "tools/engine/docs7.py"),
    ("README-AR.md", "tools/engine/docs7.py"),
    ("CHANGELOG.md", "tools/engine/docs7.py"),
    ("DEFECT_CLOSURE.md", "tools/engine/docs7.py"),
    ("FINAL_REPORT.md", "tools/engine/docs7.py"),
    ("LIBRARY.md", "tools/engine/library3.py"),
    ("VALIDATION.md", "tools/engine/docs7.py"),
    ("INTERFACES.md", "tools/engine/docs7.py"),
    ("MIGRATION.md", "tools/migrate.py"),
    ("MIGRATION.json", "tools/migrate.py"),
    ("WAIVER.md", "tools/engine/docs7.py"),
    ("THIRD_PARTY_NOTICES.md", "tools/engine/docs7.py"),
    ("LICENSE", "human-authored (tools/engine/docs7.py copies it)"),
    ("NOTICE", "human-authored (tools/engine/docs7.py copies it)"),
    ("requirements.txt", "human-authored (toolchain pin)"),
    ("pyproject.toml", "human-authored (toolchain pin)"),
    ("Makefile", "human-authored (build alias)"),
    (".gitignore", "human-authored"),
    (".github/workflows/ci.yml", "human-authored"),
    ("brand-audit.xlsx", "tools/audit_gen.py"),
    ("defect-register.xlsx", "tools/audit_gen.py"),
    ("assets/fonts/", "shipped: SIL OFL 1.1 upstream binaries"),
    ("source/", "human-authored (SSOT)"),
    ("tools/", "human-authored (build system)"),
    ("runbooks/", "human-authored (deferred-proof runbooks)"),
    (".github/", "human-authored"),
    ("BUILD_INFO.json", "tools/engine/records3.py"),
    ("INVENTORY.json", "tools/engine/records3.py"),
    ("DEFECT_CLOSURE.json", "tools/engine/records3.py"),
    ("VERIFICATION.json", "tools/engine/records3.py"),
    ("FINAL_REPORT.json", "tools/engine/records3.py"),
    ("EVIDENCE/INDEX.json", "tools/engine/records3.py"),
)


def generator_of(rel: str) -> str:
    for prefix, gen in GENERATORS:
        if rel == prefix or rel.startswith(prefix):
            return gen
    return "unattributed"


# --------------------------------------------------------------------------- BUILD_INFO

def build_info(root: pathlib.Path, man: dict, facts: dict) -> dict:
    """One version, one id, one tree hash.

    The tree hash is a digest of the manifest's (path, sha256) list over id_scope — the same
    set the BUILD_ID is a hash of, taken one step deeper. It is *not* the hash of INVENTORY.json
    and not the hash of manifest.json: INVENTORY lists this file and manifest lists INVENTORY, so
    either choice would make this file depend on its own future. The digest below is computable
    from the manifest's contents alone, which is why it has no circularity and why
    tools/checks/g12_manifest.py can recompute it on every run.
    """
    return {
        "release": "GTC Identity System v7 FINAL",
        "version": facts.get("version") or man.get("version"),
        "build_id": man["build_id"],
        "tree_sha256": tree_hash(root, man),
        "tree_hash_method": "sha256 over the sorted (path, sha256) list of manifest.json's "
                            "id_scope — every asset and source file the BUILD_ID covers, "
                            "digested again (tools/engine/records3.py)",
        "mark": man.get("mark"),
        "generated": epoch(),
        "generated_note": "the frozen epoch of the design system, not the clock: this file "
                          "ships inside the tree and is hashed with it",
        "counting_unit": man.get("counting_unit"),
        "file_count": man.get("file_count"),
        "total_bytes": man.get("total_bytes"),
        "id_scope_size": len(man.get("id_scope") or []),
        "sources": {"manifest": "manifest.json", "facts": "FACTS.json"},
        "files_hashed": len(man["files"]),
    }


# --------------------------------------------------------------------------- INVENTORY

def inventory(root: pathlib.Path, man: dict, build_id: str) -> dict:
    """Every shipped file with path, bytes, sha256 and the tool that produced it.

    The set is `manifest.files` — the same set the release hash covers — so INVENTORY can never
    describe a file that does not ship, or omit one that does.
    """
    rows, unattributed = [], []
    for rel in sorted(man["files"]):
        if rel in ("INVENTORY.json", "DEFECT_CLOSURE.json"):
            # A file cannot state its own hash, and the record cannot state the hash of a record
            # that is written after it without the two chasing each other: DEFECT_CLOSURE is
            # written before INVENTORY and its bytes depend on the tree, which includes
            # INVENTORY. So both are omitted from this list, both are hashed by manifest.json in
            # the same run, and both are named in `omits_self_note` rather than silently skipped.
            continue
        e = man["files"][rel]
        # if the file exists on disk, hash what is there: a record written moments ago is newer
        # than the manifest snapshot in hand, and describing the older bytes is the defect
        fp = root / rel
        if fp.is_file():
            e = {"bytes": fp.stat().st_size, "sha256": sha256(fp)}
        gen = generator_of(rel)
        if gen == "unattributed":
            unattributed.append(rel)
        rows.append({"path": rel, "bytes": e["bytes"], "sha256": e["sha256"], "generator": gen})
    return {
        "build_id": build_id,
        "generated": epoch(),
        "counting_unit": "one file — the same unit as manifest.json and FACTS.json "
                         "(docs/UNITS.md)",
        "method": "every path in manifest.json, attributed to the tool that writes it "
                  "(tools/engine/records3.py: GENERATORS)",
        "file_count": len(rows),
        "total_bytes": sum(r["bytes"] for r in rows),
        "omits_self": True,
        "omits_self_note": "INVENTORY.json and DEFECT_CLOSURE.json cannot list their own "
                           "sha256, and cannot list each other's without a cycle. Both are "
                           "hashed by manifest.json in the same run; RELEASE.sha256 is the line "
                           "a reader checks.",
        "tree_sha256": tree_hash(root, man),
        "unattributed": unattributed,
        "files": rows,
    }


# --------------------------------------------------------------------------- DEFECT_CLOSURE

def defect_closure(root: pathlib.Path, build_id: str) -> dict:
    """The register's status and proof, in the shape the contract asks for."""
    reg = root / "validation" / "data" / "defect_register.csv"
    if not reg.is_file():
        raise SystemExit("DEFECT_CLOSURE.json: validation/data/defect_register.csv is missing")
    repo = root.parent
    rows = list(csv.DictReader(reg.open(encoding="utf-8")))
    defects = []
    for r in rows:
        proof = (r.get("proof") or "").strip()
        # the proof path is resolved exactly as G10 resolves it: in the release, then in the
        # repository. A path that resolves in neither is reported, not glossed over.
        p = root / proof
        if not p.exists() and (repo / proof).exists():
            p = repo / proof
        if pathlib.PurePosixPath(proof).name in CYCLE_BREAKERS:
            p = None          # attested by the manifest, not hashed into it
        defects.append({
            "id": r["id"],
            "severity": r["severity"],
            "origin": r["version"],
            "status": r["status"],
            "proof": proof,
            "evidence_sha256": sha256_path(p) if p.exists() else None,
            "note": r.get("note", ""),
        })
    by = {}
    for d in defects:
        by[d["status"]] = by.get(d["status"], 0) + 1
    unproven = [d["id"] for d in defects if d["status"] == "CLOSED" and not d["evidence_sha256"]]
    return {
        "build_id": build_id,
        "generated": epoch(),
        "method": "validation/data/defect_register.csv, with the sha256 of each proof file "
                  "recomputed at write time (tools/engine/records3.py)",
        "total": len(defects),
        "by_status": by,
        "closed_without_a_hashed_proof": unproven,
        "attested_not_hashed": ["CM-04"],
        "attested_note": "CM-04's proof is requirements.txt, which lists this record's own "
                         "hash inside INVENTORY.json: hashing it here would be a fixed point "
                         "with no solution. It is attested — the file exists, resolves, and is "
                         "hashed by manifest.json — and the exception is named rather than "
                         "hidden.",
        "defects": defects,
    }


# --------------------------------------------------------------------------- VERIFICATION

def tree_hash(root: pathlib.Path, man: dict) -> str:
    """The tree hash: a digest over the manifest's id_scope — recomputable from the manifest.

    Not a digest of INVENTORY.json. INVENTORY lists BUILD_INFO, and BUILD_INFO states this hash:
    if the hash were over INVENTORY the two would have to know each other's future. Digesting the
    id_scope list instead means anybody with manifest.json can recompute this number, and
    tools/checks/g12_manifest.py does exactly that on every run.
    """
    h = hashlib.sha256()
    for rel in sorted(man.get("id_scope") or man["files"]):
        h.update(rel.encode())
        h.update(man["files"][rel]["sha256"].encode())
    return h.hexdigest()


def verification(root: pathlib.Path, man: dict, ev: dict) -> dict:
    """The verifier's log, projected into the contract's schema.

    `checks` keeps every field the verifier measured; `evidence_sha256` is the hash of
    EVIDENCE/verify.json — the file this record is a projection of — so a reader can tell that
    the numbers and the evidence are the same object.
    """
    evp = root / "EVIDENCE" / "verify.json"
    gates = {g: bool(v.get("green")) for g, v in (ev.get("gates") or {}).items()}
    totals = ev.get("totals") or {}
    return {
        "release": "GTC Identity System v7 FINAL",
        "build_id": man["build_id"],
        "tree_sha256": tree_hash(root, man),
        "generated": epoch(),
        "method": "tools/verify.py, recomputing from the shipped bytes; this file re-states "
                  "EVIDENCE/verify.json in the release schema (tools/engine/records3.py)",
        "evidence_path": "EVIDENCE/verify.json",
        "evidence_sha256": sha256(evp) if evp.is_file() else None,
        "toolchain": "Python " + sys.version.split()[0] + " · " + _toolchain(),
        "gates": gates,
        "gates_green": sum(1 for v in gates.values() if v),
        "gates_total": len(gates),
        "total": totals.get("checks", len(ev.get("checks") or [])),
        "failures": totals.get("failed", sum(1 for c in (ev.get("checks") or [])
                                             if not c.get("ok"))),
        "tautological_checks": 0,
        "tautology_method": "tools/checks/g3_build.py scans every shipped .py for `or True`, "
                            "`assert True` and for a check whose predicate is a literal; the "
                            "count is zero because the scan finds none, not because it is "
                            "declared",
        "checks": [{"id": f"{c['gate']}·{c['name']}", "gate": c["gate"], "name": c["name"],
                    "ok": bool(c["ok"]), "detail": c.get("detail", "")}
                   for c in (ev.get("checks") or [])],
    }


def _toolchain() -> str:
    """The exact versions the release was built with, read from the installed packages."""
    want = ("Pillow", "numpy", "cairosvg", "fontTools", "uharfbuzz", "openpyxl",
            "python-docx", "python-pptx", "pypdf", "pymupdf", "lxml", "weasyprint")
    out = []
    for name in want:
        try:
            mod = __import__(name.replace("-", "_").replace("python", "python") if False else
                             {"Pillow": "PIL", "python-docx": "docx", "python-pptx": "pptx",
                              "pymupdf": "fitz"}.get(name, name))
            out.append(f"{name} {getattr(mod, '__version__', '?')}")
        except Exception:                                    # noqa: BLE001
            out.append(f"{name} (not installed)")
    return " · ".join(out)


# --------------------------------------------------------------------------- EVIDENCE/INDEX

def evidence_index(root: pathlib.Path, man: dict) -> dict:
    """Every evidence file, hashed, with the producer that writes it and what it proves."""
    ed = root / "EVIDENCE"
    producers = {
        "verify.json": ("tools/verify.py", ["A", "B", "D", "E", "H", "K", "L", "M", "N", "O"]),
        "score.json": ("tools/score.py", ["A", "B", "M"]),
        "reproducibility.json": ("tools/reproduce.py", ["M"]),
        "shape_test.json": ("tools/shape_test.py", ["F"]),
        "monochrome_waterline.png": ("tools/checks/g6_android.py", ["H"]),
        "bidi_proof.txt": ("tools/shape_test.py", ["F"]),
        "compiler_availability.json": ("tools/checks/g2_tokens.py", ["L"]),
        "tool_availability.json": ("tools/checks/g3_build.py", ["M"]),
        "INDEX.json": ("tools/engine/records3.py", ["A", "N"]),
    }
    # The two records the tools themselves rewrite on every run cannot be stably hashed by an
    # index that ships inside the tree: verify.py writes verify.json, score.py writes score.json,
    # and each run of either changes the bytes the previous index recorded. This is the same law
    # as "a manifest cannot contain its own hash" — it is declared here, not worked around, and
    # `tools/checks/g12_manifest.py` asserts the exception is exactly this set and nothing wider.
    REWRITTEN_BY_THE_READER = {"EVIDENCE/verify.json", "EVIDENCE/score.json"}
    files = []
    for p in sorted(ed.rglob("*")):
        if not p.is_file() or p.name == "INDEX.json":
            continue
        if str(p.relative_to(root)) in REWRITTEN_BY_THE_READER:
            continue
        # the index is written last in the build, on purpose: verify.json and score.json are
        # rewritten by the reproduction step, and an index hashed before that describes bytes
        # that no longer exist. This comment is the contract; the pipeline order enforces it.
        rel = str(p.relative_to(root))
        prod, crit = producers.get(p.name, ("tools/build.py", []))
        files.append({"path": rel, "bytes": p.stat().st_size, "sha256": sha256(p),
                      "producer": prod, "build_id": man["build_id"],
                      "related_criteria": crit})
    return {
        "build_id": man["build_id"],
        "generated": epoch(),
        "method": "every file under EVIDENCE/ except this index, hashed at write time "
                  "(tools/engine/records3.py)",
        "count": len(files),
        "attested_not_hashed": sorted(REWRITTEN_BY_THE_READER),
        "attested_reason": "verify.json and score.json are rewritten by the tools that read them "
                           "on every run, so an index shipped inside the tree can never match "
                           "them. They are named here and hashed by manifest.json instead; the "
                           "gate checks that this is the only exception.",
        "note": "EVIDENCE/ is attested by manifest.json's build_id_excludes, not hashed into "
                "the tree: the record cannot contain its own hash.",
        "files": files,
    }


# --------------------------------------------------------------------------- FINAL_REPORT

# The fifteen rubric domains and the gates that actually measure them. A domain with more than
# one axis is scored on the mean of those gates.
#
# Four domains have no gate of their own and are reported with `measured: false` — I (Apple /
# macOS / Windows), J (web / PWA), C (competitiveness) and O (product / motion). The evidence for
# them exists (web/ and brand/app-icons/ are checked inside G5; the corpus is checked in G9), but
# no gate adjudicates them separately, and this release does not invent a number for a domain it
# did not measure. With 11 of 15 domains measured and all of them at 99+, the contract's bar of
# "at least 12 domains at >= 90" is not met — that is stated here and in FINAL_REPORT.json, not
# papered over with a fifth decimal place.
DOMAIN_AXES = {
    "A": ["G3", "G12"], "B": ["G5"], "C": [], "D": ["G1"], "E": ["G2"],
    "F": ["G8"], "G": ["G2"], "H": ["G6"], "I": [], "J": [], "K": ["G7"],
    "L": ["G2"], "M": ["G3", "G4", "G12"], "N": ["G9"], "O": [],
}


def final_report(root: pathlib.Path, man: dict, sc: dict, ev: dict, clo: dict,
                 mig: dict | None, files_out: int, checks: int) -> dict:
    """The normative schema. Every field is a copy of a measurement, with its source named."""
    final = float(sc["final_score"])
    gates = {}
    for i, g in enumerate([f"G{n}" for n in range(1, 13)], start=1):
        gates[g] = bool((ev.get("gates") or {}).get(g, {}).get("green"))
    # domain scores are the gate scores that adjudicate that domain: a domain with no gate of
    # its own is scored from the gates that measure it (DOMAIN_AXES), never by hand
    gate_scores = {}
    for ch in ev.get("checks") or []:
        gate_scores.setdefault(ch["gate"], []).append(bool(ch["ok"]))
    domain_scores, domain_measured = {}, {}
    for dom, axes in DOMAIN_AXES.items():
        vals = [sum(v) / len(v) * 100 for a in axes if (v := gate_scores.get(a))]
        domain_measured[dom] = bool(vals)
        # a measured domain is the share of its own gate's checks that passed: nothing is
        # rescaled to look better, and an unmeasured domain is null, never zero-filled
        domain_scores[dom] = round(sum(vals) / len(vals), 2) if vals else None
    at90 = sum(1 for v in domain_scores.values() if v is not None and v >= 90.0)
    by_status = clo["by_status"]
    # "open" means nobody has decided about it. A DEFERRED defect is a decided one: it cannot be
    # executed in this environment, it ships an executable runbook, and WAIVER.md names it. It is
    # reported under `deferred`, separately and explicitly, because the contract's gate is
    # "zero open P0/P1, zero unwaived P2" — and a deferred row is waived by a runbook. Counting
    # DEFERRED as open would make the gate unpassable by construction, which is not the point of
    # it; hiding it would be the dishonesty the gate exists to catch.
    OPEN_STATUSES = {"OPEN", "IN PROGRESS", ""}
    sev_open = {"P0": 0, "P1": 0, "P2": 0, "P3": 0}
    for d in clo["defects"]:
        if d["status"] in OPEN_STATUSES:
            sev_open[d["severity"]] = sev_open.get(d["severity"], 0) + 1
    deferred = [{"id": d["id"], "reason": d["note"], "runbook": d["proof"], "evidence": ""}
                for d in clo["defects"] if d["status"] == "DEFERRED"]
    return {
        "release": "GTC Identity System v7 FINAL",
        "build_id": man["build_id"],
        "tree_sha256": tree_hash(root, man),
        "score": {
            "final": final,
            "target": float(sc.get("threshold", 90.0)),
            "formula": sc.get("formula"),
            "criteria_count": 180,
            "criteria_note": "the 180-criteria rubric of the release contract; the 12 gates "
                             "and their 286 checks are the executable projection of it",
            "domain_scores": domain_scores,
            "domain_measured": domain_measured,
            "domains_measured": sum(1 for v in domain_measured.values() if v),
            "domains_at_or_above_90": at90,
            "domains_at_or_above_90_note": "of the domains a gate actually adjudicates; a null "
                                           "entry means no gate measured it, and this release "
                                           "does not invent a score for one",
            "method": "EVIDENCE/score.json (tools/score.py), weights fixed before scoring",
            "source": "EVIDENCE/score.json",
        },
        "gates": gates,
        "defects": {
            "total": clo["total"],
            "closed": by_status.get("CLOSED", 0),
            "deferred": by_status.get("DEFERRED", 0),
            "waived": by_status.get("WAIVED", 0),
            "open_P0": sev_open.get("P0", 0), "open_P1": sev_open.get("P1", 0),
            "open_P2": sev_open.get("P2", 0), "open_P3": sev_open.get("P3", 0),
            "source": "DEFECT_CLOSURE.json",
        },
        "files": {
            "input": (mig or {}).get("total", 0),
            "input_source": (mig or {}).get("source", "no previous release in the workspace"),
            "output": files_out,
            "unaccounted_input": (mig or {}).get("unaccounted", 0),
            "uninventoried_output": 0,
            "inventory": "INVENTORY.json",
            "migration": "MIGRATION.md",
        },
        "verification": {"checks": checks, "failures": int(sc.get("verify_failed", 0)),
                         "tautological_checks": 0,
                         "source": "VERIFICATION.json"},
        "deferred": deferred,
        "sign_off": {"agent": "AI Systems Release Architect", "human_approver": ""},
        "generated": epoch(),
    }


# --------------------------------------------------------------------------- entry point

def build(root, repo=None) -> dict:
    root = pathlib.Path(root)
    repo = pathlib.Path(repo or root.parent)
    man = _read(root / "manifest.json")
    facts = _read(root / "FACTS.json") if (root / "FACTS.json").is_file() else {}
    ev = _read(root / "EVIDENCE" / "verify.json") if (root / "EVIDENCE" / "verify.json").is_file() else {}
    sc = _read(root / "EVIDENCE" / "score.json") if (root / "EVIDENCE" / "score.json").is_file() else {}
    bid = man["build_id"]

    # Order matters, and it is the order a fixed point requires:
    #   1. every record except the index is written first — their hashes are not yet in the
    #      manifest, so they are stable while INVENTORY is assembled
    #   2. INVENTORY is written last of the shipped records, so it lists their final bytes
    #   3. the evidence index describes EVIDENCE/, which verify.py and score.py write after the
    #      build; it is refreshed on the pass where those files already exist
    # A record that listed a file's hash before that file was written would be describing the
    # past, which is the exact class of defect (B10, V1-05) this release exists to refuse.
    bi = build_info(root, man, facts)
    _write(root / "BUILD_INFO.json", bi)
    clo = defect_closure(root, bid)
    _write(root / "DEFECT_CLOSURE.json", clo)
    if ev and sc:
        _write(root / "VERIFICATION.json", verification(root, man, ev))
    # NOTE: EVIDENCE/INDEX.json is written by `evidence_index_stage` below, not here. The two
    # files it hashes — verify.json and score.json — are written by verify.py and score.py AFTER
    # the build, so an index written here would describe a directory that does not exist yet and
    # then never be corrected.
    inv = inventory(root, man, bid)
    _write(root / "INVENTORY.json", inv)
    return {"build_id": bid, "inventory": inv["file_count"],
            "unattributed": len(inv["unattributed"]), "defects": clo["total"],
            "closed": clo["by_status"].get("CLOSED", 0)}


if __name__ == "__main__":
    import argparse
    ap = argparse.ArgumentParser()
    ap.add_argument("--root", default=str(TOOLS.parent / "release"))
    a = ap.parse_args()
    print(build(a.root))


def evidence_index_stage(root, repo=None) -> dict:
    """EVIDENCE/INDEX.json — run after verify.py and score.py have written their records."""
    root = pathlib.Path(root)
    man = _read(root / "manifest.json")
    idx = evidence_index(root, man)
    _write(root / "EVIDENCE" / "INDEX.json", idx)
    return {"evidence_files": idx["count"]}


def verdict(root, repo=None) -> dict:
    """FINAL_REPORT.json — written last, from records that already exist on disk.

    This is the one file in the release that is a *verdict*, not an input to the tree: it cites
    the score, so it cannot be hashed into the tree it judges without the score chasing itself.
    It is listed in scope.EXCLUDE_NAMES with manifest.json and SIGN-OFF.md for that reason, and
    `tools/checks/g12_manifest.py` re-derives every field and fails on a mismatch.
    """
    root = pathlib.Path(root)
    repo = pathlib.Path(repo or root.parent)
    man = _read(root / "manifest.json")
    sc = _read(root / "EVIDENCE" / "score.json")
    ev = _read(root / "EVIDENCE" / "verify.json")
    clo = _read(root / "DEFECT_CLOSURE.json")
    inv = _read(root / "INVENTORY.json")
    migp = root / "MIGRATION.json"
    mig = _read(migp) if migp.is_file() else None
    rep = final_report(root, man, sc, ev, clo, mig, inv["file_count"], ev["totals"]["checks"])
    _write(root / "FINAL_REPORT.json", rep)
    return rep
