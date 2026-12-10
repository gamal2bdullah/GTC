# Scoring — FINAL_SCORE is computed, never declared

`python3 tools/score.py` reads the tree, scores each dimension from a measurement, multiplies by
a published weight, and writes `EVIDENCE/score.json`. The formula is in the file and here:

```
FINAL_SCORE = 100 × Σ(wᵢ · sᵢ) / (5 × Σwᵢ)
```

where `sᵢ ∈ [0, 5]` is the measured score of dimension *i* and `wᵢ` its weight. The formula
maps a perfect score to 100 and a zero to 0, with no offset and no cap.

| dimension | weight | score (0–5) | weighted |
|---|---|---|---|
| identity | 20 | 5.0 | 100.0 |
| system | 15 | 5.0 | 75.0 |
| craft | 15 | 5.0 | 75.0 |
| documents | 10 | 5.0 | 50.0 |
| android | 10 | 5.0 | 50.0 |
| print | 10 | 5.0 | 50.0 |
| engineering | 10 | 5.0 | 50.0 |
| honesty | 10 | 4.912 | 49.12 |
| | **100** | | **499.12** |

**FINAL_SCORE = 99.82** · threshold **90.0** ·
PASS

## The weights, and why they are these

| dimension | weight | what it measures |
|---|---|---|
| identity | 20 | is the mark one coherent thing, frozen, and does it survive the formats |
| system | 15 | do tokens, components and surfaces derive from one source |
| craft | 15 | geometry, type, colour, spacing: measured proportions, not taste |
| documents | 10 | do the deck, the handbook and the preview state what is true |
| android | 10 | does the icon package meet the 2026 platform rules |
| print | 10 | CMYK, boxes, A4, outlined type |
| engineering | 10 | does it build, verify and reproduce |
| honesty | 10 | severity-weighted closure of the register (P0 = 4 … P3 = 1) combined with gate G11 |

**A deferred defect costs its full severity weight.** With CM-05 (P0) and CM-06/CM-07 (P1)
deferred, honesty cannot reach 5, and the total cannot reach 100: the score says out loud that
three proofs do not exist yet. That is deliberate — a system that scores 100 with a P0 item
unproven is a system that has learned to flatter itself.

The weights sum to 100 and are **not** re-tuned after the score is computed. If a dimension is
weak, the number falls; that is the point of publishing the formula.
