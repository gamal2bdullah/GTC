# HUMAN_TEST_PACKAGE — CM-06, ready to run, not yet run

**Status: DEFERRED.** No participant has seen this mark. This package is the protocol,
the thresholds and the blank sheets; the results cell is empty on purpose.

## The six thresholds, fixed before data collection

| # | measure | threshold to pass |
|---|---|---|
| 1 | recognition hit rate at 180 px | ≥ 0.80 |
| 2 | recognition hit rate at 48 px | ≥ 0.65 |
| 3 | recognition hit rate at 32 px | ≥ 0.50 |
| 4 | false-alarm rate against the nearest confusable | ≤ 0.15 |
| 5 | d′ at 180 px | ≥ 2.0 |
| 6 | recall (name → mark) without a distractor set | ≥ 0.60 |

## Run it

```bash
python3 validation/tools/randomise.py --seed 2026 --n 30 --out panel/
# hand out panel/sheet-NN.json, collect the answers field, then:
python3 validation/tools/score_panel.py --forms panel/ --out validation/data/recognition.json
```

`n ≥ 30` per cell, Arabic and English cohorts reported separately, participants
recruited outside the design team. Until that has happened, every document in this
release describes the measurement as a *machine* proxy and says so.
