package com.gamaltankcalc.data.repositories

import android.content.Context
import com.gamaltankcalc.core.common.AppLanguage
import com.gamaltankcalc.core.common.NumberFormatters
import com.gamaltankcalc.core.common.VersionMetadata
import com.gamaltankcalc.core.engine.CalculationSnapshot
import com.gamaltankcalc.core.geometry.*
import com.gamaltankcalc.core.reporting.*
import com.gamaltankcalc.core.units.*
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import kotlin.math.max
import kotlin.math.min

/**
 * High-precision multi-page A4 vector PDF 1.7 engineering report generator.
 *
 * Uses PDFBox-Android with embedded subsetted TrueType Unicode font (`DejaVuSans.ttf`)
 * and deterministic Arabic contextual glyph shaping + BiDi visual ordering.
 */
object VectorPdfReportGenerator {

    private const val PAGE_W = 595.28f
    private const val PAGE_H = 841.89f
    private const val MARGIN_X = 36f
    private const val CONTENT_W = PAGE_W - 2f * MARGIN_X
    private const val TOP_CONTENT_Y = PAGE_H - 78f
    private const val BOTTOM_MARGIN_Y = 52f

    fun generateToBytes(
        context: Context,
        snapshot: CalculationSnapshot,
        config: ReportExportConfig
    ): ByteArray {
        val baos = ByteArrayOutputStream()
        generateToStream(context, snapshot, config, baos)
        return baos.toByteArray()
    }

