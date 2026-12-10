# validation/tools

The executable half of the deferred proofs. Each script is named by a runbook in
`runbooks/`, and each refuses to write a result it did not measure:

| script | runbook | what it does |
|---|---|---|
| `randomise.py` | CM-06 | prints the balanced, seeded panel sheets |
| `score_panel.py` | CM-06 | scores filled sheets to d′; exits 2 if none are filled |
| `legal_survey.py` | CM-05 | one dated register record per jurisdiction and class |

None of them has been run against real participants or registers. That is why the
three defects are `DEFERRED`, not `CLOSED`.
