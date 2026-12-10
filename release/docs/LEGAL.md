# Legal

**This document is not legal advice, and the package contains no clearance.** What it contains
is a record of what was and was not searched, with sources, so a lawyer starts from evidence.

## Copyright and licence

| what | licence | where |
|---|---|---|
| the original work (mark, plates, documents, code) | `LICENSE` | repo root |
| Manrope | SIL OFL 1.1 | `assets/fonts/LICENSES/OFL-Manrope.txt` |
| IBM Plex Sans Arabic | SIL OFL 1.1 | `assets/fonts/LICENSES/OFL-IBMPlexSansArabic.txt` |
| competitive corpus (57 icons) | validation only, not redistributed as brand assets | `NOTICE.md` |

## Trademarks — what was searched

A knockout search of **USPTO class 9 and 42** via the public Justia mirror, on 2026-11-24.
The records — with serial numbers, owners, statuses and source URLs — are in
`validation/data/external_facts.json`. Summary:

- a `GTC` class 42 registration (Greene Technology Corporation) was **cancelled in 2009**;
- a `GTC` class 9 application (Global Top Technologies) was **abandoned after an inter-partes
  decision in 2013**;
- no live `GTC` software mark was found in those two classes on that date.

## Trademarks — what was NOT searched

- **Yemen** — no public online register reachable from this environment.
- **Saudi Arabia, UAE, Qatar, Kuwait, Oman, Bahrain** — national registers require an agent or
  a subscription.
- **WIPO / EUIPO / TMview** — returned stubs, not results.

A US knockout is **not** a clearance for a launch in Aden. **CM-05 is DEFERRED**, and
`runbooks/CM-05-trademark-survey.md` is the procedure that closes it. Gate G11 fails the build
if any document in this package claims otherwise.

## The mark's own risk

The mark is a gauge. Gauges are common in this category — the nearest competitor by measured
distance is *Tank Gauge Rutland* at
0.4705 combined distance. That is a design fact, not a
legal one; the legal question is a register search, and it is deferred.