    fun generateToStream(
        context: Context,
        snapshot: CalculationSnapshot,
        config: ReportExportConfig,
        outputStream: OutputStream
    ) {
        require(snapshot.status.isUsableResult) {
            "Cannot generate PDF report for non-usable calculation status: ${snapshot.status}"
        }
        PDFBoxResourceLoader.init(context.applicationContext)

        val lang = config.language
        val isAr = lang == AppLanguage.ARABIC
        val u = config.units
        val dec = config.decimalPrecision
        val tank = snapshot.request.tank
        val spec = tank.geometry

        ReportComplianceVerifier.assertCompliantReportText(config.reportTitle)

        PDDocument().use { doc ->
            doc.documentInformation.apply {
                title = config.reportTitle
                author = config.preparedBy.ifBlank { VersionMetadata.PRODUCT_NAME }
                creator = "${VersionMetadata.PRODUCT_NAME} ${VersionMetadata.APP_VERSION}"
                subject = "Geometric Tank Capacity & Liquid Volume Engineering Report (Non-Certified)"
            }

            val font = context.assets.open("fonts/DejaVuSans.ttf").use { fontStream ->
                PDType0Font.load(doc, fontStream, true)
            }

            val pages = mutableListOf<PDPage>()
            var currentStream: PDPageContentStream? = null
            var cursorY = TOP_CONTENT_Y

            fun shape(text: String): String =
                ArabicBidiShaper.shapeForPdfVisualOrder(text, defaultRtl = isAr)

            fun textWidth(shaped: String, fontSize: Float): Float =
                runCatching { font.getStringWidth(shaped) / 1000f * fontSize }.getOrDefault(shaped.length * fontSize * 0.52f)

            fun drawAlignedText(
                cs: PDPageContentStream,
                logicalText: String,
                xLeft: Float,
                boxWidth: Float,
                yBaseline: Float,
                fontSize: Float,
                alignRight: Boolean = isAr,
                r: Float = 0.06f,
                g: Float = 0.11f,
                b: Float = 0.18f
            ) {
                val safeLogical = sanitizeGlyphs(logicalText, font)
                val shaped = shape(safeLogical)
                var effectiveSize = fontSize
                var w = textWidth(shaped, effectiveSize)
                if (w > boxWidth && boxWidth > 10f) {
                    effectiveSize = (fontSize * (boxWidth / w)).coerceAtLeast(5.5f)
                    w = textWidth(shaped, effectiveSize)
                }
                val drawX = if (alignRight) (xLeft + boxWidth - w).coerceAtLeast(xLeft) else xLeft
                cs.setNonStrokingColor(r, g, b)
                cs.beginText()
                cs.setFont(font, effectiveSize)
                cs.newLineAtOffset(drawX, yBaseline)
                cs.showText(shaped)
                cs.endText()
            }

            fun startNewPage(): PDPageContentStream {
                currentStream?.close()
                val page = PDPage(PDRectangle.A4)
                doc.addPage(page)
                pages += page
                val cs = PDPageContentStream(doc, page)
                currentStream = cs

                // Draw Industrial Header Banner
                cs.setNonStrokingColor(0.063f, 0.114f, 0.180f)
                cs.addRect(0f, PAGE_H - 62f, PAGE_W, 62f)
                cs.fill()

                val headerMain = if (isAr) {
                    "تقرير هندسي لسعة الخزان وحجم السائل — ${VersionMetadata.PRODUCT_NAME} v${VersionMetadata.APP_VERSION}"
                } else {
                    "${VersionMetadata.PRODUCT_NAME} v${VersionMetadata.APP_VERSION} — Geometric Tank Engineering Report"
                }
                val headerSub = if (isAr) {
                    "نموذج حساب هندسي قياسي — ليس شهادة معايرة رسمية أو قانونية | الرمز: ${tank.tagNumber.ifBlank { tank.name }} | التقرير: ${config.reportId}"
                } else {
                    "Calculated via GamalTankCalc V4 Model — NOT an Official Calibration Certificate | Tag: ${tank.tagNumber.ifBlank { tank.name }} | ID: ${config.reportId}"
                }
                drawAlignedText(cs, headerMain, MARGIN_X, CONTENT_W, PAGE_H - 26f, 11f, isAr, 1f, 1f, 1f)
                drawAlignedText(cs, headerSub, MARGIN_X, CONTENT_W, PAGE_H - 45f, 7.8f, isAr, 0.78f, 0.88f, 0.95f)

                cursorY = TOP_CONTENT_Y
                return cs
            }

            fun ensureSpace(neededHeight: Float): PDPageContentStream {
                if (currentStream == null || cursorY - neededHeight < BOTTOM_MARGIN_Y) {
                    return startNewPage()
                }
                return currentStream!!
            }

            fun drawSectionHeader(titleEn: String, titleAr: String) {
                val cs = ensureSpace(28f)
                cursorY -= 6f
                cs.setNonStrokingColor(0.91f, 0.94f, 0.97f)
                cs.addRect(MARGIN_X, cursorY - 16f, CONTENT_W, 18f)
                cs.fill()
                cs.setStrokingColor(0.08f, 0.45f, 0.56f)
                cs.setLineWidth(1.5f)
                if (isAr) {
                    cs.moveTo(MARGIN_X + CONTENT_W, cursorY + 2f)
                    cs.lineTo(MARGIN_X + CONTENT_W, cursorY - 16f)
                } else {
                    cs.moveTo(MARGIN_X, cursorY + 2f)
                    cs.lineTo(MARGIN_X, cursorY - 16f)
                }
                cs.stroke()
                drawAlignedText(cs, if (isAr) titleAr else titleEn, MARGIN_X + 6f, CONTENT_W - 12f, cursorY - 11f, 9.5f, isAr, 0.06f, 0.18f, 0.28f)
                cursorY -= 22f
            }

            fun drawKeyValueGrid(pairs: List<Pair<String, String>>) {
                for (pair in pairs.chunked(2)) {
                    val cs = ensureSpace(16f)
                    val colW = (CONTENT_W - 12f) / 2f
                    pair.forEachIndexed { idx, (k, v) ->
                        val colX = if (isAr) {
                            if (idx == 0) MARGIN_X + colW + 12f else MARGIN_X
                        } else {
                            if (idx == 0) MARGIN_X else MARGIN_X + colW + 12f
                        }
                        cs.setStrokingColor(0.85f, 0.88f, 0.91f)
                        cs.setLineWidth(0.5f)
                        cs.addRect(colX, cursorY - 13f, colW, 15f)
                        cs.stroke()
                        val line = "$k: $v"
                        drawAlignedText(cs, line, colX + 4f, colW - 8f, cursorY - 9f, 8.2f, isAr)
                    }
                    cursorY -= 16f
                }
                cursorY -= 4f
            }

            startNewPage()

            // 1. Metadata
            if (ReportSection.PROJECT_AND_TANK_METADATA in config.sections) {
                drawSectionHeader("1. Project, Site & Tank Identification", "١. تعريف المشروع والموقع والخزان")
                drawKeyValueGrid(
                    listOf(
                        (if (isAr) "عنوان التقرير" else "Report Title") to config.reportTitle,
                        (if (isAr) "المشروع" else "Project") to config.projectName,
                        (if (isAr) "الموقع / المنشأة" else "Site / Facility") to config.siteName.ifBlank { "-" },
                        (if (isAr) "المالك / العميل" else "Owner / Client") to config.clientOrOwner.ifBlank { "-" },
                        (if (isAr) "اسم الخزان" else "Tank Name") to tank.name,
                        (if (isAr) "رمز الخزان" else "Tank Tag") to tank.tagNumber.ifBlank { "-" },
                        (if (isAr) "عائلة الشكل الهندسي" else "Geometry Family") to GeometryCatalogue.byFamily(spec.familyId).title.get(lang),
                        (if (isAr) "تاريخ الإنشاء" else "Generated At") to config.generatedIsoTimestamp
                    )
                )
            }

            // 2. Calculation Summary
            if (ReportSection.CALCULATION_SUMMARY in config.sections) {
                drawSectionHeader("2. Calculation Summary & Volumes", "٢. ملخص نتائج الحساب والأحجام")
                fun fmtV(m3: Double?) = m3?.let { "${NumberFormatters.formatInvariant(Volume(it).inUnit(u.volumeUnit), dec)} ${u.volumeUnit.symbolEn}" } ?: "N/A"
                fun fmtL(m: Double?) = m?.let { "${NumberFormatters.formatInvariant(Length(it).inUnit(u.lengthUnit), dec)} ${u.lengthUnit.symbolEn}" } ?: "N/A"
                fun fmtA(m2: Double?) = m2?.let { "${NumberFormatters.formatInvariant(Area(it).inUnit(u.areaUnit), dec)} ${u.areaUnit.symbolEn}" } ?: "N/A"
                fun fmtM(kg: Double?) = kg?.let { "${NumberFormatters.formatInvariant(Mass(it).inUnit(u.massUnit), dec)} ${u.massUnit.symbolEn}" } ?: "N/A"

                drawKeyValueGrid(
                    listOf(
                        (if (isAr) "حالة الحساب" else "Status") to (if (isAr) snapshot.status.labelAr else snapshot.status.labelEn),
                        (if (isAr) "السعة الهندسية الكلية" else "Total Geometric Capacity") to fmtV(snapshot.totalCapacityM3),
                        (if (isAr) "منسوب السائل المحسوب" else "Evaluated Liquid Level") to fmtL(snapshot.evaluatedGeometricLevelMeters),
                        (if (isAr) "نسبة الامتلاء" else "Fill Percentage") to "${NumberFormatters.formatInvariant((snapshot.fillFraction ?: 0.0) * 100.0, 2)} %",
                        (if (isAr) "حجم السائل الحالي" else "Current Liquid Volume") to fmtV(snapshot.partialGeometricVolumeM3),
                        (if (isAr) "الحجم القابل للسحب" else "Usable Volume") to fmtV(snapshot.usablePartialVolumeM3),
                        (if (isAr) "الحجم الفارغ (Ullage)" else "Ullage (Empty) Volume") to fmtV(snapshot.ullageVolumeM3),
                        (if (isAr) "الحجم الميت / المتبقي" else "Residual / Dead Volume") to fmtV(snapshot.deadVolumeM3),
                        (if (isAr) "المساحة المبللة بالسائل" else "Wetted Surface Area") to fmtA(snapshot.wettedSurfaceAreaM2),
                        (if (isAr) "مساحة السطح الحر" else "Free-Surface Area") to fmtA(snapshot.freeSurfaceAreaM2),
                        (if (isAr) "المساحة الداخلية الكلية" else "Total Internal Area") to fmtA(snapshot.totalInternalSurfaceAreaM2),
                        (if (isAr) "كتلة السائل الحالية" else "Current Liquid Mass") to fmtM(snapshot.currentLiquidMassKg)
                    )
                )
            }

            // 3. Vector 2D Engineering Elevation Diagram + Capacity Curve Side-by-Side or Stacked
            if (ReportSection.GEOMETRY_DIAGRAM in config.sections && spec !is TankGeometrySpec.PlannedUnsupported) {
                drawSectionHeader("3. Vector 2D Engineering Elevation & Fill Plane", "٣. المخطط الهندسي المتجه ومنسوب السائل")
                val boxH = 148f
                val cs = ensureSpace(boxH + 10f)
                val boxYBottom = cursorY - boxH
                cs.setNonStrokingColor(0.98f, 0.99f, 1.0f)
                cs.addRect(MARGIN_X, boxYBottom, CONTENT_W, boxH)
                cs.fill()
                cs.setStrokingColor(0.75f, 0.81f, 0.87f)
                cs.setLineWidth(0.7f)
                cs.addRect(MARGIN_X, boxYBottom, CONTENT_W, boxH)
                cs.stroke()

                val wallT = tank.wallMaterial.wallThickness?.toCanonical()?.meters ?: 0.0
                val assembly = CanonicalGeometryBuilder.buildInternalAssembly(spec, wallT)
                val sOrigin = if (tank.sensor.enabled) {
                    Point3D(
                        tank.sensor.positionX.toCanonical().meters,
                        tank.sensor.positionY.toCanonical().meters,
                        tank.sensor.positionZ.toCanonical().meters
                    )
                } else null
                val sEnd = if (sOrigin != null) {
                    Point3D(sOrigin.x, sOrigin.y + assembly.totalVerticalSpan, sOrigin.z)
                } else null
                val diag = TankVisualizationModelGenerator.generate2DDiagram(
                    assembly = assembly,
                    liquidHeightMeters = snapshot.evaluatedGeometricLevelMeters ?: 0.0,
                    sensorLocalOrigin = sOrigin,
                    sensorLocalEnd = sEnd
                )

                val outline = diag.outlinePolygonWorldXY
                val minX = diag.worldXMin
                val maxX = diag.worldXMax
                val minY = diag.worldYMin
                val maxY = diag.worldYMax
                val spanX = max(1e-4f, maxX - minX)
                val spanY = max(1e-4f, maxY - minY)
                val pad = 18f
                val availW = CONTENT_W - 2f * pad
                val availH = boxH - 2f * pad
                val scale = min(availW / spanX, availH / spanY)
                val offsetX = MARGIN_X + pad + (availW - spanX * scale) * 0.5f
                val offsetY = boxYBottom + pad + (availH - spanY * scale) * 0.5f

                fun mapX(wx: Float) = offsetX + (wx - minX) * scale
                fun mapY(wy: Float) = offsetY + (wy - minY) * scale

                // Draw clipped/wetted liquid polygon
                val liqY = diag.liquidLevelWorldY
                if (liqY > minY + 1e-5f && outline.size >= 3) {
                    val clipped = clipPolygonBelowY(outline, liqY)
                    if (clipped.size >= 3) {
                        cs.setNonStrokingColor(0.14f, 0.58f, 0.68f)
                        cs.moveTo(mapX(clipped[0].x), mapY(clipped[0].y))
                        for (k in 1 until clipped.size) {
                            cs.lineTo(mapX(clipped[k].x), mapY(clipped[k].y))
                        }
                        cs.closePath()
                        cs.fill()
                    }
                    cs.setStrokingColor(0.05f, 0.36f, 0.45f)
                    cs.setLineWidth(1.1f)
                    cs.moveTo(mapX(minX), mapY(liqY.coerceIn(minY, maxY)))
                    cs.lineTo(mapX(maxX), mapY(liqY.coerceIn(minY, maxY)))
                    cs.stroke()
                }

                // Draw shell contour
                if (outline.size >= 3) {
                    cs.setStrokingColor(0.08f, 0.16f, 0.26f)
                    cs.setLineWidth(1.4f)
                    cs.moveTo(mapX(outline[0].x), mapY(outline[0].y))
                    for (k in 1 until outline.size) {
                        cs.lineTo(mapX(outline[k].x), mapY(outline[k].y))
                    }
                    cs.closePath()
                    cs.stroke()
                }

                // Draw weld seams
                cs.setStrokingColor(0.45f, 0.52f, 0.60f)
                cs.setLineWidth(0.6f)
                for (seam in diag.weldSeamSegmentsWorldXY) {
                    val a = seam.first
                    val b = seam.second
                    cs.moveTo(mapX(a.x), mapY(a.y))
                    cs.lineTo(mapX(b.x), mapY(b.y))
                    cs.stroke()
                }

                // Draw sensor axis if enabled
                diag.sensorLineWorldXY?.let { sLine ->
                    val s0 = sLine.first
                    val s1 = sLine.second
                    cs.setStrokingColor(0.85f, 0.46f, 0.04f)
                    cs.setLineWidth(1.2f)
                    cs.moveTo(mapX(s0.x), mapY(s0.y))
                    cs.lineTo(mapX(s1.x), mapY(s1.y))
                    cs.stroke()
                }

                drawAlignedText(
                    cs,
                    "Span = ${NumberFormatters.formatInvariant(Length(assembly.totalVerticalSpan).inUnit(u.lengthUnit), dec)} ${u.lengthUnit.symbolEn} | Basis: ${spec.dimensionBasis.name}",
                    MARGIN_X + 6f,
                    CONTENT_W - 12f,
                    boxYBottom + 5f,
                    7.5f,
                    alignRight = false,
                    0.25f, 0.32f, 0.40f
                )
                cursorY = boxYBottom - 8f
            }

            // 4. Vector Capacity Curve Chart
            if (ReportSection.CAPACITY_CURVE_CHART in config.sections && snapshot.capacityTable.size >= 2) {
                drawSectionHeader("4. Level-to-Volume Capacity Curve", "٤. منحنى العلاقة بين الارتفاع والحجم")
                val chartH = 128f
                val cs = ensureSpace(chartH + 10f)
                val boxBottom = cursorY - chartH
                cs.setNonStrokingColor(0.99f, 0.995f, 1.0f)
                cs.addRect(MARGIN_X, boxBottom, CONTENT_W, chartH)
                cs.fill()
                cs.setStrokingColor(0.75f, 0.81f, 0.87f)
                cs.setLineWidth(0.7f)
                cs.addRect(MARGIN_X, boxBottom, CONTENT_W, chartH)
                cs.stroke()

                val plotLeft = MARGIN_X + 42f
                val plotRight = MARGIN_X + CONTENT_W - 18f
                val plotBottom = boxBottom + 20f
                val plotTop = cursorY - 14f
                val plotW = plotRight - plotLeft
                val plotH = plotTop - plotBottom

                // Grid lines
                cs.setStrokingColor(0.88f, 0.91f, 0.94f)
                cs.setLineWidth(0.4f)
                for (g in 0..4) {
                    val gy = plotBottom + plotH * (g / 4f)
                    cs.moveTo(plotLeft, gy)
                    cs.lineTo(plotRight, gy)
                    val gx = plotLeft + plotW * (g / 4f)
                    cs.moveTo(gx, plotBottom)
                    cs.lineTo(gx, plotTop)
                }
                cs.stroke()

                val maxH = max(1e-9, snapshot.maxVerticalSpanMeters ?: 1.0)
                val maxV = max(1e-9, snapshot.totalCapacityM3 ?: 1.0)
                cs.setStrokingColor(0.06f, 0.45f, 0.56f)
                cs.setLineWidth(1.5f)
                snapshot.capacityTable.forEachIndexed { idx, row ->
                    val px = plotLeft + ((row.geometricLevelMeters / maxH).toFloat().coerceIn(0f, 1f)) * plotW
                    val py = plotBottom + ((row.geometricVolumeM3 / maxV).toFloat().coerceIn(0f, 1f)) * plotH
                    if (idx == 0) cs.moveTo(px, py) else cs.lineTo(px, py)
                }
                cs.stroke()

                // Operating point marker
                val opH = snapshot.evaluatedGeometricLevelMeters ?: 0.0
                val opV = snapshot.partialGeometricVolumeM3 ?: 0.0
                val opX = plotLeft + ((opH / maxH).toFloat().coerceIn(0f, 1f)) * plotW
                val opY = plotBottom + ((opV / maxV).toFloat().coerceIn(0f, 1f)) * plotH
                cs.setNonStrokingColor(0.85f, 0.46f, 0.04f)
                cs.addRect(opX - 2.5f, opY - 2.5f, 5f, 5f)
                cs.fill()

                drawAlignedText(
                    cs,
                    "X: Level (0 .. ${NumberFormatters.formatInvariant(Length(maxH).inUnit(u.lengthUnit), 2)} ${u.lengthUnit.symbolEn})   |   Y: Volume (0 .. ${NumberFormatters.formatInvariant(Volume(maxV).inUnit(u.volumeUnit), 2)} ${u.volumeUnit.symbolEn})",
                    plotLeft,
                    plotW,
                    boxBottom + 6f,
                    7.4f,
                    alignRight = false
                )
                cursorY = boxBottom - 8f
            }

            // 5. Dimensions, Orientation/Sensor, Materials & Solver Metadata
            if (ReportSection.DIMENSIONS_AND_BASIS in config.sections ||
                ReportSection.ORIENTATION_SENSOR_DATUM in config.sections ||
                ReportSection.MATERIALS_AND_CONTENTS in config.sections ||
                ReportSection.ENGINE_AND_SOLVER_METADATA in config.sections
            ) {
                drawSectionHeader("5. Geometry Basis, Sensor, Materials & Engine Metadata", "٥. أساس الأبعاد والحساس والمواد وبيانات المحرك")
                drawKeyValueGrid(
                    listOf(
                        (if (isAr) "أساس الأبعاد" else "Dimension Basis") to (if (isAr) spec.dimensionBasis.labelAr else spec.dimensionBasis.labelEn),
                        (if (isAr) "الوضع والميل" else "Orientation / Tilt") to "${if (isAr) spec.orientation.labelAr else spec.orientation.labelEn} (${NumberFormatters.formatInvariant(spec.inclination.toCanonical().inDegrees(), 2)} deg)",
                        (if (isAr) "وضع الحساس" else "Sensor Axis") to if (tank.sensor.enabled) (if (isAr) tank.sensor.axisMode.labelAr else tank.sensor.axisMode.labelEn) else (if (isAr) "غير مفعل (من القاع)" else "Disabled (Bottom Datum)"),
                        (if (isAr) "مادة الجدار" else "Shell Material") to "${tank.wallMaterial.materialName} (${tank.wallMaterial.wallThickness?.let { "${it.value} ${it.unit.symbolEn}" } ?: "thin-wall"})",
                        (if (isAr) "السائل والكثافة" else "Fluid & Density") to "${tank.fluid.fluidName} (${tank.fluid.fluidDensity?.let { "${it.value} ${it.unit.symbolEn}" } ?: "unspecified"})",
                        (if (isAr) "طريقة الحل" else "Solver Method") to (if (isAr) snapshot.solverMethod.labelAr else snapshot.solverMethod.labelEn),
                        (if (isAr) "إصدار المحرك" else "Engine Version") to "${snapshot.engineVersion} (${snapshot.engineBuildId})",
                        (if (isAr) "معرف اللقطة" else "Snapshot ID") to snapshot.snapshotId
                    )
                )
            }

            // 6. Warnings & Assumptions
            if (ReportSection.WARNINGS_AND_ASSUMPTIONS in config.sections) {
                drawSectionHeader("6. Engineering Assumptions, Warnings & Exclusions", "٦. الافتراضات الهندسية والتنبيهات والاستثناءات")
                val bullets = buildList {
                    for (issue in snapshot.issues) add("[${issue.severity.name}] ${issue.message.get(lang)}")
                    for (asm in snapshot.assumptions) add(asm.get(lang))
                    add(
                        if (isAr) {
                            "تنبيه قياسي: حُسبت هذه القيم هندسياً بواسطة نموذج GamalTankCalc V4 ولا تُعد شهادة معايرة رسمية أو قانونية."
                        } else {
                            "Metrology Notice: Calculated geometrically via GamalTankCalc V4 model; NOT an official or custody-transfer calibration certificate."
                        }
                    )
                }
                for (line in bullets) {
                    val cs = ensureSpace(14f)
                    drawAlignedText(cs, "• $line", MARGIN_X + 4f, CONTENT_W - 8f, cursorY - 10f, 7.6f, isAr)
                    cursorY -= 13f
                }
                cursorY -= 4f
            }

            // 7. Paginated Capacity Table
            if (ReportSection.CAPACITY_TABLE in config.sections && snapshot.capacityTable.isNotEmpty()) {
                drawSectionHeader("7. Height-to-Volume Capacity Table", "٧. جدول السعة التفصيلي (الارتفاع مقابل الحجم)")
                val rows = if (config.fullCapacityTable) {
                    snapshot.capacityTable
                } else {
                    snapshot.capacityTable.take(config.maxPreviewTableRows)
                }

                val colFractions = floatArrayOf(0.08f, 0.16f, 0.20f, 0.20f, 0.20f, 0.16f)
                val headers = listOf(
                    "#",
                    "Level (${u.lengthUnit.symbolEn})",
                    "Geom Vol (${u.volumeUnit.symbolEn})",
                    "Usable (${u.volumeUnit.symbolEn})",
                    "Ullage (${u.volumeUnit.symbolEn})",
                    "Fill (%)"
                )

                fun drawTableHeader(cs: PDPageContentStream) {
                    cs.setNonStrokingColor(0.08f, 0.16f, 0.26f)
                    cs.addRect(MARGIN_X, cursorY - 15f, CONTENT_W, 15f)
                    cs.fill()
                    var cx = MARGIN_X
                    headers.forEachIndexed { idx, hText ->
                        val cw = CONTENT_W * colFractions[idx]
                        drawAlignedText(cs, hText, cx + 3f, cw - 6f, cursorY - 11f, 7.6f, alignRight = false, 1f, 1f, 1f)
                        cx += cw
                    }
                    cursorY -= 15f
                }

                var tcs = ensureSpace(34f)
                drawTableHeader(tcs)

                rows.forEachIndexed { rowIdx, r ->
                    if (cursorY - 13.5f < BOTTOM_MARGIN_Y) {
                        tcs = startNewPage()
                        drawTableHeader(tcs)
                    }
                    if (rowIdx % 2 == 1) {
                        tcs.setNonStrokingColor(0.955f, 0.97f, 0.985f)
                        tcs.addRect(MARGIN_X, cursorY - 13f, CONTENT_W, 13f)
                        tcs.fill()
                    }
                    tcs.setStrokingColor(0.86f, 0.89f, 0.92f)
                    tcs.setLineWidth(0.35f)
                    tcs.addRect(MARGIN_X, cursorY - 13f, CONTENT_W, 13f)
                    tcs.stroke()

                    val vals = listOf(
                        r.index.toString(),
                        NumberFormatters.formatInvariant(Length(r.geometricLevelMeters).inUnit(u.lengthUnit), dec),
                        NumberFormatters.formatInvariant(Volume(r.geometricVolumeM3).inUnit(u.volumeUnit), dec),
                        NumberFormatters.formatInvariant(Volume(r.usableVolumeM3).inUnit(u.volumeUnit), dec),
                        NumberFormatters.formatInvariant(Volume(r.ullageVolumeM3).inUnit(u.volumeUnit), dec),
                        NumberFormatters.formatInvariant(r.fillPercent, 2)
                    )
                    var cx = MARGIN_X
                    vals.forEachIndexed { idx, cellVal ->
                        val cw = CONTENT_W * colFractions[idx]
                        drawAlignedText(tcs, cellVal, cx + 3f, cw - 6f, cursorY - 9.5f, 7.5f, alignRight = false)
                        cx += cw
                    }
                    cursorY -= 13f
                }
                cursorY -= 8f
            }

            // 8. Unsigned Engineering Review Block (never fabricates reviewer or signature!)
            if (ReportSection.REVIEW_SIGN_OFF_BLOCK in config.sections) {
                val cs = ensureSpace(56f)
                drawSectionHeader("8. Engineering Review Sign-Off (Unsigned)", "٨. خانة المراجعة الهندسية المستقلة (غير موقعة)")
                drawKeyValueGrid(
                    listOf(
                        (if (isAr) "إعداد" else "Prepared By") to config.preparedBy.ifBlank { if (isAr) "مستخدم محلي (غير موقع)" else "Local User (Unsigned)" },
                        (if (isAr) "المراجعة المستقلة" else "Independent Reviewer") to (if (isAr) "[فراغ للمراجعة اليدوية — غير معتمد تلقائياً]" else "[Blank for Manual Review — Not Auto-Approved]"),
                        (if (isAr) "التوقيع" else "Signature") to "____________________________",
                        (if (isAr) "التاريخ" else "Review Date") to "____ / ____ / ________"
                    )
                )
            }

            currentStream?.close()

            // Stamp Page X of Y footers across all pages
            val totalPages = pages.size
            pages.forEachIndexed { idx, page ->
                PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { fcs ->
                    fcs.setStrokingColor(0.80f, 0.84f, 0.88f)
                    fcs.setLineWidth(0.6f)
                    fcs.moveTo(MARGIN_X, 38f)
                    fcs.lineTo(PAGE_W - MARGIN_X, 38f)
                    fcs.stroke()

                    val leftFooter = "${VersionMetadata.PRODUCT_NAME} ${VersionMetadata.APP_VERSION} | Engine ${snapshot.engineVersion} | ${config.generatedIsoTimestamp}"
                    val rightFooter = if (isAr) "صفحة ${idx + 1} من $totalPages" else "Page ${idx + 1} of $totalPages"
                    drawAlignedText(fcs, leftFooter, MARGIN_X, CONTENT_W * 0.72f, 24f, 7.2f, alignRight = false, 0.35f, 0.42f, 0.49f)
                    drawAlignedText(fcs, rightFooter, MARGIN_X + CONTENT_W * 0.72f, CONTENT_W * 0.28f, 24f, 7.5f, alignRight = true, 0.20f, 0.28f, 0.36f)
                }
            }

            doc.save(outputStream)
        }
    }

