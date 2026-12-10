# Units — one counting unit, and the exceptions named

v6 was criticised (V2-22, V2-64) for mixing "assets", "files" and "elements" in one report.
v7 has exactly one unit and it is defined here.

## The unit

> **One file** = one regular file in the shipped tree that is not inside `.git/`,
> `__pycache__/` or `node_modules/`. Directories are not counted. A file that is generated
> counts exactly once, at the path it ships at.

The file count is computed by `tools/engine/docs7.py` when the page is written: the files on
disk plus the files that page's own stage is creating, so the number cannot be one build behind.
Every other count in the report is a subset of it and says so:

| key | what it counts | how |
|---|---|---|
| `svg`, `png`, `pdf` | files with that extension | glob |
| `plates` | `*.png` in `system/plates/` | glob |
| `android_res` | files under `android/res/` | glob |
| `token_files` | files under `system/tokens/` | glob |
| `total_files` | every file outside `EVIDENCE/` | glob, at write time |

## The units of measure

| unit | where | definition |
|---|---|---|
| **unit** (mark) | `mark3.py` | 1/512 of the mark's square canvas; all geometry is integers in this unit |
| **px** | SVG, web, plates | CSS pixel; a plate is 1500 px wide unless its name says otherwise |
| **dp** | Android | density-independent pixel; the launcher canvas is 108 dp |
| **sp** | Android type | scaled pixel, respects the user's font size |
| **pt** | PDF | 1/72 in; A4 is 595.276 × 841.890 pt |
| **mm** | print, DOCX | A4 is 210 × 297 mm; bleed is 3 mm |
| **EMU** | PPTX | 914400 per inch; the deck is 13.333 × 7.5 in |
| **token** | `system/tokens` | one leaf value in `tokens.json` |
| **check** | `EVIDENCE/verify.json` | one assertion that can fail; a check that cannot fail is a defect (G3) |

## What is deliberately *not* counted

- **"assets"** — the word is banned in this package outside quotes, because v6 used it for
  three different things.
- **"elements"** — a decorative path inside an SVG is not a file and is not counted.
- **Resolutions** — a `@2x` PNG is one file, not two.
