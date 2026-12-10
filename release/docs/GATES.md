# Gates — the twelve things that must be green to ship

`python3 tools/verify.py` runs one module per gate from `tools/checks/`. A gate is green only
when every check inside it passes; a check that cannot measure fails with a reason. There is no
skip, no waiver and no `or True`.

| gate | what it proves | checks | status | defects it closes |
|---|---|---|---|---|
| **G1** | identity · MARK-3, frozen | 12 | GREEN | V2-21 |
| **G10** | defects · 116 closed, each with a proof | 16 | GREEN | — |
| **G11** | honesty · DEFERRED, never invented | 11 | GREEN | CM-06, CM-07, CM-05, V1-05, V1-19 |
| **G12** | manifest · every byte accounted for | 34 | GREEN | V2-63, V2-42, V1-10, V1-12, V1-17 |
| **G2** | tokens · one source, seven dialects | 32 | GREEN | V2-01, V2-09, V2-10, V2-11, V2-12, V2-13 |
| **G3** | build · tools ship, and they run | 23 | GREEN | V2-08, V1-03, V1-04, V1-06, V1-07, V1-08 |
| **G4** | verify · counted, not claimed | 15 | GREEN | V1-04, V1-05, V1-06, V1-07, V1-18, V1-19 |
| **G5** | documents · numbers agree with disk | 38 | GREEN | V2-02, V2-03, V2-04, V2-05, V2-06, V2-07 |
| **G6** | android · adaptive, themed, sized | 53 | GREEN | V2-23, V2-24, V2-25, V2-26, V2-27, V2-54 |
| **G7** | print · PDF/X-4, CMYK, boxes, A4 | 26 | GREEN | CM-08, CM-09, V2-33, V2-34, V2-35, V2-36 |
| **G8** | fonts · OFL, licensed, shaped | 45 | GREEN | V2-38, V2-39, V2-44, V1-13, V1-14, V1-15 |
| **G9** | validation · corpus and facts, sourced | 21 | GREEN | V2-43, CM-05, CM-06, V2-41, V1-34 |

## The rules the gates enforce on themselves

1. **A gate with no checks is a failure** — `verify.py` counts the checks a module produced
   and fails the module if it produced none.
2. **A check must be falsifiable** — `g3_build.py` greps every shipped tool for `or True`,
   `assert True`, `if True:` and equivalent tautologies and fails the build.
3. **The verifier must fail on bad input** — `g4_verify.py` copies the tree, corrupts one path
   in the mark, and asserts that `verify.py` exits non-zero.
4. **Evidence is generated, not curated** — `EVIDENCE/*.json` is written by the tools during
   the same run that produces the release; each file carries `method` and `generated`.

## If a gate is red

`BLOCKED.json` is written instead of a sign-off, listing the failed checks verbatim. A red gate
is never converted into prose.
