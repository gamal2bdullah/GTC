package com.gamaltankcalc.core.engine

import com.gamaltankcalc.core.common.*
import com.gamaltankcalc.core.geometry.*
import com.gamaltankcalc.core.units.*
import com.gamaltankcalc.core.validation.TankGeometryValidator
import kotlinx.serialization.Serializable
import kotlin.math.*

@Serializable
enum class CalculationMode(val labelEn: String, val labelAr: String) {
    VOLUME_FROM_LEVEL("Volume from Liquid Level (Forward)", "حساب الحجم من منسوب السائل (أمامي)"),
    LEVEL_FROM_VOLUME("Liquid Level from Target Volume (Inverse)", "حساب منسوب السائل من الحجم المستهدف (عكسي)"),
    FULL_CAPACITY_ONLY("Full Geometric Capacity & Mass Summary", "السعة الهندسية الكلية وملخص الكتل فقط")
}

@Serializable
enum class SolverMethodUsed(val labelEn: String, val labelAr: String) {
    CLOSED_FORM_ANALYTICAL("Closed-Form Exact Analytical Equations", "معادلات تحليلية مغلقة تامة الدقة"),
    HYBRID_ANALYTICAL_AND_GAUSS_KRONROD_G7K15(
        "Hybrid Closed-Form + Adaptive Gauss-Kronrod (G7-K15) Quadrature",
        "تكامل جاوس-كرونرود التكيفي (G7-K15) المقترن بالمعادلات التحليلية"
    ),
    BRENT_INVERSE_ON_HYBRID_SOLVER(
        "Safeguarded Brent-Dekker Root Solver over Validated Forward Model",
        "خوارزمية برينت-ديكر العكسية المضمونة فوق النموذج الأمامي"
    ),
    NONE_REJECTED("Rejected / Not Evaluated", "مرفوض / لم يُنفذ")
}

@Serializable
data class CalculationRequest(
    val tank: TankDefinition,
    val mode: CalculationMode = CalculationMode.VOLUME_FROM_LEVEL,
    val enteredLiquidLevel: EnteredLength? = null,
    val levelIsSensorReading: Boolean = false,
    val enteredTargetVolume: EnteredVolume? = null,
    val generateCapacityTable: Boolean = true,
    val tableIncrementLength: EnteredLength = EnteredLength(0.1, LengthUnit.METER),
    val maxTableRows: Int = 1000,
    val relativeTolerance: Double = 1.0e-9
)

@Serializable
data class CapacityTableRow(
    val index: Int,
    val geometricLevelMeters: Double,
    val sensorReadingMeters: Double?,
    val geometricVolumeM3: Double,
    val usableVolumeM3: Double,
    val ullageVolumeM3: Double,
    val fillPercent: Double,
    val wettedAreaM2: Double,
    val freeSurfaceAreaM2: Double
)

@Serializable
data class LevelEvaluationSlice(
    val geometricLevelMeters: Double,
    val geometricVolumeM3: Double,
    val wettedAreaM2: Double,
    val freeSurfaceAreaM2: Double,
    val numericalErrorEstimateM3: Double,
    val converged: Boolean
)

@Serializable
data class CalculationSnapshot(
    val snapshotId: String,
    val projectId: String,
    val tankId: String,
    val tankRevision: Int,
    val createdAtEpochMillis: Long,
    val engineVersion: String = VersionMetadata.ENGINE_VERSION,
    val engineBuildId: String = VersionMetadata.ENGINE_BUILD_ID,
    val geometrySchemaVersion: Int = VersionMetadata.GEOMETRY_SCHEMA_VERSION,
    val snapshotSchemaVersion: Int = VersionMetadata.SNAPSHOT_SCHEMA_VERSION,
    val request: CalculationRequest,
    val status: CalculationStatus,
    val solverMethod: SolverMethodUsed,
    val relativeToleranceUsed: Double,
    val estimatedVolumeErrorM3: Double,
    val independentCrossCheckDeltaM3: Double?,
    // Canonical SI outputs (null when status is non-usable)
    val totalCapacityM3: Double?,
    val maxVerticalSpanMeters: Double?,
    val evaluatedGeometricLevelMeters: Double?,
    val evaluatedSensorReadingMeters: Double?,
    val partialGeometricVolumeM3: Double?,
    val deadVolumeM3: Double?,
    val usablePartialVolumeM3: Double?,
    val usableTotalCapacityM3: Double?,
    val ullageVolumeM3: Double?,
    val fillFraction: Double?,
    val wettedSurfaceAreaM2: Double?,
    val freeSurfaceAreaM2: Double?,
    val totalInternalSurfaceAreaM2: Double?,
    val outerEnvelopeSurfaceAreaM2: Double?,
    val wallMaterialVolumeM3: Double?,
    val emptyTankMassKg: Double?,
    val currentLiquidMassKg: Double?,
    val fullLiquidMassKg: Double?,
    val grossCurrentMassKg: Double?,
    val grossFullMassKg: Double?,
    val capacityTable: List<CapacityTableRow> = emptyList(),
    val issues: List<ValidationIssue> = emptyList(),
    val assumptions: List<BilingualText> = emptyList(),
    val userNote: String = ""
)

object TankCalculationEngine {

