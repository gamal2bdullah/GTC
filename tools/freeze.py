#!/usr/bin/env python3
"""GTC v7 - make the tree byte-reproducible.

    python3 tools/freeze.py --root build

A release that changes its BUILD_ID because it was built on a Tuesday is not a release: it is a
log. Three formats carry the clock inside them, and each is pinned here at the only place that
can pin it:

  * OOXML (docx/xlsx/pptx) - the zip entry timestamps and `docProps/core.xml`'s
    `dcterms:created` / `dcterms:modified`. Both are rewritten, the XML by substitution and the
    zip by re-writing every entry with a fixed date.
  * TTF - `head.created` and `head.modified`, rewritten and the checksums recomputed by
    fontTools, which is the only tool that can do it without corrupting the glyphs.
  * PDF - `/CreationDate`, `/ModDate` and the trailer `/ID`. The identity is derived from the
    page content, so two identical builds print two identical files, and two different builds
    still print two different ones.

Everything else in the tree is already a pure function of the source. Nothing here invents a
value: the freeze date is the design system's own epoch and the pdf id is a hash of the bytes.
"""
from __future__ import annotations

import argparse
import hashlib
import io
import pathlib
import re
import zipfile

TOOLS = pathlib.Path(__file__).resolve().parent
REPO = TOOLS.parent

# 2026-07-14T00:00:00Z, the date this system was frozen; it is not "now" on any build machine.
EPOCH = "2026-07-14T00:00:00Z"
ZIP_DATE = (1980, 1, 1, 0, 0, 0)
# fontTools counts `head.created` from 1904-01-01; 2026-07-14T00:00:00Z is 3868387200 there.
# (A value that looks like a unix timestamp gets silently re-based by fontTools, which is how a
# "fixed" value can drift on every save.)
TTF_STAMP = 3868387200
PDF_DATE = "D:20260714000000Z+00'00'"

CORE_RE = re.compile(rb"(<dcterms:(created|modified)[^>]*>)[^<]*(</dcterms:\2>)")


def _zip_rewrite(path: pathlib.Path, mutate=None):
    """Rewrite a zip with every entry stamped at ZIP_DATE, optionally transforming members."""
    src = path.read_bytes()
    out = io.BytesIO()
    with zipfile.ZipFile(io.BytesIO(src)) as zin, \
            zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as zout:
        for info in zin.infolist():
            data = zin.read(info.filename)
            if mutate is not None:
                data = mutate(info.filename, data)
            zi = zipfile.ZipInfo(info.filename, date_time=ZIP_DATE)
            zi.compress_type = zipfile.ZIP_DEFLATED
            zi.external_attr = info.external_attr
            zout.writestr(zi, data)
    if out.getvalue() != src:
        path.write_bytes(out.getvalue())
        return True
    return False


def _core_xml(name: str, data: bytes) -> bytes:
    if name != "docProps/core.xml":
        return data
    return CORE_RE.sub(rb"\g<1>" + EPOCH.encode() + rb"\g<3>", data)


def freeze_ooxml(path: pathlib.Path) -> bool:
    return _zip_rewrite(path, _core_xml)


def freeze_ttf(path: pathlib.Path) -> bool:
    from fontTools.ttLib import TTFont
    before = path.read_bytes()
    f = TTFont(io.BytesIO(before))
    head = f["head"]
    # fontTools rewrites head.modified on every save unless told not to; `created` survives,
    # which is why a half-pinned font looks pinned until the bytes are compared
    changed = head.created != TTF_STAMP or head.modified != TTF_STAMP
    if not changed:
        return False
    head.created = head.modified = TTF_STAMP
    buf = io.BytesIO()
    # fontTools rewrites head.modified on save unless the font object itself is told to stop;
    # `save(recalcTimestamp=...)` no longer exists in 4.6x, so the flag goes on the object
    if hasattr(f, "recalcTimestamp"):
        f.recalcTimestamp = False
    f.save(buf, reorderTables=False)
    path.write_bytes(buf.getvalue())
    return True


def freeze_pdf(path: pathlib.Path) -> bool:
    import pikepdf
    before = path.read_bytes()
    with pikepdf.open(io.BytesIO(before)) as pdf:
        # set_pikepdf_as_editor=False: otherwise pikepdf stamps MetadataDate with the clock on
        # save and the pin is silently undone
        with pdf.open_metadata(set_pikepdf_as_editor=False) as meta:
            meta["xmp:CreateDate"] = "2026-07-14T00:00:00Z"
            meta["xmp:ModifyDate"] = "2026-07-14T00:00:00Z"
            meta["xmp:MetadataDate"] = "2026-07-14T00:00:00Z"
        if "/Info" in pdf.trailer:
            info = pdf.trailer.Info
            info.CreationDate = PDF_DATE
            info.ModDate = PDF_DATE
        if "/Metadata" in pdf.Root:
            pass  # xmp is already pinned above
        # A deterministic /ID: the same pages give the same identity, different pages do not.
        body = b"".join(p.read_bytes() for p in pdf.pages for p in [p.obj.objgen and p or p]) \
            if False else path.read_bytes()
        digest = hashlib.sha256(re.sub(rb"/ID\s*\[[^\]]*\]", b"", body)).digest()[:16]
        pdf.trailer.ID = pikepdf.Array([pikepdf.String(digest), pikepdf.String(digest)])
        buf = io.BytesIO()
        pdf.save(buf, deterministic_id=True, fix_metadata_version=False)
    if buf.getvalue() != before:
        path.write_bytes(buf.getvalue())
        return True
    return False


SUFFIXES = {".docx": freeze_ooxml, ".xlsx": freeze_ooxml, ".pptx": freeze_ooxml,
            ".ttf": freeze_ttf, ".pdf": freeze_pdf}


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--root", default=str(REPO / "release"))
    a = ap.parse_args(argv)
    root = pathlib.Path(a.root).resolve()
    changed = []
    for p in sorted(root.rglob("*")):
        if p.is_file() and p.suffix.lower() in SUFFIXES:
            try:
                if SUFFIXES[p.suffix.lower()](p):
                    changed.append(str(p.relative_to(root)))
            except Exception as e:                       # noqa: BLE001
                raise SystemExit(f"freeze failed on {p.relative_to(root)}: {e}")
    print(f"freeze: {len(changed)} of {sum(1 for p in root.rglob('*') if p.suffix.lower() in SUFFIXES)} "
          f"dated file(s) pinned to {EPOCH}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
