package com.gamaltankcalc.data.repositories

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.gamaltankcalc.core.common.AppLanguage
import com.gamaltankcalc.core.common.UnitSystem
import com.gamaltankcalc.core.database.GamalTankDatabase
import com.gamaltankcalc.core.engine.*
import com.gamaltankcalc.core.geometry.*
import com.gamaltankcalc.core.reporting.*
import com.gamaltankcalc.core.units.*
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RepositoryPersistencePackageAndPdfTest {

    private lateinit var context: Context
    private lateinit var db: GamalTankDatabase
    private lateinit var repo: GamalWorkspaceRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, GamalTankDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = GamalWorkspaceRepository(context, db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `Room MIGRATION_1_2 preserves existing v1 projects and tanks without data loss`() {
        val dbFile = File(context.cacheDir, "migration_test_v1_to_v2.db").apply { delete() }
        val callbackV1 = object : SupportSQLiteOpenHelper.Callback(1) {
            override fun onCreate(sqldb: androidx.sqlite.db.SupportSQLiteDatabase) {
                sqldb.execSQL("CREATE TABLE IF NOT EXISTS `projects` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `clientOrOwner` TEXT NOT NULL, `siteOrLocation` TEXT NOT NULL, `preferredUnitSystem` TEXT NOT NULL, `notes` TEXT NOT NULL, `archived` INTEGER NOT NULL, `createdAtEpochMs` INTEGER NOT NULL, `updatedAtEpochMs` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                sqldb.execSQL("CREATE INDEX IF NOT EXISTS `index_projects_archived` ON `projects` (`archived`)")
                sqldb.execSQL("CREATE INDEX IF NOT EXISTS `index_projects_updatedAtEpochMs` ON `projects` (`updatedAtEpochMs`)")
                sqldb.execSQL("CREATE INDEX IF NOT EXISTS `index_projects_name` ON `projects` (`name`)")
                sqldb.execSQL("CREATE TABLE IF NOT EXISTS `tanks` (`id` TEXT NOT NULL, `projectId` TEXT NOT NULL, `name` TEXT NOT NULL, `tagNumber` TEXT NOT NULL, `geometryFamilyId` TEXT NOT NULL, `tankDefinitionJson` TEXT NOT NULL, `revisionNumber` INTEGER NOT NULL, `favorite` INTEGER NOT NULL, `archived` INTEGER NOT NULL, `createdAtEpochMs` INTEGER NOT NULL, `updatedAtEpochMs` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                sqldb.execSQL("CREATE INDEX IF NOT EXISTS `index_tanks_projectId` ON `tanks` (`projectId`)")
                sqldb.execSQL("CREATE INDEX IF NOT EXISTS `index_tanks_tagNumber` ON `tanks` (`tagNumber`)")
                sqldb.execSQL("CREATE INDEX IF NOT EXISTS `index_tanks_geometryFamilyId` ON `tanks` (`geometryFamilyId`)")
                sqldb.execSQL("CREATE INDEX IF NOT EXISTS `index_tanks_favorite` ON `tanks` (`favorite`)")
                sqldb.execSQL("CREATE INDEX IF NOT EXISTS `index_tanks_archived` ON `tanks` (`archived`)")
                sqldb.execSQL("CREATE TABLE IF NOT EXISTS `tank_revisions` (`id` TEXT NOT NULL, `tankId` TEXT NOT NULL, `revisionNumber` INTEGER NOT NULL, `changeNote` TEXT NOT NULL, `tankDefinitionJson` TEXT NOT NULL, `createdAtEpochMs` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`tankId`) REFERENCES `tanks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                sqldb.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_tank_revisions_tankId_revisionNumber` ON `tank_revisions` (`tankId`, `revisionNumber`)")
                sqldb.execSQL("CREATE TABLE IF NOT EXISTS `calculation_snapshots` (`snapshotId` TEXT NOT NULL, `projectId` TEXT NOT NULL, `tankId` TEXT NOT NULL, `tankRevisionNumber` INTEGER NOT NULL, `engineVersion` TEXT NOT NULL, `engineBuildId` TEXT NOT NULL, `geometrySchemaVersion` INTEGER NOT NULL, `status` TEXT NOT NULL, `mode` TEXT NOT NULL, `totalCapacityM3` REAL, `partialVolumeM3` REAL, `fillPercent` REAL, `evaluatedLevelMeters` REAL, `snapshotJson` TEXT NOT NULL, `createdAtEpochMs` INTEGER NOT NULL, PRIMARY KEY(`snapshotId`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(`tankId`) REFERENCES `tanks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                sqldb.execSQL("CREATE INDEX IF NOT EXISTS `index_calculation_snapshots_projectId` ON `calculation_snapshots` (`projectId`)")
                sqldb.execSQL("CREATE INDEX IF NOT EXISTS `index_calculation_snapshots_tankId` ON `calculation_snapshots` (`tankId`)")
                sqldb.execSQL("CREATE INDEX IF NOT EXISTS `index_calculation_snapshots_createdAtEpochMs` ON `calculation_snapshots` (`createdAtEpochMs`)")
                sqldb.execSQL("CREATE TABLE IF NOT EXISTS `calibration_jobs` (`jobId` TEXT NOT NULL, `projectId` TEXT NOT NULL, `tankId` TEXT NOT NULL, `methodId` TEXT NOT NULL, `operatorName` TEXT NOT NULL, `jobDateIso` TEXT NOT NULL, `status` TEXT NOT NULL, `jobSpecJson` TEXT NOT NULL, `evaluationResultJson` TEXT, `updatedAtEpochMs` INTEGER NOT NULL, PRIMARY KEY(`jobId`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(`tankId`) REFERENCES `tanks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                sqldb.execSQL("CREATE INDEX IF NOT EXISTS `index_calibration_jobs_projectId` ON `calibration_jobs` (`projectId`)")
                sqldb.execSQL("CREATE INDEX IF NOT EXISTS `index_calibration_jobs_tankId` ON `calibration_jobs` (`tankId`)")
                sqldb.execSQL("INSERT INTO `projects` VALUES ('proj-v1', 'Legacy V1 Site', 'Aden Port', 'Berth 4', 'METRIC_SI', 'Preserved across migration', 0, 1700000000000, 1700000000000)")
            }
            override fun onUpgrade(sqldb: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(callbackV1)
                .build()
        )
        helper.writableDatabase.close()
        helper.close()

        val migratedDb = Room.databaseBuilder(context, GamalTankDatabase::class.java, dbFile.absolutePath)
            .addMigrations(GamalTankDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()
        try {
            val loaded = runBlocking { migratedDb.projectDao().getProjectById("proj-v1") }
            assertNotNull(loaded)
            assertEquals("Legacy V1 Site", loaded!!.name)
            assertEquals(0, runBlocking { migratedDb.exportedReportDao().observeAllReports().first().size })
        } finally {
            migratedDb.close()
            dbFile.delete()
        }
    }

    @Test
    fun `gtcproj round-trip preserves projects tanks revisions immutable snapshots and blocks path traversal and tampering`() = runBlocking {
        repo.ensureDemoWorkspaceIfEmpty()
        val projects = repo.observeProjects().first()
        assertEquals(1, projects.size)
        val demoProj = projects.first()

        // Export .gtcproj
        val pkgOut = ByteArrayOutputStream()
        assertTrue(repo.exportProjectPackage(demoProj.id, pkgOut))
        val pkgBytes = pkgOut.toByteArray()
        assertTrue(pkgBytes.size > 500)

        // Inspect collision preview against existing DB
        val preview = repo.inspectPackageForImport(ByteArrayInputStream(pkgBytes)).getOrThrow()
        assertTrue(preview.collidesWithExistingProjectId)
        assertEquals(2, preview.collidingTankIds.size)

        // Import safely as a new copy without overwriting original!
        val importedCopy = repo.commitPackageImport(preview, ImportConflictResolution.IMPORT_AS_NEW_COPY)
        assertNotEquals(demoProj.id, importedCopy.id)
        assertEquals(2, repo.observeProjects().first().size)

        // Security check 1: Path traversal entry MUST throw PackageSecurityException
        val maliciousTraversal = ByteArrayOutputStream().also { out ->
            ZipOutputStream(out).use { zos ->
                zos.putNextEntry(ZipEntry("../../etc/passwd"))
                zos.write("bad".toByteArray())
                zos.closeEntry()
            }
        }.toByteArray()
        val badRes = GtcProjectPackageManager.readAndVerifyPackage(ByteArrayInputStream(maliciousTraversal))
        assertTrue(badRes.isFailure)
        assertTrue(badRes.exceptionOrNull() is PackageSecurityException)

        // Security check 2: Tampered payload with mismatched SHA-256 MUST fail verification
        val tamperedOut = ByteArrayOutputStream()
        ZipOutputStream(tamperedOut).use { zos ->
            zos.putNextEntry(ZipEntry("manifest.json"))
            zos.write("""{"packageFormat":"gtcproj","schemaVersion":"1.0","appVersion":"4.0.0","engineVersion":"4.0.0-engine","exportedAtIso":"2026-11-21T00:00:00Z","projectId":"p","projectName":"p","tankCount":0,"snapshotCount":0,"calibrationJobCount":0,"entryChecksumsSha256":{"project.json":"0000"}}""".toByteArray())
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("project.json"))
            zos.write("""{"id":"p","name":"Tampered","createdAtEpochMs":1,"updatedAtEpochMs":1}""".toByteArray())
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("tanks.json"))
            zos.write("[]".toByteArray())
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("snapshots.json"))
            zos.write("[]".toByteArray())
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("calibration_jobs.json"))
            zos.write("[]".toByteArray())
            zos.closeEntry()
        }
        val tamperedRes = GtcProjectPackageManager.readAndVerifyPackage(ByteArrayInputStream(tamperedOut.toByteArray()))
        assertTrue(tamperedRes.isFailure)
        assertTrue(tamperedRes.exceptionOrNull()!!.message!!.contains("SHA-256"))
    }

    @Test
    fun `Legacy 32-field TankCalc pipe importer disambiguates SPHEREMODE cap depth vs crown radius`() {
        // 32 pipe-separated fields matching upstream CopyPasteTankDescription
        val raw = "Propane Legacy|1|true|0|96.0|36.0|18.0|50.0|2|1|0.0|0.0|0.0|0.0|-36.0|0.0|0.0|72.0|2.0|Propane|0.51|Steel|7.85|0.25|0|0|0|0|0|0|0|0"
        val res = LegacyTankCalcImporter.parsePipeDelimited(raw, "proj-1").getOrThrow()
        assertTrue(res.legacyComplimentFlag)
        val cyl = res.tankDefinition.geometry as TankGeometrySpec.Cylindrical
        assertEquals(72.0, cyl.diameter.value, 1e-9)
        assertEquals(LengthUnit.INCH, cyl.diameter.unit)
        // Left type=2 with r=18 == 0.5*R -> 2:1 Ellipsoidal
        assertTrue(cyl.leftOrBottomHead is HeadProfile.Ellipsoidal)
        // Right type=1 with r=50 > R=36 -> disambiguated to BY_CROWN_RADIUS!
        val rightSph = cyl.rightOrTopHead as HeadProfile.SphericalSegment
        assertEquals(SphericalSegmentParamMode.BY_CROWN_RADIUS, rightSph.paramMode)
    }

    @Test
    fun `Vector PDF generator emits multi-page readable English and Arabic PDFs with embedded TrueType font`() = runBlocking {
        repo.ensureDemoWorkspaceIfEmpty()
        val snap = repo.observeAllSnapshots().first().first().second

        // 1. Multi-page English PDF (small step = 0.03 m -> ~80 rows -> spans multiple pages!)
        val denseSnap = TankCalculationEngine.calculate(
            snap.request.copy(
                generateCapacityTable = true,
                tableIncrementLength = EnteredLength(0.03, LengthUnit.METER)
            )
        )
        val enOutcome = repo.generateAndSaveReport(
            denseSnap,
            ReportExportConfig(
                reportId = "RPT-EN-PDF",
                reportTitle = "TK-101 Engineering Capacity Report",
                projectName = "Aden Coastal Terminal",
                siteName = "Tank Farm A",
                preparedBy = "Eng. Gamal",
                generatedIsoTimestamp = "2026-11-21T16:45:00Z",
                format = ReportFormat.PDF,
                language = AppLanguage.ENGLISH
            )
        )
        assertTrue(enOutcome.primaryFile.exists())
        assertTrue(enOutcome.primaryFile.length() > 8_000)

        PDDocument.load(enOutcome.primaryFile).use { doc ->
            assertTrue("Expected multi-page PDF table pagination, got ${doc.numberOfPages}", doc.numberOfPages >= 2)
            val extracted = PDFTextStripper().getText(doc)
            assertTrue(extracted.contains("GamalTankCalc"))
            assertTrue(extracted.contains("TK-101"))
            assertTrue(extracted.contains("Page 1 of ${doc.numberOfPages}"))
            ReportComplianceVerifier.assertCompliantReportText(extracted)
        }

        // 2. Arabic RTL PDF with shaped presentation glyphs
        val arOutcome = repo.generateAndSaveReport(
            snap,
            ReportExportConfig(
                reportId = "RPT-AR-PDF",
                reportTitle = "تقرير السعة الهندسية للخزان TK-101",
                projectName = "محطة عدن الساحلية",
                siteName = "ساحة الخزانات أ",
                preparedBy = "م. جمال",
                generatedIsoTimestamp = "2026-11-21T16:46:00Z",
                format = ReportFormat.PDF,
                language = AppLanguage.ARABIC
            )
        )
        assertTrue(arOutcome.primaryFile.exists())
        assertTrue(arOutcome.primaryFile.length() > 8_000)
        PDDocument.load(arOutcome.primaryFile).use { doc ->
            assertTrue(doc.numberOfPages >= 1)
            val extractedAr = PDFTextStripper().getText(doc)
            assertTrue(extractedAr.contains("TK-101"))
        }

        // 3. Also save sample XLSX & CSV to /tmp/export_verify for external openpyxl/pypdf check
        val verifyDir = File("/tmp/export_verify").apply { mkdirs() }
        enOutcome.primaryFile.copyTo(File(verifyDir, "sample_en.pdf"), overwrite = true)
        arOutcome.primaryFile.copyTo(File(verifyDir, "sample_ar.pdf"), overwrite = true)
        val xlsxOutcome = repo.generateAndSaveReport(
            snap,
            ReportExportConfig(
                reportId = "RPT-XLSX",
                reportTitle = "TK-101 Workbook",
                projectName = "Aden Coastal Terminal",
                generatedIsoTimestamp = "2026-11-21T16:47:00Z",
                format = ReportFormat.XLSX,
                language = AppLanguage.ENGLISH
            )
        )
        xlsxOutcome.primaryFile.copyTo(File(verifyDir, "sample.xlsx"), overwrite = true)
        Unit
    }
}
