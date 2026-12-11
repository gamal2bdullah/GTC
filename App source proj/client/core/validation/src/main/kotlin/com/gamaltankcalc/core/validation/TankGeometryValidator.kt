package com.gamaltankcalc.core.validation

import com.gamaltankcalc.core.common.*
import com.gamaltankcalc.core.geometry.*
import kotlin.math.PI
import kotlin.math.abs

data class ValidationOutcome(
    val isSupported: Boolean,
    val isValid: Boolean,
    val issues: List<ValidationIssue>
) {
    val hasWarnings: Boolean get() = issues.any { it.severity == IssueSeverity.WARNING }
    val errors: List<ValidationIssue> get() = issues.filter { it.severity == IssueSeverity.ERROR }
    val warnings: List<ValidationIssue> get() = issues.filter { it.severity == IssueSeverity.WARNING }
}

object TankGeometryValidator {

    private const val MIN_DIM_METERS = 1.0e-4 // 0.1 mm minimum modeled dimension
    private const val MAX_DIM_WARNING_METERS = 250.0

    fun validateTankDefinition(
        tank: TankDefinition,
        requestedLiquidLevelMeters: Double? = null,
        requestedTargetVolumeM3: Double? = null,
        tableStepMeters: Double? = null
    ): ValidationOutcome {
        val issues = mutableListOf<ValidationIssue>()
        val spec = tank.geometry

        // 1. Check feature maturity / supported geometry gate
        if (!spec.familyId.maturity.isOperational || spec is TankGeometrySpec.PlannedUnsupported) {
            issues += ValidationIssue(
                code = "UNSUPPORTED_GEOMETRY_FAMILY",
                severity = IssueSeverity.ERROR,
                fieldId = "geometry.familyId",
                message = BilingualText(
                    en = "Geometry '${spec.familyId.name}' is classified as ${spec.familyId.maturity.badgeEn} (target ${spec.familyId.releaseTarget}) and cannot return calculated values in V4.0.0.",
                    ar = "الشكل الهندسي (${spec.familyId.name}) مصنف كـ (${spec.familyId.maturity.badgeAr} - مستهدف في ${spec.familyId.releaseTarget}) ولا يُسمح بإرجاع قيم تقريبية له في الإصدار 4.0.0."
                ),
                correctiveAction = BilingualText(
                    en = "Select a Validated P0 or P1 tank geometry from the Geometry Catalogue.",
                    ar = "اختر أحد الأشكال الهندسية المعتمدة والمتحقق منها من دليل الأشكال الهندسية."
                )
            )
            return ValidationOutcome(isSupported = false, isValid = false, issues = issues)
        }

        // 2. Wall thickness & External Dimension Basis validation
        val wallMeters = tank.wallMaterial.wallThickness?.toCanonical()?.meters
        if (wallMeters != null && (!wallMeters.isFinite() || wallMeters < 0.0)) {
            issues += errorIssue(
                code = "INVALID_WALL_THICKNESS",
                fieldId = "wallMaterial.wallThickness",
                en = "Wall thickness must be zero or a finite positive length.",
                ar = "يجب أن تكون سماكة الجدار صفراً أو قيمة موجبة محددة.",
                fixEn = "Enter a positive wall thickness (for example 8 mm or 0.3125 in) or clear the field.",
                fixAr = "أدخل سماكة جدار موجبة (مثل 8 مم) أو اترك الحقل فارغاً."
            )
        }

        if (spec.dimensionBasis == DimensionBasis.EXTERNAL) {
            if (wallMeters == null || wallMeters <= 0.0) {
                issues += errorIssue(
                    code = "EXTERNAL_BASIS_REQUIRES_THICKNESS",
                    fieldId = "wallMaterial.wallThickness",
                    en = "External dimension basis requires a positive wall thickness (t > 0) to derive internal capacity.",
                    ar = "اختيار الأبعاد الخارجية يتطلب إدخال سماكة جدار موجبة (t > 0) لحساب الأبعاد الداخلية الصافية.",
                    fixEn = "Enter the shell wall thickness or switch Dimension Basis to Internal (ID).",
                    fixAr = "أدخل سماكة جدار الخزان أو غيّر أساس الأبعاد إلى الأبعاد الداخلية (ID)."
                )
            } else {
                issues += ValidationIssue(
                    code = "EXTERNAL_BASIS_CONVERTED",
                    severity = IssueSeverity.WARNING,
                    fieldId = "geometry.dimensionBasis",
                    message = BilingualText(
                        en = "External dimensions entered: internal cavity dimensions are derived by subtracting wall thickness t = ${NumberFormatters.formatInvariant(wallMeters * 1000.0, 2)} mm per wall.",
                        ar = "تم إدخال أبعاد خارجية: يتم اشتقاق الأبعاد الداخلية بطرح سماكة الجدار t = ${NumberFormatters.formatInvariant(wallMeters * 1000.0, 2)} مم من كل جانب."
                    )
                )
            }
        }

        val tSub = if (spec.dimensionBasis == DimensionBasis.EXTERNAL) (wallMeters ?: 0.0).coerceAtLeast(0.0) else 0.0

        // 3. Orientation & Inclination validation
        val thetaRad = CanonicalGeometryBuilder.resolveEffectiveInclinationRadians(spec)
        val thetaDeg = thetaRad * 180.0 / PI
        if (!thetaDeg.isFinite()) {
            issues += errorIssue(
                code = "INVALID_INCLINATION",
                fieldId = "geometry.inclination",
                en = "Inclination angle is not a finite number.",
                ar = "زاوية الميل غير صالحة عددياً.",
                fixEn = "Enter a valid inclination angle between -89.5° and +89.5°.",
                fixAr = "أدخل زاوية ميل صحيحة بين -89.5° و +89.5°."
            )
        } else if (spec.orientation == TankOrientation.INCLINED && abs(thetaDeg) > 89.5) {
            issues += errorIssue(
                code = "INCLINATION_OUT_OF_RANGE",
                fieldId = "geometry.inclination",
                en = "Inclined mode supports angles strictly within [-89.5°, +89.5°] (entered ${NumberFormatters.formatInvariant(thetaDeg, 2)}°).",
                ar = "وضع الخزان المائل يدعم زوايا ضمن النطاق [-89.5°، +89.5°] فقط.",
                fixEn = "Switch Orientation to Vertical (90°) for upright tanks or reduce tilt magnitude.",
                fixAr = "اختر الوضع الرأسي (90°) للخزانات العمودية أو عدّل زاوية الميل."
            )
        }

        // 4. Geometry-specific physical checks
        when (spec) {
            is TankGeometrySpec.Cylindrical -> validateCylindrical(spec, tSub, wallMeters, issues)
            is TankGeometrySpec.Spherical -> validateSpherical(spec, tSub, issues)
            is TankGeometrySpec.Rectangular -> validateRectangular(spec, tSub, thetaDeg, issues)
            is TankGeometrySpec.Oval -> validateOval(spec, tSub, issues)
            is TankGeometrySpec.PlannedUnsupported -> Unit
        }

        // 5. Sensor & Datum checks
        if (tank.sensor.enabled) {
            when (tank.sensor.axisMode) {
                SensorAxisMode.TANK_TRANSVERSE_Y -> {
                    if (abs(thetaDeg) > 87.0) {
                        issues += ValidationIssue(
                            code = "UNSUPPORTED_SENSOR_AXIS_NEAR_VERTICAL",
                            severity = IssueSeverity.ERROR,
                            fieldId = "sensor.axisMode",
                            message = BilingualText(
                                en = "Transverse (+yt) sensor axis cannot measure liquid height when tank inclination exceeds 87° because the sensor becomes nearly horizontal.",
                                ar = "لا يمكن لمحور الحساس العمودي على الجدار (+yt) قياس منسوب السائل عندما يتجاوز ميل الخزان 87° لأنه يصبح شبه أفقي."
                            ),
                            correctiveAction = BilingualText(
                                en = "Select World Vertical (+Yw) or Longitudinal (+xt) sensor axis.",
                                ar = "اختر محور الحساس الرأسي المطلق (+Yw) أو المحور الطولي (+xt)."
                            )
                        )
                    }
                }
                SensorAxisMode.TANK_LONGITUDINAL_X -> {
                    if (abs(thetaDeg) < 3.0) {
                        issues += ValidationIssue(
                            code = "UNSUPPORTED_SENSOR_AXIS_NEAR_HORIZONTAL",
                            severity = IssueSeverity.ERROR,
                            fieldId = "sensor.axisMode",
                            message = BilingualText(
                                en = "Longitudinal (+xt) sensor axis cannot resolve liquid level when tank inclination is below 3°.",
                                ar = "لا يمكن لمحور الحساس الطولي (+xt) تمييز ارتفاع السائل عندما تكون زاوية ميل الخزان أقل من 3°."
                            ),
                            correctiveAction = BilingualText(
                                en = "Select World Vertical (+Yw) or Transverse (+yt) sensor axis.",
                                ar = "اختر محور الحساس الرأسي المطلق (+Yw) أو العمودي على الجدار (+yt)."
                            )
                        )
                    }
                }
                SensorAxisMode.WORLD_VERTICAL -> Unit
            }
        }

        // 6. Density, Temperature, Mass & Residual checks
        val matDensity = tank.wallMaterial.materialDensity?.toCanonical()?.kgPerCubicMeter
        if (matDensity != null && (!matDensity.isFinite() || matDensity <= 0.0 || matDensity > 25_000.0)) {
            issues += errorIssue(
                code = "INVALID_MATERIAL_DENSITY",
                fieldId = "wallMaterial.materialDensity",
                en = "Wall material density must be positive and physically realistic (0 < ρ ≤ 25,000 kg/m³).",
                ar = "يجب أن تكون كثافة مادة الجدار موجبة وواقعية فيزيائياً (0 < ρ ≤ 25,000 كجم/م³).",
                fixEn = "Check density units (e.g. Carbon Steel ≈ 7,850 kg/m³ or 7.85 g/cm³).",
                fixAr = "تحقق من وحدة الكثافة (مثل الفولاذ الكربوني ≈ 7850 كجم/م³ أو 7.85 جم/سم³)."
            )
        }
        if (wallMeters != null && wallMeters > 0.0) {
            issues += ValidationIssue(
                code = "WALL_MASS_APPROXIMATION_DISCLOSURE",
                severity = IssueSeverity.WARNING,
                fieldId = "wallMaterial.wallThickness",
                message = BilingualText(
                    en = "Wall volume uses outer-minus-inner geometric shell envelope and excludes nozzles, manways, saddles, stiffeners, welds, and structural roof members.",
                    ar = "يُحسب حجم معدن الجدار من فرق الحجم الخارجي والداخلي الهندسي، ولا يشمل الفوهات وفتحات التفتيش والركائز واللحامات والهياكل الداعمة."
                )
            )
        }

        val fluidDensity = tank.fluid.fluidDensity?.toCanonical()?.kgPerCubicMeter
        if (fluidDensity != null && (!fluidDensity.isFinite() || fluidDensity <= 0.0 || fluidDensity > 22_000.0)) {
            issues += errorIssue(
                code = "INVALID_FLUID_DENSITY",
                fieldId = "fluid.fluidDensity",
                en = "Fluid density must be positive and physically realistic (0 < ρ ≤ 22,000 kg/m³).",
                ar = "يجب أن تكون كثافة السائل موجبة وواقعية فيزيائياً (0 < ρ ≤ 22,000 كجم/م³).",
                fixEn = "Verify explicit density unit (e.g. Water ≈ 1,000 kg/m³, Diesel ≈ 840 kg/m³).",
                fixAr = "تحقق من وحدة كثافة السائل (الماء ≈ 1000 كجم/م³، الديزل ≈ 840 كجم/م³)."
            )
        }
        if (fluidDensity != null && tank.fluid.referenceTemperature == null) {
            issues += ValidationIssue(
                code = "FLUID_TEMP_BASIS_UNSPECIFIED",
                severity = IssueSeverity.WARNING,
                fieldId = "fluid.referenceTemperature",
                message = BilingualText(
                    en = "Fluid density entered without a reference temperature; liquid mass uses isothermal geometric volume × entered density.",
                    ar = "تم إدخال كثافة السائل بدون درجة حرارة مرجعية؛ تُحسب كتلة السائل بضرب الحجم الهندسي في الكثافة المدخلة مباشرة."
                )
            )
        }

        val refTempK = tank.fluid.referenceTemperature?.toCanonical()?.kelvin
        if (refTempK != null && (!refTempK.isFinite() || refTempK <= 0.0 || refTempK > 1500.0)) {
            issues += errorIssue(
                code = "INVALID_TEMPERATURE",
                fieldId = "fluid.referenceTemperature",
                en = "Reference temperature must be above absolute zero (0 K < T ≤ 1500 K).",
                ar = "يجب أن تكون درجة الحرارة المرجعية أعلى من الصفر المطلق (0 K < T ≤ 1500 K).",
                fixEn = "Enter a valid temperature (e.g. 15 °C or 60 °F).",
                fixAr = "أدخل درجة حرارة صالحة (مثل 15 °م أو 60 °ف)."
            )
        }

        val deadVolM3 = tank.residual.deadVolume.toCanonical().cubicMeters
        if (!deadVolM3.isFinite() || deadVolM3 < 0.0) {
            issues += errorIssue(
                code = "INVALID_DEAD_VOLUME",
                fieldId = "residual.deadVolume",
                en = "Residual / dead volume cannot be negative.",
                ar = "لا يمكن أن يكون الحجم المتبقي / الميت قيمة سالبة.",
                fixEn = "Enter 0 or a positive dead-stock volume.",
                fixAr = "أدخل 0 أو حجماً متبقياً موجباً."
            )
        }

        if (tableStepMeters != null && (!tableStepMeters.isFinite() || tableStepMeters <= 0.0)) {
            issues += errorIssue(
                code = "INVALID_TABLE_STEP",
                fieldId = "calculation.tableStep",
                en = "Capacity table increment must be strictly positive.",
                ar = "يجب أن تكون خطوة جدول السعة قيمة موجبة تماماً.",
                fixEn = "Enter a positive height/volume increment (e.g. 10 mm or 1 in).",
                fixAr = "أدخل خطوة تزايد موجبة (مثل 10 مم أو 1 بوصة)."
            )
        }

        // 7. If geometry is valid so far, verify level & sensor physical bounds against canonical assembly
        val hasUnsupported = issues.any { it.code.startsWith("UNSUPPORTED_") }
        val hasErrorsSoFar = issues.any { it.severity == IssueSeverity.ERROR }
        if (!hasErrorsSoFar) {
            val assembly = CanonicalGeometryBuilder.buildInternalAssembly(spec, wallMeters ?: 0.0)
            val span = assembly.totalVerticalSpan
            if (requestedLiquidLevelMeters != null) {
                if (!requestedLiquidLevelMeters.isFinite() || requestedLiquidLevelMeters < -1e-9 || requestedLiquidLevelMeters > span + 1e-6) {
                    issues += errorIssue(
                        code = "LIQUID_LEVEL_OUT_OF_RANGE",
                        fieldId = "calculation.liquidLevel",
                        en = "Requested liquid level (${NumberFormatters.formatInvariant(requestedLiquidLevelMeters, 4)} m) lies outside the tank's valid vertical span [0, ${NumberFormatters.formatInvariant(span, 4)} m].",
                        ar = "منسوب السائل المطلوب (${NumberFormatters.formatInvariant(requestedLiquidLevelMeters, 4)} م) يقع خارج النطاق الرأسي الصالح للخزان [0، ${NumberFormatters.formatInvariant(span, 4)} م].",
                        fixEn = "Enter a liquid level between 0 and the maximum internal height.",
                        fixAr = "أدخل منسوب سائل بين 0 وأقصى ارتفاع داخلي للخزان."
                    )
                }
            }
            if (requestedTargetVolumeM3 != null && (!requestedTargetVolumeM3.isFinite() || requestedTargetVolumeM3 < -1e-12)) {
                issues += errorIssue(
                    code = "TARGET_VOLUME_NEGATIVE",
                    fieldId = "calculation.targetVolume",
                    en = "Requested target liquid volume cannot be negative.",
                    ar = "لا يمكن أن يكون حجم السائل المستهدف قيمة سالبة.",
                    fixEn = "Enter a volume ≥ 0 within the tank's total internal capacity.",
                    fixAr = "أدخل حجماً أكبر من أو يساوي الصفر وضمن السعة الكلية للخزان."
                )
            }
            if (tank.sensor.enabled) {
                val sx = tank.sensor.positionX.toCanonical().meters
                val sy = tank.sensor.positionY.toCanonical().meters
                val sz = tank.sensor.positionZ.toCanonical().meters
                val worldSensor = assembly.transform.localToWorld(Point3D(sx, sy, sz))
                if (worldSensor.y < assembly.worldYMin - 1e-4 || worldSensor.y > assembly.worldYMax + 1e-4) {
                    issues += ValidationIssue(
                        code = "SENSOR_EXTERNAL_DATUM",
                        severity = IssueSeverity.WARNING,
                        fieldId = "sensor.positionY",
                        message = BilingualText(
                            en = "Sensor datum lies outside the vertical internal boundary [Ymin, Ymax]; treated as an external/offset reference gauge.",
                            ar = "تقع نقطة مرجع الحساس خارج الحدود الرأسية الداخلية للخزان؛ سيتم التعامل معها كمرجع قياس خارجي بإزاحة."
                        )
                    )
                }
            }
        }

        val finalValid = issues.none { it.severity == IssueSeverity.ERROR }
        return ValidationOutcome(
            isSupported = !hasUnsupported,
            isValid = finalValid,
            issues = issues
        )
    }

