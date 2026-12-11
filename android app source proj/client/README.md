# GamalTankCalc V4 (`v4.0.0`)

**Bilingual (Arabic RTL / English LTR) Offline Android Engineering Workstation for Storage-Tank Geometry, Liquid-Volume Analysis, Capacity Strapping Tables, 2D/3D Technical Visualization, and Bounded Field-Calibration Observation Records.**

- **Package Namespace:** `com.gamaltankcalc.android`
- **Version:** `4.0.0` (`versionCode = 40000`)
- **Engine Version:** `gamaltankcalc-engine-4.0.0`
- **Android SDK:** `minSdk = 26` (Android 8.0), `targetSdk = 36` (Android 16), `compileSdk = 36`
- **License:** GNU General Public License v2.0 or later (`GPL-2.0-or-later`)
- **Upstream Attribution:** Inspired by `TankCalc` and `TankCalcAndroid` by **Paul Lutus** (`https://arachnoid.com/android/TankCalcAndroid/index.html`). GamalTankCalc V4 is an independent, clean-sheet Kotlin engineering architecture and is not endorsed by Paul Lutus.

---

## Key Capabilities

1. **Isolated Pure-Kotlin Engineering Engine (`:core:units`, `:core:geometry-model`, `:core:validation`, `:core:calculation-engine`)**
   - Canonical SI (`m`, `m²`, `m³`, `kg`, `rad`, `K`) internal solver pipeline (`Input -> Parse/Normalize -> Validate -> Canonical Geometry -> Transform -> Solver -> Sanity Checks -> Immutable Snapshot -> Outputs`).
   - Explicit distinction between US Liquid Gallons (`231 in³ = 3.785411784 L`), Imperial Gallons (`4.54609 L`), Petroleum Barrels (`42 US gal`), Liters, `m³`, `ft³`, and `in³`.
   - Closed-form equations where exact + adaptive 15-point Gauss–Kronrod (`G7–K15`) numerical quadrature with explicit error estimation + safeguarded Brent–Dekker inverse solver (`Level <-> Volume`).
   - Outer-minus-inner shell displacement for true wall volume and empty shell mass (never universal `internal_area * thickness`).
2. **10 Validated Geometry Families (P0 + P1 + Cone-Bottom Hopper)**
   - Horizontal Flat-End Cylinder (`HORIZONTAL_CYLINDER_FLAT`)
   - Horizontal Cylinder with Independent Left/Right Shaped Heads (`HORIZONTAL_CYLINDER_SHAPED_CAPS`: 2:1 Ellipsoidal, General Ellipsoidal, Hemispherical, Spherical-Dish Segment, Conical, Flat)
   - Horizontal Cylinder with Torispherical / Dished Heads (`HORIZONTAL_CYLINDER_TORISPHERICAL`: `ASME F&D`, `DIN 28011 Klöpper`, `DIN 28013 Korbbogen`, or custom $R_c, r_k, L_{sf}$)
   - Horizontal Capsule Tank (`CAPSULE_TANK`)
   - Vertical Flat-Bottom Cylinder (`VERTICAL_CYLINDER_FLAT`)
   - Vertical Cylinder with Shaped Bottom/Top Heads (`VERTICAL_CYLINDER_SHAPED_HEADS`)
   - Vertical Cone-Bottom Hopper Cylinder (`VERTICAL_CONE_BOTTOM_CYLINDER`)
   - Spherical Storage Tank (`SPHERICAL_TANK`)
   - Rectangular / Square Prism Tank (`RECTANGULAR_PRISM_TANK`)
   - Horizontal Oval (`Elliptical` & `Stadium / Obround`) Tank (`OVAL_TANK`)
   - *Planned 4.x families (`Stepped`, `MultiCompartment`, `CustomAxisymmetric`, `IrregularSurvey`) are visibly marked `PLANNED_FOR_LATER_4X` and safely blocked (`UNSUPPORTED_CONFIGURATION`).*
