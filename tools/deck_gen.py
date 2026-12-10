#!/usr/bin/env python3
"""GTC v7 - the deck. Wraps tools/build.py --stage deck."""
import pathlib
import sys

TOOLS = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(TOOLS))
import build                                                       # noqa: E402


def main(argv=None):
    argv = list(sys.argv[1:] if argv is None else argv)
    return build.main(argv + ["--stage", "deck"])


if __name__ == "__main__":
    raise SystemExit(main())
