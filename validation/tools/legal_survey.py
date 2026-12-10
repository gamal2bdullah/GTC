#!/usr/bin/env python3
"""GTC v7 · CM-05 runbook · record a trademark clearance survey, dated and sourced.

    python3 validation/tools/legal_survey.py --jurisdictions YE,AE,SA,EU,WO --classes 9,42 \
        --out validation/evidence/legal/

This tool does not search the registers — a search needs access, standing and a named human,
and inventing a hit list would be the worst possible outcome for a release that is otherwise
honest about what it has not done. What it does is make the *record* mechanical and auditable:

  * it writes one dated record per (jurisdiction, class) with the exact query string to run
  * every record starts `surveyed: false` and carries `searcher: ""`
  * `--manual` turns a human's result into a record, and refuses an empty searcher name
  * it refuses to mark anything CLOSED: only a completed survey or a signed opinion does that

The jurisdictions and classes are the ones the release contract names: Yemen, the GCC states,
EUIPO, WIPO, in Nice classes 9 (software) and 42 (SaaS).
"""
from __future__ import annotations

import argparse
import json
import os
import pathlib

MARKS = ("GTC", "GamalTankCalc", "جمال تانك كالك")
JURISDICTIONS = {
    "YE": "Yemen · Ministry of Industry and Trade (SAIP), national register",
    "AE": "United Arab Emirates · Ministry of Economy",
    "SA": "Saudi Arabia · SAIP",
    "GC": "GCC · Patent Office (regional mark)",
    "EU": "European Union · EUIPO eSearch",
    "WO": "WIPO · Global Brand Database (Madrid)",
}
REGISTER_URL = {
    "YE": "https://www.yemen-nic.net/ (national register; paper search required)",
    "AE": "https://www.moec.gov.ae/en/trademarks",
    "SA": "https://www.saip.gov.sa/en/services/trademarks/",
    "GC": "https://www.gccpo.org/",
    "EU": "https://euipo.europa.eu/eSearch/",
    "WO": "https://branddb.wipo.int/",
}


def epoch() -> str:
    return os.environ.get("GTC_BUILD_EPOCH") or "2026-07-14T00:00:00Z"


def main(argv=None) -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--jurisdictions", default="YE,AE,SA,GC,EU,WO")
    ap.add_argument("--classes", default="9,42")
    ap.add_argument("--out", default="validation/evidence/legal")
    ap.add_argument("--manual", default="", help="path to a JSON of human results to ingest")
    a = ap.parse_args(argv)
    out = pathlib.Path(a.out)
    out.mkdir(parents=True, exist_ok=True)
    jurisdictions = [j.strip().upper() for j in a.jurisdictions.split(",") if j.strip()]
    classes = [int(c) for c in a.classes.split(",") if c.strip()]

    manual = {}
    if a.manual:
        src = json.loads(pathlib.Path(a.manual).read_text())
        for rec in src:
            if not str(rec.get("searcher", "")).strip():
                raise SystemExit(f"--manual: record for {rec.get('jurisdiction')} has no "
                                 f"searcher; an unattributed search result is not a record")
            manual[(rec["jurisdiction"], int(rec["nice_class"]))] = rec

    records, todo = [], []
    for j in jurisdictions:
        for c in classes:
            key = (j, c)
            base = {
                "mark": "GTC",
                "jurisdiction": j,
                "jurisdiction_name": JURISDICTIONS.get(j, j),
                "nice_class": c,
                "query": f'{MARKS[0]} / {MARKS[1]} / {MARKS[2]}',
                "register_url": REGISTER_URL.get(j, ""),
                "pulled": epoch(),
                "surveyed": False,
                "hits": [],
                "searcher": "",
                "status": "NOT SURVEYED",
                "method": "validation/tools/legal_survey.py",
            }
            if key in manual:
                base.update(manual[key])
                base["surveyed"] = True
                base["status"] = "SURVEYED"
            else:
                todo.append(f"{j} class {c}")
            records.append(base)

    (out / "surveys.json").write_text(json.dumps({
        "method": "validation/tools/legal_survey.py — one dated record per jurisdiction and "
                  "class, surveyed: false until a named searcher files the result",
        "generated": epoch(),
        "records": records,
        "not_surveyed": todo,
        "warning": "This release does not state that the mark is cleared or registered in any "
                   "jurisdiction. CM-05 stays DEFERRED until every row above is surveyed or a "
                   "signed opinion is filed as EVIDENCE/legal_opinion.json.",
    }, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")

    per = {}
    for r in records:
        per.setdefault(r["jurisdiction"], 0)
        per[r["jurisdiction"]] += 1
    print(f"legal_survey: {len(records)} records across {len(jurisdictions)} jurisdictions "
          f"· {len(records) - len(todo)} surveyed · {len(todo)} still to run")
    for j, n in sorted(per.items()):
        print(f"  {j}: {n} record(s) — {JURISDICTIONS.get(j, j)}")
    if todo:
        print(f"  not surveyed: {', '.join(todo)}")
    print(f"  written to {out}/surveys.json")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
