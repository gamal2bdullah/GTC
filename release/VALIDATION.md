# Validation

Every number below is produced by a shipped tool from the 57-icon corpus in
`validation/corpus/`. Re-run any of them and the number comes back the same.

## The corpus

| | |
|---|---|
| icons | **57** (Google Play 30 · App Store 27) |
| source | `validation/corpus/index.csv` — every row carries its store URL, its pull date and its sha256 |
| excluded | search-result screenshots (a screenshot is not an icon) |
| importer | `tools/validation/corpus.py` |

## Distinctiveness

Method: dHash 64-bit (0.5) + HSV 8x4x4 chi-square (0.3) + 4x4 edge density (0.2), computed on a 128px square resize of each icon; GTC rendered from mark3

| metric | value |
|---|---|
| median combined distance to corpus | **0.5579** |
| nearest competitor | **Tank Gauge Rutland** (App Store) at **0.4705** |
| farthest | Tank Sensor by EchoCheck at 0.6822 |
| p10 / p50 / p75 | 0.5198 / 0.5579 / 0.5852 |

Read it honestly: a 0.47 distance to the nearest neighbour means the mark is **not** trivially
confusable with anything in the corpus, and it does **not** mean it is memorable to a person.

## The category's palette

25 of 57 icons (44 %) sit on a white / light grey ground; 25 of 57 (44 %) are dark. The mark uses a dark ground, so its distinctiveness has to be carried by structure — the gauge and its level — not by hue.

## Machine identifiability (not a human test)

| size | minimum distance to any corpus icon |
|---|---|
| 256 px | 0.4684 |
| 128 px | 0.4655 |
| 64 px | 0.442 |
| 48 px | 0.4378 |
| 32 px | 0.4218 |

Confusable threshold: 0.15. At no size does the mark fall
below it. **This is a proxy.** No human was asked — see `runbooks/CM-06-recognition-test.md`.

## Legal

See `docs/LEGAL.md`. A US knockout search was run; the Gulf and Yemen were **not** searched, and
CM-05 is DEFERRED.
