package com.gamaltankcalc.data.repositories

import android.content.Context
import androidx.room.withTransaction
import com.gamaltankcalc.core.common.CalculationStatus
import com.gamaltankcalc.core.common.Sha256Hasher
import com.gamaltankcalc.core.common.UnitSystem
import com.gamaltankcalc.core.database.*
import com.gamaltankcalc.core.engine.*
import com.gamaltankcalc.core.geometry.*
import com.gamaltankcalc.core.reporting.*
import com.gamaltankcalc.core.units.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant
import java.util.UUID

data class RevisionDiffLine(
    val fieldLabelEn: String,
    val fieldLabelAr: String,
    val oldValue: String,
    val newValue: String
)

data class ExportedArtifactOutcome(
    val entity: ExportedReportEntity,
    val primaryFile: File,
    val companionMetaFile: File? = null
)

/**
 * Primary offline-first repository coordinating Room persistence, immutable calculation
 * snapshots, revision comparison & re-run, calibration draft jobs, PDF/XLSX/CSV report
 * generation, and hardened `.gtcproj` package import/export.
 */
class GamalWorkspaceRepository(
    private val appContext: Context,
    private val db: GamalTankDatabase
) {

    private val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
        classDiscriminator = "_type"
    }

    val exportsRootDir: File
        get() = File(appContext.filesDir, "exports").apply { mkdirs() }

    // -------------------------------------------------------------------------
    // Projects
    // -------------------------------------------------------------------------
    fun observeProjects(includeArchived: Boolean = false): Flow<List<ProjectEntity>> =
        db.projectDao().observeProjects(includeArchived)

    fun observeProject(projectId: String): Flow<ProjectEntity?> =
        db.projectDao().observeProjectById(projectId)

    suspend fun getProject(projectId: String): ProjectEntity? =
        db.projectDao().getProjectById(projectId)

    suspend fun saveProject(
        id: String = "proj-" + UUID.randomUUID().toString().take(8),
        name: String,
        clientOrOwner: String,
        siteOrLocation: String,
        preferredUnitSystem: UnitSystem,
        notes: String
    ): ProjectEntity {
        val now = System.currentTimeMillis()
        val existing = db.projectDao().getProjectById(id)
        val entity = ProjectEntity(
            id = id,
            name = name.trim().ifBlank { "Untitled Project" },
            clientOrOwner = clientOrOwner.trim(),
            siteOrLocation = siteOrLocation.trim(),
            preferredUnitSystem = preferredUnitSystem.name,
            notes = notes.trim(),
            archived = existing?.archived ?: false,
            createdAtEpochMs = existing?.createdAtEpochMs ?: now,
            updatedAtEpochMs = now
        )
        db.projectDao().upsertProject(entity)
        return entity
    }

    suspend fun duplicateProject(sourceProjectId: String): ProjectEntity? = db.withTransaction {
        val src = db.projectDao().getProjectById(sourceProjectId) ?: return@withTransaction null
        val now = System.currentTimeMillis()
        val newProjId = "proj-" + UUID.randomUUID().toString().take(8)
        val copyProj = src.copy(
            id = newProjId,
            name = "${src.name} (Copy)",
            createdAtEpochMs = now,
            updatedAtEpochMs = now
        )
        db.projectDao().upsertProject(copyProj)
        val srcTanks = db.tankDao().getTanksForProject(sourceProjectId)
        for (t in srcTanks) {
            val newTankId = "tank-" + UUID.randomUUID().toString().take(8)
            val def = decodeTank(t.tankDefinitionJson).copy(id = newTankId, projectId = newProjId)
            val defJson = json.encodeToString(def)
            db.tankDao().upsertTank(
                t.copy(
                    id = newTankId,
                    projectId = newProjId,
                    tankDefinitionJson = defJson,
                    revisionNumber = 1,
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now
                )
            )
            db.tankDao().insertRevision(
                TankRevisionEntity(
                    id = "$newTankId-rev-1",
                    tankId = newTankId,
                    revisionNumber = 1,
                    changeNote = "Duplicated from ${src.name}",
                    tankDefinitionJson = defJson,
                    createdAtEpochMs = now
                )
            )
        }
        copyProj
    }

    suspend fun archiveProject(projectId: String, archived: Boolean) {
        db.projectDao().setProjectArchived(projectId, archived, System.currentTimeMillis())
    }

    suspend fun deleteProject(projectId: String) {
        db.projectDao().deleteProjectById(projectId)
    }

    // -------------------------------------------------------------------------
    // Tanks & Revisions
    // -------------------------------------------------------------------------
    fun observeAllActiveTanks(): Flow<List<Pair<TankEntity, TankDefinition>>> =
        db.tankDao().observeActiveTanks().map { list ->
            list.map { it to decodeTank(it.tankDefinitionJson) }
        }

    fun observeTanksForProject(projectId: String, includeArchived: Boolean = false): Flow<List<Pair<TankEntity, TankDefinition>>> =
        db.tankDao().observeTanksForProject(projectId, includeArchived).map { list ->
            list.map { it to decodeTank(it.tankDefinitionJson) }
        }

    fun observeTank(tankId: String): Flow<Pair<TankEntity, TankDefinition>?> =
        db.tankDao().observeTankById(tankId).map { entity ->
            entity?.let { it to decodeTank(it.tankDefinitionJson) }
        }

    suspend fun getTank(tankId: String): Pair<TankEntity, TankDefinition>? =
        db.tankDao().getTankById(tankId)?.let { it to decodeTank(it.tankDefinitionJson) }

    fun observeTankRevisions(tankId: String): Flow<List<Pair<TankRevisionEntity, TankDefinition>>> =
        db.tankDao().observeRevisionsForTank(tankId).map { list ->
            list.map { it to decodeTank(it.tankDefinitionJson) }
        }

    suspend fun saveTankWithRevision(
        definition: TankDefinition,
        changeNote: String = "Updated tank parameters"
    ): TankEntity = db.withTransaction {
        val now = System.currentTimeMillis()
        val existing = db.tankDao().getTankById(definition.id)
        val nextRev = (existing?.revisionNumber ?: 0) + 1
        val normalizedDef = definition.copy(
            name = definition.name.trim().ifBlank { "Unnamed Tank" },
            tagNumber = definition.tagNumber.trim()
        )
        val defJson = json.encodeToString(normalizedDef)
        val entity = TankEntity(
            id = normalizedDef.id,
            projectId = normalizedDef.projectId,
            name = normalizedDef.name,
            tagNumber = normalizedDef.tagNumber,
            geometryFamilyId = normalizedDef.geometry.familyId.name,
            tankDefinitionJson = defJson,
            revisionNumber = nextRev,
            favorite = existing?.favorite ?: false,
            archived = existing?.archived ?: false,
            createdAtEpochMs = existing?.createdAtEpochMs ?: now,
            updatedAtEpochMs = now
        )
        db.tankDao().upsertTank(entity)
        db.tankDao().insertRevision(
            TankRevisionEntity(
                id = "${normalizedDef.id}-rev-$nextRev",
                tankId = normalizedDef.id,
                revisionNumber = nextRev,
                changeNote = changeNote,
                tankDefinitionJson = defJson,
                createdAtEpochMs = now
            )
        )
        db.projectDao().touchProject(normalizedDef.projectId, now)
        entity
    }

    suspend fun duplicateTank(tankId: String): TankEntity? {
        val (srcEntity, srcDef) = getTank(tankId) ?: return null
        val newId = "tank-" + UUID.randomUUID().toString().take(8)
        return saveTankWithRevision(
            definition = srcDef.copy(
                id = newId,
                name = "${srcDef.name} (Copy)",
                tagNumber = if (srcDef.tagNumber.isNotBlank()) "${srcDef.tagNumber}-COPY" else ""
            ),
            changeNote = "Duplicated from ${srcEntity.name}"
        )
    }

    suspend fun toggleTankFavorite(tankId: String, favorite: Boolean) {
        db.tankDao().setTankFavorite(tankId, favorite, System.currentTimeMillis())
    }

    suspend fun deleteTank(tankId: String) {
        db.tankDao().deleteTankById(tankId)
    }

    fun diffRevisions(older: TankDefinition, newer: TankDefinition): List<RevisionDiffLine> {
        val diffs = mutableListOf<RevisionDiffLine>()
        fun check(en: String, ar: String, a: String, b: String) {
            if (a != b) diffs += RevisionDiffLine(en, ar, a, b)
        }
        check("Tank Name", "اسم الخزان", older.name, newer.name)
        check("Tag Number", "رمز الخزان", older.tagNumber, newer.tagNumber)
        check("Geometry Family", "الشكل الهندسي", older.geometry.familyId.name, newer.geometry.familyId.name)
        check("Dimension Basis", "أساس الأبعاد", older.geometry.dimensionBasis.name, newer.geometry.dimensionBasis.name)
        check("Orientation", "وضع التركيب", older.geometry.orientation.name, newer.geometry.orientation.name)
        check("Inclination", "زاوية الميل", "${older.geometry.inclination.value} ${older.geometry.inclination.unit.symbolEn}", "${newer.geometry.inclination.value} ${newer.geometry.inclination.unit.symbolEn}")
        check("Geometry Details", "تفاصيل الأبعاد", older.geometry.toString(), newer.geometry.toString())
        check("Wall Thickness", "سماكة الجدار", older.wallMaterial.wallThickness?.let { "${it.value} ${it.unit.symbolEn}" } ?: "None", newer.wallMaterial.wallThickness?.let { "${it.value} ${it.unit.symbolEn}" } ?: "None")
        check("Fluid Density", "كثافة السائل", older.fluid.fluidDensity?.let { "${it.value} ${it.unit.symbolEn}" } ?: "None", newer.fluid.fluidDensity?.let { "${it.value} ${it.unit.symbolEn}" } ?: "None")
        check("Dead Volume", "الحجم الميت", "${older.residual.deadVolume.value} ${older.residual.deadVolume.unit.symbolEn}", "${newer.residual.deadVolume.value} ${newer.residual.deadVolume.unit.symbolEn}")
        check("Sensor Mode", "وضع الحساس", "${older.sensor.enabled}:${older.sensor.axisMode}", "${newer.sensor.enabled}:${newer.sensor.axisMode}")
        return diffs
    }

    // -------------------------------------------------------------------------
    // Immutable Calculation Snapshots & Historical Re-Run
    // -------------------------------------------------------------------------
    fun observeAllSnapshots(): Flow<List<Pair<CalculationSnapshotEntity, CalculationSnapshot>>> =
        db.snapshotDao().observeAllSnapshots().map { list ->
            list.map { it to decodeSnapshot(it.snapshotJson) }
        }

    fun observeSnapshotsForTank(tankId: String): Flow<List<Pair<CalculationSnapshotEntity, CalculationSnapshot>>> =
        db.snapshotDao().observeSnapshotsForTank(tankId).map { list ->
            list.map { it to decodeSnapshot(it.snapshotJson) }
        }

    suspend fun getSnapshot(snapshotId: String): CalculationSnapshot? =
        db.snapshotDao().getSnapshotById(snapshotId)?.let { decodeSnapshot(it.snapshotJson) }

    suspend fun recordImmutableCalculationSnapshot(snapshot: CalculationSnapshot): CalculationSnapshotEntity {
        val now = System.currentTimeMillis()
        val tankId = snapshot.request.tank.id
        val projId = snapshot.request.tank.projectId
        val rev = db.tankDao().getTankById(tankId)?.revisionNumber ?: 1
        val uniqueSnapshot = snapshot.copy(
            snapshotId = "snap-" + UUID.randomUUID().toString().take(10),
            createdAtEpochMillis = now
        )
        val entity = CalculationSnapshotEntity(
            snapshotId = uniqueSnapshot.snapshotId,
            projectId = projId,
            tankId = tankId,
            tankRevisionNumber = rev,
            engineVersion = uniqueSnapshot.engineVersion,
            engineBuildId = uniqueSnapshot.engineBuildId,
            geometrySchemaVersion = uniqueSnapshot.geometrySchemaVersion,
            status = uniqueSnapshot.status.name,
            mode = uniqueSnapshot.request.mode.name,
            totalCapacityM3 = uniqueSnapshot.totalCapacityM3,
            partialVolumeM3 = uniqueSnapshot.partialGeometricVolumeM3,
            fillPercent = uniqueSnapshot.fillFraction?.let { it * 100.0 },
            evaluatedLevelMeters = uniqueSnapshot.evaluatedGeometricLevelMeters,
            snapshotJson = json.encodeToString(uniqueSnapshot),
            createdAtEpochMs = now
        )
        db.snapshotDao().insertImmutableSnapshot(entity)
        return entity
    }

    /**
     * Re-runs a historical snapshot's exact inputs under the current calculation engine
     * and stores a NEW immutable snapshot without mutating the historical record.
     */
    suspend fun rerunHistoricalSnapshot(historicalSnapshotId: String): Pair<CalculationSnapshot, CalculationSnapshot>? {
        val original = getSnapshot(historicalSnapshotId) ?: return null
        val fresh = withContext(Dispatchers.Default) {
            TankCalculationEngine.calculate(original.request)
        }
        val persisted = recordImmutableCalculationSnapshot(fresh)
        val persistedDecoded = decodeSnapshot(persisted.snapshotJson)
        return original to persistedDecoded
    }

    // -------------------------------------------------------------------------
    // Bounded Calibration Support Jobs
    // -------------------------------------------------------------------------
    fun observeCalibrationJobsForTank(tankId: String): Flow<List<Pair<CalibrationJobSpec, CalibrationEvaluationResult?>>> =
        db.calibrationJobDao().observeJobsForTank(tankId).map { list ->
            list.map { entity ->
                val spec = json.decodeFromString<CalibrationJobSpec>(entity.jobSpecJson)
                val res = entity.evaluationResultJson?.let { json.decodeFromString<CalibrationEvaluationResult>(it) }
                spec to res
            }
        }

    fun observeAllCalibrationJobs(): Flow<List<Pair<CalibrationJobSpec, CalibrationEvaluationResult?>>> =
        db.calibrationJobDao().observeAllJobs().map { list ->
            list.map { entity ->
                val spec = json.decodeFromString<CalibrationJobSpec>(entity.jobSpecJson)
                val res = entity.evaluationResultJson?.let { json.decodeFromString<CalibrationEvaluationResult>(it) }
                spec to res
            }
        }

    suspend fun evaluateAndSaveCalibrationJob(spec: CalibrationJobSpec): CalibrationEvaluationResult {
        val result = withContext(Dispatchers.Default) {
            CalibrationSupportEvaluator.evaluate(spec)
        }
        val now = System.currentTimeMillis()
        db.calibrationJobDao().upsertJob(
            CalibrationJobEntity(
                jobId = spec.jobId,
                projectId = spec.projectId,
                tankId = spec.tankId,
                methodId = spec.methodId.name,
                operatorName = spec.operatorName,
                jobDateIso = spec.jobDateIso,
                status = result.status.name,
                jobSpecJson = json.encodeToString(spec),
                evaluationResultJson = json.encodeToString(result),
                updatedAtEpochMs = now
            )
        )
        return result
    }

    // -------------------------------------------------------------------------
    // Offline Report Exports (PDF / XLSX / CSV)
    // -------------------------------------------------------------------------
    fun observeExportedReports(): Flow<List<ExportedReportEntity>> =
        db.exportedReportDao().observeAllReports()

    suspend fun generateAndSaveReport(
        snapshot: CalculationSnapshot,
        config: ReportExportConfig
    ): ExportedArtifactOutcome = withContext(Dispatchers.IO) {
        val safeTag = (snapshot.request.tank.tagNumber.ifBlank { snapshot.request.tank.name })
            .replace(Regex("[^A-Za-z0-9_-]"), "_")
            .take(24)
            .ifBlank { "tank" }
        val baseFileName = "GamalTankCalc_${safeTag}_${config.reportId}.${config.format.extension}"
        val targetFile = File(exportsRootDir, baseFileName)
        var companionFile: File? = null

        when (config.format) {
            ReportFormat.PDF -> {
                targetFile.outputStream().buffered().use { out ->
                    VectorPdfReportGenerator.generateToStream(appContext, snapshot, config, out)
                }
            }
            ReportFormat.XLSX -> {
                targetFile.outputStream().buffered().use { out ->
                    StreamingXlsxWorkbookWriter.writeToStream(snapshot, config, out)
                }
            }
            ReportFormat.CSV -> {
                val bundle = CsvReportExporter.export(snapshot, config)
                targetFile.writeBytes(bundle.csvBytesUtf8)
                companionFile = File(exportsRootDir, "$baseFileName.meta.json").apply {
                    writeBytes(bundle.companionMetaJsonUtf8)
                }
            }
        }

        val bytes = targetFile.readBytes()
        val sha = Sha256Hasher.sha256Hex(bytes)
        val entity = ExportedReportEntity(
            reportId = config.reportId,
            projectId = snapshot.request.tank.projectId,
            tankId = snapshot.request.tank.id,
            snapshotId = snapshot.snapshotId,
            reportTitle = config.reportTitle,
            format = config.format.name,
            language = config.language.tag,
            relativeFilePath = targetFile.name,
            sha256Hex = sha,
            fileSizeBytes = bytes.size.toLong(),
            createdAtEpochMs = System.currentTimeMillis()
        )
        db.exportedReportDao().insertReport(entity)
        ExportedArtifactOutcome(entity, targetFile, companionFile)
    }

    // -------------------------------------------------------------------------
    // .gtcproj Package Export & Hardened Import
    // -------------------------------------------------------------------------
    suspend fun exportProjectPackage(projectId: String, outputStream: OutputStream): Boolean = withContext(Dispatchers.IO) {
        val proj = db.projectDao().getProjectById(projectId) ?: return@withContext false
        val tankEntities = db.tankDao().getTanksForProject(projectId)
        val exportedTanks = tankEntities.map { te ->
            val revs = db.tankDao().getRevisionsForTank(te.id).map { rev ->
                GtcExportedRevisionRecord(
                    revisionNumber = rev.revisionNumber,
                    changeNote = rev.changeNote,
                    definition = decodeTank(rev.tankDefinitionJson),
                    createdAtEpochMs = rev.createdAtEpochMs
                )
            }
            GtcExportedTankRecord(
                currentDefinition = decodeTank(te.tankDefinitionJson),
                revisionNumber = te.revisionNumber,
                favorite = te.favorite,
                archived = te.archived,
                createdAtEpochMs = te.createdAtEpochMs,
                updatedAtEpochMs = te.updatedAtEpochMs,
                revisions = revs
            )
        }
        val snapshots = db.snapshotDao().getSnapshotsForProject(projectId).map { decodeSnapshot(it.snapshotJson) }
        val jobs = db.calibrationJobDao().getJobsForProject(projectId).map { je ->
            GtcExportedCalibrationRecord(
                spec = json.decodeFromString(je.jobSpecJson),
                latestResult = je.evaluationResultJson?.let { json.decodeFromString(it) },
                updatedAtEpochMs = je.updatedAtEpochMs
            )
        }
        GtcProjectPackageManager.writePackage(
            project = GtcExportedProjectRecord(
                id = proj.id,
                name = proj.name,
                clientOrOwner = proj.clientOrOwner,
                siteOrLocation = proj.siteOrLocation,
                preferredUnitSystem = proj.preferredUnitSystem,
                notes = proj.notes,
                archived = proj.archived,
                createdAtEpochMs = proj.createdAtEpochMs,
                updatedAtEpochMs = proj.updatedAtEpochMs
            ),
            tanks = exportedTanks,
            snapshots = snapshots,
            calibrationJobs = jobs,
            exportedAtIso = Instant.now().toString(),
            outputStream = outputStream
        )
        true
    }

    suspend fun inspectPackageForImport(inputStream: InputStream): Result<PackageImportPreview> = withContext(Dispatchers.IO) {
        GtcProjectPackageManager.readAndVerifyPackage(inputStream).map { unpacked ->
            val collidesProj = db.projectDao().getProjectById(unpacked.project.id) != null
            val collidingTanks = unpacked.tanks.mapNotNull { rec ->
                val id = rec.currentDefinition.id
                if (db.tankDao().getTankById(id) != null) id else null
            }
            PackageImportPreview(
                manifest = unpacked.manifest,
                collidesWithExistingProjectId = collidesProj,
                collidingTankIds = collidingTanks,
                unpacked = unpacked
            )
        }
    }

    suspend fun commitPackageImport(
        preview: PackageImportPreview,
        resolution: ImportConflictResolution = ImportConflictResolution.IMPORT_AS_NEW_COPY
    ): ProjectEntity = db.withTransaction {
        val unpacked = preview.unpacked
        val now = System.currentTimeMillis()
        val copyMode = resolution == ImportConflictResolution.IMPORT_AS_NEW_COPY &&
            (preview.collidesWithExistingProjectId || preview.collidingTankIds.isNotEmpty())

        val targetProjectId = if (copyMode) "proj-" + UUID.randomUUID().toString().take(8) else unpacked.project.id
        val targetProjectName = if (copyMode) "${unpacked.project.name} (Imported)" else unpacked.project.name

        if (!copyMode && preview.collidesWithExistingProjectId) {
            db.projectDao().deleteProjectById(targetProjectId)
        }

        val projEntity = ProjectEntity(
            id = targetProjectId,
            name = targetProjectName,
            clientOrOwner = unpacked.project.clientOrOwner,
            siteOrLocation = unpacked.project.siteOrLocation,
            preferredUnitSystem = unpacked.project.preferredUnitSystem,
            notes = unpacked.project.notes,
            archived = unpacked.project.archived,
            createdAtEpochMs = unpacked.project.createdAtEpochMs,
            updatedAtEpochMs = now
        )
        db.projectDao().upsertProject(projEntity)

        val tankIdMap = mutableMapOf<String, String>()
        for (tankRec in unpacked.tanks) {
            val oldId = tankRec.currentDefinition.id
            val newId = if (copyMode) "tank-" + UUID.randomUUID().toString().take(8) else oldId
            tankIdMap[oldId] = newId
            val updatedDef = tankRec.currentDefinition.copy(id = newId, projectId = targetProjectId)
            val defJson = json.encodeToString(updatedDef)
            db.tankDao().upsertTank(
                TankEntity(
                    id = newId,
                    projectId = targetProjectId,
                    name = updatedDef.name,
                    tagNumber = updatedDef.tagNumber,
                    geometryFamilyId = updatedDef.geometry.familyId.name,
                    tankDefinitionJson = defJson,
                    revisionNumber = tankRec.revisionNumber.coerceAtLeast(1),
                    favorite = tankRec.favorite,
                    archived = tankRec.archived,
                    createdAtEpochMs = tankRec.createdAtEpochMs,
                    updatedAtEpochMs = now
                )
            )
            val revs = tankRec.revisions.ifEmpty {
                listOf(GtcExportedRevisionRecord(1, "Imported package baseline", updatedDef, tankRec.createdAtEpochMs))
            }
            for (rev in revs) {
                val revDef = rev.definition.copy(id = newId, projectId = targetProjectId)
                db.tankDao().insertRevision(
                    TankRevisionEntity(
                        id = "$newId-rev-${rev.revisionNumber}",
                        tankId = newId,
                        revisionNumber = rev.revisionNumber,
                        changeNote = rev.changeNote,
                        tankDefinitionJson = json.encodeToString(revDef),
                        createdAtEpochMs = rev.createdAtEpochMs
                    )
                )
            }
        }

        for (snap in unpacked.snapshots) {
            val mappedTankId = tankIdMap[snap.request.tank.id] ?: continue
            val mappedSnapId = if (copyMode) "snap-" + UUID.randomUUID().toString().take(10) else snap.snapshotId
            val mappedSnap = snap.copy(
                snapshotId = mappedSnapId,
                request = snap.request.copy(
                    tank = snap.request.tank.copy(id = mappedTankId, projectId = targetProjectId)
                )
            )
            db.snapshotDao().insertImportedSnapshotIfAbsent(
                CalculationSnapshotEntity(
                    snapshotId = mappedSnap.snapshotId,
                    projectId = targetProjectId,
                    tankId = mappedTankId,
                    tankRevisionNumber = 1,
                    engineVersion = mappedSnap.engineVersion,
                    engineBuildId = mappedSnap.engineBuildId,
                    geometrySchemaVersion = mappedSnap.geometrySchemaVersion,
                    status = mappedSnap.status.name,
                    mode = mappedSnap.request.mode.name,
                    totalCapacityM3 = mappedSnap.totalCapacityM3,
                    partialVolumeM3 = mappedSnap.partialGeometricVolumeM3,
                    fillPercent = mappedSnap.fillFraction?.let { it * 100.0 },
                    evaluatedLevelMeters = mappedSnap.evaluatedGeometricLevelMeters,
                    snapshotJson = json.encodeToString(mappedSnap),
                    createdAtEpochMs = mappedSnap.createdAtEpochMillis
                )
            )
        }

        for (jobRec in unpacked.calibrationJobs) {
            val mappedTankId = tankIdMap[jobRec.spec.tankId] ?: continue
            val mappedJobId = if (copyMode) "cal-" + UUID.randomUUID().toString().take(8) else jobRec.spec.jobId
            val mappedSpec = jobRec.spec.copy(jobId = mappedJobId, projectId = targetProjectId, tankId = mappedTankId)
            val mappedRes = jobRec.latestResult
            db.calibrationJobDao().upsertJob(
                CalibrationJobEntity(
                    jobId = mappedJobId,
                    projectId = targetProjectId,
                    tankId = mappedTankId,
                    methodId = mappedSpec.methodId.name,
                    operatorName = mappedSpec.operatorName,
                    jobDateIso = mappedSpec.jobDateIso,
                    status = mappedRes?.status?.name ?: CalculationStatus.VALID_WITH_WARNINGS.name,
                    jobSpecJson = json.encodeToString(mappedSpec),
                    evaluationResultJson = mappedRes?.let { json.encodeToString(it) },
                    updatedAtEpochMs = jobRec.updatedAtEpochMs
                )
            )
        }

        projEntity
    }

    // -------------------------------------------------------------------------
    // Initial Demo Project Seed (Reversible, Deletable Local Engineering Sample)
    // -------------------------------------------------------------------------
    suspend fun ensureDemoWorkspaceIfEmpty() {
        if (db.projectDao().countProjects() > 0) return
        val proj = saveProject(
            id = "proj-demo-aden",
            name = "Aden Coastal Storage Terminal (Sample)",
            clientOrOwner = "Field Engineering Reference",
            siteOrLocation = "Aden, Yemen",
            preferredUnitSystem = UnitSystem.METRIC_SI,
            notes = "Sample offline engineering workspace demonstrating horizontal, vertical, and dished-head tanks."
        )
        val dieselTank = TankDefinition(
            id = "tank-demo-tk101",
            projectId = proj.id,
            name = "Horizontal Diesel Tank",
            tagNumber = "TK-101",
            geometry = TankGeometrySpec.Cylindrical(
                familyId = TankGeometryFamilyId.CYLINDER_WITH_END_CAPS,
                orientation = TankOrientation.HORIZONTAL,
                diameter = EnteredLength(2.4, LengthUnit.METER),
                shellLength = EnteredLength(8.0, LengthUnit.METER),
                leftOrBottomHead = HeadProfile.Ellipsoidal(EllipsoidalPreset.TWO_TO_ONE),
                rightOrTopHead = HeadProfile.Ellipsoidal(EllipsoidalPreset.TWO_TO_ONE)
            ),
            wallMaterial = WallAndMaterialSpec(
                materialName = "Carbon Steel",
                wallThickness = EnteredLength(10.0, LengthUnit.MILLIMETER),
                materialDensity = EnteredDensity(7850.0, DensityUnit.KG_PER_CUBIC_METER)
            ),
            fluid = FluidContentSpec(
                fluidName = "Diesel Fuel",
                fluidDensity = EnteredDensity(840.0, DensityUnit.KG_PER_CUBIC_METER),
                referenceTemperature = EnteredTemperature(25.0, TemperatureUnit.CELSIUS)
            ),
            residual = ResidualVolumeSpec(EnteredVolume(80.0, VolumeUnit.LITER))
        )
        saveTankWithRevision(dieselTank, "Initial sample tank TK-101")
        toggleTankFavorite(dieselTank.id, true)

        val snap = withContext(Dispatchers.Default) {
            TankCalculationEngine.calculate(
                CalculationRequest(
                    tank = dieselTank,
                    mode = CalculationMode.VOLUME_FROM_LEVEL,
                    enteredLiquidLevel = EnteredLength(1.45, LengthUnit.METER),
                    generateCapacityTable = true
                )
            )
        }
        recordImmutableCalculationSnapshot(snap)

        val waterSilo = TankDefinition(
            id = "tank-demo-tk202",
            projectId = proj.id,
            name = "Vertical Cone-Bottom Water Silo",
            tagNumber = "TK-202",
            geometry = TankGeometrySpec.Cylindrical(
                familyId = TankGeometryFamilyId.VERTICAL_CONE_BOTTOM_TANK,
                orientation = TankOrientation.VERTICAL,
                diameter = EnteredLength(3.2, LengthUnit.METER),
                shellLength = EnteredLength(5.0, LengthUnit.METER),
                leftOrBottomHead = HeadProfile.Conical(
                    axialLength = EnteredLength(1.4, LengthUnit.METER),
                    truncationRadius = EnteredLength(0.125, LengthUnit.METER)
                ),
                rightOrTopHead = HeadProfile.Torispherical(TorisphericalPreset.DIN_28011_KLOEPPER)
            ),
            wallMaterial = WallAndMaterialSpec(
                materialName = "Stainless Steel 304",
                wallThickness = EnteredLength(8.0, LengthUnit.MILLIMETER),
                materialDensity = EnteredDensity(7930.0, DensityUnit.KG_PER_CUBIC_METER)
            ),
            fluid = FluidContentSpec(
                fluidName = "Potable Water",
                fluidDensity = EnteredDensity(998.2, DensityUnit.KG_PER_CUBIC_METER),
                referenceTemperature = EnteredTemperature(20.0, TemperatureUnit.CELSIUS)
            )
        )
        saveTankWithRevision(waterSilo, "Initial sample cone-bottom tank TK-202")
    }

    fun decodeTank(jsonStr: String): TankDefinition = json.decodeFromString(jsonStr)
    fun decodeSnapshot(jsonStr: String): CalculationSnapshot = json.decodeFromString(jsonStr)
}