    private fun validateCylindrical(
        spec: TankGeometrySpec.Cylindrical,
        tSub: Double,
        wallMeters: Double?,
        issues: MutableList<ValidationIssue>
    ) {
        val rawD = spec.diameter.toCanonical().meters
        val rawL = spec.shellLength.toCanonical().meters
        if (!rawD.isFinite() || rawD <= MIN_DIM_METERS) {
            issues += errorIssue(
                "INVALID_DIAMETER", "geometry.diameter",
                "Cylinder diameter D must be finite and positive.",
                "يجب أن يكون قطر الأسطوانة D قيمة موجبة محددة.",
                "Enter a positive diameter D > 0.", "أدخل قطراً موجباً D > 0."
            )
            return
        }
        val allowZeroCylinder = spec.leftOrBottomHead != HeadProfile.Flat || spec.rightOrTopHead != HeadProfile.Flat
        if (!rawL.isFinite() || rawL < 0.0 || (!allowZeroCylinder && rawL <= MIN_DIM_METERS)) {
            issues += errorIssue(
                "INVALID_SHELL_LENGTH", "geometry.shellLength",
                "Straight shell length L must be positive (or ≥ 0 when shaped heads are present).",
                "يجب أن يكون طول الجدار الأسطواني L موجباً.",
                "Enter a positive straight cylinder length L.", "أدخل طولاً موجباً للجدار الأسطواني L."
            )
            return
        }
        val rIn = rawD * 0.5 - tSub
        val flatSub = (if (spec.leftOrBottomHead == HeadProfile.Flat) tSub else 0.0) +
            (if (spec.rightOrTopHead == HeadProfile.Flat) tSub else 0.0)
        val lIn = rawL - flatSub
        if (rIn <= MIN_DIM_METERS || lIn < 0.0 || (!allowZeroCylinder && lIn <= MIN_DIM_METERS)) {
            issues += errorIssue(
                "WALL_THICKNESS_INVERTS_GEOMETRY", "wallMaterial.wallThickness",
                "Wall thickness exceeds external radius or shell length, causing inverted inner geometry.",
                "سماكة الجدار تتجاوز نصف القطر الخارجي أو الطول، مما يؤدي لانعكاس الهندسة الداخلية.",
                "Verify whether diameter/length and wall thickness use matching units.",
                "تحقق من توافق وحدات القطر والطول مع وحدة سماكة الجدار."
            )
            return
        }
        if (rawD > MAX_DIM_WARNING_METERS || rawL > MAX_DIM_WARNING_METERS) {
            issues += ValidationIssue(
                code = "LARGE_TANK_DIMENSION_NOTICE",
                severity = IssueSeverity.WARNING,
                fieldId = "geometry.diameter",
                message = BilingualText(
                    en = "Entered tank dimension exceeds 250 m; verify that millimeters were not accidentally entered in meters.",
                    ar = "أحد أبعاد الخزان يتجاوز 250 متراً؛ يرجى التأكد من عدم إدخال قيم المليمتر بوحدة المتر بالخطأ."
                )
            )
        }
        validateHead(spec.leftOrBottomHead, rIn, wallMeters, "geometry.leftOrBottomHead", issues)
        validateHead(spec.rightOrTopHead, rIn, wallMeters, "geometry.rightOrTopHead", issues)
    }