    fun calculate(
        request: CalculationRequest,
        snapshotId: String = "snap-${System.currentTimeMillis()}",
        timestampMillis: Long = System.currentTimeMillis(),
        userNote: String = ""
    ): CalculationSnapshot {
        val tank = request.tank
        val wallMeters = tank.wallMaterial.wallThickness?.toCanonical()?.meters ?: 0.0

        // Pre-validate basic geometry first (without level bounds if sensor conversion is needed)
        val baseValidation = TankGeometryValidator.validateTankDefinition(
            tank = tank,
            requestedLiquidLevelMeters = null,
            requestedTargetVolumeM3 = if (request.mode == CalculationMode.LEVEL_FROM_VOLUME) {
                request.enteredTargetVolume?.toCanonical()?.cubicMeters ?: Double.NaN
            } else null,
            tableStepMeters = if (request.generateCapacityTable) {
                request.tableIncrementLength.toCanonical().meters
            } else null
        )

        if (!baseValidation.isSupported) {
            return rejectedSnapshot(
                snapshotId, timestampMillis, request, userNote,
                CalculationStatus.UNSUPPORTED_CONFIGURATION,
                baseValidation.issues
            )
        }
        if (!baseValidation.isValid) {
            return rejectedSnapshot(
                snapshotId, timestampMillis, request, userNote,
                CalculationStatus.INVALID_INPUT,
                baseValidation.issues
            )
        }

        val assembly = CanonicalGeometryBuilder.buildInternalAssembly(tank.geometry, wallMeters)
        val span = assembly.totalVerticalSpan
        val issues = baseValidation.issues.toMutableList()
        val assumptions = buildAssumptionsList(tank, assembly)

        // Compute full geometric capacity & total internal surface area
        val fullEval = evaluateAtGeometricLevel(assembly, span, request.relativeTolerance)
        if (!fullEval.converged || !fullEval.geometricVolumeM3.isFinite()) {
            issues += ValidationIssue(
                code = "FULL_VOLUME_NON_CONVERGENT",
                severity = IssueSeverity.ERROR,
                message = BilingualText(
                    en = "Numerical quadrature did not meet convergence tolerance while computing full tank capacity.",
                    ar = "لم يحقق التكامل العددي دقة التقارب المطلوبة أثناء حساب السعة الكلية للخزان."
                )
            )
            return rejectedSnapshot(
                snapshotId, timestampMillis, request, userNote,
                CalculationStatus.NON_CONVERGENT, issues
            )
        }

        val totalCapM3 = fullEval.geometricVolumeM3
        val totalInternalAreaM2 = fullEval.wettedAreaM2
        val deadVolM3 = tank.residual.deadVolume.toCanonical().cubicMeters
        if (deadVolM3 > totalCapM3 + 1e-12) {
            issues += ValidationIssue(
                code = "DEAD_VOLUME_EXCEEDS_CAPACITY",
                severity = IssueSeverity.ERROR,
                fieldId = "residual.deadVolume",
                message = BilingualText(
                    en = "Residual / dead volume (${NumberFormatters.formatInvariant(deadVolM3, 4)} m³) exceeds total geometric capacity (${NumberFormatters.formatInvariant(totalCapM3, 4)} m³).",
                    ar = "الحجم المتبقي / الميت (${NumberFormatters.formatInvariant(deadVolM3, 4)} م³) يتجاوز السعة الهندسية الكلية للخزان (${NumberFormatters.formatInvariant(totalCapM3, 4)} م³)."
                ),
                correctiveAction = BilingualText(
                    en = "Reduce residual volume below total tank capacity.",
                    ar = "قلل قيمة الحجم المتبقي بحيث تكون أقل من السعة الكلية للخزان."
                )
            )
            return rejectedSnapshot(
                snapshotId, timestampMillis, request, userNote,
                CalculationStatus.INVALID_INPUT, issues
            )
        }

        // Resolve requested geometric level or solve inverse level-from-volume
        var solverMethod = usesPureClosedForm(assembly)
        val evaluatedLevelM: Double
        var errorEstimateM3 = fullEval.numericalErrorEstimateM3

        when (request.mode) {
            CalculationMode.FULL_CAPACITY_ONLY -> {
                evaluatedLevelM = span
            }
            CalculationMode.VOLUME_FROM_LEVEL -> {
                val rawLevelMeters = request.enteredLiquidLevel?.toCanonical()?.meters ?: 0.0
                val geomLevel = if (request.levelIsSensorReading && tank.sensor.enabled) {
                    sensorReadingToGeometricLevel(assembly, tank.sensor, rawLevelMeters)
                } else {
                    rawLevelMeters
                }
                if (!geomLevel.isFinite() || geomLevel < -1e-9 || geomLevel > span + 1e-6) {
                    issues += ValidationIssue(
                        code = "LIQUID_LEVEL_OUT_OF_RANGE",
                        severity = IssueSeverity.ERROR,
                        fieldId = "calculation.liquidLevel",
                        message = BilingualText(
                            en = "Effective geometric liquid level (${NumberFormatters.formatInvariant(geomLevel, 4)} m) lies outside [0, ${NumberFormatters.formatInvariant(span, 4)} m].",
                            ar = "منسوب السائل الهندسي الفعلي (${NumberFormatters.formatInvariant(geomLevel, 4)} م) يقع خارج النطاق المسموح [0، ${NumberFormatters.formatInvariant(span, 4)} م]."
                        ),
                        correctiveAction = BilingualText(
                            en = "Enter a valid level or verify sensor zero offset / position.",
                            ar = "أدخل منسوباً صالحاً أو راجع موقع وإزاحة صفر الحساس."
                        )
                    )
                    return rejectedSnapshot(
                        snapshotId, timestampMillis, request, userNote,
                        CalculationStatus.INVALID_INPUT, issues
                    )
                }
                evaluatedLevelM = geomLevel.coerceIn(0.0, span)
            }
            CalculationMode.LEVEL_FROM_VOLUME -> {
                val targetVol = request.enteredTargetVolume?.toCanonical()?.cubicMeters
                if (targetVol == null || !targetVol.isFinite() || targetVol < -1e-12 || targetVol > totalCapM3 + 1e-9 * max(1.0, totalCapM3)) {
                    issues += ValidationIssue(
                        code = "TARGET_VOLUME_OUT_OF_CAPACITY",
                        severity = IssueSeverity.ERROR,
                        fieldId = "calculation.targetVolume",
                        message = BilingualText(
                            en = "Requested target volume lies outside [0, ${NumberFormatters.formatInvariant(totalCapM3, 6)} m³].",
                            ar = "الحجم المستهدف يقع خارج النطاق الصالح لسعة الخزان [0، ${NumberFormatters.formatInvariant(totalCapM3, 6)} م³]."
                        ),
                        correctiveAction = BilingualText(
                            en = "Enter a target volume between 0 and full tank capacity.",
                            ar = "أدخل حجماً مستهدفاً بين 0 والسعة الكلية للخزان."
                        )
                    )
                    return rejectedSnapshot(
                        snapshotId, timestampMillis, request, userNote,
                        CalculationStatus.INVALID_INPUT, issues
                    )
                }
                val clampedV = targetVol.coerceIn(0.0, totalCapM3)
                solverMethod = SolverMethodUsed.BRENT_INVERSE_ON_HYBRID_SOLVER
                if (clampedV <= 1e-15 * max(1.0, totalCapM3)) {
                    evaluatedLevelM = 0.0
                } else if (clampedV >= totalCapM3 - 1e-15 * max(1.0, totalCapM3)) {
                    evaluatedLevelM = span
                } else {
                    val solveRes = BrentRootSolver.solve(
                        lower = 0.0,
                        upper = span,
                        xTol = 1e-11 * max(1.0, span),
                        fTol = max(1e-12, request.relativeTolerance * 0.01 * totalCapM3),
                        maxIterations = 120
                    ) { h ->
                        evaluateAtGeometricLevel(assembly, h, request.relativeTolerance * 0.1).geometricVolumeM3 - clampedV
                    }
                    if (!solveRes.converged || !solveRes.root.isFinite()) {
                        issues += ValidationIssue(
                            code = "INVERSE_SOLVER_NON_CONVERGENT",
                            severity = IssueSeverity.ERROR,
                            message = BilingualText(
                                en = "Inverse Brent-Dekker solver failed to converge within 120 iterations (residual = ${solveRes.residual} m³).",
                                ar = "لم تتقارب خوارزمية الحل العكسي (برينت-ديكر) خلال 120 تكراراً."
                            )
                        )
                        return rejectedSnapshot(
                            snapshotId, timestampMillis, request, userNote,
                            CalculationStatus.NON_CONVERGENT, issues
                        )
                    }
                    evaluatedLevelM = solveRes.root.coerceIn(0.0, span)
                    errorEstimateM3 = max(errorEstimateM3, solveRes.residual)
                }
            }
        }

        val partialEval = evaluateAtGeometricLevel(assembly, evaluatedLevelM, request.relativeTolerance)
        if (!partialEval.converged) {
            issues += ValidationIssue(
                code = "PARTIAL_VOLUME_NON_CONVERGENT",
                severity = IssueSeverity.ERROR,
                message = BilingualText(
                    en = "Numerical quadrature did not meet convergence tolerance at the requested liquid level.",
                    ar = "لم يحقق التكامل العددي شرط التقارب عند منسوب السائل المطلوب."
                )
            )
            return rejectedSnapshot(
                snapshotId, timestampMillis, request, userNote,
                CalculationStatus.NON_CONVERGENT, issues
            )
        }

        val partialVolM3 = partialEval.geometricVolumeM3.coerceIn(0.0, totalCapM3)
        errorEstimateM3 = max(errorEstimateM3, partialEval.numericalErrorEstimateM3)

        // Independent numerical cross-check against general slice quadrature
        val crossCheckDelta = computeIndependentCrossCheckDelta(assembly, evaluatedLevelM, partialVolM3)
        if (crossCheckDelta != null && crossCheckDelta > 1e-5 * max(1.0, totalCapM3)) {
            issues += ValidationIssue(
                code = "CROSS_CHECK_DISCREPANCY_WARNING",
                severity = IssueSeverity.WARNING,
                message = BilingualText(
                    en = "Independent numerical cross-check delta = ${NumberFormatters.formatInvariant(crossCheckDelta, 8)} m³.",
                    ar = "فرق التدقيق العددي المستقل = ${NumberFormatters.formatInvariant(crossCheckDelta, 8)} م³."
                )
            )
        }

        val usablePartialM3 = (partialVolM3 - deadVolM3).coerceAtLeast(0.0)
        val usableTotalM3 = (totalCapM3 - deadVolM3).coerceAtLeast(0.0)
        val ullageM3 = (totalCapM3 - partialVolM3).coerceAtLeast(0.0)
        val fillFraction = if (totalCapM3 > 0.0) (partialVolM3 / totalCapM3).coerceIn(0.0, 1.0) else 0.0

        val sensorReadingM = if (tank.sensor.enabled) {
            geometricLevelToSensorReading(assembly, tank.sensor, evaluatedLevelM)
        } else null

        // Outer-minus-inner wall volume & mass properties
        val (wallVolM3, outerSurfaceM2) = if (wallMeters > 0.0) {
            computeOuterMinusInnerWallProperties(tank.geometry, assembly, wallMeters, totalCapM3)
        } else (null to null)

        val matDensityKgM3 = tank.wallMaterial.materialDensity?.toCanonical()?.kgPerCubicMeter
        val emptyTankMassKg = if (wallVolM3 != null && matDensityKgM3 != null) {
            wallVolM3 * matDensityKgM3
        } else null

        val fluidDensityKgM3 = tank.fluid.fluidDensity?.toCanonical()?.kgPerCubicMeter
        val currentLiquidMassKg = fluidDensityKgM3?.let { partialVolM3 * it }
        val fullLiquidMassKg = fluidDensityKgM3?.let { totalCapM3 * it }
        val grossCurrentMassKg = if (emptyTankMassKg != null && currentLiquidMassKg != null) {
            emptyTankMassKg + currentLiquidMassKg
        } else null
        val grossFullMassKg = if (emptyTankMassKg != null && fullLiquidMassKg != null) {
            emptyTankMassKg + fullLiquidMassKg
        } else null

        // Generate Capacity Table if requested
        val tableRows = if (request.generateCapacityTable) {
            generateCapacityTable(
                assembly = assembly,
                sensor = tank.sensor,
                totalCapM3 = totalCapM3,
                deadVolM3 = deadVolM3,
                requestedStepMeters = request.tableIncrementLength.toCanonical().meters,
                maxRows = request.maxTableRows,
                relTol = request.relativeTolerance,
                issuesOut = issues
            )
        } else emptyList()

        val finalStatus = if (issues.any { it.severity == IssueSeverity.WARNING }) {
            CalculationStatus.VALID_WITH_WARNINGS
        } else {
            CalculationStatus.VALIDATED
        }

        return CalculationSnapshot(
            snapshotId = snapshotId,
            projectId = tank.projectId,
            tankId = tank.id,
            tankRevision = tank.revisionNumber,
            createdAtEpochMillis = timestampMillis,
            request = request,
            status = finalStatus,
            solverMethod = solverMethod,
            relativeToleranceUsed = request.relativeTolerance,
            estimatedVolumeErrorM3 = errorEstimateM3,
            independentCrossCheckDeltaM3 = crossCheckDelta,
            totalCapacityM3 = totalCapM3,
            maxVerticalSpanMeters = span,
            evaluatedGeometricLevelMeters = evaluatedLevelM,
            evaluatedSensorReadingMeters = sensorReadingM,
            partialGeometricVolumeM3 = partialVolM3,
            deadVolumeM3 = deadVolM3,
            usablePartialVolumeM3 = usablePartialM3,
            usableTotalCapacityM3 = usableTotalM3,
            ullageVolumeM3 = ullageM3,
            fillFraction = fillFraction,
            wettedSurfaceAreaM2 = partialEval.wettedAreaM2,
            freeSurfaceAreaM2 = partialEval.freeSurfaceAreaM2,
            totalInternalSurfaceAreaM2 = totalInternalAreaM2,
            outerEnvelopeSurfaceAreaM2 = outerSurfaceM2,
            wallMaterialVolumeM3 = wallVolM3,
            emptyTankMassKg = emptyTankMassKg,
            currentLiquidMassKg = currentLiquidMassKg,
            fullLiquidMassKg = fullLiquidMassKg,
            grossCurrentMassKg = grossCurrentMassKg,
            grossFullMassKg = grossFullMassKg,
            capacityTable = tableRows,
            issues = issues,
            assumptions = assumptions,
            userNote = userNote
        )
    }

