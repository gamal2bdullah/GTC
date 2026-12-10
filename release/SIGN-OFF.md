# SIGN-OFF

**Issued by `tools/signoff.py` at 2026-07-14T00:00:00Z.** Not by a person, and not by editing a document:
the two conditions below are read from the files named, and either one failing writes
`BLOCKED.json` instead of this page.

| condition | required | measured | source |
|---|---|---|---|
| every gate green | 12 / 12 | **12 / 12** | `EVIDENCE/verify.json` |
| every check passing | 0 failed | **0 failed of 326** | `EVIDENCE/verify.json` |
| FINAL_SCORE | ≥ 90.0 | **99.82** | `EVIDENCE/score.json` |

**BUILD_ID `GTC7-fbd9c9cac193`** · version 7.0.0.0 ·
mark GTC-MARK-3 `b1e2b39437d0fa6a`

## What this signature claims

Exactly three things:

1. Every check in `EVIDENCE/verify.json` passed, and each of those checks recomputes its claim
   from the shipped bytes.
2. `FINAL_SCORE` was produced by `tools/score.py` from those results with the weights published
   in `docs/SCORING.md`.
3. Three defects are **DEFERRED**, not closed: CM-05, CM-06, CM-07. Each names a runbook in
   `DEFECT_CLOSURE.md`, and no document in this package claims otherwise.

It does **not** claim trademark clearance, human recognition, or a device install. Those are the
three deferred items, and a signature is not a substitute for them.