3. **Neo-Glass Precision Studio SCADA & CAD Material 3 UI (18 Screens, Bilingual Arabic RTL / English LTR)**
   - **Neo-Glass Design System (`:core:design-system`):** Three semantic studio palettes (`Light Titanium`, `Dark Obsidian SCADA`, and `Tactical Sunlight Field` with automatic `WindowCompat` bar synchronization), **45 custom stroked vector icons** (`GamalIcons`), upgraded adaptive + Android 13+ monochrome pressure-vessel launcher icons, inline **Precision Engineering CalcPad (`⌗`)** arithmetic evaluator (`evaluateSimpleMathExpression` supporting `+ - * / ()` and Arabic-Indic digits), **dual-wave sinusoidal liquid gauges** (`CircularTankFillGauge` & `ScadaVerticalSightGlass`), **Dual-Projection 2D CAD Blueprint** (`Dual | Side | Cross-Section` `Engineering2DDiagramCanvas`), **Dual-Curve `V(h) + dV/dh` Strapping Studio** (`EngineeringCapacityCurveCanvas`), **`SpiritLevelClinometerGauge`**, **`CalibrationShellCourseStackCanvas`**, and **`ReportPageMiniaturePreview`**.
   - **Elevated 18-Screen Field & Studio UX (`:app`):** `GamalAppShell` with frosted **`GamalFloatingNavigationDock`**, Neo-Glass `TopAppBar` live fill-ring vessel switcher & unified action capsule, Universal Quick Command Palette, and auto-centering `01..09` pipeline ribbon; interactive onboarding liquid-wave demo; Dashboard live `Quick Level Scrubber` + Studio Launchpad; Tank Library 2-column Bento Grid / List toggle; Thermal Density `ρ(T)` calculator in Fluid Setup; OpenGL ES 2.0 3D Studio with **`Orbit 360°` turntable auto-orbit**; Leibniz sensitivity rate (`dV/dh = A_free` in `L/mm`) + operating zone telemetry in Calculation Workspace; tap-to-jump strapping rows; visual strapping course tower in Calibration; and live A4 report preview in Report Builder.
4. **Offline Persistence, `.gtcproj` Packaging & Genuine Multi-Format Reports**
   - Room SQLite (`v2`, exported schema + `MIGRATION_1_2`) with immutable calculation snapshots + DataStore preferences.
   - Versioned `.gtcproj` ZIP archive export/import with path-traversal, zip-bomb, schema-version, SHA-256 tamper, and UUID collision modes + Legacy TankCalc 32-field `|`-delimited importer.
   - Offline **Vector A4 PDF** (`PDFBox-Android` + embedded `DejaVuSans.ttf` + `ArabicBidiShaper`), **9-Sheet Streaming OOXML `.xlsx`**, and **RFC 4180 UTF-8 `.csv` + `.meta.json`**, shared via `FileProvider`.
   - **Zero system/network/storage/wake permissions** in built APKs (`aapt2 dump permissions`).

---

## Building & Testing Locally

Prerequisites: **JDK 17 or 21** and **Android SDK Platform 36** (`ANDROID_HOME` set or configured in `local.properties`).

```bash
# Run pure-JVM mathematical, validation, unit-system, and reporting tests
./gradlew :core:units:test :core:validation:test :core:calculation-engine:test :core:reporting-model:test

# Run Android Robolectric persistence, .gtcproj security, PDF/XLSX, and Compose UI tests
./gradlew :data:repositories:testDebugUnitTest :app:testDebugUnitTest

# Build installable Debug APK and R8-minified Unsigned Release APK
./gradlew :app:assembleDebug :app:assembleRelease
```

## Engineering Scope Notice

GamalTankCalc V4 performs rigid-body geometric tank volume, strapping-table, mass, and bounded field-observation calculations. Outputs are **engineering calculations** and do **not** constitute legal metrology certificates or custody-transfer calibration approvals without independent verification by an authorized metrology body. See `docs/calibration-boundaries.md`.