    // ========================================================================
    // Core Forward Evaluators (Exact Closed-Form + Adaptive G7-K15 Quadrature)
    // ========================================================================

    fun evaluateAtGeometricLevel(
        assembly: CanonicalTankAssembly,
        geometricLevelMeters: Double,
        relTol: Double = 1.0e-9
    ): LevelEvaluationSlice {
        val span = assembly.totalVerticalSpan
        val h = geometricLevelMeters.coerceIn(0.0, span)
        if (h <= 0.0) {
            return LevelEvaluationSlice(0.0, 0.0, 0.0, 0.0, 0.0, true)
        }

        return when (assembly) {
            is CanonicalTankAssembly.SphericalAssembly -> evaluateSphere(assembly.radius, h)
            is CanonicalTankAssembly.RectangularAssembly -> evaluateRectangular(assembly, h, relTol)
            is CanonicalTankAssembly.OvalAssembly -> evaluateOval(assembly, h, relTol)
            is CanonicalTankAssembly.AxisymmetricAssembly -> evaluateAxisymmetric(assembly, h, relTol)
        }
    }

    private fun evaluateSphere(r: Double, h: Double): LevelEvaluationSlice {
        val hc = h.coerceIn(0.0, 2.0 * r)
        val vol = (PI * hc * hc / 3.0) * (3.0 * r - hc)
        val wetted = 2.0 * PI * r * hc
        val freeArea = if (hc <= 0.0 || hc >= 2.0 * r) 0.0 else PI * hc * (2.0 * r - hc)
        return LevelEvaluationSlice(hc, vol, wetted, freeArea, 0.0, true)
    }

