#!/usr/bin/env python3
"""GTC v7 - the distribution bundles.

    python3 tools/bundle.py --root build

Three zips, cut deterministically (sorted entries, fixed timestamps), each one a coherent
subset rather than a copy of everything:

  GTC-v7-complete.zip       the whole package
  GTC-v7-android-icons.zip  android/res + the two documents that explain it
  GTC-v7-design-system.zip  brand, system, motifs, patterns, web, print
  GTC-v7-preview.zip        preview.html + the two documents

`unzip -tq` must pass on every one; the bundle is not written until it does.
"""
from __future__ import annotations

import argparse
import hashlib
import pathlib
import subprocess
import zipfile

TOOLS = pathlib.Path(__file__).resolve().parent
REPO = TOOLS.parent

BUNDLES = {
    "GTC-v7-complete.zip": None,
    "GTC-v7-android-icons.zip": ("android", "docs/ANDROID.md", "GTC-v7-handbook.pdf"),
    "GTC-v7-design-system.zip": ("brand", "system", "motifs", "patterns", "web", "print"),
    "GTC-v7-preview.zip": ("preview.html", "GTC-v7-handbook.pdf", "GTC-v7-deck.pptx"),
}


def _add(zf, path, arc):
    # the frozen epoch, the same one tools/freeze.py pins inside every dated format: a zip made
    # with the clock in it is a different file on every build, and the release is reproducible
    info = zipfile.ZipInfo(arc, date_time=(2026, 7, 14, 0, 0, 0))
    info.compress_type = zipfile.ZIP_DEFLATED
    info.external_attr = 0o644 << 16
    zf.writestr(info, path.read_bytes())


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--root", default=str(REPO / "release"))
    a = ap.parse_args(argv)
    root = pathlib.Path(a.root).resolve()
    made = []
    for name, sel in BUNDLES.items():
        out = root / "bundles" / name
        out.parent.mkdir(parents=True, exist_ok=True)
        with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as zf:
            if sel is None:
                for p in sorted(root.rglob("*")):
                    # a zip cannot contain itself, and cannot contain its siblings either:
                    # `bundles/` holds THIS directory's four deliverables
                    if "bundles" in p.relative_to(root).parts:
                        continue
                    if p.is_file() and "__pycache__" not in p.parts:
                        _add(zf, p, str(p.relative_to(root)))
            else:
                for rel in sel:
                    p = root / rel
                    if p.is_dir():
                        for f in sorted(p.rglob("*")):
                            if f.is_file():
                                _add(zf, f, str(f.relative_to(root)))
                    elif p.is_file():
                        _add(zf, p, rel)
        r = subprocess.run(["unzip", "-tq", str(out)], capture_output=True, text=True)
        if r.returncode != 0:
            raise SystemExit(f"{name} failed its integrity test:\n{r.stdout}{r.stderr}")
        made.append((name, out.stat().st_size))
    # the bundles are deliverables, so they are hashed and listed beside everything else: an
    # artefact a reviewer downloads should be verifiable with the same command as the tree
    # paths are relative to the bundles directory, so `cd release/bundles && sha256sum -c
    # BUNDLES.sha256` works from the directory the file lives in
    lines = [f"{hashlib.sha256((root / 'bundles' / n).read_bytes()).hexdigest()}  {n}"
             for n, _ in made]
    (root / "bundles" / "BUNDLES.sha256").write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(f"  bundles: {len(made)} zips · hashes in BUNDLES.sha256")
    for name, size in made:
        print(f"  {name}  {size / 1e6:.1f} MB")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
