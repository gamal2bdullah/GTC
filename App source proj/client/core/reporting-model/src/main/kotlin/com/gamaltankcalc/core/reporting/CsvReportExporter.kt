package com.gamaltankcalc.core.reporting

import com.gamaltankcalc.core.common.NumberFormatters
import com.gamaltankcalc.core.common.VersionMetadata
import com.gamaltankcalc.core.engine.CalculationSnapshot
import com.gamaltankcalc.core.units.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class CsvCompanionMetadata(
    val generator: String = VersionMetadata.PRODUCT_NAME,
    val appVersion: String = VersionMetadata.APP_VERSION,
    val engineVersion: String,
    val reportId: String,
    val snapshotId: String,
    val projectName: String,
    val tankName: String,
    val tankTag: String,
    val geometryFamily: String,
    val status: String,
    val generatedTimestamp: String,
    val delimiter: String = ",",
    val decimalConvention: String,
    val lengthUnit: String,
    val volumeUnit: String,
    val areaUnit: String,
    val rowCount: Int,
    val notice: String = "Geometric capacity calculation via GamalTankCalc V4 model; not a legal calibration certificate."
)

data class CsvExportBundle(
    val csvBytesUtf8: ByteArray,
    val companionMetaJsonUtf8: ByteArray
)

object CsvReportExporter {

    private val prettyJson = Json { prettyPrint = true; encodeDefaults = true }

    fun export(snapshot: CalculationSnapshot, config: ReportExportConfig): CsvExportBundle {
        require(snapshot.status.isUsableResult) {
            "Cannot export CSV for non-usable calculation status: ${snapshot.status}"
        }
        val uLen = config.units.lengthUnit
        val uVol = config.units.volumeUnit
        val uArea = config.units.areaUnit
        val dec = config.decimalPrecision

        fun fmt(v: Double): String = if (config.csvLocaleFormatted) {
            NumberFormatters.formatForUi(v, dec, config.language)
        } else {
            NumberFormatters.formatInvariant(v, dec)
        }

        val sb = StringBuilder()
        val headers = listOf(
            "row_index",
            "geometric_level",
            "level_unit",
            "sensor_reading",
            "geometric_volume",
            "usable_volume",
            "ullage_volume",
            "volume_unit",
            "fill_percent",
            "wetted_surface_area",
            "free_surface_area",
            "area_unit"
        )
        appendCsvRow(sb, headers)

        val rowsToWrite = if (config.fullCapacityTable) {
            snapshot.capacityTable
        } else {
            snapshot.capacityTable.take(config.maxPreviewTableRows)
        }

        for (row in rowsToWrite) {
            val lv = Length(row.geometricLevelMeters).inUnit(uLen)
            val sr = row.sensorReadingMeters?.let { fmt(Length(it).inUnit(uLen)) } ?: ""
            val gv = Volume(row.geometricVolumeM3).inUnit(uVol)
            val uv = Volume(row.usableVolumeM3).inUnit(uVol)
            val ulv = Volume(row.ullageVolumeM3).inUnit(uVol)
            val wa = Area(row.wettedAreaM2).inUnit(uArea)
            val fa = Area(row.freeSurfaceAreaM2).inUnit(uArea)
            appendCsvRow(
                sb,
                listOf(
                    row.index.toString(),
                    fmt(lv),
                    uLen.symbolEn,
                    sr,
                    fmt(gv),
                    fmt(uv),
                    fmt(ulv),
                    uVol.symbolEn,
                    fmt(row.fillPercent),
                    fmt(wa),
                    fmt(fa),
                    uArea.symbolEn
                )
            )
        }

        val meta = CsvCompanionMetadata(
            engineVersion = snapshot.engineVersion,
            reportId = config.reportId,
            snapshotId = snapshot.snapshotId,
            projectName = config.projectName,
            tankName = snapshot.request.tank.name,
            tankTag = snapshot.request.tank.tagNumber,
            geometryFamily = snapshot.request.tank.geometry.familyId.name,
            status = snapshot.status.name,
            generatedTimestamp = config.generatedIsoTimestamp,
            decimalConvention = if (config.csvLocaleFormatted) "locale (${config.language.tag})" else "invariant (dot)",
            lengthUnit = uLen.symbolEn,
            volumeUnit = uVol.symbolEn,
            areaUnit = uArea.symbolEn,
            rowCount = rowsToWrite.size
        )

        return CsvExportBundle(
            csvBytesUtf8 = sb.toString().toByteArray(Charsets.UTF_8),
            companionMetaJsonUtf8 = prettyJson.encodeToString(meta).toByteArray(Charsets.UTF_8)
        )
    }

    private fun appendCsvRow(sb: StringBuilder, fields: List<String>) {
        fields.forEachIndexed { idx, raw ->
            if (idx > 0) sb.append(',')
            sb.append(escapeRfc4180(raw))
        }
        sb.append("\r\n")
    }

    fun escapeRfc4180(field: String): String {
        val needsQuotes = field.any { it == ',' || it == '"' || it == '\r' || it == '\n' }
        if (!needsQuotes) return field
        return "\"" + field.replace("\"", "\"\"") + "\""
    }
}