    private fun evaluateRectangular(
        assembly: CanonicalTankAssembly.RectangularAssembly,
        h: Double,
        relTol: Double
    ): LevelEvaluationSlice {
        val lx = assembly.lengthX
        val wz = assembly.widthZ
        val hy = assembly.heightY
        val span = assembly.totalVerticalSpan
        val cosT = assembly.transform.cosTheta
        val sinT = assembly.transform.sinTheta

        if (abs(sinT) <= 1e-12) {
            // Exact horizontal box
            val hc = h.coerceIn(0.0, hy)
            val vol = lx * wz * hc
            val topArea = if (hc >= hy - 1e-13) lx * wz else 0.0
            val wetted = lx * wz + 2.0 * (lx + wz) * hc + topArea
            val free = if (hc <= 1e-13 || hc >= hy - 1e-13) 0.0 else lx * wz
            return LevelEvaluationSlice(hc, vol, wetted, free, 0.0, true)
        }

        val yLevel = assembly.worldYMin + h
        if (h >= span - 1e-13 * span) {
            val vol = lx * wz * hy
            val area = 2.0 * (lx * wz + lx * hy + wz * hy)
            return LevelEvaluationSlice(span, vol, area, 0.0, 0.0, true)
        }

        // Breakpoints where local cut yCut(x) = (yLevel - x*sinT)/cosT equals -hy/2 and +hy/2
        val halfL = lx * 0.5
        val halfH = hy * 0.5
        val xBreakBot = (yLevel + halfH * cosT) / sinT
        val xBreakTop = (yLevel - halfH * cosT) / sinT
        val breaks = listOf(xBreakBot, xBreakTop)

        val volQuad = AdaptiveGaussKronrod.integrate(-halfL, halfL, breaks, relTol = relTol) { x ->
            val yCut = (yLevel - x * sinT) / cosT
            val fillH = (yCut + halfH).coerceIn(0.0, hy)
            wz * fillH
        }
        val wetShellQuad = AdaptiveGaussKronrod.integrate(-halfL, halfL, breaks, relTol = relTol) { x ->
            val yCut = (yLevel - x * sinT) / cosT
            when {
                yCut <= -halfH -> 0.0
                yCut >= halfH -> 2.0 * wz + 2.0 * hy
                else -> wz + 2.0 * (yCut + halfH)
            }
        }
        val endLeftFill = (((yLevel - (-halfL) * sinT) / cosT) + halfH).coerceIn(0.0, hy)
        val endRightFill = (((yLevel - halfL * sinT) / cosT) + halfH).coerceIn(0.0, hy)
        val wettedTotal = wetShellQuad.value + wz * (endLeftFill + endRightFill)

        val freeQuad = AdaptiveGaussKronrod.integrate(-halfL, halfL, breaks, relTol = relTol) { x ->
            val yCut = (yLevel - x * sinT) / cosT
            if (yCut > -halfH && yCut < halfH) wz / cosT else 0.0
        }

        return LevelEvaluationSlice(
            geometricLevelMeters = h,
            geometricVolumeM3 = volQuad.value,
            wettedAreaM2 = wettedTotal,
            freeSurfaceAreaM2 = freeQuad.value,
            numericalErrorEstimateM3 = volQuad.estimatedError,
            converged = volQuad.converged && wetShellQuad.converged
        )
    }

    private fun evaluateOval(
        assembly: CanonicalTankAssembly.OvalAssembly,
        h: Double,
        relTol: Double
    ): LevelEvaluationSlice {
        val lx = assembly.shellLength
        val a = assembly.halfWidthZ
        val b = assembly.halfHeightY
        val span = assembly.totalVerticalSpan
        val cosT = assembly.transform.cosTheta
        val sinT = assembly.transform.sinTheta
        val yLevel = assembly.worldYMin + h

        fun fullCrossSectionArea(): Double = when (assembly.shape) {
            OvalCrossSectionShape.TRUE_ELLIPSE -> PI * a * b
            OvalCrossSectionShape.STADIUM_OBROUND -> {
                if (a >= b) 4.0 * b * (a - b) + PI * b * b
                else 4.0 * a * (b - a) + PI * a * a
            }
        }

        fun sliceArea(y: Double): Double {
            if (y <= -b) return 0.0
            if (y >= b) return fullCrossSectionArea()
            return when (assembly.shape) {
                OvalCrossSectionShape.TRUE_ELLIPSE -> (a / b) * circleSegmentArea(b, y)
                OvalCrossSectionShape.STADIUM_OBROUND -> {
                    if (a >= b) {
                        2.0 * (a - b) * (y + b) + circleSegmentArea(b, y)
                    } else {
                        val r = a
                        val straightHalf = b - r
                        when {
                            y <= -straightHalf -> circleSegmentArea(r, y + straightHalf)
                            y <= straightHalf -> 0.5 * PI * r * r + 2.0 * r * (y + straightHalf)
                            else -> 0.5 * PI * r * r + 4.0 * r * straightHalf +
                                (circleSegmentArea(r, y - straightHalf) - 0.5 * PI * r * r)
                        }
                    }
                }
            }
        }

        fun sliceFreeWidth(y: Double): Double {
            if (y <= -b || y >= b) return 0.0
            return when (assembly.shape) {
                OvalCrossSectionShape.TRUE_ELLIPSE -> 2.0 * a * sqrt((1.0 - (y * y) / (b * b)).coerceAtLeast(0.0))
                OvalCrossSectionShape.STADIUM_OBROUND -> {
                    if (a >= b) {
                        2.0 * (a - b) + 2.0 * sqrt((b * b - y * y).coerceAtLeast(0.0))
                    } else {
                        val r = a
                        val straightHalf = b - r
                        when {
                            y < -straightHalf -> {
                                val dy = y + straightHalf
                                2.0 * sqrt((r * r - dy * dy).coerceAtLeast(0.0))
                            }
                            y <= straightHalf -> 2.0 * r
                            else -> {
                                val dy = y - straightHalf
                                2.0 * sqrt((r * r - dy * dy).coerceAtLeast(0.0))
                            }
                        }
                    }
                }
            }
        }

        fun sliceWettedPerimeter(y: Double): Double {
            if (y <= -b) return 0.0
            return when (assembly.shape) {
                OvalCrossSectionShape.TRUE_ELLIPSE -> {
                    val psiMax = if (y >= b) PI else acos((-y / b).coerceIn(-1.0, 1.0))
                    2.0 * AdaptiveGaussKronrod.integrate(0.0, psiMax, relTol = 1e-11) { psi ->
                        val cp = cos(psi)
                        val sp = sin(psi)
                        sqrt(a * a * cp * cp + b * b * sp * sp)
                    }.value
                }
                OvalCrossSectionShape.STADIUM_OBROUND -> {
                    if (a >= b) {
                        val bottomFlat = 2.0 * (a - b)
                        val topFlat = if (y >= b) 2.0 * (a - b) else 0.0
                        bottomFlat + topFlat + circleWettedPerimeter(b, y)
                    } else {
                        val r = a
                        val straightHalf = b - r
                        when {
                            y <= -straightHalf -> circleWettedPerimeter(r, y + straightHalf)
                            y < straightHalf -> PI * r + 2.0 * (y + straightHalf)
                            y < b -> PI * r + 4.0 * straightHalf + (circleWettedPerimeter(r, y - straightHalf) - PI * r)
                            else -> 2.0 * PI * r + 4.0 * straightHalf
                        }
                    }
                }
            }
        }

        if (abs(sinT) <= 1e-12) {
            // Exact horizontal oval tank
            val y = (-b + h).coerceIn(-b, b)
            val aSlice = sliceArea(y)
            val vol = lx * aSlice
            val wet = lx * sliceWettedPerimeter(y) + 2.0 * aSlice
            val free = if (h <= 1e-13 || h >= 2.0 * b - 1e-13) 0.0 else lx * sliceFreeWidth(y)
            return LevelEvaluationSlice(h, vol, wet, free, 0.0, true)
        }

        if (abs(cosT) <= 1e-12) {
            // Vertical (90 deg): tank axis xt is world vertical
            val hc = h.coerceIn(0.0, lx)
            val fullA = fullCrossSectionArea()
            val fullP = sliceWettedPerimeter(b)
            val vol = fullA * hc
            val topDisk = if (hc >= lx - 1e-13) fullA else 0.0
            val wet = fullA + fullP * hc + topDisk
            val free = if (hc <= 1e-13 || hc >= lx - 1e-13) 0.0 else fullA
            return LevelEvaluationSlice(hc, vol, wet, free, 0.0, true)
        }

        if (h >= span - 1e-13 * span) {
            val fullA = fullCrossSectionArea()
            val fullP = sliceWettedPerimeter(b)
            return LevelEvaluationSlice(span, fullA * lx, fullP * lx + 2.0 * fullA, 0.0, 0.0, true)
        }

        val halfL = lx * 0.5
        val breaks = listOf((yLevel + b * cosT) / sinT, (yLevel - b * cosT) / sinT)
        val volQ = AdaptiveGaussKronrod.integrate(-halfL, halfL, breaks, relTol = relTol) { x ->
            sliceArea((yLevel - x * sinT) / cosT)
        }
        val wetQ = AdaptiveGaussKronrod.integrate(-halfL, halfL, breaks, relTol = relTol) { x ->
            sliceWettedPerimeter((yLevel - x * sinT) / cosT)
        }
        val freeQ = AdaptiveGaussKronrod.integrate(-halfL, halfL, breaks, relTol = relTol) { x ->
            sliceFreeWidth((yLevel - x * sinT) / cosT) / cosT
        }
        val endAreas = sliceArea((yLevel - (-halfL) * sinT) / cosT) + sliceArea((yLevel - halfL * sinT) / cosT)
        return LevelEvaluationSlice(
            geometricLevelMeters = h,
            geometricVolumeM3 = volQ.value,
            wettedAreaM2 = wetQ.value + endAreas,
            freeSurfaceAreaM2 = freeQ.value,
            numericalErrorEstimateM3 = volQ.estimatedError,
            converged = volQ.converged && wetQ.converged
        )
    }

