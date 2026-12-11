package com.gamaltankcalc.data.repositories

import com.gamaltankcalc.core.common.Sha256Hasher
import com.gamaltankcalc.core.common.VersionMetadata
import com.gamaltankcalc.core.engine.CalibrationEvaluationResult
import com.gamaltankcalc.core.engine.CalibrationJobSpec
import com.gamaltankcalc.core.engine.CalculationSnapshot
import com.gamaltankcalc.core.geometry.TankDefinition
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@Serializable
data class GtcPackageManifest(
    val packageFormat: String = "gtcproj",
    val schemaVersion: String = "1.0",
    val appVersion: String = VersionMetadata.APP_VERSION,
    val engineVersion: String = VersionMetadata.ENGINE_VERSION,
    val exportedAtIso: String,
    val projectId: String,
    val projectName: String,
    val tankCount: Int,
    val snapshotCount: Int,
    val calibrationJobCount: Int,
    val entryChecksumsSha256: Map<String, String>
)

@Serializable
data class GtcExportedProjectRecord(
    val id: String,
    val name: String,
    val clientOrOwner: String = "",
    val siteOrLocation: String = "",
    val preferredUnitSystem: String = "METRIC_SI",
    val notes: String = "",
    val archived: Boolean = false,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

@Serializable
data class GtcExportedRevisionRecord(
    val revisionNumber: Int,
    val changeNote: String,
    val definition: TankDefinition,
    val createdAtEpochMs: Long
)

@Serializable
data class GtcExportedTankRecord(
    val currentDefinition: TankDefinition,
    val revisionNumber: Int,
    val favorite: Boolean = false,
    val archived: Boolean = false,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val revisions: List<GtcExportedRevisionRecord> = emptyList()
)

@Serializable
data class GtcExportedCalibrationRecord(
    val spec: CalibrationJobSpec,
    val latestResult: CalibrationEvaluationResult? = null,
    val updatedAtEpochMs: Long
)

data class GtcUnpackedPackage(
    val manifest: GtcPackageManifest,
    val project: GtcExportedProjectRecord,
    val tanks: List<GtcExportedTankRecord>,
    val snapshots: List<CalculationSnapshot>,
    val calibrationJobs: List<GtcExportedCalibrationRecord>
)

enum class ImportConflictResolution {
    IMPORT_AS_NEW_COPY,
    REPLACE_EXISTING
}

data class PackageImportPreview(
    val manifest: GtcPackageManifest,
    val collidesWithExistingProjectId: Boolean,
    val collidingTankIds: List<String>,
    val unpacked: GtcUnpackedPackage
)

class PackageSecurityException(message: String) : SecurityException(message)

/**
 * Versioned `.gtcproj` (`gtcproj/1.0`) local project package serializer and hardened validator.
 *
 * Security defenses enforced before database writes:
 * 1. Rejects path traversal (`..`, leading `/`, `\`, control characters, unexpected filenames).
 * 2. Caps entry count (`<= 32`), per-entry uncompressed size (`<= 16 MiB`), total uncompressed
 *    size (`<= 32 MiB`), and inflation ratio (`<= 120x` for entries > 4 KiB) via streaming byte count.
 * 3. Verifies SHA-256 checksum of every payload JSON file against `manifest.json`.
 * 4. Validates schema version compatibility before exposing [GtcUnpackedPackage].
 */
object GtcProjectPackageManager {

    const val MAX_ZIP_ENTRIES = 32
    const val MAX_SINGLE_ENTRY_BYTES = 16L * 1024L * 1024L
    const val MAX_TOTAL_UNCOMPRESSED_BYTES = 32L * 1024L * 1024L
    const val MAX_COMPRESSION_RATIO = 120.0

    private val ALLOWED_ENTRY_NAMES = setOf(
        "manifest.json",
        "project.json",
        "tanks.json",
        "snapshots.json",
        "calibration_jobs.json"
    )

    val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = false
        classDiscriminator = "_type"
    }

    fun writePackage(
        project: GtcExportedProjectRecord,
        tanks: List<GtcExportedTankRecord>,
        snapshots: List<CalculationSnapshot>,
        calibrationJobs: List<GtcExportedCalibrationRecord>,
        exportedAtIso: String,
        outputStream: OutputStream
    ) {
        val payloads = linkedMapOf(
            "project.json" to json.encodeToString(project).toByteArray(Charsets.UTF_8),
            "tanks.json" to json.encodeToString(tanks).toByteArray(Charsets.UTF_8),
            "snapshots.json" to json.encodeToString(snapshots).toByteArray(Charsets.UTF_8),
            "calibration_jobs.json" to json.encodeToString(calibrationJobs).toByteArray(Charsets.UTF_8)
        )
        val checksums = payloads.mapValues { (_, bytes) -> Sha256Hasher.sha256Hex(bytes) }
        val manifest = GtcPackageManifest(
            exportedAtIso = exportedAtIso,
            projectId = project.id,
            projectName = project.name,
            tankCount = tanks.size,
            snapshotCount = snapshots.size,
            calibrationJobCount = calibrationJobs.size,
            entryChecksumsSha256 = checksums
        )
        val manifestBytes = json.encodeToString(manifest).toByteArray(Charsets.UTF_8)

        ZipOutputStream(outputStream).use { zos ->
            zos.putNextEntry(ZipEntry("manifest.json"))
            zos.write(manifestBytes)
            zos.closeEntry()

            for ((name, bytes) in payloads) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(bytes)
                zos.closeEntry()
            }
        }
    }

    fun readAndVerifyPackage(inputStream: InputStream): Result<GtcUnpackedPackage> = runCatching {
        val rawEntries = mutableMapOf<String, ByteArray>()
        var totalUncompressed = 0L
        var entryCount = 0

        ZipInputStream(inputStream).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entryCount++
                if (entryCount > MAX_ZIP_ENTRIES) {
                    throw PackageSecurityException("Package exceeds maximum allowed entry count ($MAX_ZIP_ENTRIES).")
                }
                val entryName = entry.name
                validateSafeEntryName(entryName)
                if (entry.isDirectory) {
                    throw PackageSecurityException("Directories are not permitted inside flat .gtcproj archives: $entryName")
                }
                if (entryName !in ALLOWED_ENTRY_NAMES) {
                    throw PackageSecurityException("Unexpected archive entry rejected: $entryName")
                }
                if (rawEntries.containsKey(entryName)) {
                    throw PackageSecurityException("Duplicate archive entry rejected: $entryName")
                }

                val baos = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var entryBytes = 0L
                while (true) {
                    val read = zis.read(buf)
                    if (read < 0) break
                    entryBytes += read
                    totalUncompressed += read
                    if (entryBytes > MAX_SINGLE_ENTRY_BYTES) {
                        throw PackageSecurityException("Entry '$entryName' exceeds single-file uncompressed limit.")
                    }
                    if (totalUncompressed > MAX_TOTAL_UNCOMPRESSED_BYTES) {
                        throw PackageSecurityException("Archive exceeds total uncompressed size limit (zip-bomb defense).")
                    }
                    val compSize = entry.compressedSize
                    if (compSize > 0 && entryBytes > 4096 && (entryBytes.toDouble() / compSize.toDouble()) > MAX_COMPRESSION_RATIO) {
                        throw PackageSecurityException("Suspicious compression expansion ratio in '$entryName' (zip-bomb defense).")
                    }
                    baos.write(buf, 0, read)
                }
                rawEntries[entryName] = baos.toByteArray()
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val manifestBytes = rawEntries["manifest.json"]
            ?: throw PackageSecurityException("Missing required manifest.json in .gtcproj package.")
        val manifest = json.decodeFromString<GtcPackageManifest>(manifestBytes.toString(Charsets.UTF_8))

        if (manifest.packageFormat != "gtcproj") {
            throw PackageSecurityException("Unsupported package format '${manifest.packageFormat}'.")
        }
        val majorVersion = manifest.schemaVersion.substringBefore('.').toIntOrNull()
        if (majorVersion != 1) {
            throw PackageSecurityException("Unsupported .gtcproj schema version '${manifest.schemaVersion}' (expected 1.x).")
        }

        // Verify SHA-256 of every required payload entry against manifest
        for (requiredFile in listOf("project.json", "tanks.json", "snapshots.json", "calibration_jobs.json")) {
            val payload = rawEntries[requiredFile]
                ?: throw PackageSecurityException("Missing required payload '$requiredFile' in package.")
            val expectedHash = manifest.entryChecksumsSha256[requiredFile]?.lowercase()
                ?: throw PackageSecurityException("Missing SHA-256 checksum for '$requiredFile' in manifest.")
            val actualHash = Sha256Hasher.sha256Hex(payload).lowercase()
            if (actualHash != expectedHash) {
                throw PackageSecurityException("SHA-256 integrity check failed for '$requiredFile' (expected $expectedHash, actual $actualHash).")
            }
        }

        val project = json.decodeFromString<GtcExportedProjectRecord>(rawEntries.getValue("project.json").toString(Charsets.UTF_8))
        val tanks = json.decodeFromString<List<GtcExportedTankRecord>>(rawEntries.getValue("tanks.json").toString(Charsets.UTF_8))
        val snapshots = json.decodeFromString<List<CalculationSnapshot>>(rawEntries.getValue("snapshots.json").toString(Charsets.UTF_8))
        val jobs = json.decodeFromString<List<GtcExportedCalibrationRecord>>(rawEntries.getValue("calibration_jobs.json").toString(Charsets.UTF_8))

        GtcUnpackedPackage(
            manifest = manifest,
            project = project,
            tanks = tanks,
            snapshots = snapshots,
            calibrationJobs = jobs
        )
    }

    fun validateSafeEntryName(name: String) {
        if (name.isBlank() ||
            name.contains("..") ||
            name.startsWith("/") ||
            name.startsWith("\\") ||
            name.contains('\\') ||
            name.contains('/') ||
            name.any { it.code < 0x20 }
        ) {
            throw PackageSecurityException("Unsafe or traversal path rejected in archive: '$name'")
        }
    }
}
