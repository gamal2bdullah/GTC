"""GTC v7 - one definition of "the release", used by every tool that counts it.

    from scope import payload_files, payload_count

Three files in this system print or record a file count: `FACTS.json` (facts3),
`README.md` / `docs/INVENTORY.md` / `FINAL_REPORT.md` (docs7), and `manifest.json`
(manifest.py). When each computed the number with its own idea of what to exclude, they
disagreed — by one, by two, and by however many files had been written between the runs.

This module is the single definition. It is deliberately small and has no dependencies, so
there is no temptation to re-implement it.

What is *not* the payload, and why:

  * `EVIDENCE/` - the record OF the run (verify, score, shape test, reproduction). It grows
    as it describes the tree, so counting it would mean the count never settles.
  * `manifest.json`, `RELEASE.sha256` - the index of the tree, not part of it.
  * `SIGN-OFF.md`, `BLOCKED.json`, `FINAL_REPORT.json` - the verdict, written after the tree
    is hashed. FINAL_REPORT.json cites the score, so hashing it into the tree it judges would
    make the score depend on itself; it is attested by manifest.json's exclusion list and
    re-derived field by field by tools/checks/g12_manifest.py.
The two audit workbooks are payload: they ship, they are hashed, they are counted. They are
excluded from the BUILD_ID's input (they index the tree, so hashing them into its identity would
make the identity chase itself), but that is a different question from "is this a release file".

The list is published in `FACTS.build_id_excludes` and in `manifest.json > build_id_excludes`,
so nobody has to read this file to know what the number means.
"""
from __future__ import annotations

import pathlib

EXCLUDE_DIRS = {"EVIDENCE", "bundles", "__pycache__", ".git", "node_modules", ".pytest_cache"}
EXCLUDE_NAMES = {"manifest.json", "RELEASE.sha256", "SIGN-OFF.md", "BLOCKED.json",
                 "FINAL_REPORT.json"}


# The workbooks ARE release files - they ship and they are hashed - but an index cannot list
# itself, and two indexes cannot list each other: A would contain B's size, B would contain A's
# size, and neither could ever be written twice with the same bytes. So they are counted, and
# omitted from each other's sheets.
INDEX_OMITS = {"brand-audit.xlsx", "defect-register.xlsx", "asset-index.xlsx"}


def index_files(root) -> list[pathlib.Path]:
    """What an index sheet lists: the payload, minus the indexes themselves."""
    return [p for p in payload_files(root) if p.name not in INDEX_OMITS]


def payload_files(root) -> list[pathlib.Path]:
    """Every file that is the release, in a stable order."""
    root = pathlib.Path(root)
    out = []
    for p in sorted(root.rglob("*")):
        if not p.is_file():
            continue
        rel = p.relative_to(root)
        if rel.parts[0] in EXCLUDE_DIRS:
            continue
        if p.name in EXCLUDE_NAMES:
            continue
        out.append(p)
    return out


def payload_count(root, extra=()) -> int:
    """The count, exact for a tree that is about to contain `extra` (relative paths)."""
    root = pathlib.Path(root)
    have = {str(p.relative_to(root)) for p in payload_files(root)}
    add = {str(e) for e in extra if pathlib.PurePosixPath(str(e)).name not in EXCLUDE_NAMES}
    return len(have | add)