    private fun evaluateAxisymmetric(
        assembly: CanonicalTankAssembly.AxisymmetricAssembly,
        h: Double,
        relTol: Double
    ): LevelEvaluationSlice {
        val span = assembly.totalVerticalSpan
        val cosT = assembly.transform.cosTheta
        val sinT = assembly.transform.sinTheta
        val rCyl = assembly.cylinderRadius
        val lCyl = assembly.cylinderLength
        val left = assembly.leftHead
        val right = assembly.rightHead

        // Exact full-tank fast-path at h == span
        if (h >= span - 1e-14 * max(1.0, span)) {
            val fullVol = PI * rCyl * rCyl * lCyl + left.exactFullVolume() + right.exactFullVolume()
            val fullArea = 2.0 * PI * rCyl * lCyl +
                left.exactFullInternalSurfaceArea() +
                right.exactFullInternalSurfaceArea()
            return LevelEvaluationSlice(span, fullVol, fullArea, 0.0, 0.0, true)
        }

        // Case 1: Pure Horizontal (theta = 0) with closed-form cylinder + exact/G7K15 heads
        if (abs(sinT) <= 1e-12) {
            val yCut = (-rCyl + h).coerceIn(-rCyl, rCyl)
            val cylSegArea = circleSegmentArea(rCyl, yCut)
            val cylVol = lCyl * cylSegArea
            val cylWet = lCyl * circleWettedPerimeter(rCyl, yCut)
            val cylFree = if (h <= 1e-14 || h >= 2.0 * rCyl - 1e-14) 0.0 else lCyl * 2.0 * sqrt((rCyl * rCyl - yCut * yCut).coerceAtLeast(0.0))

            val leftSlice = evaluateHorizontalHead(left, yCut, relTol)
            val rightSlice = evaluateHorizontalHead(right, yCut, relTol)

            return LevelEvaluationSlice(
                geometricLevelMeters = h,
                geometricVolumeM3 = cylVol + leftSlice.geometricVolumeM3 + rightSlice.geometricVolumeM3,
                wettedAreaM2 = cylWet + leftSlice.wettedAreaM2 + rightSlice.wettedAreaM2,
                freeSurfaceAreaM2 = cylFree + leftSlice.freeSurfaceAreaM2 + rightSlice.freeSurfaceAreaM2,
                numericalErrorEstimateM3 = leftSlice.numericalErrorEstimateM3 + rightSlice.numericalErrorEstimateM3,
                converged = leftSlice.converged && rightSlice.converged
            )
        }

        // Case 2: Pure Vertical (theta = +90 deg) — xt points straight up (+Yw)
        if (abs(cosT) <= 1e-12 && sinT > 0.0) {
            return evaluateVerticalAxisymmetric(assembly, h, relTol)
        }

        // Case 3: General Inclined (-90 deg < theta < +90 deg)
        val yLevel = assembly.worldYMin + h
        val halfL = assembly.halfCylinder
        val xMin = assembly.xMinLocal
        val xMax = assembly.xMaxLocal

        val structuralBreaks = buildList {
            add(-halfL)
            add(halfL)
            // Cylinder liquid pinch points where yLevel - x*sinT = +-rCyl*cosT
            if (abs(sinT) > 1e-9) {
                add((yLevel - rCyl * cosT) / sinT)
                add((yLevel + rCyl * cosT) / sinT)
            }
            if (left is ResolvedHeadProfile.Torispherical) {
                add(xMin + left.crownDepth)
                add(xMin + left.dishDepth)
            }
            if (right is ResolvedHeadProfile.Torispherical) {
                add(xMax - right.crownDepth)
                add(xMax - right.dishDepth)
            }
        }

        val volQuad = AdaptiveGaussKronrod.integrate(xMin, xMax, structuralBreaks, relTol = relTol) { x ->
            val r = assembly.radiusAtLocalX(x)
            val yCut = (yLevel - x * sinT) / cosT
            circleSegmentArea(r, yCut)
        }

        val wetQuad = AdaptiveGaussKronrod.integrate(xMin, xMax, structuralBreaks, relTol = relTol) { x ->
            val r = assembly.radiusAtLocalX(x)
            val dr = assembly.drDxAtLocalX(x)
            val yCut = (yLevel - x * sinT) / cosT
            circleWettedPerimeter(r, yCut) * sqrt(1.0 + dr * dr)
        }

        val freeQuad = AdaptiveGaussKronrod.integrate(xMin, xMax, structuralBreaks, relTol = relTol) { x ->
            val r = assembly.radiusAtLocalX(x)
            val yCut = (yLevel - x * sinT) / cosT
            if (r <= 0.0 || yCut <= -r || yCut >= r) 0.0
            else (2.0 * sqrt((r * r - yCut * yCut).coerceAtLeast(0.0))) / cosT
        }

        // Add submerged flat end disks or truncated cone disks at xMin and xMax
        var endDiskWet = 0.0
        val rLeftTip = when (left) {
            is ResolvedHeadProfile.Flat -> left.shellRadius
            is ResolvedHeadProfile.Conical -> left.truncationRadius
            else -> 0.0
        }
        if (rLeftTip > 0.0) {
            endDiskWet += circleSegmentArea(rLeftTip, (yLevel - xMin * sinT) / cosT)
        }
        val rRightTip = when (right) {
            is ResolvedHeadProfile.Flat -> right.shellRadius
            is ResolvedHeadProfile.Conical -> right.truncationRadius
            else -> 0.0
        }
        if (rRightTip > 0.0) {
            endDiskWet += circleSegmentArea(rRightTip, (yLevel - xMax * sinT) / cosT)
        }

        return LevelEvaluationSlice(
            geometricLevelMeters = h,
            geometricVolumeM3 = volQuad.value,
            wettedAreaM2 = wetQuad.value + endDiskWet,
            freeSurfaceAreaM2 = freeQuad.value,
            numericalErrorEstimateM3 = volQuad.estimatedError,
            converged = volQuad.converged && wetQuad.converged && freeQuad.converged
        )
    }

