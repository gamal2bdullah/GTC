# Source & Asset Inventory — GamalTankCalc V4

**Audit date:** 2026-11-21  
**Audit phase:** Phase 0 (Mandatory Source, Environment, and License Gate)

## 1. Directly Supplied Owner Attachments

The following file was attached directly by the owner in `/home/user/uploads/`:

| Asset Name | Workspace Path | Size (Bytes) | SHA-256 Checksum | Encoding / Format | Access Status | Role |
|---|---|---:|---|---|---|---|
| `GamalTankCalc_V4_Development_Master_Plan.md` | `/home/user/uploads/GamalTankCalc_V4_Development_Master_Plan.md` | `60,679` | `cc3bb9107996afacf4d628f0854bc5c0362bce946f15109030258d0d06510972` | UTF-8 with BOM (`EF BB BF`), 914 lines Markdown | Read completely (lines 1–914) | Controlling product specification, engineering architecture, standards boundaries, and Definition of Done |

No legacy `.apk` or source archive was directly attached in `/home/user/uploads/`. Rather than guessing or claiming unverified inspection, the engineering team retrieved the official upstream author archives directly from Paul Lutus's canonical publication URLs cited in Section 21 of `GamalTankCalc_V4_Development_Master_Plan.md` and preserved read-only copies (`chmod 0444`) under `/home/user/upstream_audit/readonly/`.

## 2. Lawfully Retrieved Official Upstream Archives (Read-Only Preserved)

Retrieved on **2026-11-21** over HTTPS from `https://arachnoid.com`:

| Upstream Asset | Canonical URL | Local Read-Only Path | Size (Bytes) | SHA-256 Checksum | Role |
|---|---|---|---:|---|---|
| `TankCalcAndroid.apk` | `https://arachnoid.com/android/TankCalcAndroid/resources/TankCalcAndroid.apk` | `/home/user/upstream_audit/readonly/TankCalcAndroid.apk` | `1,933,380` | `9c79e79775bf612d91946d3b1cb30b90a97d818859719cad4d001493cb1d9b48` | Legacy binary release v3.1 (`versionCode=31`, `minSdk=16`, `targetSdk=29`, `compileSdk=29`) |
| `TankCalcAndroid_source.tar.bz2` | `https://arachnoid.com/android/TankCalcAndroid/resources/TankCalcAndroid_source.tar.bz2` | `/home/user/upstream_audit/readonly/TankCalcAndroid_source.tar.bz2` | `129,047` | `c86b20056d7b9baee8f07fff2df5fc02c0d5dbe34e10f6c299e1ba97803bb46c` | Official GPL-licensed Android Studio `src/` tree by Paul Lutus |
| `version.txt` | `https://arachnoid.com/android/TankCalcAndroid/resources/version.txt` | `/home/user/upstream_audit/readonly/version.txt` | `4` | `08423c1ee488176f64566989e4dddd157093b0294c16e0c906f1cbd23bacaa11` | Declares upstream version string `3.1` |
| `TankCalc_source.tar.gz` | `https://arachnoid.com/TankCalc/java/TankCalc_source.tar.gz` | `/home/user/upstream_audit/readonly/TankCalc_source.tar.gz` | `1,096,968` | `2c4079476087fb197951f5541b7e35be0a8322acde89cb556601901eb94e79ec` | Official GPL-licensed desktop Java TankCalc source archive sharing core math classes and pipe-delimited tank export logic |

## 3. Static Inspection of `TankCalcAndroid.apk` (`aapt2` & ZIP Manifest)

Verified via Android SDK Build-Tools 36.0.0 `aapt2 dump badging`:

- **Package ID:** `com.arachnoid.tankcalcandroid`
- **Version:** `versionName='3.1'`, `versionCode='31'`
- **SDK Levels:** `minSdkVersion='16'`, `targetSdkVersion='29'`, `compileSdkVersion='29'`
- **Declared Permissions:** `android.permission.WRITE_EXTERNAL_STORAGE` (plus implied `READ_EXTERNAL_STORAGE`)
- **Launchable Activity:** `com.arachnoid.tankcalcandroid.TankCalcAndroidActivity`
- **Embedded Help:** `assets/help.html` (`10,951` bytes; byte-for-byte identical to `TankCalcAndroid_source/main/assets/help.html`)
- **Bundled Runtime Metadata:** `META-INF/androidx.appcompat_appcompat.version`, `META-INF/com.google.android.material_material.version`

## 4. Upstream Source Map & Discrepancies Between Source, APK, and Help

