# Architecture Decisions — GamalTankCalc V4

## 1. Product & Package Identity
- **Product Name:** `GamalTankCalc`
- **Application ID / Namespace:** `com.gamaltankcalc.android`
- **Release Version:** `4.0.0` (`versionCode = 40000`)
- **Calculation Engine Version:** `4.0.0-gtc-core`
- **Geometry Schema Version:** `1`
- **Database Schema Version:** `2` (includes tested `MIGRATION_1_2` adding calibration uncertainty notes & draft workspace recovery metadata)
- **Project Package Format Version:** `gtcproj/1.0`

## 2. Clean Architecture Module Graph

```text
:app (Android Application — Compose UI, Navigation, ViewModels, GLES20 3D View, Localization EN/AR)
 ├── :core:design-system (Android Compose Library — Industrial M3 Tokens, RTL/LTR, Field Mode, 2D Diagrams, Charts)
 ├── :data:repositories  (Android Library — Repositories, .gtcproj Import/Export, Legacy Importer, Android PDF, WorkManager)
 │    ├── :core:database (Android Library — Room SQLite v2 + Migrations, DataStore Preferences)
 │    └── :core:reporting-model (Pure Kotlin — Report Profiles, RFC 4180 CSV, Streaming OOXML XLSX, Portable PDF)
 └── Pure Domain Layer (Zero Android / Compose / Room / Network dependencies):
      ├── :core:calculation-engine (Solvers, Coordinate Transforms, Gauss-Kronrod, Brent Root-Finder, Calibration Draft Evaluator)
      ├── :core:validation         (Physical, Geometric, Wall, Head, Sensor, Density, Inclination Validators)
      ├── :core:geometry-model     (Composable TankAssembly, Heads, Sections, Parametric 3D Mesh & 2D Projection Models)
      ├── :core:units              (Strongly Typed SI Quantities, Explicit US vs Imperial Units, Exact Conversions)
      └── :core:common             (CalculationStatus, FeatureMaturityStatus, Versioning, Hashing, Formatting Contracts)
```

### Enforced Dependency Rules
1. `:core:common`, `:core:units`, `:core:geometry-model`, `:core:validation`, `:core:calculation-engine`, and `:core:reporting-model` apply `org.jetbrains.kotlin.jvm` **only** — it is impossible at compile time for them to import `android.*`, `androidx.compose.*`, or `androidx.room.*`.
2. Every UI screen, capacity table, level-volume curve, 2D diagram, 3D scene, PDF report, XLSX workbook, and CSV export consumes the **same** immutable `CalculationSnapshot` emitted by `TankCalculationEngine`.
3. Rendering meshes (`TankMesh3D`) are visual consumers derived from `TankAssembly`; mesh triangles are never integrated to compute engineering volumes.
4. Zero network permissions (`android.permission.INTERNET` is **absent** from `AndroidManifest.xml`) and zero broad storage permissions (`WRITE_EXTERNAL_STORAGE` / `READ_EXTERNAL_STORAGE` / `MANAGE_EXTERNAL_STORAGE` are **absent**). File interchange uses Android Storage Access Framework (`ActivityResultContracts.CreateDocument` / `OpenDocument`) and scoped `FileProvider` `content://` URIs.

## 3. Brand & Modern Industrial Engineering Visual System

| Semantic Token | Light Mode | Dark Mode | Field High-Contrast Mode | Purpose |
|---|---|---|---|---|
| Primary Brand / Action | `#0E7C7B` (Precision Teal) | `#22C1BD` | `#005F5E` / `#4FF5F0` | Primary CTAs, active tabs, verified states |
| Brand Surface / Header | `#101D2E` (Industrial Navy) | `#0B111A` | `#000000` | App chrome, navigation rail, engineering header |
| Secondary Panel | `#273647` (Graphite) | `#182433` | `#111822` | Diagram viewports, technical metadata cards |
| Canvas Background | `#F3F6F8` | `#0B111A` | `#FFFFFF` / `#000000` | Primary workspace background |
| Card Surface | `#FFFFFF` | `#121C29` | `#FFFFFF` / `#0D131A` | Form sections, project cards, tables |
| Liquid Fill Accent | `#0284C7` | `#38BDF8` | `#0055AA` / `#55CCFF` | 2D/3D liquid plane & fill curve |
| Warning / Attention | `#B86E00` (`#FFF4E0` bg) | `#F2A541` (`#33220A` bg) | `#8A4F00` / `#FFD166` | Approximations, sensor offsets, tilt notes |
| Error / Invalid | `#C62828` (`#FDECEA` bg) | `#F06A65` (`#381212` bg) | `#A00000` / `#FF8080` | Physical constraint violations, non-convergence |

Every status badge pairs **Icon + Border Shape + Explicit Text Label** (`VALIDATED`, `VALID WITH WARNINGS`, `NON-CONVERGENT`, `INVALID INPUT`, `UNSUPPORTED`) so state is never communicated by colour alone.
