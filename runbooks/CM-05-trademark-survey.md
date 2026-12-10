# Runbook · CM-05 — trademark survey in the launch markets

**Status: DEFERRED.** Nothing in this package is a clearance. This file exists so the gap is a
task with a procedure, not a sentence in a report.

## Why it is deferred

The registers that matter for a launch in Yemen and the Gulf are not reachable from the build
environment: no public online register for Yemen, and the regional/GCC systems require a
subscription or a human session. The US knockout search that *was* run is recorded in
`validation/data/external_facts.json`; it is a knockout, not a clearance.

## What must be done, in order

1. **National registers, first.** For each launch market, search the national IP office:
   - Yemen — Ministry of Industry & Trade, Trademarks Directorate (in person or via an agent)
   - Saudi Arabia — SAIP (`saip.gov.sa`), Nice classes 9 and 42
   - UAE — Ministry of Economy (`moec.gov.ae`), classes 9 and 42
   - Qatar, Kuwait, Oman, Bahrain — the same two classes
2. **Regional systems.** ARIPO is not applicable; for the Gulf use the GCC Trademark Law's
   unified procedure via a local agent. WIPO Madrid is only useful if a member-state base
   filing exists.
3. **Class scope.** 9 (software) and 42 (SaaS / design services). A tank-volume calculator is
   class 9; a hosted version is class 42.
4. **The mark to search** is three things, and all three must be searched:
   - the word **GTC**
   - the word **GamalTankCalc**
   - the **device** (the gauge) as a figurative mark — search the Vienna classification codes
     for "gauge / dial", not just the word.
5. **Record the result in the same shape as the existing file** so a reader cannot tell which
   rows are older:

```json
{"mark": "GTC", "register": "SAIP", "nice_class": 9,
 "status": "…", "url": "https://…", "pulled": "YYYY-MM-DD", "surveyed": true}
```

6. **Escalate before publishing.** Any hit in class 9 for a live mark that is confusingly
   similar is a stop; the runbook does not decide that, a lawyer does.

## What would let this be marked CLOSED

A signed opinion, or a completed register search for every launch market, stored as
`EVIDENCE/legal_opinion.json` with `{"method": …, "generated": …, "opinion": …}`. Until then
`tools/checks/g11_honesty.py` refuses any document that says "cleared" or "registered".

## The commands

Collect the register hits into one machine-readable file, then let the audit read it:

```bash
python3 validation/tools/legal_survey.py --jurisdictions YE,AE,SA,EU,WO --classes 9,42 \
    --out validation/evidence/legal/
python3 tools/audit_gen.py --root release --legal validation/evidence/legal/
```

`legal_survey.py` writes one dated record per register with the exact query, the class, the
status and the source URL. A search conducted by a person is entered with `--manual`, with the
searcher named. Only a completed survey, or a signed opinion, moves this defect to `CLOSED`.
