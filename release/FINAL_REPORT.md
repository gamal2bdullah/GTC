# FINAL REPORT — GTC v7

**BUILD_ID `GTC7-fbd9c9cac193`** · version **7.0.0.0** · mark **GTC-MARK-3** `b1e2b39437d0fa6a`

---

## 1 · What this is

A complete brand system for GTC — GamalTankCalc, a tank-volume calculator — rebuilt from zero,
with the code that produces it. The design direction is **MARK-3**: a gauge whose liquid sits
on the diameter, whose graduations are solved by area, and whose bar reaches the outlet.

## 2 · The number

| | |
|---|---|
| **FINAL_SCORE** | **99.82** / 100 (threshold 90.0) |
| computed by | `tools/score.py`, formula `100·Σw·s/(5·Σw)`, weights in `docs/SCORING.md` |
| evidence | `EVIDENCE/score.json` |
| not computed by | this document. Every figure below is quoted from a file. |

## 3 · Gates

| | |
|---|---|
| gates green | **12/12** |
| checks | **326**, **0** failed |
| recorded in | `EVIDENCE/verify.json` (`all_green: True`) |

All twelve gates are green.

## 4 · Defects

- register: **116** (66 V2 · 35 V1 · 15 CM)
- **closed: 113** — each with a proof path that exists
- **DEFERRED: 3** — CM-05, CM-06, CM-07; each with a runbook, none of them closed
- waived: **0**

## 5 · The three fixes that mattered most

**1 · The tools exist, and they run.** v6's central credibility defect (V2-08): a package that
said "every file is generated from code" and shipped no code. v7 ships 54 Python modules
behind eleven entry points, and gate G3 rebuilds `brand/gtc-mark.svg` in a temporary root and
compares its SHA-256 with the shipped file. A README command that does not run is a defect, so
CI runs the README's own commands.

**2 · The themed icon keeps the level.** v6's monochrome layer drew the *lens* path, so the
single thing the mark is for — where the liquid sits — disappeared under a system tint
(V2-25). v7 draws the liquid as a solid fill whose top edge **is** the waterline, and the check
measures the alpha column of the rendered layer: opaque from y = 270 to 387 at 540 px, i.e.
from exactly the diameter to the foot of the counter.

**3 · The token files compile.** v6 shipped a Swift file that used an undefined `Color(hex:)`, a
second file that redeclared the `GTC` type, and Kotlin with hyphens in identifiers (V2-09/10/11).
v7 camelises every name once, ships `GTCColor+Hex.swift` beside `GTCTokens.swift` with exactly
one `public enum GTC`, declares the Compose dependency in the Kotlin header, and gate G2
validates every identifier in every dialect.

## 6 · What is deferred, and why

| id | what | why it cannot be closed here | runbook |
|---|---|---|---|
| CM-05 | **DEFERRED** — trademark survey in Yemen and the Gulf | the registers are not reachable from a sandbox; a US knockout is not a clearance | `runbooks/CM-05-trademark-survey.md` |
| CM-06 | **DEFERRED** — human recognition / recall test | needs a panel and a protocol; a machine distance is a proxy and is labelled as one | `runbooks/CM-06-recognition-test.md` |
| CM-07 | **DEFERRED** — install on devices, `assetutil` | no Android SDK, no Xcode, no phone | `runbooks/CM-07-device-install.md` |

Additionally, one **technical** limitation that is not a defect but must be read as one:
the print master's CMYK values are a documented coated-stock approximation, because no press
ICC profile exists in this environment. `docs/PRINT.md` states it and gives the one-line command
that closes it (`verapdf --flavour 4`).

## 7 · Numbers

| | |
|---|---|
| files | **561** (20,639,301 bytes) |
| SVG / PNG / plates | 216 / 218 / 13 |
| Android resources | 22 files (12 XML) |
| token files | 12 (seven dialects) |
| deck | 16 slides, 1865 KB |
| handbook | 15 pages, A4, PDF/X-4, 3201 KB |
| preview | 2498 KB, self-contained |
| validation corpus | 57 icons, sourced and hashed |
| reproducibility | measured by `tools/reproduce.py` → `EVIDENCE/reproducibility.json` |

## 8 · Where to look

| question | file |
|---|---|
| what does each gate check? | `docs/GATES.md` |
| how is the score computed? | `docs/SCORING.md` |
| what happened to every v6 input? | `docs/MIGRATION.md` |
| what was wrong, and what was done about it? | `DEFECT_CLOSURE.md` |
| how do I rebuild this? | `docs/REPRODUCE.md` |
| can I use it, and under what licence? | `LICENSE`, `NOTICE.md`, `docs/LEGAL.md` |

## 9 · Sign-off

Signed by the build, not by a person: `SIGN-OFF.md` is generated only when `verify.py` returns
all-green and `score.py` clears the threshold. If either fails, `BLOCKED.json` is written
instead and this report says so at the top.
