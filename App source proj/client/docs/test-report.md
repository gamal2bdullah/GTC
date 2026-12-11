# Automated Test & Artifact Verification Report — GamalTankCalc V4

**Execution Date:** 2026-11-21  
**Toolchain:** OpenJDK `21.0.13`, Gradle `8.11.1`, Android Gradle Plugin `8.7.3`, Kotlin `2.0.21`, Android SDK `36` (`build-tools;36.0.0`), Robolectric `4.14.1`

---

## 1. Automated Test Execution Summary (`29/29 Passed, 0 Failed`)

Command executed:
```bash
./gradlew :core:units:test :core:validation:test :core:calculation-engine:test \
  :core:reporting-model:test :data:repositories:testDebugUnitTest \
  :app:testDebugUnitTest --max-workers=1 --no-daemon
```

| Test Suite | Module | Tests | Failures | Errors | Scope Covered |
|---|---|---:|---:|---:|---|
| `PhysicalUnitsTest` | `:core:units` | 4 | 0 | 0 | US gal (`231 in³`) vs Imp gal (`4.54609 L`) vs oil bbl (`42 US gal`), `°C/°F/K`, density (`kg/m³`, `SG`, `lb/ft³`, `lb/US gal`), Arabic-Indic digit parsing (`١٢٫٥٠`) |
| `TankGeometryValidatorTest` | `:core:validation` | 2 | 0 | 0 | Negative/zero dimensions, `knuckleRadius >= R`, `crownRadius < R`, `deadBottom >= span`, `PLANNED_FOR_LATER_4X` blocking |
| `TankCalculationBenchmarkAndInvariantTest` | `:core:calculation-engine` | 8 | 0 | 0 | Paul Lutus propane tank (`< 1e-10`), `ASME_FD` / `DIN_28011` / `DIN_28013` heads (`< 1e-11`), all 10 families monotonicity/bounds/Brent inverse round-trip (`< 1e-7`), 50% symmetry, `0°..90°` inclination conservation, outer-minus-inner wall volume, dead-bottom separation, calibration strapping & wording gate |
| `ReportingExportTest` | `:core:reporting-model` | 3 | 0 | 0 | 9-sheet OOXML `.xlsx` ZIP/XML validity, RFC 4180 CSV + `.meta.json`, `ArabicBidiShaper` contextual ligatures & LTR number preservation |
| `RepositoryPersistencePackageAndPdfTest` | `:data:repositories` | 4 | 0 | 0 | Room SQLite CRUD + immutable snapshots, `MIGRATION_1_2` on real v1 SQLite DB, `.gtcproj` round-trip + UUID collision `IMPORT_AS_COPY` + path-traversal & SHA-256 tamper rejection, legacy 32-field `|` importer, EN + AR multi-page vector PDF generation |
| `GamalAppComposeWorkflowTest` | `:app` | 8 | 0 | 0 | Merged `AndroidManifest` zero network/storage permissions, `OnboardingScreen` interactive wave demo + EN LTR -> AR RTL switch, Neo-Glass SCADA UX navigation (`Dashboard` -> `GamalFloatingNavigationDock` -> `CalculationWorkspace` -> `01..09` pipeline ribbon -> `Light/Dark/Field` theme cycling -> Arabic RTL), Universal `Quick Engineering Command` palette search & jump, inline `evaluateSimpleMathExpression` CalcPad arithmetic & Arabic-Indic digits (`٢.٥ + ١.٥`), Neo-Glass Studio interactive widgets (`Dual | Side | Sec` 2D CAD projection switcher, `Grid/List` Tank Library toggle, `V(h) + dV/dh` dual-curve overlay), 59-icon Unified `Lucide-24 × Phosphor-Duotone` `24×24` optical grid & RTL `autoMirror` invariants + `0.sp` Arabic typography tracking + `HeadProfileVisualTile` & `50 m³` preset interaction, and full 18-screen rendering sweep across both English LTR and Arabic RTL with zero layout crashes |
| **TOTAL** | **All Modules** | **29** | **0** | **0** | **100% Pass Rate** |

---

## 2. Independent External Tool Verification

1. **Spreadsheet Inspection (`python3-openpyxl`):** Loaded generated 9-sheet `.xlsx` workbook, confirmed sheet names (`Summary`, `Geometry & Dimensions`, `Orientation & Sensor`, `Materials & Contents`, `Capacity Table`, `Chart Data`, `Calibration Data`, `Warnings & Assumptions`, `Metadata`), verified numeric `Summary!B6 = 39810.2621063`, formula `Summary!B9 = '=MAX(0,B6-B8)'`, `freeze_panes = 'A2'`, and `auto_filter = 'A1:J26'`.
2. **PDF Inspection (`pdfinfo`, `pdftotext`, `pdftoppm`):** Verified valid PDF 1.6 structure (`A4 595 x 842 pts`), extracted text streams in both English and Arabic, rendered `page_ar-1.png` at 150 DPI, and visually inspected connected RTL Arabic glyphs, LTR numeric/unit formatting, vector 2D tank fill diagram, and Level-vs-Volume chart.
3. **APK Binary & Permission Inspection (`aapt2 dump badging/permissions`):**
   - `app-debug.apk` (`22 MB`): `package='com.gamaltankcalc.android'`, `versionCode='40000'`, `versionName='4.0.0-debug'`, `minSdkVersion:'26'`, `targetSdkVersion:'36'`, `application-label-ar:'جمال لحساب الخزانات'`, adaptive + monochrome vector launcher icons, zero system/network/storage permissions.
   - `app-release-unsigned.apk` (`8.7 MB`): R8-minified, resource-shrunk APK, `versionName='4.0.0'`, zero system/network/storage permissions.

---

## 3. Disclosed Sandbox Environment Limitation

Hardware virtualization (`/dev/kvm`) is not exposed inside the container build environment, so live Android Emulator (`connectedDebugAndroidTest`) GPU frame capture could not be executed. Headless Android framework, SQLite, PDFBox, and all 18 Jetpack Compose UI screens (across both English LTR and Arabic RTL) were verified via Robolectric 4.14.1 (API 34 shadow runtime) and `aapt2` binary inspection. Physical device smoke verification is recommended before production signing.