    private fun clipPolygonBelowY(poly: List<Point2D>, clipY: Float): List<Point2D> {
        if (poly.isEmpty()) return emptyList()
        val out = ArrayList<Point2D>(poly.size + 4)
        var prev = poly.last()
        var prevIn = prev.y <= clipY
        for (curr in poly) {
            val currIn = curr.y <= clipY
            if (currIn) {
                if (!prevIn) {
                    val dy = curr.y - prev.y
                    val t = if (kotlin.math.abs(dy) > 1e-8f) (clipY - prev.y) / dy else 0f
                    out += Point2D(prev.x + t * (curr.x - prev.x), clipY)
                }
                out += curr
            } else if (prevIn) {
                val dy = curr.y - prev.y
                val t = if (kotlin.math.abs(dy) > 1e-8f) (clipY - prev.y) / dy else 0f
                out += Point2D(prev.x + t * (curr.x - prev.x), clipY)
            }
            prev = curr
            prevIn = currIn
        }
        return out
    }

    private fun sanitizeGlyphs(text: String, font: PDType0Font): String = buildString(text.length) {
        for (ch in text) {
            if (ch == '\n' || ch == '\r' || ch == '\t') {
                append(' ')
            } else {
                val encodable = runCatching { font.encode(ch.toString()); true }.getOrDefault(false)
                append(if (encodable) ch else '?')
            }
        }
    }
}