    private fun validateHead(
        head: HeadProfile,
        rIn: Double,
        wallMeters: Double?,
        fieldPrefix: String,
        issues: MutableList<ValidationIssue>
    ) {
        when (head) {
            HeadProfile.Flat, HeadProfile.Hemispherical -> Unit
            is HeadProfile.Ellipsoidal -> {
                if (head.preset == EllipsoidalPreset.CUSTOM_SEMI_AXIS) {
                    val h = head.customSemiAxisDepth?.toCanonical()?.meters
                    if (h == null || !h.isFinite() || h <= MIN_DIM_METERS) {
                        issues += errorIssue(
                            "INVALID_ELLIPSOIDAL_DEPTH", "$fieldPrefix.customSemiAxisDepth",
                            "Custom ellipsoidal head axial depth h must be strictly positive.",
                            "يجب أن يكون العمق المحوري للرأس الإهليلجي المخصص h قيمة موجبة تماماً.",
                            "Enter h > 0 (or choose Standard 2:1 Ellipsoidal where h = D/4).",
                            "أدخل عمقاً موجباً h > 0 أو اختر الرأس الإهليلجي القياسي 2:1."
                        )
                    } else if (h > 2.0 * rIn) {
                        issues += ValidationIssue(
                            code = "PROLATE_HEAD_NOTICE",
                            severity = IssueSeverity.WARNING,
                            fieldId = "$fieldPrefix.customSemiAxisDepth",
                            message = BilingualText(
                                en = "Ellipsoidal head depth h exceeds diameter D (deep prolate spheroid); exact prolate surface formula applied.",
                                ar = "عمق الرأس الإهليلجي h يتجاوز القطر D؛ تم تطبيق معادلة السطح الإهليلجي المتطاول الدقيقة."
                            )
                        )
                    }
                }
            }
            is HeadProfile.SphericalSegment -> {
                val p = head.parameter.toCanonical().meters
                if (!p.isFinite() || p <= MIN_DIM_METERS) {
                    issues += errorIssue(
                        "INVALID_SPHERICAL_SEGMENT_PARAM", "$fieldPrefix.parameter",
                        "Spherical-segment parameter must be finite and positive.",
                        "يجب أن يكون معامل القطاع الكروي قيمة موجبة محددة.",
                        "Enter a positive cap depth h or crown sphere radius Rs.",
                        "أدخل عمق قبة موجباً h أو نصف قطر تكور موجباً Rs."
                    )
                } else when (head.paramMode) {
                    SphericalSegmentParamMode.BY_CAP_DEPTH -> {
                        if (p > rIn + 1e-9) {
                            issues += errorIssue(
                                "SPHERICAL_CAP_DEPTH_EXCEEDS_RADIUS", "$fieldPrefix.parameter",
                                "Spherical-segment cap depth h (${NumberFormatters.formatInvariant(p, 4)} m) cannot exceed cylinder radius R (${NumberFormatters.formatInvariant(rIn, 4)} m). GamalTankCalc V4 does not silently reinterpret h > R as crown radius.",
                                "لا يمكن أن يتجاوز عمق القطاع الكروي h نصف قطر الأسطوانة R. إذا كنت تقصد نصف قطر تكور التاج Rs فاختر وضع (بدلالة نصف قطر الكرة Rs).",
                                "Enter h ≤ R, or switch mode to 'By Sphere Crown Radius Rs (Rs ≥ R)'.",
                                "أدخل قيمة h ≤ R، أو غيّر الوضع إلى (بدلالة نصف قطر تكور الكرة Rs)."
                            )
                        }
                    }
                    SphericalSegmentParamMode.BY_CROWN_RADIUS -> {
                        if (p < rIn - 1e-9) {
                            issues += errorIssue(
                                "CROWN_RADIUS_SMALLER_THAN_SHELL", "$fieldPrefix.parameter",
                                "Sphere crown radius Rs (${NumberFormatters.formatInvariant(p, 4)} m) must be ≥ cylinder radius R (${NumberFormatters.formatInvariant(rIn, 4)} m).",
                                "يجب أن يكون نصف قطر تكور الكرة Rs أكبر من أو مساوياً لنصف قطر الأسطوانة R.",
                                "Increase Rs so Rs ≥ R, or switch mode to 'By Cap Axial Depth h'.",
                                "ارفع قيمة Rs بحيث تكون Rs ≥ R، أو اختر الإدخال بدلالة عمق القبة h."
                            )
                        }
                    }
                }
            }
            is HeadProfile.Torispherical -> {
                val dIn = 2.0 * rIn
                val rc = head.preset.crownOverDiameter?.let { it * dIn } ?: head.customCrownRadius?.toCanonical()?.meters
                val rk = head.preset.knuckleOverDiameter?.let { it * dIn } ?: head.customKnuckleRadius?.toCanonical()?.meters
                val sf = head.straightFlange.toCanonical().meters
                if (rc == null || !rc.isFinite() || rc < rIn) {
                    issues += errorIssue(
                        "INVALID_TORISPHERICAL_CROWN", "$fieldPrefix.customCrownRadius",
                        "Torispherical crown radius Rc must be ≥ internal shell radius R.",
                        "يجب أن يكون نصف قطر التاج المقعر Rc أكبر من أو مساوياً لنصف قطر الأسطوانة الداخلي R.",
                        "Set Rc ≥ R (typically Rc ≈ 0.8D to 1.0D).",
                        "اجعل Rc ≥ R (عادة بين 0.8D و 1.0D)."
                    )
                }
                if (rk == null || !rk.isFinite() || rk <= 0.0 || rk >= rIn) {
                    issues += errorIssue(
                        "INVALID_TORISPHERICAL_KNUCKLE", "$fieldPrefix.customKnuckleRadius",
                        "Torispherical knuckle radius rk must satisfy 0 < rk < R.",
                        "يجب أن يحقق نصف قطر الحافة الحلقية rk الشرط (0 < rk < R).",
                        "Set rk between 0.06D (ASME) and 0.308D (Korbbogen), strictly less than R.",
                        "اضبط rk بحيث يكون موجباً وأقل تماماً من نصف القطر R."
                    )
                }
                if (!sf.isFinite() || sf < 0.0) {
                    issues += errorIssue(
                        "INVALID_STRAIGHT_FLANGE", "$fieldPrefix.straightFlange",
                        "Straight flange length Lsf cannot be negative.",
                        "لا يمكن أن يكون طول الشفة المستقيمة Lsf سالباً.",
                        "Enter Lsf ≥ 0.", "أدخل قيمة Lsf ≥ 0."
                    )
                }
                if (rk != null && rk > 0 && rk < 0.06 * dIn - 1e-6) {
                    issues += ValidationIssue(
                        code = "SHARP_KNUCKLE_WARNING",
                        severity = IssueSeverity.WARNING,
                        fieldId = "$fieldPrefix.customKnuckleRadius",
                        message = BilingualText(
                            en = "Knuckle radius rk is smaller than 6% of diameter D (ASME minimum); verify vessel drawing.",
                            ar = "نصف قطر الحافة rk أقل من 6% من القطر D؛ يرجى مراجعة المخطط الهندسي للوعاء."
                        )
                    )
                }
            }
            is HeadProfile.Conical -> {
                val h = head.axialLength.toCanonical().meters
                val r0 = head.truncationRadius.toCanonical().meters
                if (!h.isFinite() || h <= MIN_DIM_METERS) {
                    issues += errorIssue(
                        "INVALID_CONE_LENGTH", "$fieldPrefix.axialLength",
                        "Conical head axial length must be strictly positive.",
                        "يجب أن يكون الطول المحوري للرأس المخروطي موجباً تماماً.",
                        "Enter cone height h > 0.", "أدخل ارتفاع مخروط موجباً h > 0."
                    )
                }
                if (!r0.isFinite() || r0 < 0.0 || r0 >= rIn) {
                    issues += errorIssue(
                        "INVALID_CONE_TRUNCATION", "$fieldPrefix.truncationRadius",
                        "Conical truncation radius r0 must satisfy 0 ≤ r0 < cylinder radius R.",
                        "يجب أن يحقق نصف قطر قطع المخروط الشرط (0 ≤ r0 < R).",
                        "Enter 0 for a pointed cone apex or 0 < r0 < R for a frustum.",
                        "أدخل 0 لمخروط كامل القمة أو قيمة أقل من R لمخروط ناقص."
                    )
                }
            }
        }
    }

