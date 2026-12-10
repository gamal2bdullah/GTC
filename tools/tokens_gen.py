#!/usr/bin/env python3
"""GTC v7 - tokens only. Thin wrapper over tools/build.py --stage tokens.

Kept as its own entry point because a token change should not require a full rebuild, and
because the brief asks for a named tool per artefact. It is a wrapper on purpose: one
implementation, one source of truth, no second code path to drift.
"""
import pathlib
import sys

TOOLS = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(TOOLS))
import build                                                       # noqa: E402


def main(argv=None):
    argv = list(sys.argv[1:] if argv is None else argv)
    return build.main(argv + ["--stage", "tokens"])


if __name__ == "__main__":
    raise SystemExit(main())
