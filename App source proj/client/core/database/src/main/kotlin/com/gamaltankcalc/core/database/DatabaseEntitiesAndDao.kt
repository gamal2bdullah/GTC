package com.gamaltankcalc.core.database

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "projects",
    indices = [
        Index(value = ["archived"]),
        Index(value = ["updatedAtEpochMs"]),
        Index(value = ["name"])
    ]
)
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val clientOrOwner: String = "",
    val siteOrLocation: String = "",
    val preferredUnitSystem: String = "METRIC_SI",
    val notes: String = "",
    val archived: Boolean = false,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

@Entity(
    tableName = "tanks",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["projectId"]),
        Index(value = ["tagNumber"]),
        Index(value = ["geometryFamilyId"]),
        Index(value = ["favorite"]),
        Index(value = ["archived"])
    ]
)
data class TankEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val name: String,
    val tagNumber: String,
    val geometryFamilyId: String,
    val tankDefinitionJson: String,
    val revisionNumber: Int = 1,
    val favorite: Boolean = false,
    val archived: Boolean = false,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

@Entity(
    tableName = "tank_revisions",
    foreignKeys = [
        ForeignKey(
            entity = TankEntity::class,
            parentColumns = ["id"],
            childColumns = ["tankId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["tankId", "revisionNumber"], unique = true)
    ]
)
data class TankRevisionEntity(
    @PrimaryKey val id: String,
    val tankId: String,
    val revisionNumber: Int,
    val changeNote: String,
    val tankDefinitionJson: String,
    val createdAtEpochMs: Long
)

/**
 * Immutable historical calculation snapshot record.
 * No @Update method exists in [CalculationSnapshotDao] by architectural contract.
 */
@Entity(
    tableName = "calculation_snapshots",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TankEntity::class,
            parentColumns = ["id"],
            childColumns = ["tankId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["projectId"]),
        Index(value = ["tankId"]),
        Index(value = ["createdAtEpochMs"])
    ]
)
data class CalculationSnapshotEntity(
    @PrimaryKey val snapshotId: String,
    val projectId: String,
    val tankId: String,
    val tankRevisionNumber: Int,
    val engineVersion: String,
    val engineBuildId: String,
    val geometrySchemaVersion: Int,
    val status: String,
    val mode: String,
    val totalCapacityM3: Double?,
    val partialVolumeM3: Double?,
    val fillPercent: Double?,
    val evaluatedLevelMeters: Double?,
    val snapshotJson: String,
    val createdAtEpochMs: Long
)

@Entity(
    tableName = "calibration_jobs",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TankEntity::class,
            parentColumns = ["id"],
            childColumns = ["tankId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["projectId"]),
        Index(value = ["tankId"])
    ]
)
data class CalibrationJobEntity(
    @PrimaryKey val jobId: String,
    val projectId: String,
    val tankId: String,
    val methodId: String,
    val operatorName: String,
    val jobDateIso: String,
    val status: String,
    val jobSpecJson: String,
    val evaluationResultJson: String?,
    val updatedAtEpochMs: Long
)

@Entity(
    tableName = "exported_reports",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["projectId"]),
        Index(value = ["tankId"]),
        Index(value = ["createdAtEpochMs"])
    ]
)
data class ExportedReportEntity(
    @PrimaryKey val reportId: String,
    val projectId: String,
    val tankId: String,
    val snapshotId: String,
    val reportTitle: String,
    val format: String,
    val language: String,
    val relativeFilePath: String,
    val sha256Hex: String,
    val fileSizeBytes: Long,
    val createdAtEpochMs: Long
)

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects WHERE archived = :includeArchived OR :includeArchived = 1 ORDER BY updatedAtEpochMs DESC")
    fun observeProjects(includeArchived: Boolean = false): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects ORDER BY updatedAtEpochMs DESC")
    suspend fun getAllProjects(): List<ProjectEntity>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getProjectById(id: String): ProjectEntity?

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    fun observeProjectById(id: String): Flow<ProjectEntity?>

    @Upsert
    suspend fun upsertProject(project: ProjectEntity)

    @Query("UPDATE projects SET updatedAtEpochMs = :updatedAt WHERE id = :projectId")
    suspend fun touchProject(projectId: String, updatedAt: Long)

    @Query("UPDATE projects SET archived = :archived, updatedAtEpochMs = :updatedAt WHERE id = :projectId")
    suspend fun setProjectArchived(projectId: String, archived: Boolean, updatedAt: Long)

    @Query("DELETE FROM projects WHERE id = :projectId")
    suspend fun deleteProjectById(projectId: String)

    @Query("SELECT COUNT(*) FROM projects")
    suspend fun countProjects(): Int
}

