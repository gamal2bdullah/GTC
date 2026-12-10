# Reproduce

## From nothing

```bash
git clone <this repo> gtc && cd gtc
python3 -m venv .venv && . .venv/bin/activate
pip install -r requirements.txt

./run_release.sh                  # the whole release, in dependency order
python3 tools/verify.py --root release          # the one command that must never depend on you
```

## Reproducible, and measured — not asserted

```bash
./run_release.sh          # build, measure, freeze, record, verify, score, sign off, bundle
python3 tools/reproduce.py --root release    # rebuild in place and compare every byte
```

`tools/reproduce.py` is the proof, and it is part of the release: it reads the certified
`manifest.json`, rebuilds the whole tree from source, then compares the id, the file list and
every SHA-256. On this tree it reports **two builds identical, 536 files compared, 0 changed**;
write `EVIDENCE/reproducibility.json` and the release stops if it is anything else.

Three formats carry a clock, and each is pinned at the only place that can pin it
(`tools/freeze.py`):

| format | what carried the clock | how it is pinned |
|---|---|---|
| `.docx` `.xlsx` `.pptx` | zip entry dates, `docProps/core.xml` created/modified | entries rewritten at a fixed date; the two XML values substituted |
| `.ttf` (the icon font) | `head.created`, `head.modified` | set to the epoch with `recalcTimestamp = False`, so fontTools cannot re-stamp on save |
| `.pdf` (handbook, print master) | `/CreationDate`, `/ModDate`, XMP dates, trailer `/ID` | dates pinned; `/ID` derived from the content, so identical pages print an identical file |

Every record that ships inside the tree — `EVIDENCE/*.json`, `FACTS.json`, the audit workbooks,
`SIGN-OFF.md` — states the design system's frozen epoch (`2026-07-14T00:00:00Z`), not the clock.
A document that says when it was written cannot also be certified by a hash of its own bytes.

The `BUILD_ID` covers the assets and the code: `.md`, `.json`, `FACTS*.json` and the two
self-index workbooks are excluded, because a document that quotes the id, or an index that
describes the tree, must not be able to change the id it quotes. The exclusion list is published
in `manifest.json` as `build_id_excludes` and in `FACTS.build_id_excludes`, and it is the same
list in both places.

Gate G12 re-hashes every file against the manifest on every run, and `sha256sum -c
RELEASE.sha256` (537 lines, written at the repository root) verifies the same list independently.

## The one command that must not depend on you

```bash
python3 tools/verify.py --root release
```

If that exits non-zero, the release is not a release — regardless of what the documents say.
