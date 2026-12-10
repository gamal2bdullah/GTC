# GTC — GamalTankCalc · brand system v7

**Build `GTC7-fbd9c9cac193`** · version **7.0.0.0** · mark **GTC-MARK-3**
`b1e2b39437d0fa6a`

The complete brand system for a tank-volume calculator: the mark, its geometry, the tokens,
the Android package, the print masters, the documents — and the code that produces all of it.

## Build it

```bash
pip install -r requirements.txt
python3 tools/build.py --root release          # tokens -> plates -> brand -> android -> print -> docs
python3 tools/shape_test.py                  # Arabic shaping, font licences
python3 tools/manifest.py --root release       # hash every file, derive the BUILD_ID
python3 tools/verify.py --root release         # 326 checks across 12 gates
python3 tools/score.py --root release          # FINAL_SCORE, weighted, computed
```

Nothing in `release/` is hand-made. Delete it and the four commands reproduce it.

## What is in here

| | |
|---|---|
| **216** SVG · **218** PNG · **13** plates | the drawn system |
| **561** files, **20,639,301** bytes | one counting unit: a file (`docs/UNITS.md`) |
| **54** Python tools | the build, the verifier, the scorer, the audits |
| **12/12** gates green · **326** checks · **0** failed | `EVIDENCE/verify.json` |
| **113/116** defects closed, **3** deferred with runbooks | `DEFECT_CLOSURE.md` |
| **FINAL_SCORE 99.82** | `EVIDENCE/score.json`, formula in `docs/SCORING.md` |
| **113/116** defects closed · **3** deferred | `DEFECT_CLOSURE.md` |

Documents: `GTC-v7-deck.pptx` (16 slides) ·
`GTC-v7-handbook.pdf` (15 pages, A4, PDF/X-4) ·
`preview.html` (2498 KB, self-contained) ·
`FINAL_REPORT.md` · `VALIDATION.md`

## The mark in one line

A gauge: an open ring, a liquid whose surface sits exactly on the diameter, a bar that reaches
the outlet, and eight graduations placed by **area**, not by height. The counter is 50.000 %
full by symmetry, and the scale is the chord of a circular segment — which is the whole reason
the product exists.

## Read next

1. `FINAL_REPORT.md` — what was done, what was measured, what is deferred and why
2. `docs/GATES.md` — what each of the twelve release gates actually checks
3. `docs/MIGRATION.md` — every input from v6, and what happened to it
4. `DEFECT_CLOSURE.md` — all 116 defects, one row each, with a proof path
