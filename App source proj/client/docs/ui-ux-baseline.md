# GamalTankCalc V4 → V4.1 UI/UX Baseline Report (`v4.0.0-ui-baseline`)

**Recorded Date:** 2026-11-21 (Asia/Aden)  
**Project Root:** `/home/user/GamalTankCalc`  
**Baseline Git Commit:** `d4d73b8` (tagged `v4.0.0-ui-baseline`)  
**Working Branch:** `feature/v4.1-ui-ux-refinement`  
**Governing Specification:** `GamalTankCalc_V4_UI_UX_Deep_Audit_and_Enhancement_Roadmap.md`

---

## 1. Verified Source Baseline Metadata

| Property | Verified Baseline Value | Source File |
|---|---|---|
| Product Name | `GamalTankCalc` | `core/common/.../CoreCommon.kt` |
| Version Name / Code | `4.0.0` (`versionCode = 40000`) | `app/build.gradle.kts` |
| Application ID / Namespace | `com.gamaltankcalc.android` | `app/build.gradle.kts` |
| Engine Version | `4.0.0-gtc-core` (`2026.11.21-r1`) | `CoreCommon.kt` |
| Minimum / Target / Compile SDK | `minSdk = 26`, `targetSdk = 36`, `compileSdk = 36` | `app/build.gradle.kts` |
| Language & Toolchain | Kotlin `2.0.21`, Java `17` target, OpenJDK `21.0.13.1`, Gradle `8.11.1`, AGP `8.7.3` | `gradle/libs.versions.toml` |
| UI Stack | Jetpack Compose BOM `2024.12.01`, Material 3 | `gradle/libs.versions.toml` |
| Persistence | Room SQLite `2.6.1` (schema v2) + DataStore Preferences `1.1.1` | `gradle/libs.versions.toml` |
| License | `GPL-2.0-or-later` (with Paul Lutus upstream conceptual attribution) | `LICENSE`, `NOTICE.md`, `THIRD_PARTY_NOTICES.md` |
| Permissions | Zero runtime/network/storage permissions (offline-first SAF + app-private storage) | `AndroidManifest.xml`, `aapt2` verified |

## 2. Module Topology (10 Modules)

1. `:core:common` — Bilingual strings, status enums, formatting/parsing (`NumberFormatters`), SHA-256 hasher.
2. `:core:units` — Canonical SI physical quantities (`Length`, `Area`, `Volume`, `Mass`, `Density`, `Temperature`, `Angle`).
3. `:core:geometry-model` — 14 geometry families (10 operational + 4 planned 4.x), 2D/3D mesh & diagram generators.
4. `:core:validation` — Domain constraints (`TankGeometryValidator`), inclination bounds (`[-89.5°, +89.5°]`, `±85°` rectangular), head constraints.
5. `:core:calculation-engine` — Adaptive Gauss–Kronrod `G7–K15` + safeguarded Brent solver + calibration strapping evaluator.
6. `:core:reporting-model` — 9-sheet OOXML `.xlsx`, RFC-4180 CSV + `.meta.json`, `ArabicBidiShaper`.
7. `:core:database` — Room SQLite v2 (`ProjectEntity`, `TankEntity`, `TankRevisionEntity`, `CalculationSnapshotEntity`, `CalibrationJobEntity`, `ExportedReportEntity`) + `UserPreferencesStore`.
8. `:core:design-system` — `GamalTheme.kt`, `GamalIcons.kt` (59 vectors), `EngineeringComponents.kt`, `Tank3DViewport.kt`.
9. `:data:repositories` — `GamalWorkspaceRepository`, `.gtcproj` SHA-256 package I/O, legacy 32-field importer, vector PDF generator.
10. `:app` — `MainActivity.kt`, `GamalMainViewModel.kt`, 18 screens across 3 screen files, Robolectric + Compose UI tests.

## 3. Identified Baseline UX & Architectural Gaps (Traceable to Roadmap)

- **P0-01 / P0-03 (Calculation Pipeline & Stale State):** `updateWorkingTank()` and `updateCalculationInputs()` both launch uncancelled coroutines into `recalculateCurrentWorkingTank(false)` without monotonic request generation IDs, debounce separation, or explicit `Draft / Calculating / Stale / Ready` tracking.
- **P0-02 (Tank Setup Wizard):** `TankSetupWizardScreen` renders all 3 step cards simultaneously inside a single `LazyColumn` rather than isolating steps 1/3, 2/3, and 3/3 with per-stage validation and `Expert Setup` bypass.
- **P0-04 (App Shell, 6-Tab Crowding & 8-Tank Picker Limit):** Phone dock has 6 items (`Dashboard`, `Projects`, `Tanks`, `Calculate`, `Reports`, `Settings`); `TopAppBar` packs 5 action icons into a single pill; `01..09` workflow ribbon shows on non-editing screens; Quick Tank Switcher `AlertDialog` truncates at `.take(8)` without full-library search/filter.
- **P0-05 (Canvas & 3D Semantic Alternatives):** Custom Canvas instruments and `Tank3DViewport` lack structured accessible text summaries (`AccessibleChartSummary` / `ModelFallbackPanel`).
- **P0-06 (Inclination Range & Arabic Geometry Search):** Slider uses `-45°..+45°` while text field accepts `-89.5°..+89.5°` (and rectangular tanks cap at `±85°`) without UI explanation; `GeometrySelectionScreen` omits `entry.summary.ar` and Arabic aliases in search filtering.
- **P1/P2 Gaps:** Fixed `720.dp` breakpoint instead of Compact/Medium/Expanded window classes; unlocalized English headers in `CapacityTableAndGraphScreen`; 3 cramped horizontal text fields per course in `CalibrationJobScreen`; `ReportPageMiniaturePreview` naming ambiguity; history diff restricted to latest 2 items; oversized monolithic screen/design-system files; missing `Reduce Motion` and `Field Day` high-contrast daylight option.

## 4. Environment & Visual Capture Disclosure

- **Gradle + JVM + Robolectric + Compose UI Tests:** Fully operational (`29/29` passing at baseline in `5m 05s`).
- **Hardware Emulator / Physical Device (`/dev/kvm`):** `/dev/kvm` is not present in this Linux container sandbox, so live Android Emulator GPU frame capture and physical outdoor sunlight display photometry cannot be executed here. Visual verification relies on source-level layout inspection, automated Compose semantic/bounds assertions across Compact/Medium/Expanded viewports, and PDF rasterization checks; physical hardware verification is explicitly marked pending.
