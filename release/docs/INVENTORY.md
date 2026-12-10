# Inventory — every input, and what happened to it

`docs/MIGRATION.md` classifies the v6 tree path by path. This file is the map of the v7 tree.

## Inputs

| input | kind | fate |
|---|---|---|
| `gtc-v6/` (492 files) | the previous release | classified in `docs/MIGRATION.md`: KEPT / TRANSFORMED / REPLACED / RETIRED |
| `gtc-android-icon/tools/*.py` | the v6 builder | ported to `tools/engine/`, absolute paths removed, `--root` added |
| `GTC_DEFECT_REGISTER.csv` (116 rows) | the audit | carried into `source/content/` and closed in `validation/data/defect_register.csv` |
| `GTC_AUDIT_REPORT.md` | the audit prose | the numbers are re-measured here; the prose is not carried |
| `GTC-Validation/` (57 icons + 8 datasets) | the competitive pull | corpus re-indexed with hashes; measurements re-run by `tools/validation/measure.py` |
| v6 handbook, deck, hand-built assets | previous artefacts | not copied: `tools/build.py` regenerates every one of them from the engines, and `tools/reproduce.py` proves the rebuild is byte-identical |
| Manrope + IBM Plex Sans Arabic (6 binaries) | type | shipped in `assets/fonts/` with OFL texts |
| 3 uploaded images | reference | see `docs/MIGRATION.md` — reference only, not shipped |

## Output

| directory | files | what |
|---|---|---|
| `brand/` | 84 SVG + launchers | mark, lockups, variants, gradients, social, app icons, QR |
| `system/` | plates, tokens, icons, pictograms, print, doc-templates, reports | the system layer |
| `motifs/` + `patterns/` | 5 + 12 | ornament, derived from the mark's geometry |
| `android/` | 22 | the complete icon package |
| `web/` | favicons, manifest, head snippet, social card | the web layer |
| `print/` | PDF/X-4 master, invoice, templates | print |
| `validation/` | corpus + measurements + register | the evidence |
| `EVIDENCE/` | verify, score, shape test, manifest run | the proof |
| `docs/` | this file and its neighbours | the documents |

**Total: 561 files.** One counting unit: a file. `EVIDENCE/` is the
record OF the run rather than part of the release, so it is excluded here and in
`FACTS.counts.total_files` — a tree that counted its own log would never settle on a number.
The byte figure beside it counts the assets and the code, and `FACTS.build_id_excludes` publishes
the rest of the scope rule in full.