    private fun validateSpherical(
        spec: TankGeometrySpec.Spherical,
        tSub: Double,
        issues: MutableList<ValidationIssue>
    ) {
        val d = spec.diameter.toCanonical().meters
        if (!d.isFinite() || d <= MIN_DIM_METERS) {
            issues += errorIssue(
                "INVALID_SPHERE_DIAMETER", "geometry.diameter",
                "Sphere diameter D must be finite and positive.",
                "يجب أن يكون قطر الكرة D موجباً ومحدداً.",
                "Enter D > 0.", "أدخل قطراً موجباً D > 0."
            )
            return
        }
        if (d * 0.5 - tSub <= MIN_DIM_METERS) {
            issues += errorIssue(
                "WALL_THICKNESS_INVERTS_SPHERE", "wallMaterial.wallThickness",
                "Wall thickness exceeds sphere external radius.",
                "سماكة الجدار تتجاوز نصف قطر الكرة الخارجي.",
                "Reduce wall thickness or verify units.", "قلل سماكة الجدار أو تحقق من الوحدات."
            )
        }
    }

    private fun validateRectangular(
        spec: TankGeometrySpec.Rectangular,
        tSub: Double,
        thetaDeg: Double,
        issues: MutableList<ValidationIssue>
    ) {
        val l = spec.length.toCanonical().meters - 2.0 * tSub
        val w = spec.width.toCanonical().meters - 2.0 * tSub
        val h = spec.height.toCanonical().meters - 2.0 * tSub
        if (!l.isFinite() || !w.isFinite() || !h.isFinite() || l <= MIN_DIM_METERS || w <= MIN_DIM_METERS || h <= MIN_DIM_METERS) {
            issues += errorIssue(
                "INVALID_RECTANGULAR_DIMENSIONS", "geometry.length",
                "Internal Length, Width, and Height of a rectangular tank must all be strictly positive.",
                "يجب أن تكون أبعاد الطول والعرض والارتفاع الصافية للخزان المستطيل موجبة تماماً.",
                "Check L, W, H and wall thickness units.", "تحقق من قيم ووحدات الطول والعرض والارتفاع وسماكة الجدار."
            )
        }
        if (spec.orientation == TankOrientation.VERTICAL || abs(thetaDeg) > 85.0) {
            issues += errorIssue(
                "RECTANGULAR_TILT_LIMIT", "geometry.inclination",
                "Rectangular tank model supports horizontal (0°) and longitudinal tilt up to ±85°; for rotated box orientations swap L and H.",
                "يدعم نموذج الخزان المستطيل الوضع الأفقي والميل الطولي حتى ±85°؛ لتدوير الصندوق 90° بدّل قيم الطول والارتفاع.",
                "Set Orientation to Horizontal or Inclined within ±85°.",
                "اختر الوضع الأفقي أو المائل ضمن ±85°."
            )
        }
    }

