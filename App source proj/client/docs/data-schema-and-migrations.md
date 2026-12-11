# Local Database Schema, Immutability & `.gtcproj` Migrations — GamalTankCalc V4

## 1. Room SQLite Schema (`GamalTankDatabase`, Version `2`)

Exported Room schema JSON is committed under `core/database/schemas/com.gamaltankcalc.core.database.GamalTankDatabase/2.json`.

### Core Entities (`DatabaseEntitiesAndDao.kt`)
1. **`projects` (`ProjectEntity`):** `id` (PK), `name`, `code`, `clientName`, `siteName`, `engineerName`, `unitSystem`, `notes`, `archived`, `createdAtEpochMs`, `updatedAtEpochMs`.
2. **`tanks` (`TankEntity`, FK -> `projects.id` CASCADE, indexed on `projectId`, `tagCode`, `geometryFamily`):** `id` (PK), `projectId`, `name`, `tagCode`, `geometryFamily`, `tankSpecJson` (canonical `TankSpecification` JSON), `revisionNumber`, `favorite`, `archived`, `notes`, `createdAtEpochMs`, `updatedAtEpochMs`.
3. **`tank_revisions` (`TankRevisionEntity`, FK -> `tanks.id` CASCADE):** Immutable revision history (`revisionNumber`, `changeSummary`, `authorNote`, `tankSpecJson`, `createdAtEpochMs`).
4. **`calculation_snapshots` (`CalculationSnapshotEntity`, FK -> `tanks.id` CASCADE):** Append-only immutable calculation records (`engineVersion`, `tankRevisionNumber`, `tankSpecJson`, `inputMode`, `inputValueSi`, `status`, `resultJson`, `strappingStepMeters`, `createdAtEpochMs`). `CalculationSnapshotDao` exposes **only** `@Insert(ABORT)` and `SELECT` queries—no `UPDATE` or individual overwrite exists.
5. **`calibration_jobs` (`CalibrationJobEntity`, FK -> `tanks.id` CASCADE):** Bounded field strapping observation jobs (`jobJson`, `operatorName`, `organization`, `referenceTempC`, `createdAtEpochMs`, `updatedAtEpochMs`).
6. **`report_records` (`ReportRecordEntity`):** Export audit trail (`projectId`, `tankId`, `snapshotId`, `format`, `language`, `fileName`, `sha256Checksum`, `createdAtEpochMs`).

### Foreign-Key Integrity Lesson (`@Upsert`)
Parent `ProjectDao.upsertProject` and `TankDao.upsertTank` use Room's `@Upsert` (`INSERT ... ON CONFLICT DO UPDATE`) rather than `OnConflictStrategy.REPLACE` (`DELETE + INSERT`), preventing SQLite `ON DELETE CASCADE` from wiping child tanks, revisions, or calculation snapshots when updating a project or tank record.

### Explicit Migration (`MIGRATION_1_2`)
Adds `archived INTEGER NOT NULL DEFAULT 0` to `projects` and `favorite INTEGER NOT NULL DEFAULT 0` to `tanks`, verified by `RepositoryPersistencePackageAndPdfTest` against real SQLite v1 databases.

---

## 2. Versioned `.gtcproj` Project Package (`formatVersion = "1.0"`)

A `.gtcproj` file is a deterministic ZIP package containing:
- `manifest.json` (`formatId = "com.gamaltankcalc.gtcproj"`, `formatVersion = "1.0"`, `appVersion`, `engineVersion`, `projectName`, `tankCount`, `snapshotCount`, `sha256Digests` map)
- `project.json` (project + all tanks + tank revisions + calibration jobs)
- `calculations.json` (immutable calculation snapshots)

### Import Preview & Conflict Resolution Modes
`GtcProjectPackageManager` validates entry count, uncompressed size, path traversal, schema version, and SHA-256 checksums before returning a `GtcImportPreview` (`hasProjectIdCollision`, `collidingTankIds`). Callers select:
- `ConflictStrategy.IMPORT_AS_COPY` (mints fresh UUIDs for project, tanks, revisions, snapshots, and calibration jobs so zero existing user records are overwritten), or
- `ConflictStrategy.OVERWRITE_EXISTING` (explicit replacement when confirmed by user).
