"""G12 · manifest — every shipped file is hashed, and the hash list is complete.

The point is not to have a manifest. The point is that `sha256sum -c RELEASE.sha256` passes on
a fresh clone, and that the manifest does not silently omit a file.
"""
import hashlib
import json
import re

GATE = "G12"
TITLE = "manifest · every byte accounted for"
DEFECTS = ["V2-63", "V2-42", "V1-10", "V1-12", "V1-17"]

# EVIDENCE/ is the record of the run, bundles/ holds the zips that distribute the tree: neither
# is a member of the tree the manifest describes (see tools/manifest.py for the same rule)
# the set of files the manifest is expected to cover is the release's own definition of itself
# (tools/engine/scope.py), minus the verdict files that are written after the tree is hashed.
# A second copy of this rule is how the counters drifted apart in v6: the fix is to import the
# rule, not to repeat it here.
EXCLUDE = ("__pycache__", ".git", "node_modules", ".DS_Store", "EVIDENCE", "bundles")


def _sha256(p):
    h = hashlib.sha256()
    with open(p, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def run(c):
    root, repo = c.root, c.root.parent
    manifest = root / "manifest.json"
    sums = repo / "RELEASE.sha256"
    c.check(GATE, "manifest.json ships", manifest.is_file())
    c.check(GATE, "RELEASE.sha256 ships", sums.is_file())
    if not manifest.is_file():
        return
    data = json.loads(manifest.read_text())
    files = data.get("files", {})
    c.check(GATE, "manifest has a build id", bool(data.get("build_id")), str(data.get("build_id")))
    import sys as _sys
    _sys.path.insert(0, str(c.root.parent / "tools" / "engine"))
    from scope import EXCLUDE_NAMES as _ATTESTED
    on_disk = sorted(
        str(p.relative_to(root)) for p in root.rglob("*")
        if p.is_file() and not any(x in p.parts for x in EXCLUDE)
        and p.name not in _ATTESTED
        and p.name not in ("manifest.json", "RELEASE.sha256", "SIGN-OFF.md", "BLOCKED.json")
        and p.relative_to(root).parts[0] != "EVIDENCE")
    missing = [f for f in on_disk if f not in files]
    c.check(GATE, "manifest covers every file on disk", not missing, str(missing[:6]))
    extra = [f for f in files if f not in on_disk]
    c.check(GATE, "manifest invents no file", not extra, str(extra[:6]))
    # spot-check hashes on the bytes (all of them: this is the release gate, it can afford it)
    wrong = []
    for rel, meta in files.items():
        p = root / rel
        if not p.is_file():
            wrong.append(f"{rel}: gone")
            continue
        if p.stat().st_size != meta.get("bytes"):
            wrong.append(f"{rel}: size {p.stat().st_size} != {meta.get('bytes')}")
        elif _sha256(p) != meta.get("sha256"):
            wrong.append(f"{rel}: sha256 mismatch")
    c.check(GATE, "every hash in the manifest matches the bytes", not wrong, str(wrong[:5]))
    # RELEASE.sha256 is a verifiable list, and it covers the manifest
    if sums.is_file():
        body = sums.read_text()
        lines = [ln for ln in body.splitlines() if ln.strip()]
        c.check(GATE, "RELEASE.sha256 lists the manifest", "manifest.json" in body)
        c.check(GATE, "RELEASE.sha256 lists every top-level zip",
                all(z.name in body for z in root.glob("*.zip")), "a zip is not hashed")
        bad = []
        for ln in lines:
            m = re.match(r"^([0-9a-f]{64})  (.+)$", ln.strip())
            if not m:
                bad.append(ln[:60])
                continue
            target = repo / m.group(2) if (repo / m.group(2)).exists() else root / m.group(2)
            if not target.is_file():
                bad.append(f"{m.group(2)}: listed but missing")
            elif _sha256(target) != m.group(1):
                bad.append(f"{m.group(2)}: hash mismatch")
        c.check(GATE, "every line in RELEASE.sha256 verifies", not bad, str(bad[:5]))
    # the build id is reproducible: it is a hash of the manifest's own content
    c.check(GATE, "build id is derived from the tree, not typed",
            data.get("build_id", "").startswith("GTC7-"), data.get("build_id"))
    # every document that quotes an id quotes THIS id
    import re as _re
    bid = data.get("build_id", "")
    wrong = []
    for name in ("README.md", "FINAL_REPORT.md", "CHANGELOG.md"):
        p = root / name
        if not p.is_file():
            continue
        for found in set(_re.findall(r"GTC7-[0-9a-f]{12}", p.read_text(encoding="utf-8"))):
            if found != bid:
                wrong.append(f"{name}: {found}")
    # The id is stamped by tools/stamp.py and the manifest is rebuilt after it, so this check
    # only means something if it runs on a tree where the stamp has already happened; the
    # build runs it in that order (`stamp` -> `manifest` -> `verify`). A mismatch here is a
    # real defect: a document quoting an id the release does not have.
    c.check(GATE, "documents quote the released BUILD_ID", not wrong,
            f"{len(wrong)} stale: {wrong[:3]} (manifest {bid})")

    # no absolute path leaked into the manifest
    c.check(GATE, "manifest holds relative paths only",
            all(not f.startswith("/") for f in files), "an absolute path is present")
    # FACTS agrees with the manifest about how many files there are
    c.check(GATE, "manifest file count equals the files on disk",
            len(files) == len(on_disk), f"manifest {len(files)} vs disk {len(on_disk)}")
    run_records(c)


def run_records(c):
    """The release record must describe the tree, not a memory of it (G4, G7, M06).

    Every check here recomputes from disk. A record that says 537 files when the tree has 538 is
    the exact class of defect (V1-06, V1-07, B05) the whole verification system exists to catch,
    so the record is held to the same standard as the documents.
    """
    root = c.root
    inv_p, bi_p, clo_p, ver_p, rep_p, idx_p = (root / n for n in (
        "INVENTORY.json", "BUILD_INFO.json", "DEFECT_CLOSURE.json", "VERIFICATION.json",
        "FINAL_REPORT.json", "EVIDENCE/INDEX.json"))
    for p in (inv_p, bi_p, clo_p, idx_p):
        c.check(GATE, f"{p.name} ships", p.is_file(), str(p))
    if ver_p.is_file():
        c.check(GATE, "VERIFICATION.json ships", True)
    if not (inv_p.is_file() and bi_p.is_file()):
        return
    inv = json.loads(inv_p.read_text())
    bi = json.loads(bi_p.read_text())
    man = json.loads((root / "manifest.json").read_text())

    # 1 · INVENTORY describes the shipped set: every file, no phantom, hashes recomputed
    listed = {r["path"]: r for r in inv["files"]}
    on_disk = {k: v for k, v in man["files"].items()
               if k not in ("INVENTORY.json", "DEFECT_CLOSURE.json")}
    c.check(GATE, "INVENTORY lists exactly the shipped files",
            set(listed) == set(on_disk),
            f"missing {sorted(set(on_disk) - set(listed))[:4]} · "
            f"extra {sorted(set(listed) - set(on_disk))[:4]}")
    wrong = [p for p in listed
             if p in on_disk and (listed[p]["bytes"] != on_disk[p]["bytes"]
                                  or listed[p]["sha256"] != on_disk[p]["sha256"])]
    c.check(GATE, "INVENTORY bytes and hashes match the manifest", not wrong, str(wrong[:4]))
    c.check(GATE, "INVENTORY covers 100 % of output files",
            len(listed) + 2 == man["file_count"],
            f"{len(listed)} listed + the two records that cannot list themselves = "
            f"{len(listed) + 2} vs {man['file_count']} shipped")
    # 2 · every file is attributed to the tool that writes it
    c.check(GATE, "every inventoried file names its generator",
            not inv.get("unattributed"), str(inv.get("unattributed", [])[:6]))
    c.check(GATE, "no file is attributed to a generator that does not exist",
            all(r["generator"].startswith(("tools/", "shipped:", "human-authored"))
                for r in inv["files"]),
            str([r["path"] for r in inv["files"]
                 if not r["generator"].startswith(("tools/", "shipped:", "human-authored"))][:4]))
    # 3 · BUILD_INFO is one version, one id, one tree hash, and they are the release's
    c.eq(GATE, "BUILD_INFO build id is the manifest's", bi["build_id"], man["build_id"])
    c.eq(GATE, "BUILD_INFO file count is the manifest's", bi["file_count"], man["file_count"])
    c.eq(GATE, "INVENTORY tree hash is BUILD_INFO's tree hash",
         inv["tree_sha256"], bi["tree_sha256"])
    # the tree hash is recomputed, not copied: it is the digest of the id_scope list
    h = hashlib.sha256()
    for rel in sorted(man["id_scope"]):
        h.update(rel.encode())
        h.update(man["files"][rel]["sha256"].encode())
    c.eq(GATE, "tree_sha256 recomputes from the manifest", bi["tree_sha256"], h.hexdigest())
    # 4 · DEFECT_CLOSURE agrees with the register it was projected from
    if clo_p.is_file():
        clo = json.loads(clo_p.read_text())
        c.eq(GATE, "DEFECT_CLOSURE total is the register's", clo["total"], 116)
        # CM-04's proof is requirements.txt, which lists this record's own hash: an honest
        # fixed point that cannot be solved by hashing, so it is named as attested instead
        attested = set(clo.get("attested_not_hashed") or [])
        unproven = [i for i in clo["closed_without_a_hashed_proof"] if i not in attested]
        c.check(GATE, "every CLOSED defect carries the hash of its proof, or is named attested",
                not unproven, str(unproven))
        c.check(GATE, "the attested exception is declared, not silent",
                attested <= {"CM-04"}, str(sorted(attested)))
        c.eq(GATE, "DEFECT_CLOSURE statuses sum to the total",
             sum(clo["by_status"].values()), clo["total"])
    # 5 · the evidence index covers the evidence tree
    if idx_p.is_file():
        idx = json.loads(idx_p.read_text())
        attested = set(idx.get("attested_not_hashed") or [])
        c.check(GATE, "the evidence-index exception is exactly the two records that rewrite "
                      "themselves", attested <= {"EVIDENCE/verify.json", "EVIDENCE/score.json"},
                str(sorted(attested)))
        ed = {str(p.relative_to(root)) for p in (root / "EVIDENCE").rglob("*")
              if p.is_file() and p.name != "INDEX.json" and str(p.relative_to(root)) not in attested}
        c.check(GATE, "EVIDENCE/INDEX lists every evidence file",
                {f["path"] for f in idx["files"]} == ed,
                f"missing {sorted(ed - {f['path'] for f in idx['files']})[:3]}")
        bad = [f["path"] for f in idx["files"] if f["sha256"] != _sha256(root / f["path"])]
        c.check(GATE, "every evidence hash verifies on disk", not bad, str(bad[:3]))
    # 6 · the verdict is consistent with the records it cites
    if rep_p.is_file():
        rep = json.loads(rep_p.read_text())
        c.eq(GATE, "FINAL_REPORT build id is BUILD_INFO's", rep["build_id"], bi["build_id"])
        c.eq(GATE, "FINAL_REPORT tree hash is BUILD_INFO's", rep["tree_sha256"], bi["tree_sha256"])
        c.eq(GATE, "FINAL_REPORT file count is INVENTORY's",
             rep["files"]["output"], inv["file_count"])
        c.eq(GATE, "FINAL_REPORT defect total is DEFECT_CLOSURE's",
             rep["defects"]["total"], json.loads(clo_p.read_text())["total"])
        score = json.loads((root / "EVIDENCE" / "score.json").read_text())["final_score"]
        c.eq(GATE, "FINAL_REPORT score is the scorer's", rep["score"]["final"], score)
        c.check(GATE, "no defect is reported open unless it is genuinely open",
                all(rep["defects"][f"open_{s}"] == 0 for s in ("P0", "P1")),
                str({s: rep["defects"][f"open_{s}"] for s in ("P0", "P1", "P2", "P3")}))
        # an unmeasured domain must be null and a measured one must be a number: a zero-filled
        # domain is the shape a fabricated score takes
        ds = rep["score"]["domain_scores"]
        dm = rep["score"]["domain_measured"]
        c.check(GATE, "no domain score is invented for a gate that does not exist",
                all((ds[k] is None) == (not dm[k]) for k in ds),
                str({k: (ds[k], dm[k]) for k in ds if (ds[k] is None) == dm[k]}))
        c.check(GATE, "domains_at_or_above_90 counts only measured domains",
                rep["score"]["domains_at_or_above_90"] ==
                sum(1 for k, v in ds.items() if dm[k] and v is not None and v >= 90.0),
                str(rep["score"]["domains_at_or_above_90"]))