### 4.1 Upstream Source Structure (`TankCalcAndroid_source.tar.bz2`)
Contains 23 Java classes in `com.arachnoid.tankcalcandroid`:
- **Domain / Math (`TankProcessor.java`, `TankProperties.java`, `TankCompResult.java`, `AreaResult.java`, `Constants.java`, `CartesianNumber.java`, `CartesianPoint.java`):** Numerical cross-section slicing, end-cap rules, unit scaling, sensor offsets.
- **3D Projection (`ImageGenerator.java`, `ImageArray.java`, `Transform3D.java`, `GPolygon.java`, `IColor.java`, `TankImageView.java`):** Software wireframe/polygon 3D projection onto an Android `Canvas`, including anaglyph red/cyan rendering.
- **Android UI & Persistence (`TankCalcAndroidActivity.java`, `TankCalcAndroidApplication.java`, `PlaceholderFragment.java`, `TableDataGenerator.java`, `MyWebView.java`, `AndroidConstants.java`):** 4-tab `ViewPager` (`Setup`, `Table`, `Model`, `Help`), HTML table rendering in `WebView`, email intent sharing, and Java `ObjectOutputStream` serialization of `TankProperties` (`serialVersionUID = -1906362301686945532L`).

### 4.2 Buildability of Unmodified Upstream Source
Unmodified `TankCalcAndroid_source.tar.bz2` **cannot** be built out-of-the-box for two verified reasons:
1. The archive contains only the module `src/` directory (`main/`, `test/`, `androidTest/`) and omits top-level `settings.gradle`, `build.gradle`, `app/build.gradle`, and Gradle Wrapper files.
2. Source files import deprecated pre-AndroidX `android.support.v7.app.AppCompatActivity` and `android.support.design.widget.TabLayout`, whereas `TankCalcAndroid.apk` v3.1 was compiled with AndroidX Jetifier (`META-INF/androidx.*`). Moreover, `ExampleUnitTest.java` declares mismatched package `com.arachnoid.lutusp.tankcalcandroid`.

### 4.3 Critical Mathematical & Engineering Defects Identified in Legacy `TankProcessor.java`
Direct source inspection revealed six material defects in legacy `TankCalcAndroid` 3.1 that forbid blind algorithm reuse and mandate GamalTankCalc V4's clean re-derivation:

1. **Asymmetric End-Cap Surface Area Swap Bug (`TankProcessor.java:228-235`):**
   `endCapFullSurfaceArea(boolean rightCap)` passes `(leftEndCapMode, g_R, g_rL, rightMajorSphereRadius)` when `rightCap == true`, and `(rightEndCapMode, g_R, g_rR, leftMajorSphereRadius)` when `rightCap == false`. Asymmetric spherical-segment or mixed end caps compute erroneous wetted/total surface areas.
2. **Prolate Ellipsoidal Head Surface Area Truncation (`TankProcessor.java:206-218`):**
   `endCapFullSurfaceAreaType` checks `if (r >= R) result = 2 * Math.PI * R * R;` — silently treating any prolate ellipsoidal head (`r > R`) as a hemisphere of radius `R` instead of evaluating the prolate spheroid surface formula.
3. **Silent Overload of Sphere-Segment Parameter `r` (`TankProcessor.java:93-104`):**
   In `SPHEREMODE`, if entered `r < R`, `r` is interpreted as axial cap depth; if `r >= R`, `r` is silently reinterpreted as major sphere crown radius `R_sphere`. At the boundary `r = R` or near `R`, users can unknowingly switch physical definitions.
4. **Fixed-Step Left-Riemann Quadrature (`TankProcessor.java:359-484`):**
   Uses non-adaptive left-endpoint rectangle summation (`n = 200` cylinder, `n = 400` end cap) with O(1/n) truncation bias and no error estimate.
5. **Silent `Double.NaN` Replacement (`TankCalcAndroidActivity.java:436-444`):**
   `computeLine` replaces `Double.NaN` solver outputs with `tankFullVolume()` or `maxHeight` without surfacing a non-convergence error.
6. **Implicit US-Only Gallon & Unlabelled Specific Gravity (`Constants.java:73-81`, `TankProperties.java:75-77`):**
   `"gallons"` hardcodes US liquid gallons (`6.41646195294³ ≈ 264.172052 gal/m³`) with no Imperial gallon or oil barrel distinction, and densities assume dimensionless specific gravity `(water=1)` rather than typed SI density units.

## 5. Reuse vs Clean Re-Implementation Decision

- **Reused legacy code:** **None (`0` lines copied).** All V4 Kotlin domain, validation, solver, persistence, UI, 3D, and reporting modules are cleanly authored in Kotlin for V4.
- **Preserved legacy concepts & compatibility:** Functional capabilities documented in `assets/help.html` (independent left/right end caps, horizontal/vertical/inclined orientations, sensor XYZ & axis modes, residual volume, wall thickness/density/content mass, forward & inverse tables, 3D inspection) plus a safe **Legacy Pipe-Delimited Tank Description Importer** compatible with `CopyPasteTankDescription.java` (`32`-field `|`-delimited text format), with explicit preview and migration warnings.
- **License posture:** Even with a ground-up Kotlin implementation, GamalTankCalc V4 honors the owner's directive as a GPL-compliant successor/derivative in spirit and specification by distributing under **GNU GPL v2.0 or later (`GPL-2.0-or-later`)** with full attribution to Paul Lutus.