    private fun validateOval(
        spec: TankGeometrySpec.Oval,
        tSub: Double,
        issues: MutableList<ValidationIssue>
    ) {
        val l = spec.shellLength.toCanonical().meters - 2.0 * tSub
        val w = spec.horizontalWidth.toCanonical().meters - 2.0 * tSub
        val h = spec.verticalHeight.toCanonical().meters - 2.0 * tSub
        if (!l.isFinite() || !w.isFinite() || !h.isFinite() || l <= MIN_DIM_METERS || w <= MIN_DIM_METERS || h <= MIN_DIM_METERS) {
            issues += errorIssue(
                "INVALID_OVAL_DIMENSIONS", "geometry.horizontalWidth",
                "Oval tank shell length, horizontal width W, and vertical height H must all be strictly positive after wall thickness adjustment.",
                "يجب أن تكون أبعاد الطول والعرض والارتفاع للخزان البيضوي موجبة تماماً بعد خصم سماكة الجدار.",
                "Enter positive L, W, and H values.", "أدخل قيماً موجبة للطول L والعرض W والارتفاع H."
            )
        }
    }

    private fun errorIssue(
        code: String,
        fieldId: String,
        en: String,
        ar: String,
        fixEn: String,
        fixAr: String
    ): ValidationIssue = ValidationIssue(
        code = code,
        severity = IssueSeverity.ERROR,
        fieldId = fieldId,
        message = BilingualText(en, ar),
        correctiveAction = BilingualText(fixEn, fixAr)
    )
}