    private fun evaluateHorizontalHead(
        head: ResolvedHeadProfile,
        yCut: Double,
        relTol: Double
    ): LevelEvaluationSlice {
        val rShell = head.shellRadius
        val hFill = (yCut + rShell).coerceIn(0.0, 2.0 * rShell)
        return when (head) {
            is ResolvedHeadProfile.Flat -> {
                val diskWet = circleSegmentArea(rShell, yCut)
                LevelEvaluationSlice(hFill, 0.0, diskWet, 0.0, 0.0, true)
            }
            is ResolvedHeadProfile.Hemispherical -> {
                // Exact half-spherical-cap volume & wetted area!
                val vol = (PI * hFill * hFill / 6.0) * (3.0 * rShell - hFill)
                val wet = PI * rShell * hFill
                val free = if (hFill <= 0.0 || hFill >= 2.0 * rShell) 0.0 else 0.5 * PI * hFill * (2.0 * rShell - hFill)
                LevelEvaluationSlice(hFill, vol, wet, free, 0.0, true)
            }
            is ResolvedHeadProfile.Ellipsoidal -> {
                // Exact analytical volume & free surface by affine longitudinal stretch (c / R);
                // exact wetted surface area via G7-K15 arc-length integral!
                val c = head.semiAxisDepth
                val vol = (c / rShell) * (PI * hFill * hFill / 6.0) * (3.0 * rShell - hFill)
                val free = if (hFill <= 0.0 || hFill >= 2.0 * rShell) 0.0
                else (c / rShell) * 0.5 * PI * hFill * (2.0 * rShell - hFill)
                // Pinch point uPinch where r(u) = |yCut|
                val uPinch = c * (1.0 - sqrt((1.0 - (yCut * yCut) / (rShell * rShell)).coerceIn(0.0, 1.0)))
                val wetQuad = AdaptiveGaussKronrod.integrate(0.0, c, listOf(uPinch), relTol = relTol) { u ->
                    val r = head.radiusAtFromTip(u)
                    val dr = head.drDuAtFromTip(u)
                    circleWettedPerimeter(r, yCut) * sqrt(1.0 + dr * dr)
                }
                LevelEvaluationSlice(hFill, vol, wetQuad.value, free, 0.0, wetQuad.converged)
            }
            else -> {
                val depth = head.totalAxialDepth
                val breaks = mutableListOf<Double>()
                if (head is ResolvedHeadProfile.Torispherical) {
                    breaks += head.crownDepth
                    breaks += head.dishDepth
                }
                // Find pinch u where r(u) crosses |yCut| if monotone
                val absY = abs(yCut)
                if (absY > 0.0 && absY < rShell) {
                    val pinch = BrentRootSolver.solve(0.0, depth, xTol = 1e-12, fTol = 1e-12) { u ->
                        head.radiusAtFromTip(u) - absY
                    }
                    if (pinch.converged) breaks += pinch.root
                }
                val volQ = AdaptiveGaussKronrod.integrate(0.0, depth, breaks, relTol = relTol) { u ->
                    circleSegmentArea(head.radiusAtFromTip(u), yCut)
                }
                val wetQ = AdaptiveGaussKronrod.integrate(0.0, depth, breaks, relTol = relTol) { u ->
                    val r = head.radiusAtFromTip(u)
                    val dr = head.drDuAtFromTip(u)
                    circleWettedPerimeter(r, yCut) * sqrt(1.0 + dr * dr)
                }
                val freeQ = AdaptiveGaussKronrod.integrate(0.0, depth, breaks, relTol = relTol) { u ->
                    val r = head.radiusAtFromTip(u)
                    if (r <= 0.0 || yCut <= -r || yCut >= r) 0.0
                    else 2.0 * sqrt((r * r - yCut * yCut).coerceAtLeast(0.0))
                }
                val tipDisk = if (head is ResolvedHeadProfile.Conical && head.truncationRadius > 0.0) {
                    circleSegmentArea(head.truncationRadius, yCut)
                } else 0.0
                LevelEvaluationSlice(
                    geometricLevelMeters = hFill,
                    geometricVolumeM3 = volQ.value,
                    wettedAreaM2 = wetQ.value + tipDisk,
                    freeSurfaceAreaM2 = freeQ.value,
                    numericalErrorEstimateM3 = volQ.estimatedError,
                    converged = volQ.converged && wetQ.converged && freeQ.converged
                )
            }
        }
    }

    private fun evaluateVerticalAxisymmetric(
        assembly: CanonicalTankAssembly.AxisymmetricAssembly,
        h: Double,
        relTol: Double
    ): LevelEvaluationSlice {
        val xMin = assembly.xMinLocal
        val xMax = assembly.xMaxLocal
        val halfL = assembly.halfCylinder
        val rCyl = assembly.cylinderRadius
        val xLevel = (xMin + h).coerceIn(xMin, xMax)

        // Exact closed-form for pure flat-bottom flat-top vertical cylinder
        if (assembly.leftHead is ResolvedHeadProfile.Flat && assembly.rightHead is ResolvedHeadProfile.Flat) {
            val vol = PI * rCyl * rCyl * h
            val topDisk = if (h >= assembly.cylinderLength - 1e-14) PI * rCyl * rCyl else 0.0
            val wet = PI * rCyl * rCyl + 2.0 * PI * rCyl * h + topDisk
            val free = if (h <= 1e-14 || h >= assembly.cylinderLength - 1e-14) 0.0 else PI * rCyl * rCyl
            return LevelEvaluationSlice(h, vol, wet, free, 0.0, true)
        }

        val leftH = assembly.leftHead
        val rightH = assembly.rightHead
        val breaks = buildList {
            add(-halfL)
            add(halfL)
            if (leftH is ResolvedHeadProfile.Torispherical) {
                add(xMin + leftH.crownDepth)
                add(xMin + leftH.dishDepth)
            }
            if (rightH is ResolvedHeadProfile.Torispherical) {
                add(xMax - rightH.crownDepth)
                add(xMax - rightH.dishDepth)
            }
        }

        val volQ = AdaptiveGaussKronrod.integrate(xMin, xLevel, breaks, relTol = relTol) { x ->
            val r = assembly.radiusAtLocalX(x)
            PI * r * r
        }
        val wetQ = AdaptiveGaussKronrod.integrate(xMin, xLevel, breaks, relTol = relTol) { x ->
            val r = assembly.radiusAtLocalX(x)
            val dr = assembly.drDxAtLocalX(x)
            2.0 * PI * r * sqrt(1.0 + dr * dr)
        }

        val bottomDisk = when (val bHead = assembly.leftHead) {
            is ResolvedHeadProfile.Flat -> PI * bHead.shellRadius * bHead.shellRadius
            is ResolvedHeadProfile.Conical -> PI * bHead.truncationRadius * bHead.truncationRadius
            else -> 0.0
        }
        val topDisk = if (xLevel >= xMax - 1e-14) {
            when (val tHead = assembly.rightHead) {
                is ResolvedHeadProfile.Flat -> PI * tHead.shellRadius * tHead.shellRadius
                is ResolvedHeadProfile.Conical -> PI * tHead.truncationRadius * tHead.truncationRadius
                else -> 0.0
            }
        } else 0.0

        val rFree = assembly.radiusAtLocalX(xLevel)
        val freeArea = if (xLevel <= xMin + 1e-14 || xLevel >= xMax - 1e-14) 0.0 else PI * rFree * rFree

        return LevelEvaluationSlice(
            geometricLevelMeters = h,
            geometricVolumeM3 = volQ.value,
            wettedAreaM2 = bottomDisk + wetQ.value + topDisk,
            freeSurfaceAreaM2 = freeArea,
            numericalErrorEstimateM3 = volQ.estimatedError,
            converged = volQ.converged && wetQ.converged
        )
    }

