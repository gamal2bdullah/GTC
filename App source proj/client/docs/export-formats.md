# Offline Report & Data Export Formats — GamalTankCalc V4

GamalTankCalc V4 generates three genuine, offline engineering export formats under `context.cacheDir/exports/` and shares them safely through `androidx.core.content.FileProvider` (`content://com.gamaltankcalc.android.fileprovider/exports/...`).

---

## 1. Vector Multi-Page A4 PDF (`VectorPdfReportGenerator.kt`)

- **Engine:** `com.tom-roush:pdfbox-android:2.0.27.0` with embedded Unicode TrueType subset font `DejaVuSans.ttf` (`PDType0Font.load`).
- **Bilingual EN & AR RTL Shaping:** `ArabicBidiShaper.kt` performs contextual Arabic glyph joining (`U+0600..U+06FF` -> `U+FE70..U+FEFC`, including Lam-Alef ligatures `لا`, `لأ`, `لإ`, `لآ`) and BiDi visual run ordering while preserving LTR numeric/unit tokens (`m³`, `kg/m³`, `%`, `±`).
- **Included Sections:**
  1. Branded header with project, tank tag, geometry family, timestamp, snapshot ID, and engine version (`gamaltankcalc-engine-4.0.0`).
  2. Engineering non-certification notice banner.
  3. Vector 2D tank longitudinal fill diagram + vector Level-vs-Volume capacity curve.
  4. Summary KPI table (auto-fit cell font scaling so wide numbers never overflow cell borders), canonical dimensions, material/fluid properties, validation warnings, paginated strapping capacity table, and unsigned Prepared-By / Reviewed-By block with page footers (`Page X of Y`).

---

## 2. Genuine 9-Sheet ECMA-376 OOXML Workbook (`StreamingXlsxWorkbookWriter.kt`)

Never exports CSV disguised as `.xlsx`. Writes standards-compliant `[Content_Types].xml`, `_rels/.rels`, `xl/workbook.xml` (with XML-escaped `<definedName name="_xlnm.Print_Area">` entries), `xl/styles.xml`, and 9 structured worksheets directly via `ZipOutputStream`:
1. `Summary` — True numeric cells (`t="n"`) and live Excel formula `B9 = MAX(0,B6-B8)` for net extractable capacity.
2. `Geometry & Dimensions` — Canonical SI parameters and head geometry.
3. `Orientation & Sensor` — Orientation, inclination angle, datum, and sensor coordinates.
4. `Materials & Contents` — Shell/fluid densities, dead-bottom heel, and temperatures.
5. `Capacity Table` — Frozen header row (`A2`), auto-filter (`A1:J...`), and 10 numeric columns (`Level_m`, `Fill_Percent`, `Volume_m3`, `Volume_L`, `Volume_US_gal`, `Volume_Imp_gal`, `Volume_bbl`, `WettedArea_m2`, `FreeSurface_m2`, `LiquidMass_kg`).
6. `Chart Data` — Normalized curve series for instant Excel chart insertion.
7. `Calibration Data` — Bounded strapping observation courses (when attached).
8. `Warnings & Assumptions` — Validation diagnostics and rigid-body model assumptions.
9. `Metadata` — App version, engine version, snapshot ID, and non-certification scope notice.

---

## 3. RFC 4180 UTF-8 CSV + Companion `.meta.json` (`CsvReportExporter.kt`)

- Exports clean tabular strapping rows (`UTF-8`, optional BOM for spreadsheet compatibility, strict RFC 4180 quoting) paired with a structured `.meta.json` file recording tank metadata, units, snapshot ID, engine version, and assumptions so the CSV remains pure rectangular data.
