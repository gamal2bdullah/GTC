# Baseline Design Token & Component Inventory — `v4.0.0-ui-baseline`

## 1. Baseline Color Tokens (`GamalTheme.kt`)

| Role | Light Titanium (`LIGHT`) | Dark Obsidian (`DARK`) | Tactical Field (`FIELD_HIGH_CONTRAST`) | V4.1 Refinement Action |
|---|---|---|---|---|
| `background` | `#ECF2F8` | `#040912` | `#010306` | Calm to `#F3F6F9` / `#0A111B`; add `FIELD_DAY` (`#F4F7FA` surface + `#062B45` ink) alongside `FIELD_NIGHT` |
| `surface` | `#FFFFFF` | `#0D1829` | `#060D17` | Keep opaque `Z1` content surfaces; eliminate decorative glow around regular cards |
| `primary` | `#063B5E` | `#38BDF8` | `#00F2FF` | Harmonize Dark primary `#67C6F2` & verify WCAG 2.2 AA contrast across all modes |
| `secondary` | `#0E7490` | `#2DD4BF` | `#00FFB2` | Harmonize `#0B7285` / `#56C6C0` |
| `validatedBg / Fg` | `#DCFCE7` / `#14532D` | `#052E1E` / `#4ADE80` | `#002B16` / `#00FF87` | Pair every color badge with icon + explicit text label |
| `warningBg / Fg` | `#FEF3C7` / `#78350F` | `#362004` / `#FBBF24` | `#2B1F00` / `#FFD600` | Reserve Amber strictly for warnings/attention |
| `dangerBg / Fg` | `#FEE2E2` / `#7F1D1D` | `#3B0A11` / `#FB7185` | `#330008` / `#FF3355` | Reserve Red strictly for invalid/error/destructive states |

## 2. Baseline Spacing, Radii & Motion (`GamalStudioMetrics` & `GamalExpressiveMotion`)

- **Radii:** `OuterCardRadius = 24.dp`, `MediumCardRadius = 18.dp`, `InnerControlRadius = 12.dp`, `MicroBadgeRadius = 8.dp`.
  - *V4.1 Adjustment:* Make screen horizontal padding (`16.dp` Compact, `20.dp` Medium, `24.dp` Expanded) and card padding (`16.dp` Compact, `20.dp` Expanded) window-class responsive; enforce `48.dp × 48.dp` minimum interactive touch targets.
- **Typography:** `GamalTypography` (Latin) + `GamalArabicTypography` (`0.sp` letterSpacing, `+0.6..1.0sp` optical boost, `1.65x..1.74x` line-height) + `TabularValueTextStyle` (`FontFamily.Monospace`, `tnum`).
- **Motion:** `spatialSnappy`, `spatialGentle`, `criticalDamped`, `effectsSmooth` + `LocalEnableAmbientAnimations`.
  - *V4.1 Adjustment:* Wire user-controllable `reduceMotion` preference into `LocalReduceMotion` / `LocalEnableAmbientAnimations`, replace perpetual background bloom with calm neutral `Z0` surface, and ensure 3D `autoOrbit` defaults to `false`.

## 3. Baseline Component Audit (`:core:design-system`)

- **59 Vector Icons (`GamalIcons.kt`):** Unified `24×24` `2.0px` Lucide-Duotone vector set (`0` legacy `Icons.Default` usages). Preserved in V4.1 with documented RTL `autoMirror` semantics.
- **Specialized Engineering Widgets (`EngineeringComponents.kt` & `Tank3DViewport.kt`):**
  - `QuantityWithUnitField` + `EngineeringKeypadDialog` — Keep & refine inline error/draft handling + 48dp targets.
  - `Engineering2DDiagramCanvas`, `EngineeringCapacityCurveCanvas`, `CircularTankFillGauge`, `ScadaVerticalSightGlass`, `TankVolumePartitionBar`, `SpiritLevelClinometerGauge`, `CalibrationShellCourseStackCanvas`, `Tank3DOrFallbackViewport` — Keep & enrich with `AccessibleChartSummary` / `ModelFallbackPanel` semantic alternatives.
  - `ReportPageMiniaturePreview` — Rename to `ReportLayoutPreview` with explicit schematic label.
