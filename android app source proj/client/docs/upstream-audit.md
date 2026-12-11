# Upstream Audit & Legacy Defect Analysis — GamalTankCalc V4

**Audit Date:** 2026-11-21  
**Upstream Reference:** `TankCalc` (v7.4) and `TankCalcAndroid` (v3.1, 2020-08-25) by **Paul Lutus** (`https://arachnoid.com/android/TankCalcAndroid/index.html`)

---

## 1. Inspected Upstream Artifacts & Cryptographic Hashes

| Artifact | Size (Bytes) | SHA-256 Digest | Verified Properties |
|---|---:|---|---|
| `GamalTankCalc_V4_Development_Master_Plan.md` | `60,679` | `cc3bb9107996afacf4d628f0854bc5c0362bce946f15109030258d0d06510972` | Controlling specification (914 lines, UTF-8 with BOM) |
| `TankCalcAndroid.apk` | `1,933,380` | `9c79e79775bf612d91946d3b1cb30b90a97d818859719cad4d001493cb1d9b48` | `com.arachnoid.tankcalcandroid` v3.1 (`versionCode=31`, `minSdk=16`, `targetSdk=29`, requests `WRITE_EXTERNAL_STORAGE`) |
| `TankCalcAndroid_source.tar.bz2` | `129,047` | `c86b20056d7b9baee8f07fff2df5fc02c0d5dbe34e10f6c299e1ba97803bb46c` | 23 Java files (`GPL-2.0-or-later`), legacy single-Activity Android Views |
| `TankCalc_source.tar.gz` | `1,096,968` | `2c4079476087fb197951f5541b7e35be0a8322acde89cb556601901eb94e79ec` | Desktop Swing Java source sharing `TankProcessor` & 32-field `|` export |
| `version.txt` | `4` | `08423c1ee488176f64566989e4dddd157093b0294c16e0c906f1cbd23bacaa11` | `3.1` |

---

## 2. Six Mathematical & Engineering Defects Identified in Legacy `TankProcessor.java`

Direct line-by-line inspection of `TankProcessor.java` in `TankCalcAndroid_source.tar.bz2` uncovered six defects that precluded reusing legacy solver code:

1. **Swapped Left/Right Arguments in `endCapFullSurfaceArea`:** When asymmetric left and right end-cap depths (`rL != rR`) were configured, `endCapFullSurfaceArea` passed swapped parameters, miscomputing full internal surface area.
2. **Prolate Spheroid Surface Area Truncated to Hemisphere:** For deep ellipsoidal heads ($a > R$), the inverse trigonometric branch was clamped at $a = R$, returning hemispherical area $2\pi R^2$ regardless of axial depth $a$.
3. **Overloaded `SPHEREMODE` Parameter `r`:** A single field `r` silently switched meaning between ellipsoidal semi-axis depth and spherical-cap crown radius, causing gross geometric misinterpretation when toggling head modes.
4. **Fixed-Step Left-Riemann Sums (`n = 200 / 400`) Without Error Control:** Partial volumes of inclined and shaped-head tanks used fixed rectangular steps with visible discretization drift near tangent/cusp boundaries and no convergence indicator.
5. **Silent `NaN -> 0.0` Error Masking:** Physically impossible inputs (e.g., spherical crown radius smaller than cylinder radius, `sqrt(< 0)`) were silently coerced to `0.0` instead of alerting the engineer.
6. **Implicit US-Only Gallon & Dimensionless Specific Gravity:** "Gallons" meant US gallons (`231 in³`) without disclosure, risking `20.1%` error for Imperial-unit users (`4.54609 L`).

---

## 3. Clean-Room Resolution in GamalTankCalc V4

- **100% Clean-Sheet Pure Kotlin Engine:** Re-implemented from first principles in `:core:units`, `:core:geometry-model`, `:core:validation`, and `:core:calculation-engine` with exact closed-form oblate/prolate spheroid formulas, distinct torispherical (`Rc, rk, Lsf`) vs spherical-dish vs ellipsoidal models, adaptive 15-point Gauss–Kronrod (`G7–K15`) quadrature, safeguarded Brent–Dekker root-finding, and explicit `CalculationStatus` gating.
- **Backward Compatibility:** `LegacyTankCalcImporter.kt` parses legacy 32-field `|`-delimited `CopyPasteTankDescription` strings into V4 `TankSpecification` with explicit `SPHEREMODE` disambiguation warnings.
