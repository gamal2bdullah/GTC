package com.gamaltankcalc.core.reporting

import com.gamaltankcalc.core.common.AppLanguage
import com.gamaltankcalc.core.engine.CalculationMode
import com.gamaltankcalc.core.engine.CalculationRequest
import com.gamaltankcalc.core.engine.TankCalculationEngine
import com.gamaltankcalc.core.geometry.*
import com.gamaltankcalc.core.units.*
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

class ReportingExportTest {

    private fun sampleSnapshot() = TankCalculationEngine.calculate(
        CalculationRequest(
            tank = TankDefinition(
                id = "t-export",
                projectId = "p-export",
                name = "Aden Diesel Storage TK-204",
                tagNumber = "TK-204",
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
                    wallThickness = EnteredLength(12.0, LengthUnit.MILLIMETER),
                    materialDensity = EnteredDensity(7850.0, DensityUnit.KG_PER_CUBIC_METER)
                ),
                fluid = FluidContentSpec(
                    fluidName = "Diesel",
                    fluidDensity = EnteredDensity(840.0, DensityUnit.KG_PER_CUBIC_METER),
                    referenceTemperature = EnteredTemperature(25.0, TemperatureUnit.CELSIUS)
                ),
                residual = ResidualVolumeSpec(EnteredVolume(120.0, VolumeUnit.LITER))
            ),
            mode = CalculationMode.VOLUME_FROM_LEVEL,
            enteredLiquidLevel = EnteredLength(1.5, LengthUnit.METER),
            generateCapacityTable = true,
            tableIncrementLength = EnteredLength(0.2, LengthUnit.METER)
        )
    )

    @Test
    fun `CSV export follows RFC 4180 invariant decimals and emits companion metadata`() {
        val snap = sampleSnapshot()
        val cfg = ReportExportConfig(
            reportId = "RPT-001",
            reportTitle = "TK-204 Capacity Report",
            projectName = "Aden Refinery Farm, North",
            generatedIsoTimestamp = "2026-11-21T16:30:00Z",
            format = ReportFormat.CSV,
            language = AppLanguage.ARABIC,
            csvLocaleFormatted = false
        )
        val bundle = CsvReportExporter.export(snap, cfg)
        val csvText = bundle.csvBytesUtf8.toString(Charsets.UTF_8)
        val metaText = bundle.companionMetaJsonUtf8.toString(Charsets.UTF_8)

        assertTrue(csvText.contains("\r\n"))
        val lines = csvText.trim().split("\r\n")
        assertTrue(lines.size >= 12)
        assertTrue(lines.first().startsWith("row_index,geometric_level,level_unit"))
        // Even in ARABIC UI language, csvLocaleFormatted = false keeps dot invariant numbers!
        assertTrue(lines[1].startsWith("0,0.000,m,"))
        assertTrue(metaText.contains("\"projectName\": \"Aden Refinery Farm, North\""))
        ReportComplianceVerifier.assertCompliantReportText(metaText)
    }

    @Test
    fun `XLSX export creates genuine 9-sheet OOXML ZIP workbook with numeric cells formulas frozen header and autofilter`() {
        val snap = sampleSnapshot()
        val cfg = ReportExportConfig(
            reportId = "RPT-002",
            reportTitle = "TK-204 Workbook",
            projectName = "Aden Terminal",
            generatedIsoTimestamp = "2026-11-21T16:30:00Z",
            format = ReportFormat.XLSX,
            language = AppLanguage.ARABIC
        )
        val xlsxBytes = StreamingXlsxWorkbookWriter.writeToBytes(snap, cfg)
        // Must start with PK\x03\x04 ZIP signature (NOT CSV disguised as .xlsx!)
        assertEquals('P'.code.toByte(), xlsxBytes[0])
        assertEquals('K'.code.toByte(), xlsxBytes[1])

        val entries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(xlsxBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entries[entry.name] = zis.readBytes().toString(Charsets.UTF_8)
                entry = zis.nextEntry
            }
        }
        assertTrue(entries.containsKey("[Content_Types].xml"))
        assertTrue(entries.containsKey("xl/workbook.xml"))
        assertTrue(entries.containsKey("xl/worksheets/sheet1.xml"))
        assertTrue(entries.containsKey("xl/worksheets/sheet4.xml"))
        assertTrue(entries.containsKey("xl/worksheets/sheet9.xml"))

        val wbXml = entries.getValue("xl/workbook.xml")
        for (sheetName in listOf(
            "Summary", "Tank Inputs", "Geometry", "Capacity Table",
            "Materials &amp; Contents", "Sensor &amp; Datum", "Corrections",
            "Calculation Metadata", "Warnings &amp; Assumptions"
        )) {
            assertTrue("Workbook missing $sheetName", wbXml.contains(sheetName))
        }
        val summarySheet = entries.getValue("xl/worksheets/sheet1.xml")
        assertTrue(summarySheet.contains("<f>MAX(0,B6-B8)</f>"))
        assertTrue(summarySheet.contains("rightToLeft=\"1\""))
        assertTrue(summarySheet.contains("state=\"frozen\""))

        val capTableSheet = entries.getValue("xl/worksheets/sheet4.xml")
        assertTrue(capTableSheet.contains("t=\"n\""))
        assertTrue(capTableSheet.contains("<autoFilter"))
    }

    @Test
    fun `Arabic BiDi shaper produces connected presentation glyphs and preserves LTR numbers`() {
        val shaped = ArabicBidiShaper.shapeForPdfVisualOrder("خزان TK-204 سعة 125.5 m³", defaultRtl = true)
        assertTrue(shaped.isNotBlank())
        assertTrue(shaped.contains("TK-204"))
        assertTrue(shaped.contains("125.5"))
        // Should contain contextual Arabic presentation form glyphs (U+FE80..U+FEFC)
        assertTrue(shaped.any { it.code in 0xFE80..0xFEFC })
    }
}
