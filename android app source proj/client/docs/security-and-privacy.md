# Security, Privacy & Offline Data Architecture — GamalTankCalc V4

## 1. Zero-Telemetry, Zero-Network Privacy Guarantee

- **Zero Network Access:** `GamalTankCalc V4` declares **no** `android.permission.INTERNET` or `android.permission.ACCESS_NETWORK_STATE` permission. Verified directly via `aapt2 dump permissions` on both `app-debug.apk` and `app-release-unsigned.apk`.
- **Zero Ad / Analytics / Crash-Reporting SDKs:** No Google Mobile Services, Firebase, Crashlytics, AdMob, or third-party tracking libraries are included in `gradle/libs.versions.toml`.
- **Local-Only Engineering Data:** All projects, tank specifications, revision histories, immutable calculation snapshots, calibration observation jobs, and preferences remain inside app-private storage (`context.getDatabasePath("gamal_tankcalc_v4.db")` and Jetpack `DataStore`) until explicitly exported by the user.

## 2. Scoped File Sharing & Backup Controls

- **FileProvider Sharing:** Exported `.pdf`, `.xlsx`, `.csv`, `.meta.json`, and `.gtcproj` files are written inside app-private subdirectories (`cacheDir/exports`, `filesDir/exports`, `filesDir/packages`) exposed strictly via temporary `FLAG_GRANT_READ_URI_PERMISSION` intents through `res/xml/file_paths.xml`.
- **Backup Configuration:** `android:allowBackup="false"` is configured in `AndroidManifest.xml` so sensitive industrial facility/site tank inventories are not silently uploaded to unencrypted third-party cloud backups without explicit `.gtcproj` user export.

## 3. Archive & Parser Defenses

- **`.gtcproj` ZIP Defenses (`GtcProjectPackageManager.kt`):**
  - Rejects `..`, leading `/`, `\`, and unknown filenames prior to stream reading.
  - Enforces `MAX_ENTRIES = 64` and `MAX_TOTAL_UNCOMPRESSED_BYTES = 32 MiB` via bounded chunk reading (never trusting spoofed ZIP header `entry.size`).
  - Verifies SHA-256 digests (`manifest.json -> sha256Digests`) prior to deserialization.
- **Legacy Pipe Importer (`LegacyTankCalcImporter.kt`):**
  - Bounds input length, rejects `NaN`/`Infinity` tokens, maps `SPHEREMODE` ambiguity transparently with explicit review warnings, and runs `TankGeometryValidator` before persistence.
