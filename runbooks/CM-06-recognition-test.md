# Runbook · CM-06 — human recognition / recall test

**Status: DEFERRED.** No human panel was run. What the package does contain is a *machine*
distance measurement (`validation/data/recognition.json`), and it is labelled as exactly that.

## Why it is deferred

A recognition test needs people, a protocol and a supervisor. None of those exist in a build
environment, and inventing a panel would be worse than not having one.

## The protocol, if you are going to run it

- **n ≥ 30** per cell, recruited outside the design team.
- **Two arms.** (a) recognition: mark shown among 20 distractor tank-calculator icons for 2 s,
  then "which one did you see?" (b) recall: the name is given, the participant draws or picks.
- **Sizes that matter:** 32 px, 48 px, 180 px. Below 32 px a launcher shows the *name*.
- **The confusable pair** to watch is `ltd.tcool.tankvolume` — the nearest neighbour in
  `validation/data/distinctiveness.json`. Show it deliberately as a distractor.
- **Metric:** hit rate, false-alarm rate, and d′. Report d′, not "most people recognised it".
- **Arabic and English cohorts separately**: the wordmark is one register, the descriptor the
  other, and they should not be pooled.

## Output contract

`validation/data/recognition.json` with `{"method": "human panel", "n": 30, "date": …,
"d_prime": …, "per_size": {…}}`. `tools/checks/g9_validation.py` will then prefer it over the
machine proxy, because a real measurement beats a proxy every time.

## Until then

The machine proxy is not a substitute and the report says so; any deck or README that implies a
human test is a false claim, and gate G11 fails the build for it.

## The commands

The package is ready to run as it stands. From the release root:

```bash
python3 validation/tools/randomise.py --seed 2026 --n 30 --out panel/
python3 validation/tools/score_panel.py --forms panel/ --out validation/data/recognition.json
```

`randomise.py` writes the balanced presentation order (mark, confusables, size ladder) and a
blank result sheet per participant; `score_panel.py` computes hit rate, false-alarm rate and d′
and writes the file `g9_validation.py` already reads. Until those two commands have run on real
people, the status stays `DEFERRED` — the presence of the scripts is not a result.
