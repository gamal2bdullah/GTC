# Licensing, Attribution & Third-Party Supply-Chain Review

**Review date:** 2026-11-21  
**Gate status:** **PASSED (Gate A Verified from Official Upstream Source)**

## 1. Authoritative Upstream License Verification

The official upstream source archive `TankCalcAndroid_source.tar.bz2` (SHA-256: `c86b20056d7b9baee8f07fff2df5fc02c0d5dbe34e10f6c299e1ba97803bb46c`) and `TankCalc_source.tar.gz` (SHA-256: `2c4079476087fb197951f5541b7e35be0a8322acde89cb556601901eb94e79ec`) published by **Paul Lutus** (`https://arachnoid.com/android/TankCalcAndroid/index.html`) were inspected directly.

Every license-bearing Java source file in `TankCalcAndroid_source` (`AndroidConstants.java`, `CartesianNumber.java`, `CartesianPoint.java`, `ImageGenerator.java`, `TableDataGenerator.java`, `TankCalcAndroidActivity.java`, `TankCalcAndroidApplication.java`, `TankImageView.java`, `TankProcessor.java`, `Transform3D.java`) carries the verbatim Free Software Foundation notice:

```text
Copyright (C) 2009, 2012, 2014, 2017 by Paul Lutus
lutusp@arachnoid.com

This program is free software; you can redistribute it and/or modify
it under the terms of the GNU General Public License as published by
the Free Software Foundation; either version 2 of the License, or
(at your option) any later version.
```

### Verified Upstream License Identifier
- **Exact SPDX Expression:** `GPL-2.0-or-later` (GNU General Public License v2.0 or, at your option, any later version).
- **Additional upstream conditions:** None. No proprietary clauses, CLA restrictions, or incompatible binary blobs exist in `TankCalcAndroid_source.tar.bz2`. (Note: `TankCalc_source.tar.gz` contains NetBeans IDE-generated `nbproject/jnlp-impl.xml` under `CDDL-1.0 OR GPL-2.0-only WITH Classpath-exception-2.0`; no NetBeans files or desktop Swing code are used in GamalTankCalc V4.)
- **Upstream archive note:** Upstream `TankCalcAndroid_source.tar.bz2` did not bundle a root `LICENSE`/`COPYING` text file. GamalTankCalc V4 remedies this by including the verbatim FSF GNU General Public License Version 2 text in both `LICENSE` and `COPYING`.

## 2. GamalTankCalc V4 License & Attribution Compliance

1. **Project License:** GamalTankCalc V4 is licensed under **GNU General Public License v2.0 or later (`GPL-2.0-or-later`)**, preserving full downstream freedom and exact compatibility with Paul Lutus's upstream grant.
2. **Preserved Attribution:**
   - Top-level `LICENSE`, `COPYING`, `NOTICE.md`, `ACKNOWLEDGEMENTS.md`, and `THIRD_PARTY_NOTICES.md` credit Paul Lutus (`https://arachnoid.com/android/TankCalcAndroid/index.html`) as the author of the original `TankCalc` and `TankCalcAndroid` applications that inspired GamalTankCalc V4, while clearly stating that V4 is an independent derivative engineering evolution and is not endorsed by Paul Lutus.
   - The in-app **Settings → Legal, GPL License & Attribution** screen renders the full attribution notice, exact `GPL-2.0-or-later` license summary, calculation-engine version (`gamaltankcalc-engine-4.0.0`), and instructions for obtaining the complete corresponding source package (`source-project.zip`).
3. **Corresponding Source:** Complete, buildable Android Studio / Gradle source code (`source-project.zip`) accompanies every built APK artifact in `GamalTankCalc_V4_Delivery/`.

## 3. Third-Party Dependency License Compatibility Matrix

All runtime dependencies in `gradle/libs.versions.toml` and bundled assets were verified for compatibility with `GPL-2.0-or-later`:

| Dependency / Asset | Version | SPDX / License | GPL-2.0-or-later Compatibility | Notes |
|---|---|---|---|---|
| `org.jetbrains.kotlin:*` (`stdlib`) | `2.0.21` | `Apache-2.0` | Compatible (via `or-later` → GPLv3 compatibility) | Official Kotlin runtime |
| `org.jetbrains.kotlinx:kotlinx-coroutines-*` | `1.9.0` | `Apache-2.0` | Compatible | Structured concurrency |
| `org.jetbrains.kotlinx:kotlinx-serialization-json` | `1.7.3` | `Apache-2.0` | Compatible | `.gtcproj` & snapshot JSON |
| `androidx.compose.*` (BOM `2024.12.01`) | `1.7.6` / M3 `1.3.1` | `Apache-2.0` | Compatible | Jetpack Compose & Material 3 |
| `androidx.room:room-*` | `2.6.1` | `Apache-2.0` | Compatible | Local SQLite persistence |
| `androidx.datastore:datastore-preferences` | `1.1.1` | `Apache-2.0` | Compatible | App preferences |
| `androidx.navigation:navigation-compose` | `2.8.5` | `Apache-2.0` | Compatible | Navigation support |
| `androidx.appcompat:appcompat` | `1.7.0` | `Apache-2.0` | Compatible | Per-app locale APIs |
| `androidx.core:core-ktx` / `activity-compose` / `lifecycle-*` | `1.15.0` / `1.9.3` / `2.8.7` | `Apache-2.0` | Compatible | Android Jetpack core |
| `com.tom-roush:pdfbox-android` | `2.0.27.0` | `Apache-2.0` | Compatible | Offline vector A4 PDF generation |
| `DejaVuSans.ttf` (`assets/fonts/`) | `2.37` | `Bitstream-Vera` | FSF GPL-compatible permissive font license | Embedded TrueType subset font covering Latin + Arabic presentation forms; verbatim license bundled in `DejaVuSans-LICENSE.txt` |
| `junit:junit` (test only) | `4.13.2` | `EPL-1.0` | Test-only (not distributed in APK) | Unit testing |
| `org.robolectric:robolectric` (test only) | `4.14.1` | `MIT` / `Apache-2.0` | Test-only (not distributed in APK) | Headless Android/Compose/Room testing |

> **GPLv2+ / Apache-2.0 Note:** Because upstream explicitly grants *"either version 2 of the License, or (at your option) any later version"* (`GPL-2.0-or-later`), combined binary distribution with `Apache-2.0` Jetpack/Kotlin/PDFBox libraries is fully compliant under GNU GPL v3 terms as explicitly authorized by Section 9 of GPLv2 (`any later version`). Both verbatim GPLv2 text and the explicit `or-later` notice are documented in `LICENSE` and `NOTICE.md`.

## 4. Standards Copyright & Intellectual Property Compliance

- **Zero copyrighted standards text copied:** No normative text, copyrighted tables, or protected figures from ISO (`7507-1`, `12917-1`), API (`MPMS Ch. 2.2A–2.2F`, `Ch. 12.1.1`), OIML (`R 71`), or NIST (`Handbook 44`) are reproduced in source code, strings, help pages, or generated reports.
- Standards identifiers are referenced strictly nominatively inside `docs/calibration-boundaries.md` and bounded field-survey metadata records.
