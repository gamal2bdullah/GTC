package com.gamaltankcalc.core.reporting

import com.gamaltankcalc.core.common.AppLanguage
import com.gamaltankcalc.core.common.NumberFormatters
import com.gamaltankcalc.core.common.VersionMetadata
import com.gamaltankcalc.core.engine.CalculationSnapshot
import com.gamaltankcalc.core.geometry.*
import com.gamaltankcalc.core.units.*
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Genuine ECMA-376 / ISO 29500 Office Open XML SpreadsheetML (.xlsx) streaming workbook writer.
 *
 * Emits 9 structured worksheets with real numeric cells (`t="n"`), formulas (`<f>`),
 * frozen header panes, auto-filters, explicit column widths, RTL sheet support for Arabic,
 * and print areas — with O(1) row streaming memory footprint.
 */
object StreamingXlsxWorkbookWriter {

    private sealed interface XlsxCell {
        val styleIndex: Int
        data class Text(val value: String, override val styleIndex: Int = 0) : XlsxCell
        data class Number(val value: Double, override val styleIndex: Int = 2) : XlsxCell
        data class Formula(val formula: String, val cachedValue: Double, override val styleIndex: Int = 2) : XlsxCell
    }

    private data class SheetSpec(
        val name: String,
        val colWidths: List<Double>,
        val autoFilterRange: String? = null,
        val freezeHeaderRow: Boolean = true,
        val rowsProvider: ((List<XlsxCell>) -> Unit) -> Int
    )

    fun writeToBytes(snapshot: CalculationSnapshot, config: ReportExportConfig): ByteArray {
        val out = ByteArrayOutputStream()
        writeToStream(snapshot, config, out)
        return out.toByteArray()
    }

