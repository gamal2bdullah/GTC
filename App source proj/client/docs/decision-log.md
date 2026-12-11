# Engineering Decision Log — GamalTankCalc V4

Chronological record of material product, mathematical, architectural, and licensing decisions. No Master Plan requirement has been silently weakened.

---

## DEC-001 — Upstream License Verification & Combined Binary Licensing
- **Date:** 2026-11-21
- **Context:** Master Plan Gate A required inspecting the original upstream `TankCalcAndroid` source archive before freezing licensing.
- **Evidence:** Official `TankCalcAndroid_source.tar.bz2` headers state `either version 2 of the License, or (at your option) any later version` (`GPL-2.0-or-later`). Android Jetpack/Kotlin libraries use `Apache-2.0`.
- **Decision:** License GamalTankCalc V4 source as `GPL-2.0-or-later`, include verbatim GNU GPL v2 in `LICENSE`/`COPYING`, preserve full Paul Lutus attribution in `NOTICE.md`/`ACKNOWLEDGEMENTS.md`/in-app About screen, and note GPLv3 compatibility for binary distribution alongside Apache-2.0 AndroidX libraries under the upstream `(at your option) any later version` clause.

## DEC-002 — Clean-Sheet Kotlin Calculation Core vs Legacy `TankProcessor.java` Refactoring
- **Date:** 2026-11-21
- **Context:** Master Plan Section 2.4 asked to identify code that can be refactored vs replaced behind a stable calculation interface.
- **Evidence:** Inspection of `TankProcessor.java` uncovered six defects (swapped left/right parameters in `endCapFullSurfaceArea`, prolate spheroid surface area truncated to hemisphere, overloaded sphere-segment parameter `r`, fixed-step left-Riemann integration without error bounds, silent `NaN` fallback, and implicit US-only gallon / relative density assumptions).
- **Decision:** Re-implement 100% of the calculation engine cleanly in pure Kotlin (`:core:units`, `:core:geometry-model`, `:core:validation`, `:core:calculation-engine`) using typed SI quantities, unambiguous head profiles, closed-form analytical equations where exact, adaptive Gauss–Kronrod (G7–K15) quadrature for general/inclined assemblies, and safeguarded Brent–Dekker root-finding for inverse problems. Support legacy `|`-delimited tank descriptions via an explicit read-only import parser with preview.

## DEC-003 — Android SDK Baseline (`minSdk = 26`, `targetSdk = 36`, `compileSdk = 36`)
- **Date:** 2026-11-21
- **Context:** Master Plan Section 7.4 specified verifying Google Play's target SDK policy and evaluating `minSdk` 26 or 28.
- **Evidence:** Verified directly from `https://developer.android.com/google/play/requirements/target-sdk` on 2026-11-21: effective 31 August 2026, all new apps and updates submitted to Google Play must target **Android 16 (API level 36)** or higher.
- **Decision:** Set `compileSdk = 36`, `targetSdk = 36`, and `minSdk = 26` (Android 8.0 Oreo, supporting `java.time`, adaptive launcher icons, Android Keystore AES-GCM, Storage Access Framework improvements, and Compose/Room/WorkManager baselines across >97% of active Android devices).

## DEC-004 — Application ID (`com.gamaltankcalc.android`)
- **Date:** 2026-11-21
- **Context:** Select a clean namespace distinct from `com.arachnoid.tankcalcandroid`.
- **Decision:** Adopt `com.gamaltankcalc.android` with side-by-side installation (never overwriting `com.arachnoid.tankcalcandroid`) and provide `.gtcproj` + legacy TankCalc pipe-delimited import workflows.

## DEC-005 — 3D Visualization Engine Selection (Native OpenGL ES 2.0 + Compose 2D Engineering Fallback)
- **Date:** 2026-11-21
- **Context:** Master Plan Section 7.1 & Prompt Section 5.1 recommended evaluating Filament or a similarly suitable Android 3D renderer without forcing incompatible binary dependencies.
- **Evidence:** Filament requires ~20 MB of ABI-specific native `.so` libraries and host-compiled `.filamat` binary shaders tightly coupled to exact minor versions, and fails on devices/containers lacking Vulkan/GLES3 features. Android's framework `GLSurfaceView` + `GLES20` is universally present on API 26–36 with zero native `.so` bloat, supports custom GLSL lighting, translucent shell + clipped liquid body + cutaway plane + sensor vector + XYZ triad, and pairs cleanly with a pure-Kotlin `ParametricTankMeshGenerator` testable in JUnit and a Compose Canvas 2D engineering projection fallback.
- **Decision:** Use pure-Kotlin `ParametricTankMeshGenerator` feeding an interactive `GLES20` `GLSurfaceView` renderer (`Tank3DViewport`) with automatic and manual fallback to `Tank2DEngineeringDiagram`. Neither renderer computes engineering volumes; both consume the validated canonical `TankAssembly` and `CalculationSnapshot`.

