#!/usr/bin/env bash
# GTC v7 · the release, end to end. One command, in the order the artefacts depend on each other.
#
#   ./run_release.sh [output-dir]   (default: release/)
#
# It stops at the first failure: a red gate never produces a sign-off.
#
# tools/build.py owns the ordering (see its PIPELINE, which is a documented fixed point). This
# script is the last mile: prove the tree is reproducible, re-derive the evidence index over the
# files the proof just wrote, certify, write the verdict from that certification, and bundle.
# Nothing here decides a number — every number is read back from the tool that measured it.
set -euo pipefail

ROOT="${1:-release}"
cd "$(dirname "$0")"

echo "== build =="
python3 tools/build.py --root "$ROOT"

echo "== reproducibility (rebuild and compare every byte) =="
python3 tools/reproduce.py --root "$ROOT"

# reproduce.py has just rebuilt the whole tree, so EVIDENCE/ holds fresh verify.json,
# score.json and its own reproducibility.json. The index describes exactly those files, so it is
# re-derived here instead of shipping one build stale.
echo "== re-index the evidence the proof wrote =="
python3 tools/build.py --root "$ROOT" --stage manifest --stage evidence --stage manifest

echo "== verify the rebuilt tree =="
python3 tools/verify.py --root "$ROOT" --json "$ROOT/EVIDENCE/verify.json"

echo "== score =="
python3 tools/score.py --root "$ROOT" --json "$ROOT/EVIDENCE/score.json"

echo "== record + verdict, from the certification just written =="
python3 tools/build.py --root "$ROOT" --stage records --stage manifest --stage verdict

echo "== the release hash list =="
sha256sum -c RELEASE.sha256 --quiet
echo "RELEASE.sha256: $(wc -l < RELEASE.sha256) lines · 0 failures"

echo "== bundles =="
python3 tools/bundle.py --root "$ROOT"
