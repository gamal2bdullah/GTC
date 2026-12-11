# Release Readiness Checklist — GamalTankCalc V4 (`v4.0.0`)

| Gate | Criterion | Status | Evidence |
|---|---|---|---|
| **Gate A — Licensing** | Exact upstream license verified from source (`GPL-2.0-or-later`); `LICENSE`, `COPYING`, `NOTICE.md`, `ACKNOWLEDGEMENTS.md`, `THIRD_PARTY_NOTICES.md` present | **PASS** | `docs/licensing-review.md` |
| **Gate B — Scope Honesty** | All 10 shipped geometries mathematically validated; 4 planned 4.x geometries explicitly marked `PLANNED_FOR_LATER_4X` and blocked (`UNSUPPORTED_CONFIGURATION`) | **PASS** | `docs/geometry-catalog.md`, `TankGeometryValidatorTest` |
| **Gate C — Math Verification** | Analytical benchmarks, Gauss–Kronrod quadrature, Brent inverse round-trip, outer-minus-inner wall volume, inclination conservation all green | **PASS** | `docs/validation-report.md` |
| **Gate D — Bilingual EN/AR RTL** | Complete EN & AR strings, instant RTL `LayoutDirection` toggle, Arabic-Indic digit parsing, shaped RTL Arabic PDF exports | **PASS** | `GamalAppComposeWorkflowTest`, `docs/ux-localization.md` |
| **Gate E — Persistence & `.gtcproj`** | Room v2 schema exported, `@Upsert` FK safety, immutable calculation snapshots, `MIGRATION_1_2` tested, `.gtcproj` security & collision modes verified | **PASS** | `RepositoryPersistencePackageAndPdfTest` |
| **Gate F — Genuine Exports** | Multi-page vector PDF (`PDFBox-Android` + `DejaVuSans.ttf`), 9-sheet OOXML `.xlsx` (`openpyxl` verified), RFC 4180 CSV + `.meta.json` | **PASS** | `ReportingExportTest`, `docs/export-formats.md` |
| **Gate G — Security & Privacy** | Zero internet, network-state, storage, wake-lock, or ad/telemetry permissions in built APKs | **PASS** | `aapt2 dump permissions` on debug & release APKs |
| **Gate H — Packaging & Handoff** | Clean `source-project.zip`, `GamalTankCalc-v4.0.0-debug.apk`, `GamalTankCalc-v4.0.0-release-unsigned.apk`, `docs/`, `checksums.sha256` | **PASS** | `GamalTankCalc_V4_Delivery/checksums.sha256` |
| **Owner Step — Production Signing** | Sign `GamalTankCalc-v4.0.0-release-unsigned.apk` (or build `:app:bundleRelease`) with owner's private production upload keystore & run physical device smoke check | **REQUIRED BEFORE PLAY STORE PUBLISH** | `docs/build-and-signing.md` |