## DEC-006 — Streaming ECMA-376 OOXML `.xlsx` Writer & Vector Android PDF Generator
- **Date:** 2026-11-21
- **Context:** Master Plan Section 10 & Section 16 warned against Apache POI memory exhaustion on mobile devices while strictly requiring genuine `.xlsx` workbooks (never renamed CSV) and crisp offline Arabic/English PDFs.
- **Decision:**
  1. Implement a zero-dependency streaming ECMA-376 SpreadsheetML `.xlsx` writer (`StreamingXlsxWorkbookWriter`) writing directly to `ZipOutputStream` with 9 structured worksheets, numeric cells (`t="n"`), formulas, frozen header panes, auto-filters, column widths, and print areas — verified in automated tests AND via independent Python `openpyxl` parsing.
  2. Implement multi-page vector A4 PDF generation (`VectorPdfReportGenerator`) using `com.tom-roush:pdfbox-android:2.0.27.0` with embedded `DejaVuSans.ttf` (`PDType0Font` covering 5,452 Latin, engineering superscript, and Arabic presentation-form glyphs), `ArabicBidiShaper` contextual shaping & BiDi run ordering, dynamic cell-width font scaling, vector 2D tank fill diagram, and vector Level-vs-Volume curve — verified in automated tests AND via external `pdfinfo`, `pdftotext`, and `pdftoppm` PNG visual inspection.

## DEC-007 — Geometry & Calibration Scope Discipline for V4.0.0
- **Date:** 2026-11-21
- **Context:** Enforce strict truth-in-engineering classification (`IMPLEMENTED_AND_VALIDATED` vs `PLANNED_FOR_LATER_4X` / `UNSUPPORTED`).
- **Decision:**
  - Ship and fully validate **all P0 geometries** (Horizontal Flat-End Cylinder, Horizontal Cylinder with Independent Ellipsoidal / Hemispherical / Spherical-Segment / Conical / Flat End Caps, Vertical Cylinder with Flat & Shaped Bottom/Top Heads, across Horizontal, Vertical, and Inclined orientations) **plus all five P1 geometries** (Torispherical/Dished-Head Cylinders with Crown/Knuckle/Straight-Flange parameters, Rectangular/Square Prism Tanks, Spherical Tanks, Capsule Tanks, and Oval Elliptical/Stadium Cross-Section Tanks) **plus Vertical Cone-Bottom Hopper Cylinder**.
  - Explicitly classify remaining P2/P3 geometries (`SteppedDiameterTank`, `MultiCompartmentSharedShell`, `CustomAxisymmetricProfile`, `IrregularSurveyGeometry`) as `PLANNED_FOR_LATER_4X` / `UNSUPPORTED` in the Geometry Catalogue and return `CalculationStatus.UNSUPPORTED_CONFIGURATION` if invoked programmatically.
  - Implement a bounded **Field Strapping & Survey Observation Record (`CalibrationJob`)** workflow capturing shell courses, instrument IDs/calibration dates, operator/organization, reference temperature, thermal shell expansion factor (documented linear thermal model), and unsigned review blocks, while keeping unverified optical/EOR/custody-transfer standards (`API 2.2B/C/D`, `API 12.1.1`) explicitly unavailable and prohibiting certification claims in all UI and report outputs.

## DEC-008 — Removal of Transitive `WorkManager` Permissions & Inline Vector Icons (`GamalIcons`)
- **Date:** 2026-11-21
- **Context:** Initial `aapt2 dump permissions` inspection of `app-debug.apk` revealed that including `androidx.work:work-runtime-ktx` injected four merged Android manifest permissions (`WAKE_LOCK`, `ACCESS_NETWORK_STATE`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`), and `androidx.compose.material:material-icons-extended` added >10,000 icon classes causing R8 heap pressure.
- **Decision:** Remove unused `androidx.work:work-runtime-ktx` (all local PDF/XLSX/CSV/`.gtcproj` exports complete deterministically within coroutine scopes in <200 ms) and replace `material-icons-extended` with lightweight inline vector icons (`GamalIcons.kt`). Re-verified via `aapt2 dump permissions` on both `app-debug.apk` and `app-release-unsigned.apk`: **zero system/network/storage/wake permissions remain**, and the R8-minified release APK shrank to **8.6 MB**.