    // ========================================================================
    // Sensor Frame Mapping & Outer-Minus-Inner Wall Model
    // ========================================================================

    fun sensorReadingToGeometricLevel(
        assembly: CanonicalTankAssembly,
        sensor: SensorConfigurationSpec,
        sensorReadingMeters: Double
    ): Double {
        val originLocal = Point3D(
            sensor.positionX.toCanonical().meters,
            sensor.positionY.toCanonical().meters,
            sensor.positionZ.toCanonical().meters
        )
        val originWorld = assembly.transform.localToWorld(originLocal)
        val distanceAlongAxis = sensor.zeroOffset.toCanonical().meters + sensorReadingMeters
        val worldLevelY = when (sensor.axisMode) {
            SensorAxisMode.WORLD_VERTICAL -> originWorld.y + distanceAlongAxis
            SensorAxisMode.TANK_TRANSVERSE_Y -> originWorld.y + distanceAlongAxis * assembly.transform.cosTheta
            SensorAxisMode.TANK_LONGITUDINAL_X -> originWorld.y + distanceAlongAxis * assembly.transform.sinTheta
        }
        return worldLevelY - assembly.worldYMin
    }

    fun geometricLevelToSensorReading(
        assembly: CanonicalTankAssembly,
        sensor: SensorConfigurationSpec,
        geometricLevelMeters: Double
    ): Double? {
        val originLocal = Point3D(
            sensor.positionX.toCanonical().meters,
            sensor.positionY.toCanonical().meters,
            sensor.positionZ.toCanonical().meters
        )
        val originWorld = assembly.transform.localToWorld(originLocal)
        val worldLevelY = assembly.worldYMin + geometricLevelMeters
        val dy = worldLevelY - originWorld.y
        val offset = sensor.zeroOffset.toCanonical().meters
        return when (sensor.axisMode) {
            SensorAxisMode.WORLD_VERTICAL -> dy - offset
            SensorAxisMode.TANK_TRANSVERSE_Y -> {
                val c = assembly.transform.cosTheta
                if (abs(c) < 0.05) null else (dy / c) - offset
            }
            SensorAxisMode.TANK_LONGITUDINAL_X -> {
                val s = assembly.transform.sinTheta
                if (abs(s) < 0.05) null else (dy / s) - offset
            }
        }
    }

    private fun computeOuterMinusInnerWallProperties(
        spec: TankGeometrySpec,
        innerAssembly: CanonicalTankAssembly,
        wallThicknessMeters: Double,
        innerCapacityM3: Double
    ): Pair<Double, Double> {
        val t = wallThicknessMeters
        return when (innerAssembly) {
            is CanonicalTankAssembly.SphericalAssembly -> {
                val rOut = innerAssembly.radius + t
                val vOut = (4.0 / 3.0) * PI * rOut * rOut * rOut
                val aOut = 4.0 * PI * rOut * rOut
                (vOut - innerCapacityM3).coerceAtLeast(0.0) to aOut
            }
            is CanonicalTankAssembly.RectangularAssembly -> {
                val lOut = innerAssembly.lengthX + 2.0 * t
                val wOut = innerAssembly.widthZ + 2.0 * t
                val hOut = innerAssembly.heightY + 2.0 * t
                val vOut = lOut * wOut * hOut
                val aOut = 2.0 * (lOut * wOut + lOut * hOut + wOut * hOut)
                (vOut - innerCapacityM3).coerceAtLeast(0.0) to aOut
            }
            is CanonicalTankAssembly.OvalAssembly -> {
                val lOut = innerAssembly.shellLength + 2.0 * t
                val aOutHalf = innerAssembly.halfWidthZ + t
                val bOutHalf = innerAssembly.halfHeightY + t
                val outerAssembly = innerAssembly.copy(
                    shellLength = lOut,
                    halfWidthZ = aOutHalf,
                    halfHeightY = bOutHalf,
                    worldYMin = -bOutHalf,
                    worldYMax = bOutHalf,
                    transform = TankCoordinateTransform(0.0)
                )
                val fullOut = evaluateOval(outerAssembly, outerAssembly.totalVerticalSpan, 1e-10)
                (fullOut.geometricVolumeM3 - innerCapacityM3).coerceAtLeast(0.0) to fullOut.wettedAreaM2
            }
            is CanonicalTankAssembly.AxisymmetricAssembly -> {
                val cylSpec = spec as TankGeometrySpec.Cylindrical
                val rIn = innerAssembly.cylinderRadius
                val rOut = rIn + t
                val flatAdd = (if (cylSpec.leftOrBottomHead == HeadProfile.Flat) t else 0.0) +
                    (if (cylSpec.rightOrTopHead == HeadProfile.Flat) t else 0.0)
                val lOut = innerAssembly.cylinderLength + flatAdd
                val leftOut = CanonicalGeometryBuilder.resolveHeadProfile(cylSpec.leftOrBottomHead, rIn, t)
                val rightOut = CanonicalGeometryBuilder.resolveHeadProfile(cylSpec.rightOrTopHead, rIn, t)
                val vOut = PI * rOut * rOut * lOut + leftOut.exactFullVolume() + rightOut.exactFullVolume()
                val aOut = 2.0 * PI * rOut * lOut + leftOut.exactFullInternalSurfaceArea() + rightOut.exactFullInternalSurfaceArea()
                (vOut - innerCapacityM3).coerceAtLeast(0.0) to aOut
            }
        }
    }

    /**
     * Independent numerical cross-check using horizontal world-elevation Cavalieri integration
     * or vertical Simpson rule to detect any formula discrepancy automatically.
     */
    private fun computeIndependentCrossCheckDelta(
        assembly: CanonicalTankAssembly,
        h: Double,
        primaryVolM3: Double
    ): Double? {
        if (h <= 0.0) return 0.0
        return when (assembly) {
            is CanonicalTankAssembly.SphericalAssembly -> {
                // Cross-check closed-form sphere against G7-K15 integral of pi*(R^2 - y^2) dy
                val r = assembly.radius
                val q = AdaptiveGaussKronrod.integrate(-r, (-r + h).coerceAtMost(r), relTol = 1e-11) { y ->
                    PI * (r * r - y * y).coerceAtLeast(0.0)
                }
                abs(primaryVolM3 - q.value)
            }
            is CanonicalTankAssembly.AxisymmetricAssembly -> {
                val sinT = assembly.transform.sinTheta
                if (abs(sinT) <= 1e-12) {
                    // Cross-check horizontal closed-form against full axial G7-K15 integration
                    val yCut = -assembly.cylinderRadius + h
                    val q = AdaptiveGaussKronrod.integrate(
                        assembly.xMinLocal,
                        assembly.xMaxLocal,
                        listOf(-assembly.halfCylinder, assembly.halfCylinder),
                        relTol = 1e-10
                    ) { x ->
                        circleSegmentArea(assembly.radiusAtLocalX(x), yCut)
                    }
                    abs(primaryVolM3 - q.value)
                } else null
            }
            else -> null
        }
    }

