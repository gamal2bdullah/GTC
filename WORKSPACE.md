# GTC Identity System v7 FINAL — where everything is

**Everything for this release is in this one directory.** `release/` is the output tree: it is
not scratch, and it survives. `.v6-baseline/` is the previous release, kept only so
`MIGRATION.md` can classify all 492 of its files; it is not part of this release.

```
gtc-v7/
├── run_release.sh            one command: build → prove → re-index → certify → verdict → bundle
├── Makefile                  `make`, `make verify`, `make clean`
├── requirements.txt          pinned — the exact stack the release was verified against
├── pyproject.toml            the same pins, for a packaging tool
├── LICENSE  NOTICE.md        the original work and the two OFL families
├── .github/workflows/ci.yml  build · verify · score · reproduce on every push
├── tools/                    the build system and the 12 gates
│   ├── build.py              the pipeline, documented as a fixed point
│   ├── engine/               mark3, tokens3, plates3, pdf3, docs7, records3, …
│   ├── checks/               g1…g12 — the gates
│   └── validation/           corpus and measurements
├── validation/               corpus, closure data, and the runbook tools
├── runbooks/                 CM-05, CM-06, CM-07 — each with the commands that close it
├── .v6-baseline/gtc-v6/      the 492-file previous release, for MIGRATION.md only
└── release/                  ← THE DELIVERABLES
```

## The release

| file | what it is |
|---|---|
| `README.md` · `README-EN.md` · `README-AR.md` | the entry points; the two locales carry identical numbers |
| `FINAL_REPORT.md` · `FINAL_REPORT.json` | the report, and the same facts in the normative schema |
| `BUILD_INFO.json` | one version, one build id, one tree hash — what every document derives from |
| `INVENTORY.json` | every shipped file: path, bytes, sha256, and the tool that produced it |
| `MIGRATION.md` | all 492 v6 inputs, each KEPT / TRANSFORMED / REPLACED / RETIRED |
| `DEFECT_CLOSURE.json` · `DEFECT_CLOSURE.md` | all 116 defects with a status and a hashed proof |
| `VERIFICATION.json` | the verifier's pass/fail log, in the release schema |
| `WAIVER.md` | the 3 deferred external proofs, each with the command that closes it |
| `INTERFACES.md` | copy-paste integration contracts, read out of the shipped tokens |
| `THIRD_PARTY_NOTICES.md` · `LICENSE` · `NOTICE` | the licences that travel with the bytes |
| `GTC-v7-handbook.pdf` | 15 pages, A4 (portrait cover, landscape plates), PDF/X-4, outlined type |
| `GTC-v7-deck.pptx` | 16 slides |
| `preview.html` | self-contained: 0 external references, every image a data URI |
| `brand-audit.xlsx` · `defect-register.xlsx` | the audit, and the register with its proofs |
| `bundles/` | the four ZIPs + `BUNDLES.sha256` |
| `EVIDENCE/` | index, verify, score, reproducibility, shaping proof |

## Verify it yourself

```bash
cd gtc-v7
sha256sum -c RELEASE.sha256                          # 562 lines, 0 failures
cd release/bundles && sha256sum -c BUNDLES.sha256    # the four ZIPs
cd ../.. && ./run_release.sh                         # rebuild from source and re-prove it
```

`./run_release.sh` ends by rebuilding the entire tree from source in place and comparing every
byte against the manifest it just certified. Two independent runs from an empty directory produce
**the same BUILD_ID and zero differing files**.

## The numbers, as measured

| | |
|---|---|
| BUILD_ID | `GTC7-fbd9c9cac193` · version 7.0.0.0 |
| files | 559 payload · 492 inputs accounted for · 0 unaccounted |
| gates | 12/12 green · 326 checks · 0 failed |
| FINAL_SCORE | 99.82 / 100 (threshold 90) |
| defects | 116 = 113 CLOSED + 3 DEFERRED · 0 open P0/P1/P2/P3 |
| domains | 11 of 15 measured by a gate, all ≥ 90; 4 have no gate of their own and are reported as unmeasured rather than invented |

## The three things that are deferred, and why

`CM-05` trademark clearance, `CM-06` human recognition study, `CM-07` device install. None of them
can be executed in this environment — they need a lawyer, real participants, and a device. Each
ships an executable runbook under `runbooks/`, the tool scripts they call under
`validation/tools/`, and a `DEFERRED` marker in `WAIVER.md`. Nothing in this release claims they
were run.
