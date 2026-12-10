# Print

## The master

`print/GTC-print-master-X4.pdf` · 3 pages · every page:

| property | value | verified by |
|---|---|---|
| MediaBox | 612.284 × 858.898 pt (216 × 303 mm) | `g7_print.py` |
| TrimBox | 595.276 × 841.890 pt = **A4** | `g7_print.py` |
| BleedBox | MediaBox = trim + **3 mm** each side | `g7_print.py` |
| ArtBox / CropBox | set explicitly on every page | `g7_print.py` |
| colour | **DeviceCMYK only** — `k`/`K`; zero `rg` operators | `g7_print.py` |
| intent | `/OutputIntents` → `FOGRA39`, `GTS_PDFXVersion` = PDF/X-4 | `g7_print.py` |
| type | **outlined** — no font resources at all | `requirements.txt` has no font dependency at print time |

## The CMYK values

The conversion is the standard coated-stock approximation and it is stated as one, because a
colorimetric match needs the printer's ICC profile, which this environment does not have.

| name | sRGB | C | M | Y | K |
|---|---|---|---|---|---|
| petrol | `#04252B` | 86 | 41 | 32 | 83 |
| deep | `#03181C` | 89 | 44 | 33 | 89 |
| chalk | `#EDF4F1` | 1 | 0 | 1 | 4 |
| mint | `#35E0BF` | 52 | 0 | 48 | 3 |
| copper | `#A04A1A` | 18 | 72 | 93 | 18 |
| copper-lit | `#E4834B` | 7 | 56 | 74 | 3 |

Total ink coverage peaks at **255 %** on `deep`, under a 300 % limit. Small type is set in
`deep` and `petrol` only.

## What is deferred

A certified PDF/X-4 preflight (Acrobat or `veraPDF`) was not run: neither exists here. The
structural claims above are checked with pypdf, operator by operator, and the gap is stated in
`FINAL_REPORT.md`. Run `verapdf --flavour 4 --format text GTC-print-master-X4.pdf` to close it.