    fun writeToStream(snapshot: CalculationSnapshot, config: ReportExportConfig, outputStream: OutputStream) {
        require(snapshot.status.isUsableResult) {
            "Cannot export XLSX for non-usable calculation status: ${snapshot.status}"
        }
        val lang = config.language
        val isAr = lang == AppLanguage.ARABIC
        val u = config.units
        val tank = snapshot.request.tank
        val spec = tank.geometry

        val tableRows = if (config.fullCapacityTable) {
            snapshot.capacityTable
        } else {
            snapshot.capacityTable.take(config.maxPreviewTableRows)
        }
        val capTableLastExcelRow = (tableRows.size + 1).coerceAtLeast(2)

        val totalCapDisp = Volume(snapshot.totalCapacityM3 ?: 0.0).inUnit(u.volumeUnit)
        val partialVolDisp = Volume(snapshot.partialGeometricVolumeM3 ?: 0.0).inUnit(u.volumeUnit)
        val ullageDisp = Volume(snapshot.ullageVolumeM3 ?: 0.0).inUnit(u.volumeUnit)
        val deadDisp = Volume(snapshot.deadVolumeM3 ?: 0.0).inUnit(u.volumeUnit)
        val usableDisp = Volume(snapshot.usablePartialVolumeM3 ?: 0.0).inUnit(u.volumeUnit)
        val levelDisp = Length(snapshot.evaluatedGeometricLevelMeters ?: 0.0).inUnit(u.lengthUnit)
        val spanDisp = Length(snapshot.maxVerticalSpanMeters ?: 0.0).inUnit(u.lengthUnit)

        val sheets = listOf(
            // 1. Summary
            SheetSpec(
                name = "Summary",
                colWidths = listOf(34.0, 22.0, 18.0, 42.0),
                autoFilterRange = "A1:D16"
            ) { emit ->
                emit(headerRow(if (isAr) listOf("البند الهندسي", "القيمة", "الوحدة", "ملاحظات") else listOf("Parameter", "Value", "Unit", "Notes")))
                emit(kvTextRow(if (isAr) "اسم التطبيق" else "Product", VersionMetadata.PRODUCT_NAME, "v${VersionMetadata.APP_VERSION}", "Geometric Tank Analysis Report (Not a Calibration Certificate)"))
                emit(kvTextRow(if (isAr) "المشروع" else "Project", config.projectName, config.siteName, "Report ID: ${config.reportId}"))
                emit(kvTextRow(if (isAr) "الخزان / الرمز" else "Tank / Tag", tank.name, tank.tagNumber, spec.familyId.name))
                emit(kvTextRow(if (isAr) "حالة الحساب" else "Calculation Status", if (isAr) snapshot.status.labelAr else snapshot.status.labelEn, snapshot.status.name, snapshot.solverMethod.name))
                emit(kvNumRow(if (isAr) "السعة الهندسية الكلية" else "Total Geometric Capacity", totalCapDisp, u.volumeUnit.symbolEn, "Row B6"))
                emit(kvNumRow(if (isAr) "منسوب السائل المحسوب" else "Evaluated Liquid Level", levelDisp, u.lengthUnit.symbolEn, "Max span = ${NumberFormatters.formatInvariant(spanDisp, 3)} ${u.lengthUnit.symbolEn}"))
                emit(kvNumRow(if (isAr) "حجم السائل الحالي" else "Current Liquid Volume", partialVolDisp, u.volumeUnit.symbolEn, "Row B8"))
                // Formula cell verifying Ullage = Capacity - Current Liquid Volume!
                emit(
                    listOf(
                        XlsxCell.Text(if (isAr) "الحجم الفارغ (Ullage)" else "Empty / Ullage Volume"),
                        XlsxCell.Formula("MAX(0,B6-B8)", ullageDisp, styleIndex = 2),
                        XlsxCell.Text(u.volumeUnit.symbolEn),
                        XlsxCell.Text("Formula: =MAX(0,B6-B8)")
                    )
                )
                emit(kvNumRow(if (isAr) "الحجم المتبقي / الميت" else "Residual / Dead Volume", deadDisp, u.volumeUnit.symbolEn, "Separate from geometric zero"))
                emit(kvNumRow(if (isAr) "الحجم القابل للسحب" else "Usable Liquid Volume", usableDisp, u.volumeUnit.symbolEn, "Formula: =MAX(0,B8-B10)"))
                emit(kvNumRow(if (isAr) "نسبة الامتلاء" else "Fill Percentage", (snapshot.fillFraction ?: 0.0) * 100.0, "%", ""))
                emit(kvNumRow(if (isAr) "المساحة المبللة بالسائل" else "Liquid-Wetted Surface Area", Area(snapshot.wettedSurfaceAreaM2 ?: 0.0).inUnit(u.areaUnit), u.areaUnit.symbolEn, ""))
                emit(kvNumRow(if (isAr) "مساحة السطح الحر للسائل" else "Liquid Free-Surface Area", Area(snapshot.freeSurfaceAreaM2 ?: 0.0).inUnit(u.areaUnit), u.areaUnit.symbolEn, ""))
                emit(kvNumRow(if (isAr) "المساحة الداخلية الكلية" else "Total Internal Surface Area", Area(snapshot.totalInternalSurfaceAreaM2 ?: 0.0).inUnit(u.areaUnit), u.areaUnit.symbolEn, ""))
                snapshot.currentLiquidMassKg?.let {
                    emit(kvNumRow(if (isAr) "كتلة السائل الحالية" else "Current Liquid Mass", Mass(it).inUnit(u.massUnit), u.massUnit.symbolEn, tank.fluid.fluidName))
                }
                16
            },
            // 2. Tank Inputs
            SheetSpec(
                name = "Tank Inputs",
                colWidths = listOf(30.0, 22.0, 18.0, 22.0, 18.0),
                autoFilterRange = "A1:E8"
            ) { emit ->
                emit(headerRow(listOf("Input Field", "Entered Value", "Entered Unit", "Canonical SI Value", "SI Unit")))
                when (spec) {
                    is TankGeometrySpec.Cylindrical -> {
                        emit(enteredLengthRow("Diameter (D)", spec.diameter))
                        emit(enteredLengthRow("Shell Length / Height (L)", spec.shellLength))
                        emit(headSummaryRows("Left / Bottom Head", spec.leftOrBottomHead).first())
                        emit(headSummaryRows("Right / Top Head", spec.rightOrTopHead).first())
                    }
                    is TankGeometrySpec.Spherical -> {
                        emit(enteredLengthRow("Sphere Diameter (D)", spec.diameter))
                    }
                    is TankGeometrySpec.Rectangular -> {
                        emit(enteredLengthRow("Length (L)", spec.length))
                        emit(enteredLengthRow("Width (W)", spec.width))
                        emit(enteredLengthRow("Height (H)", spec.height))
                    }
                    is TankGeometrySpec.Oval -> {
                        emit(enteredLengthRow("Shell Length (L)", spec.shellLength))
                        emit(enteredLengthRow("Horizontal Width (W)", spec.horizontalWidth))
                        emit(enteredLengthRow("Vertical Height (H)", spec.verticalHeight))
                    }
                    is TankGeometrySpec.PlannedUnsupported -> Unit
                }
                snapshot.request.enteredLiquidLevel?.let { emit(enteredLengthRow("Entered Liquid Level", it)) }
                snapshot.request.enteredTargetVolume?.let {
                    emit(
                        listOf(
                            XlsxCell.Text("Entered Target Volume"),
                            XlsxCell.Number(it.value),
                            XlsxCell.Text(it.unit.symbolEn),
                            XlsxCell.Number(it.toCanonical().cubicMeters, styleIndex = 3),
                            XlsxCell.Text("m³")
                        )
                    )
                }
                8
            },
            // 3. Geometry
            SheetSpec(
                name = "Geometry",
                colWidths = listOf(30.0, 38.0)
            ) { emit ->
                emit(headerRow(listOf("Geometry Attribute", "Specification")))
                emit(listOf(XlsxCell.Text("Geometry Family ID"), XlsxCell.Text(spec.familyId.name)))
                emit(listOf(XlsxCell.Text("Priority & Validation State"), XlsxCell.Text("${spec.familyId.priority.name} — ${spec.familyId.maturity.badgeEn}")))
                emit(listOf(XlsxCell.Text("Dimension Basis"), XlsxCell.Text(spec.dimensionBasis.labelEn)))
                emit(listOf(XlsxCell.Text("Orientation"), XlsxCell.Text(spec.orientation.labelEn)))
                emit(listOf(XlsxCell.Text("Inclination (deg)"), XlsxCell.Number(spec.inclination.toCanonical().inDegrees())))
                emit(listOf(XlsxCell.Text("Max Vertical Span (m)"), XlsxCell.Number(snapshot.maxVerticalSpanMeters ?: 0.0, styleIndex = 3)))
                7
            },
            // 4. Capacity Table
            SheetSpec(
                name = "Capacity Table",
                colWidths = listOf(10.0, 18.0, 14.0, 18.0, 20.0, 20.0, 20.0, 14.0, 18.0, 18.0),
                autoFilterRange = "A1:J$capTableLastExcelRow"
            ) { emit ->
                emit(
                    headerRow(
                        listOf(
                            "Step #",
                            "Level (${u.lengthUnit.symbolEn})",
                            "Level Unit",
                            "Sensor (${u.lengthUnit.symbolEn})",
                            "Geometric Vol (${u.volumeUnit.symbolEn})",
                            "Usable Vol (${u.volumeUnit.symbolEn})",
                            "Ullage Vol (${u.volumeUnit.symbolEn})",
                            "Fill (%)",
                            "Wetted Area (${u.areaUnit.symbolEn})",
                            "Free Area (${u.areaUnit.symbolEn})"
                        )
                    )
                )
                for (row in tableRows) {
                    emit(
                        listOf(
                            XlsxCell.Number(row.index.toDouble(), styleIndex = 4),
                            XlsxCell.Number(Length(row.geometricLevelMeters).inUnit(u.lengthUnit)),
                            XlsxCell.Text(u.lengthUnit.symbolEn),
                            row.sensorReadingMeters?.let { XlsxCell.Number(Length(it).inUnit(u.lengthUnit)) } ?: XlsxCell.Text(""),
                            XlsxCell.Number(Volume(row.geometricVolumeM3).inUnit(u.volumeUnit)),
                            XlsxCell.Number(Volume(row.usableVolumeM3).inUnit(u.volumeUnit)),
                            XlsxCell.Number(Volume(row.ullageVolumeM3).inUnit(u.volumeUnit)),
                            XlsxCell.Number(row.fillPercent),
                            XlsxCell.Number(Area(row.wettedAreaM2).inUnit(u.areaUnit)),
                            XlsxCell.Number(Area(row.freeSurfaceAreaM2).inUnit(u.areaUnit))
                        )
                    )
                }
                capTableLastExcelRow
            },
            // 5. Materials & Contents
            SheetSpec(
                name = "Materials & Contents",
                colWidths = listOf(32.0, 22.0, 18.0)
            ) { emit ->
                emit(headerRow(listOf("Property", "Value", "Unit")))
                emit(listOf(XlsxCell.Text("Wall Material"), XlsxCell.Text(tank.wallMaterial.materialName), XlsxCell.Text("")))
                tank.wallMaterial.wallThickness?.let {
                    emit(listOf(XlsxCell.Text("Wall Thickness"), XlsxCell.Number(it.toCanonical().inUnit(u.lengthUnit)), XlsxCell.Text(u.lengthUnit.symbolEn)))
                }
                tank.wallMaterial.materialDensity?.let {
                    emit(listOf(XlsxCell.Text("Material Density"), XlsxCell.Number(it.toCanonical().inUnit(u.densityUnit)), XlsxCell.Text(u.densityUnit.symbolEn)))
                }
                snapshot.wallMaterialVolumeM3?.let {
                    emit(listOf(XlsxCell.Text("Outer-Minus-Inner Wall Volume"), XlsxCell.Number(Volume(it).inUnit(u.volumeUnit)), XlsxCell.Text(u.volumeUnit.symbolEn)))
                }
                snapshot.emptyTankMassKg?.let {
                    emit(listOf(XlsxCell.Text("Estimated Empty Shell Mass"), XlsxCell.Number(Mass(it).inUnit(u.massUnit)), XlsxCell.Text(u.massUnit.symbolEn)))
                }
                emit(listOf(XlsxCell.Text("Fluid Name"), XlsxCell.Text(tank.fluid.fluidName), XlsxCell.Text("")))
                tank.fluid.fluidDensity?.let {
                    emit(listOf(XlsxCell.Text("Fluid Density"), XlsxCell.Number(it.toCanonical().inUnit(u.densityUnit)), XlsxCell.Text(u.densityUnit.symbolEn)))
                }
                tank.fluid.referenceTemperature?.let {
                    emit(listOf(XlsxCell.Text("Reference Temperature"), XlsxCell.Number(it.toCanonical().inUnit(u.temperatureUnit)), XlsxCell.Text(u.temperatureUnit.symbolEn)))
                }
                snapshot.currentLiquidMassKg?.let {
                    emit(listOf(XlsxCell.Text("Current Liquid Mass"), XlsxCell.Number(Mass(it).inUnit(u.massUnit)), XlsxCell.Text(u.massUnit.symbolEn)))
                }
                snapshot.grossFullMassKg?.let {
                    emit(listOf(XlsxCell.Text("Gross Full Mass (Shell + Fluid)"), XlsxCell.Number(Mass(it).inUnit(u.massUnit)), XlsxCell.Text(u.massUnit.symbolEn)))
                }
                11
            },
            // 6. Sensor & Datum
            SheetSpec(
                name = "Sensor & Datum",
                colWidths = listOf(30.0, 26.0, 18.0)
            ) { emit ->
                emit(headerRow(listOf("Sensor / Datum Parameter", "Value", "Unit")))
                emit(listOf(XlsxCell.Text("Sensor Enabled"), XlsxCell.Text(tank.sensor.enabled.toString()), XlsxCell.Text("")))
                emit(listOf(XlsxCell.Text("Sensor Axis Mode"), XlsxCell.Text(tank.sensor.axisMode.labelEn), XlsxCell.Text("")))
                emit(listOf(XlsxCell.Text("Datum Label"), XlsxCell.Text(tank.sensor.datumLabel), XlsxCell.Text("")))
                emit(listOf(XlsxCell.Text("Local Position X"), XlsxCell.Number(tank.sensor.positionX.toCanonical().inUnit(u.lengthUnit)), XlsxCell.Text(u.lengthUnit.symbolEn)))
                emit(listOf(XlsxCell.Text("Local Position Y"), XlsxCell.Number(tank.sensor.positionY.toCanonical().inUnit(u.lengthUnit)), XlsxCell.Text(u.lengthUnit.symbolEn)))
                emit(listOf(XlsxCell.Text("Local Position Z"), XlsxCell.Number(tank.sensor.positionZ.toCanonical().inUnit(u.lengthUnit)), XlsxCell.Text(u.lengthUnit.symbolEn)))
                emit(listOf(XlsxCell.Text("Zero Offset"), XlsxCell.Number(tank.sensor.zeroOffset.toCanonical().inUnit(u.lengthUnit)), XlsxCell.Text(u.lengthUnit.symbolEn)))
                8
            },
            // 7. Corrections
            SheetSpec(
                name = "Corrections",
                colWidths = listOf(32.0, 48.0)
            ) { emit ->
                emit(headerRow(listOf("Correction Factor / Domain", "Status & Rationale")))
                emit(listOf(XlsxCell.Text("Geometric Model"), XlsxCell.Text("Isothermal rigid-boundary 3D geometry evaluated in GamalTankCalc V4.")))
                emit(listOf(XlsxCell.Text("Shell Thermal Expansion"), XlsxCell.Text("Disabled in geometric mode; available as linear draft factor in Calibration Strapping Job.")))
                emit(listOf(XlsxCell.Text("Hydrostatic Head Expansion"), XlsxCell.Text("Excluded in V4.0.0.")))
                emit(listOf(XlsxCell.Text("Petroleum VCF / CTL / CPL"), XlsxCell.Text("Excluded (API MPMS Ch. 12.1.1 / 11.1 not applied).")))
                5
            },
            // 8. Calculation Metadata
            SheetSpec(
                name = "Calculation Metadata",
                colWidths = listOf(32.0, 44.0)
            ) { emit ->
                emit(headerRow(listOf("Metadata Key", "Recorded Value")))
                emit(listOf(XlsxCell.Text("Snapshot ID"), XlsxCell.Text(snapshot.snapshotId)))
                emit(listOf(XlsxCell.Text("Calculation Engine Version"), XlsxCell.Text(snapshot.engineVersion)))
                emit(listOf(XlsxCell.Text("Engine Build ID"), XlsxCell.Text(snapshot.engineBuildId)))
                emit(listOf(XlsxCell.Text("Geometry Schema Version"), XlsxCell.Number(snapshot.geometrySchemaVersion.toDouble(), styleIndex = 4)))
                emit(listOf(XlsxCell.Text("Solver Method"), XlsxCell.Text(snapshot.solverMethod.labelEn)))
                emit(listOf(XlsxCell.Text("Relative Tolerance"), XlsxCell.Number(snapshot.relativeToleranceUsed, styleIndex = 3)))
                emit(listOf(XlsxCell.Text("Estimated Numerical Error (m³)"), XlsxCell.Number(snapshot.estimatedVolumeErrorM3, styleIndex = 3)))
                snapshot.independentCrossCheckDeltaM3?.let {
                    emit(listOf(XlsxCell.Text("Independent Cross-Check Delta (m³)"), XlsxCell.Number(it, styleIndex = 3)))
                }
                emit(listOf(XlsxCell.Text("Generated Timestamp"), XlsxCell.Text(config.generatedIsoTimestamp)))
                emit(listOf(XlsxCell.Text("Prepared By"), XlsxCell.Text(config.preparedBy.ifBlank { "Unsigned / Local User" })))
                emit(listOf(XlsxCell.Text("Reviewer Sign-Off"), XlsxCell.Text("UNSIGNED — Independent engineering review required")))
                12
            },
            // 9. Warnings & Assumptions
            SheetSpec(
                name = "Warnings & Assumptions",
                colWidths = listOf(18.0, 26.0, 72.0)
            ) { emit ->
                emit(headerRow(listOf("Category", "Code", "Description")))
                var count = 1
                for (issue in snapshot.issues) {
                    emit(listOf(XlsxCell.Text(issue.severity.name), XlsxCell.Text(issue.code), XlsxCell.Text(issue.message.get(lang))))
                    count++
                }
                for ((idx, assumption) in snapshot.assumptions.withIndex()) {
                    emit(listOf(XlsxCell.Text("ASSUMPTION"), XlsxCell.Text("ASM-${idx + 1}"), XlsxCell.Text(assumption.get(lang))))
                    count++
                }
                emit(
                    listOf(
                        XlsxCell.Text("METROLOGY_BOUNDARY"),
                        XlsxCell.Text("NON_CERTIFIED"),
                        XlsxCell.Text("Geometric capacity calculated using the GamalTankCalc V4 model. Not an official calibration certificate.")
                    )
                )
                count + 1
            }
        )

        ZipOutputStream(outputStream).use { zos ->
            putXmlEntry(zos, "[Content_Types].xml", buildContentTypesXml(sheets.size))
            putXmlEntry(zos, "_rels/.rels", buildRootRelsXml())
            putXmlEntry(zos, "xl/_rels/workbook.xml.rels", buildWorkbookRelsXml(sheets.size))
            putXmlEntry(zos, "xl/styles.xml", buildStylesXml(config.decimalPrecision))

            val printAreaRowCounts = IntArray(sheets.size)
            sheets.forEachIndexed { index, sheet ->
                zos.putNextEntry(ZipEntry("xl/worksheets/sheet${index + 1}.xml"))
                val writer = zos.writer(Charsets.UTF_8)
                writer.write("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                writer.write("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
                writer.write("""<sheetViews><sheetView workbookViewId="0"${if (index == 0) """ tabSelected="1"""" else ""}${if (isAr) """ rightToLeft="1"""" else ""}>""")
                if (sheet.freezeHeaderRow) {
                    writer.write("""<pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/>""")
                }
                writer.write("""</sheetView></sheetViews>""")
                writer.write("""<cols>""")
                sheet.colWidths.forEachIndexed { colIdx, w ->
                    writer.write("""<col min="${colIdx + 1}" max="${colIdx + 1}" width="$w" customWidth="1"/>""")
                }
                writer.write("""</cols>""")
                writer.write("""<sheetData>""")

                var rowNum = 0
                sheet.rowsProvider { cells ->
                    rowNum++
                    writer.write("""<row r="$rowNum">""")
                    cells.forEachIndexed { colIdx, cell ->
                        val ref = "${colLetter(colIdx)}$rowNum"
                        when (cell) {
                            is XlsxCell.Text -> {
                                writer.write("""<c r="$ref" s="${cell.styleIndex}" t="inlineStr"><is><t xml:space="preserve">${escapeXml(cell.value)}</t></is></c>""")
                            }
                            is XlsxCell.Number -> {
                                if (cell.value.isFinite()) {
                                    writer.write("""<c r="$ref" s="${cell.styleIndex}" t="n"><v>${formatRawDouble(cell.value)}</v></c>""")
                                } else {
                                    writer.write("""<c r="$ref" s="0" t="inlineStr"><is><t>N/A</t></is></c>""")
                                }
                            }
                            is XlsxCell.Formula -> {
                                writer.write("""<c r="$ref" s="${cell.styleIndex}" t="n"><f>${escapeXml(cell.formula)}</f><v>${formatRawDouble(cell.cachedValue)}</v></c>""")
                            }
                        }
                    }
                    writer.write("""</row>""")
                }
                printAreaRowCounts[index] = rowNum.coerceAtLeast(1)
                writer.write("""</sheetData>""")
                if (sheet.autoFilterRange != null) {
                    writer.write("""<autoFilter ref="${sheet.autoFilterRange}"/>""")
                }
                writer.write("""<pageSetup paperSize="9" orientation="landscape" fitToWidth="1" fitToHeight="0"/>""")
                writer.write("""</worksheet>""")
                writer.flush()
                zos.closeEntry()
            }

            putXmlEntry(zos, "xl/workbook.xml", buildWorkbookXml(sheets, printAreaRowCounts))
        }
    }

    private fun headerRow(titles: List<String>): List<XlsxCell> =
        titles.map { XlsxCell.Text(it, styleIndex = 1) }

    private fun kvTextRow(label: String, v1: String, v2: String, note: String): List<XlsxCell> =
        listOf(XlsxCell.Text(label), XlsxCell.Text(v1), XlsxCell.Text(v2), XlsxCell.Text(note))

    private fun kvNumRow(label: String, value: Double, unit: String, note: String): List<XlsxCell> =
        listOf(XlsxCell.Text(label), XlsxCell.Number(value, styleIndex = 2), XlsxCell.Text(unit), XlsxCell.Text(note))

    private fun enteredLengthRow(label: String, len: EnteredLength): List<XlsxCell> =
        listOf(
            XlsxCell.Text(label),
            XlsxCell.Number(len.value, styleIndex = 2),
            XlsxCell.Text(len.unit.symbolEn),
            XlsxCell.Number(len.toCanonical().meters, styleIndex = 3),
            XlsxCell.Text("m")
        )

    private fun headSummaryRows(label: String, head: HeadProfile): List<List<XlsxCell>> {
        val desc = when (head) {
            HeadProfile.Flat -> "Flat Bulkhead"
            HeadProfile.Hemispherical -> "Hemispherical (h = R)"
            is HeadProfile.Ellipsoidal -> "Ellipsoidal (${head.preset.name})"
            is HeadProfile.SphericalSegment -> "Spherical Segment (${head.paramMode.name}: ${head.parameter.value} ${head.parameter.unit.symbolEn})"
            is HeadProfile.Torispherical -> "Torispherical (${head.preset.name})"
            is HeadProfile.Conical -> "Conical (L=${head.axialLength.value} ${head.axialLength.unit.symbolEn})"
        }
        return listOf(
            listOf(XlsxCell.Text(label), XlsxCell.Text(desc), XlsxCell.Text("-"), XlsxCell.Number(0.0, styleIndex = 4), XlsxCell.Text("-"))
        )
    }

    private fun colLetter(colIdxZeroBased: Int): String {
        var n = colIdxZeroBased
        val sb = StringBuilder()
        while (n >= 0) {
            sb.insert(0, ('A'.code + (n % 26)).toChar())
            n = (n / 26) - 1
        }
        return sb.toString()
    }

    private fun formatRawDouble(v: Double): String =
        String.format(Locale.ROOT, "%.12g", if (kotlin.math.abs(v) < 1e-16) 0.0 else v)

    private fun escapeXml(s: String): String = buildString(s.length) {
        for (ch in s) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> if (ch.code >= 0x20 || ch == '\n' || ch == '\r' || ch == '\t') append(ch)
            }
        }
    }

    private fun putXmlEntry(zos: ZipOutputStream, path: String, xml: String) {
        zos.putNextEntry(ZipEntry(path))
        zos.write(xml.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
    }

    private fun buildContentTypesXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        append("""<Default Extension="xml" ContentType="application/xml"/>""")
        append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
        append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
        for (i in 1..sheetCount) {
            append("""<Override PartName="/xl/worksheets/sheet$i.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
        }
        append("""</Types>""")
    }

    private fun buildRootRelsXml(): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>""" +
            """</Relationships>"""

    private fun buildWorkbookRelsXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        for (i in 1..sheetCount) {
            append("""<Relationship Id="rId$i" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$i.xml"/>""")
        }
        append("""<Relationship Id="rId${sheetCount + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
        append("""</Relationships>""")
    }

    private fun buildWorkbookXml(sheets: List<SheetSpec>, rowCounts: IntArray): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
        append("""<sheets>""")
        sheets.forEachIndexed { idx, s ->
            append("""<sheet name="${escapeXml(s.name)}" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>""")
        }
        append("""</sheets>""")
        append("""<definedNames>""")
        sheets.forEachIndexed { idx, s ->
            val lastCol = colLetter(s.colWidths.lastIndex.coerceAtLeast(0))
            val lastRow = rowCounts[idx]
            val quotedName = escapeXml("'" + s.name.replace("'", "''") + "'")
            append("""<definedName name="_xlnm.Print_Area" localSheetId="$idx">$quotedName!${'$'}A${'$'}1:${'$'}$lastCol${'$'}$lastRow</definedName>""")
        }
        append("""</definedNames>""")
        append("""</workbook>""")
    }

    private fun buildStylesXml(decimals: Int): String {
        val clamped = decimals.coerceIn(1, 6)
        val dispFmt = "#,##0." + "0".repeat(clamped)
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""" +
            """<numFmts count="2">""" +
            """<numFmt numFmtId="164" formatCode="$dispFmt"/>""" +
            """<numFmt numFmtId="165" formatCode="0.000000E+00"/>""" +
            """</numFmts>""" +
            """<fonts count="2">""" +
            """<font><sz val="10"/><color rgb="FF101D2E"/><name val="Calibri"/></font>""" +
            """<font><b/><sz val="10"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>""" +
            """</fonts>""" +
            """<fills count="3">""" +
            """<fill><patternFill patternType="none"/></fill>""" +
            """<fill><patternFill patternType="gray125"/></fill>""" +
            """<fill><patternFill patternType="solid"><fgColor rgb="FF101D2E"/></patternFill></fill>""" +
            """</fills>""" +
            """<borders count="2">""" +
            """<border><left/><right/><top/><bottom/><diagonal/></border>""" +
            """<border><left style="thin"><color rgb="FFD0D7DE"/></left><right style="thin"><color rgb="FFD0D7DE"/></right><top style="thin"><color rgb="FFD0D7DE"/></top><bottom style="thin"><color rgb="FFD0D7DE"/></bottom><diagonal/></border>""" +
            """</borders>""" +
            """<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>""" +
            """<cellXfs count="5">""" +
            """<xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1"/>""" + // 0: body text
            """<xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1"/>""" + // 1: header
            """<xf numFmtId="164" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1"/>""" + // 2: display decimal
            """<xf numFmtId="165" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1"/>""" + // 3: scientific SI
            """<xf numFmtId="1" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1"/>""" + // 4: integer
            """</cellXfs>""" +
            """</styleSheet>"""
    }
}