    private fun generateCapacityTable(
        assembly: CanonicalTankAssembly,
        sensor: SensorConfigurationSpec,
        totalCapM3: Double,
        deadVolM3: Double,
        requestedStepMeters: Double,
        maxRows: Int,
        relTol: Double,
        issuesOut: MutableList<ValidationIssue>
    ): List<CapacityTableRow> {
        val span = assembly.totalVerticalSpan
        if (span <= 0.0 || requestedStepMeters <= 0.0) return emptyList()

        val rawCount = ceil(span / requestedStepMeters).toLong()
        val effectiveStep = if (rawCount > maxRows) {
            val adjusted = span / maxRows
            issuesOut += ValidationIssue(
                code = "TABLE_STEP_AUTO_BOUNDED",
                severity = IssueSeverity.WARNING,
                fieldId = "calculation.tableStep",
                message = BilingualText(
                    en = "Requested step would exceed $maxRows rows; step adjusted to ${NumberFormatters.formatInvariant(adjusted * 1000.0, 2)} mm.",
                    ar = "الخطوة المطلوبة تتجاوز $maxRows صف؛ تم ضبط الخطوة تلقائياً إلى ${NumberFormatters.formatInvariant(adjusted * 1000.0, 2)} مم."
                )
            )
            adjusted
        } else requestedStepMeters

        val levels = mutableListOf<Double>()
        var idx = 0
        while (true) {
            val lv = idx * effectiveStep
            if (lv >= span - 1e-12 * span) break
            levels += lv
            idx++
        }
        levels += span

        return levels.mapIndexed { rowIdx, h ->
            val slice = evaluateAtGeometricLevel(assembly, h, relTol)
            val geomVol = slice.geometricVolumeM3.coerceIn(0.0, totalCapM3)
            val usable = (geomVol - deadVolM3).coerceAtLeast(0.0)
            val ullage = (totalCapM3 - geomVol).coerceAtLeast(0.0)
            val pct = if (totalCapM3 > 0.0) (geomVol * 100.0 / totalCapM3).coerceIn(0.0, 100.0) else 0.0
            val sensorVal = if (sensor.enabled) geometricLevelToSensorReading(assembly, sensor, h) else null
            CapacityTableRow(
                index = rowIdx,
                geometricLevelMeters = h,
                sensorReadingMeters = sensorVal,
                geometricVolumeM3 = geomVol,
                usableVolumeM3 = usable,
                ullageVolumeM3 = ullage,
                fillPercent = pct,
                wettedAreaM2 = slice.wettedAreaM2,
                freeSurfaceAreaM2 = slice.freeSurfaceAreaM2
            )
        }
    }

    private fun usesPureClosedForm(assembly: CanonicalTankAssembly): SolverMethodUsed = when (assembly) {
        is CanonicalTankAssembly.SphericalAssembly -> SolverMethodUsed.CLOSED_FORM_ANALYTICAL
        is CanonicalTankAssembly.RectangularAssembly -> {
            if (abs(assembly.transform.sinTheta) <= 1e-12) SolverMethodUsed.CLOSED_FORM_ANALYTICAL
            else SolverMethodUsed.HYBRID_ANALYTICAL_AND_GAUSS_KRONROD_G7K15
        }
        is CanonicalTankAssembly.AxisymmetricAssembly -> {
            val flatEnds = assembly.leftHead is ResolvedHeadProfile.Flat && assembly.rightHead is ResolvedHeadProfile.Flat
            val isHorizOrVert = abs(assembly.transform.sinTheta) <= 1e-12 || abs(assembly.transform.cosTheta) <= 1e-12
            if (flatEnds && isHorizOrVert) SolverMethodUsed.CLOSED_FORM_ANALYTICAL
            else SolverMethodUsed.HYBRID_ANALYTICAL_AND_GAUSS_KRONROD_G7K15
        }
        is CanonicalTankAssembly.OvalAssembly -> SolverMethodUsed.HYBRID_ANALYTICAL_AND_GAUSS_KRONROD_G7K15
    }

    private fun buildAssumptionsList(tank: TankDefinition, assembly: CanonicalTankAssembly): List<BilingualText> = buildList {
        add(
            BilingualText(
                en = "Ideal rigid geometric boundary assumed; hydrostatic shell deformation, floor irregularities, and internal deadwood/piping are not modeled unless captured separately.",
                ar = "يفترض النموذج حدوداً هندسية مثالية صلبة؛ ولا يشمل تشوهات الضغط الهيدروستاتيكي أو تعرجات القاع أو الأنابيب الداخلية."
            )
        )
        add(
            BilingualText(
                en = "Geometric volume is isothermal at recorded dimensions; thermal volume correction factors (VCF/CTL) for custody transfer are outside V4.0.0 geometric scope.",
                ar = "الحجم المحسوب حجم هندسي عند الأبعاد المسجلة؛ ولا يشمل معاملات التصحيح الحراري القياسية لنقل الملكية التجارية (VCF/CTL)."
            )
        )
        if (tank.residual.deadVolume.toCanonical().cubicMeters > 0.0) {
            add(
                BilingualText(
                    en = "Usable liquid volume subtracts configured residual/dead stock separately while preserving true geometric zero.",
                    ar = "يُطرح الحجم الميت/المتبقي بشكل منفصل لحساب الحجم القابل للسحب مع الحفاظ على الصفر الهندسي الحقيقي."
                )
            )
        }
    }

    private fun rejectedSnapshot(
        snapshotId: String,
        timestampMillis: Long,
        request: CalculationRequest,
        userNote: String,
        status: CalculationStatus,
        issues: List<ValidationIssue>
    ): CalculationSnapshot = CalculationSnapshot(
        snapshotId = snapshotId,
        projectId = request.tank.projectId,
        tankId = request.tank.id,
        tankRevision = request.tank.revisionNumber,
        createdAtEpochMillis = timestampMillis,
        request = request,
        status = status,
        solverMethod = SolverMethodUsed.NONE_REJECTED,
        relativeToleranceUsed = request.relativeTolerance,
        estimatedVolumeErrorM3 = Double.NaN,
        independentCrossCheckDeltaM3 = null,
        totalCapacityM3 = null,
        maxVerticalSpanMeters = null,
        evaluatedGeometricLevelMeters = null,
        evaluatedSensorReadingMeters = null,
        partialGeometricVolumeM3 = null,
        deadVolumeM3 = null,
        usablePartialVolumeM3 = null,
        usableTotalCapacityM3 = null,
        ullageVolumeM3 = null,
        fillFraction = null,
        wettedSurfaceAreaM2 = null,
        freeSurfaceAreaM2 = null,
        totalInternalSurfaceAreaM2 = null,
        outerEnvelopeSurfaceAreaM2 = null,
        wallMaterialVolumeM3 = null,
        emptyTankMassKg = null,
        currentLiquidMassKg = null,
        fullLiquidMassKg = null,
        grossCurrentMassKg = null,
        grossFullMassKg = null,
        capacityTable = emptyList(),
        issues = issues,
        assumptions = emptyList(),
        userNote = userNote
    )

    // ========================================================================
    // Exact Circle Segment Primitives
    // ========================================================================

    fun circleSegmentArea(radius: Double, yCut: Double): Double {
        if (radius <= 0.0 || yCut <= -radius) return 0.0
        if (yCut >= radius) return PI * radius * radius
        val ratio = (-yCut / radius).coerceIn(-1.0, 1.0)
        return radius * radius * acos(ratio) + yCut * sqrt((radius * radius - yCut * yCut).coerceAtLeast(0.0))
    }

    fun circleWettedPerimeter(radius: Double, yCut: Double): Double {
        if (radius <= 0.0 || yCut <= -radius) return 0.0
        if (yCut >= radius) return 2.0 * PI * radius
        val ratio = (-yCut / radius).coerceIn(-1.0, 1.0)
        return 2.0 * radius * acos(ratio)
    }
}