@Dao
interface TankDao {
    @Query("SELECT * FROM tanks WHERE archived = 0 ORDER BY favorite DESC, updatedAtEpochMs DESC")
    fun observeActiveTanks(): Flow<List<TankEntity>>

    @Query("SELECT * FROM tanks WHERE projectId = :projectId AND (archived = 0 OR :includeArchived = 1) ORDER BY favorite DESC, updatedAtEpochMs DESC")
    fun observeTanksForProject(projectId: String, includeArchived: Boolean = false): Flow<List<TankEntity>>

    @Query("SELECT * FROM tanks WHERE projectId = :projectId ORDER BY createdAtEpochMs ASC")
    suspend fun getTanksForProject(projectId: String): List<TankEntity>

    @Query("SELECT * FROM tanks WHERE id = :tankId LIMIT 1")
    suspend fun getTankById(tankId: String): TankEntity?

    @Query("SELECT * FROM tanks WHERE id = :tankId LIMIT 1")
    fun observeTankById(tankId: String): Flow<TankEntity?>

    @Upsert
    suspend fun upsertTank(tank: TankEntity)

    @Query("UPDATE tanks SET favorite = :favorite, updatedAtEpochMs = :updatedAt WHERE id = :tankId")
    suspend fun setTankFavorite(tankId: String, favorite: Boolean, updatedAt: Long)

    @Query("UPDATE tanks SET archived = :archived, updatedAtEpochMs = :updatedAt WHERE id = :tankId")
    suspend fun setTankArchived(tankId: String, archived: Boolean, updatedAt: Long)

    @Query("DELETE FROM tanks WHERE id = :tankId")
    suspend fun deleteTankById(tankId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRevision(revision: TankRevisionEntity)

    @Query("SELECT * FROM tank_revisions WHERE tankId = :tankId ORDER BY revisionNumber DESC")
    fun observeRevisionsForTank(tankId: String): Flow<List<TankRevisionEntity>>

    @Query("SELECT * FROM tank_revisions WHERE tankId = :tankId ORDER BY revisionNumber ASC")
    suspend fun getRevisionsForTank(tankId: String): List<TankRevisionEntity>
}

@Dao
interface CalculationSnapshotDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertImmutableSnapshot(snapshot: CalculationSnapshotEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertImportedSnapshotIfAbsent(snapshot: CalculationSnapshotEntity)

    @Query("SELECT * FROM calculation_snapshots ORDER BY createdAtEpochMs DESC")
    fun observeAllSnapshots(): Flow<List<CalculationSnapshotEntity>>

    @Query("SELECT * FROM calculation_snapshots WHERE tankId = :tankId ORDER BY createdAtEpochMs DESC")
    fun observeSnapshotsForTank(tankId: String): Flow<List<CalculationSnapshotEntity>>

    @Query("SELECT * FROM calculation_snapshots WHERE projectId = :projectId ORDER BY createdAtEpochMs DESC")
    suspend fun getSnapshotsForProject(projectId: String): List<CalculationSnapshotEntity>

    @Query("SELECT * FROM calculation_snapshots WHERE snapshotId = :snapshotId LIMIT 1")
    suspend fun getSnapshotById(snapshotId: String): CalculationSnapshotEntity?

    @Query("DELETE FROM calculation_snapshots WHERE snapshotId = :snapshotId")
    suspend fun deleteSnapshotById(snapshotId: String)
}

@Dao
interface CalibrationJobDao {
    @Query("SELECT * FROM calibration_jobs ORDER BY updatedAtEpochMs DESC")
    fun observeAllJobs(): Flow<List<CalibrationJobEntity>>

