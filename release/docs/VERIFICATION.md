# Verification — what was measured, and how

**Run**: `python3 tools/verify.py --root release --json release/EVIDENCE/verify.json`
**Result**: 326 passed · 0 failed ·
326 checks · 12 gates · all green: **True**

Every check recomputes its claim from the shipped bytes. None reads a number out of a document.

## The shape of a check

```python
c.check("G6", "monochrome keeps the level", M.PATHS["liquid"] in mono,
        "the liquid path is absent: the level would vanish in themed mode")
```

The third argument is the measurement, the fourth is what a failure *means*. That is the rule:
a failure message explains the consequence, not the comparison.

## Gates

See `docs/GATES.md`. The count above is the count in `EVIDENCE/verify.json`; if a document in
this package states another number, gate G4 fails the build.

## Failures in the recorded run

None. The recorded run has zero failures; that is a measurement, not an assertion.

## What is NOT verified here, and cannot be

| claim | why it cannot be verified in this environment | where it is recorded |
|---|---|---|
| trademark clearance in Yemen / the Gulf | registers are not reachable from a sandbox | `runbooks/CM-05-trademark-survey.md` |
| human recognition | needs a panel | `runbooks/CM-06-recognition-test.md` |
| install on a device, `assetutil` | no Android SDK, no Xcode | `runbooks/CM-07-device-install.md` |
| colour accuracy against a printer's ICC | no press profile available | `docs/PRINT.md` |

Those four are the whole DEFERRED list. Nothing else in the package relies on an unverified
claim.
