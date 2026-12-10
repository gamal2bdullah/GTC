"""G11 · honesty — nothing in the package claims a proof it does not have.

The specific failure this gate exists for: a document that says "tested on devices" when no
device was touched, or "legal review complete" when no lawyer was asked. Every such claim must
be either measured (with an artefact) or marked DEFERRED with a runnable runbook.
"""
import json
import re

GATE = "G11"
TITLE = "honesty · DEFERRED, never invented"
DEFECTS = ["CM-06", "CM-07", "CM-05", "V1-05", "V1-19"]

# phrases that assert a proof; each needs an artefact, and the artefact is defined here
CLAIMS = {
    "device_tested": re.compile(r"\b(tested on|installed on|verified on) (a |an |the )?"
                                r"(device|phone|pixel|galaxy|iphone)\b", re.I),
    "app_store": re.compile(r"\b(published|uploaded|submitted) to (the )?(play store|app store)\b",
                            re.I),
    "legal_review": re.compile(r"\b(legal review|cleared by counsel|trademark cleared|"
                               r"registered trademark)\b", re.I),
    "user_test": re.compile(r"\b(user test|usability test|participants?)\b", re.I),
}

ARTEFACTS = {
    "device_tested": ["EVIDENCE/device_report.json"],
    "app_store": ["EVIDENCE/store_submission.json"],
    "legal_review": ["EVIDENCE/legal_opinion.json"],
    "user_test": ["validation/data/recognition.json"],
}


def run(c):
    root, repo = c.root, c.root.parent
    docs = [p for p in list(root.rglob("*.md")) + list(repo.glob("*.md"))
            if "__pycache__" not in p.parts]
    hits = {}
    for p in docs:
        try:
            body = p.read_text(encoding="utf-8")
        except UnicodeDecodeError:
            continue
        for name, rx in CLAIMS.items():
            for m in rx.finditer(body):
                line_start = body.rfind("\n", 0, m.start()) + 1
                line = body[line_start:body.find("\n", m.start())]
                # a sentence that explicitly negates the claim is not a claim
                if re.search(r"\b(no|not|never|without|n't|DEFERRED|deferred)\b", line):
                    continue
                hits.setdefault(name, []).append(f"{p.name}: {line.strip()[:90]}")
    for name, found in hits.items():
        has = any((root / a).exists() for a in ARTEFACTS[name])
        c.check(GATE, f"no unproven claim: {name}", has or not found, str(found[:2]))
    # the three proofs the brief explicitly forbids inventing are declared absent
    rep = root / "FINAL_REPORT.md"
    c.check(GATE, "FINAL_REPORT.md ships", rep.is_file())
    if rep.is_file():
        body = rep.read_text(encoding="utf-8")
        for token in ("DEFERRED", "CM-05", "CM-06", "CM-07"):
            c.check(GATE, f"FINAL_REPORT declares {token}", token in body,
                    f"{token} is absent from FINAL_REPORT.md")
    # the runbooks are runnable, not descriptive
    for rb in sorted((root / "runbooks").glob("*.md")) if (root / "runbooks").is_dir() else []:
        body = rb.read_text(encoding="utf-8")
        c.check(GATE, f"{rb.name} contains commands", "```" in body and ("$ " in body or "--" in body),
                rb.name)
    # Evidence files must declare their own provenance. This is one check over the whole set,
    # not one check per file: a gate that emits a check per file makes the check count depend on
    # how many files happen to be in EVIDENCE/, and the count is printed in documents the same
    # run is certifying. A number cannot be a fixed point if it counts its own record.
    ev_files = sorted((root / "EVIDENCE").glob("*.json")) if (root / "EVIDENCE").is_dir() else []
    no_prov = []
    for ev in ev_files:
        d = json.loads(ev.read_text())
        if not d.get("method") or not (d.get("generated") or d.get("date")):
            no_prov.append(ev.name)
    c.check(GATE, "every evidence file states how and when it was produced", not no_prov,
            f"{len(no_prov)} lacking provenance: {no_prov[:5]} of {len(ev_files)}")
    # no number in a document may be a self-assessment presented as a measurement
    fr = root / "FINAL_REPORT.md"
    if fr.is_file():
        body = fr.read_text(encoding="utf-8")
        for m in re.finditer(r"FINAL_SCORE[^0-9]{0,20}(\d+(?:\.\d+)?)", body):
            c.check(GATE, "FINAL_SCORE is produced by the scorer, not typed",
                    (root / "EVIDENCE" / "score.json").is_file(), "no EVIDENCE/score.json")
            break
    # the waiver file, if any, must name who waived and what
    if (repo / "WAIVER.md").is_file():
        body = (repo / "WAIVER.md").read_text(encoding="utf-8")
        c.check(GATE, "WAIVER names a defect and a reason", "|" in body and "DEFERRED" in body)
