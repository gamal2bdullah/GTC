# System Architecture — GamalTankCalc V4

## 1. Product & Module Topology

- **Application ID:** `com.gamaltankcalc.android` (`versionName = "4.0.0"`, `versionCode = 40000`, `minSdk = 26`, `targetSdk = 36`, `compileSdk = 36`)
- **Engine Identifier:** `gamaltankcalc-engine-4.0.0`

```text
:app (Jetpack Compose UI, 18 Screens, MVVM StateFlow, Bilingual EN/AR RTL, Adaptive Phone/Tablet Shell)
 ├── :core:design-system (Android Library — Industrial M3 Theme, High-Contrast Field Mode, GLES20 3D Viewport, 2D Diagrams, Charts)
 ├── :data:repositories  (Android Library — Workspace Repository, .gtcproj ZIP Security/Import/Export, Legacy Importer, Vector PDFBox Generator)
 │    ├── :core:database        (Android Library — Room SQLite v2 + MIGRATION_1_2, @Upsert FK Safety, DataStore Preferences)
 │    └── :core:reporting-model (Pure Kotlin JVM — Report Models, 9-Sheet Streaming OOXML .xlsx Writer, RFC 4180 CSV, ArabicBidiShaper)
 └── Pure Kotlin Domain Layer (Zero Android / Compose / Room / 3D / Network Dependencies):
      ├── :core:calculation-engine (TankCalculationEngine, Adaptive Gauss–Kronrod G7–K15, Safeguarded Brent Solver, CalibrationSupportEvaluator)
      ├── :core:validation         (TankGeometryValidator — Bilingual Physical, Geometric, Head, Wall, Sensor & Scope Gates)
      ├── :core:geometry-model     (GeometryFamily Catalogue, CanonicalTankAssembly, Outer/Inner Shell Builders, Parametric Mesh Generator)
      ├── :core:units              (Typed SI Quantities: Length, Area, Volume, Mass, Density, Angle, Temperature + Exact NIST Conversions)
      └── :core:common             (CalculationStatus, FeatureMaturityStatus, BilingualText, EngineeringNumberParser, Sha256Hasher)
```

## 2. Deterministic Calculation Pipeline

Every forward (`Level -> Volume`), percentage (`Fill% -> Volume`), inverse (`Volume -> Level`), strapping-table, and report workflow executes through one immutable pipeline:

`User Input -> Parse (EN/AR Digits) & Normalize to SI -> TankGeometryValidator -> CanonicalTankAssembly (Inner & Outer) -> 3D Inclination/Datum Transform -> Closed-Form / Adaptive G7–K15 Solver -> Monotonicity & Bound Sanity Checks -> Immutable CalculationSnapshot -> Presentation Unit Conversion & Exports`

## 3. Non-Negotiable Architectural Invariants

1. **Pure JVM Domain Isolation:** Modules `:core:common` through `:core:reporting-model` apply `kotlin("jvm")` only; they cannot import Android framework, Room, or OpenGL classes.
2. **Immutable Calculation History:** `CalculationSnapshotDao` permits `INSERT` and `SELECT` only; historical snapshots store full serialized `TankSpecification`, `engineVersion`, and `CalculationResult` so results remain reproducible across app upgrades and unit changes.
3. **Zero Mesh Authority:** `Tank3DViewport` and `Tank2DEngineeringDiagram` are downstream consumers of `CanonicalTankAssembly`; triangle meshes are never integrated for volume.
4. **Zero System Permissions:** Built APKs request zero network, storage, wake-lock, or background-service permissions.