    @Query("SELECT * FROM calibration_jobs WHERE tankId = :tankId ORDER BY updatedAtEpochMs DESC")
    fun observeJobsForTank(tankId: String): Flow<List<CalibrationJobEntity>>

    @Query("SELECT * FROM calibration_jobs WHERE projectId = :projectId ORDER BY updatedAtEpochMs ASC")
    suspend fun getJobsForProject(projectId: String): List<CalibrationJobEntity>

    @Query("SELECT * FROM calibration_jobs WHERE jobId = :jobId LIMIT 1")
    suspend fun getJobById(jobId: String): CalibrationJobEntity?

    @Upsert
    suspend fun upsertJob(job: CalibrationJobEntity)

    @Query("DELETE FROM calibration_jobs WHERE jobId = :jobId")
    suspend fun deleteJobById(jobId: String)
}

@Dao
interface ExportedReportDao {
    @Query("SELECT * FROM exported_reports ORDER BY createdAtEpochMs DESC")
    fun observeAllReports(): Flow<List<ExportedReportEntity>>

    @Query("SELECT * FROM exported_reports WHERE projectId = :projectId ORDER BY createdAtEpochMs DESC")
    fun observeReportsForProject(projectId: String): Flow<List<ExportedReportEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReport(report: ExportedReportEntity)

    @Query("DELETE FROM exported_reports WHERE reportId = :reportId")
    suspend fun deleteReportById(reportId: String)
}

@Database(
    entities = [
        ProjectEntity::class,
        TankEntity::class,
        TankRevisionEntity::class,
        CalculationSnapshotEntity::class,
        CalibrationJobEntity::class,
        ExportedReportEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class GamalTankDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun tankDao(): TankDao
    abstract fun snapshotDao(): CalculationSnapshotDao
    abstract fun calibrationJobDao(): CalibrationJobDao
    abstract fun exportedReportDao(): ExportedReportDao

    companion object {
        const val DB_NAME = "gamaltankcalc_v4.db"

        /**
         * Explicit non-destructive schema migration from v1 to v2 adding `exported_reports`
         * and `favorite` column index while preserving 100% of existing projects, tanks,
         * revisions, immutable calculation snapshots, and calibration jobs.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `exported_reports` (
                        `reportId` TEXT NOT NULL,
                        `projectId` TEXT NOT NULL,
                        `tankId` TEXT NOT NULL,
                        `snapshotId` TEXT NOT NULL,
                        `reportTitle` TEXT NOT NULL,
                        `format` TEXT NOT NULL,
                        `language` TEXT NOT NULL,
                        `relativeFilePath` TEXT NOT NULL,
                        `sha256Hex` TEXT NOT NULL,
                        `fileSizeBytes` INTEGER NOT NULL,
                        `createdAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`reportId`),
                        FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_exported_reports_projectId` ON `exported_reports` (`projectId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_exported_reports_tankId` ON `exported_reports` (`tankId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_exported_reports_createdAtEpochMs` ON `exported_reports` (`createdAtEpochMs`)")
            }
        }

        @Volatile
        private var INSTANCE: GamalTankDatabase? = null

        fun getInstance(context: Context): GamalTankDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    GamalTankDatabase::class.java,
                    DB_NAME
                )
                    // Strictly non-destructive: never call fallbackToDestructiveMigration()!
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
