package com.gamaltankcalc.data.repositories

import com.gamaltankcalc.core.common.BilingualText
import com.gamaltankcalc.core.geometry.*
import com.gamaltankcalc.core.units.*
import java.util.UUID

data class LegacyImportResult(
    val tankDefinition: TankDefinition,
    val legacyComplimentFlag: Boolean,
    val migrationNotes: List<BilingualText>
)

/**
 * Read-only legacy format importer for Paul Lutus's 32-field pipe-delimited (`|`)
 * `CopyPasteTankDescription` format used in TankCalc v7.4 and TankCalcAndroid v3.1.
 *
 * Converts overloaded legacy SPHEREMODE (`r <= R` cap depth vs `r > R` crown radius)
 * into explicit, unambiguous GamalTankCalc V4 [HeadProfile] variants.
 */
object LegacyTankCalcImporter {

    fun parsePipeDelimited(
        rawLine: String,
        targetProjectId: String,
        assignedTankId: String = "tank-" + UUID.randomUUID().toString().take(8)
    ): Result<LegacyImportResult> = runCatching {
        val trimmed = rawLine.trim()
        require(trimmed.isNotEmpty()) { "Legacy tank description string is empty." }
        val tokens = trimmed.split('|')
        require(tokens.size >= 24) {
            "Expected at least 24 pipe-delimited fields in legacy TankCalc record, found ${tokens.size}."
        }

        val tankName = tokens[0].trim().ifBlank { "Imported Legacy Tank" }
        val isImperial = tokens[1].trim() == "1"
        val lenUnit = if (isImperial) LengthUnit.INCH else LengthUnit.METER
        val compliment = tokens[2].trim().equals("true", ignoreCase = true)

        val shellLengthVal = tokens[4].trim().toDouble().coerceAtLeast(0.0)
        val mainRadiusVal = tokens[5].trim().toDouble()
        require(mainRadiusVal > 0.0) { "Legacy mainRadius must be > 0." }
        val leftR = tokens[6].trim().toDouble().coerceAtLeast(0.0)
        val rightR = tokens[7].trim().toDouble().coerceAtLeast(0.0)
        val leftType = tokens[8].trim().toInt()
        val rightType = tokens[9].trim().toInt()
        val leftConeTipR = tokens[10].trim().toDouble().coerceAtLeast(0.0)
        val rightConeTipR = tokens[11].trim().toDouble().coerceAtLeast(0.0)
        val tiltDeg = tokens[12].trim().toDouble()
        val sX = tokens[13].trim().toDouble()
        val sY = tokens[14].trim().toDouble()
        val sZ = tokens[15].trim().toDouble()

        val contentName = tokens[19].trim().ifBlank { "Imported Fluid" }
        val contentSg = tokens[20].trim().toDoubleOrNull()?.takeIf { it > 0.0 }
        val materialName = tokens[21].trim().ifBlank { "Steel" }
        val materialSg = tokens[22].trim().toDoubleOrNull()?.takeIf { it > 0.0 }
        val wallThick = tokens[23].trim().toDoubleOrNull()?.takeIf { it > 0.0 }

        val notes = mutableListOf<BilingualText>()

        fun convertLegacyCap(type: Int, rParam: Double, coneTipR: Double, sideLabel: String): HeadProfile {
            return when (type) {
                0 -> HeadProfile.Flat
                1 -> {
                    if (rParam <= 1e-9) {
                        HeadProfile.Flat
                    } else if (kotlin.math.abs(rParam - mainRadiusVal) <= 1e-6 * mainRadiusVal) {
                        HeadProfile.Hemispherical
                    } else if (rParam < mainRadiusVal) {
                        notes += BilingualText(
                            "Legacy $sideLabel SPHEREMODE parameter ($rParam ${lenUnit.symbolEn} < R=$mainRadiusVal) mapped to explicit Spherical Cap Depth.",
                            "تم تحويل معامل الغطاء الكروي ($sideLabel = $rParam) الأصغر من نصف القطر إلى عمق قبة كروية صريح."
                        )
                        HeadProfile.SphericalSegment(SphericalSegmentParamMode.BY_CAP_DEPTH, EnteredLength(rParam, lenUnit))
                    } else {
                        notes += BilingualText(
                            "Legacy $sideLabel SPHEREMODE parameter ($rParam ${lenUnit.symbolEn} > R=$mainRadiusVal) disambiguated to Spherical Crown Radius.",
                            "تم فصل معامل الغطاء الكروي ($sideLabel = $rParam) الأكبر من نصف القطر إلى نصف قطر تكور كروي صريح."
                        )
                        HeadProfile.SphericalSegment(SphericalSegmentParamMode.BY_CROWN_RADIUS, EnteredLength(rParam, lenUnit))
                    }
                }
                2 -> {
                    if (rParam <= 1e-9) HeadProfile.Flat
                    else if (kotlin.math.abs(rParam - 0.5 * mainRadiusVal) <= 1e-5 * mainRadiusVal) {
                        HeadProfile.Ellipsoidal(EllipsoidalPreset.TWO_TO_ONE)
                    } else {
                        HeadProfile.Ellipsoidal(EllipsoidalPreset.CUSTOM_SEMI_AXIS, EnteredLength(rParam, lenUnit))
                    }
                }
                3 -> {
                    if (rParam <= 1e-9) HeadProfile.Flat
                    else HeadProfile.Conical(
                        axialLength = EnteredLength(rParam, lenUnit),
                        truncationRadius = EnteredLength(coneTipR, lenUnit)
                    )
                }
                else -> HeadProfile.Flat
            }
        }

        val leftHead = convertLegacyCap(leftType, leftR, leftConeTipR, "left")
        val rightHead = convertLegacyCap(rightType, rightR, rightConeTipR, "right")

        val orientation = when {
            kotlin.math.abs(kotlin.math.abs(tiltDeg) - 90.0) <= 1e-4 -> TankOrientation.VERTICAL
            kotlin.math.abs(tiltDeg) <= 1e-4 -> TankOrientation.HORIZONTAL
            else -> TankOrientation.INCLINED
        }

        val family = when {
            shellLengthVal <= 1e-9 && leftHead is HeadProfile.Hemispherical && rightHead is HeadProfile.Hemispherical ->
                TankGeometryFamilyId.SPHERICAL_TANK
            orientation == TankOrientation.VERTICAL && leftHead is HeadProfile.Flat && rightHead is HeadProfile.Flat ->
                TankGeometryFamilyId.VERTICAL_CYLINDER
            orientation == TankOrientation.HORIZONTAL && leftHead is HeadProfile.Flat && rightHead is HeadProfile.Flat ->
                TankGeometryFamilyId.HORIZONTAL_CYLINDER_FLAT
            leftHead is HeadProfile.Hemispherical && rightHead is HeadProfile.Hemispherical ->
                TankGeometryFamilyId.CAPSULE_TANK
            else -> TankGeometryFamilyId.CYLINDER_WITH_END_CAPS
        }

        val geomSpec = if (family == TankGeometryFamilyId.SPHERICAL_TANK) {
            TankGeometrySpec.Spherical(
                diameter = EnteredLength(mainRadiusVal * 2.0, lenUnit)
            )
        } else {
            TankGeometrySpec.Cylindrical(
                familyId = family,
                orientation = orientation,
                inclination = EnteredAngle(tiltDeg.coerceIn(-89.5, 89.5), AngleUnit.DEGREE),
                diameter = EnteredLength(mainRadiusVal * 2.0, lenUnit),
                shellLength = EnteredLength(shellLengthVal, lenUnit),
                leftOrBottomHead = leftHead,
                rightOrTopHead = rightHead
            )
        }

        if (compliment) {
            notes += BilingualText(
                "Legacy 'compliment' (ullage) mode detected — GamalTankCalc V4 displays both Liquid Volume and Ullage Volume simultaneously.",
                "تم رصد وضع الفراغ (Ullage) في السجل القديم — يعرض الإصدار الرابع حجم السائل والحجم الفارغ معاً تلقائياً."
            )
        }

        val hasCustomSensor = kotlin.math.abs(sX) > 1e-9 || kotlin.math.abs(sY + mainRadiusVal) > 1e-6 || kotlin.math.abs(sZ) > 1e-9
        val def = TankDefinition(
            id = assignedTankId,
            projectId = targetProjectId,
            name = tankName,
            tagNumber = "IMP-LEG",
            serviceNote = "Imported from legacy TankCalc 32-field format",
            geometry = geomSpec,
            sensor = SensorConfigurationSpec(
                enabled = hasCustomSensor,
                axisMode = SensorAxisMode.WORLD_VERTICAL,
                positionX = EnteredLength(sX, lenUnit),
                positionY = EnteredLength(sY, lenUnit),
                positionZ = EnteredLength(sZ, lenUnit)
            ),
            wallMaterial = WallAndMaterialSpec(
                materialName = materialName,
                wallThickness = wallThick?.let { EnteredLength(it, lenUnit) },
                materialDensity = materialSg?.let { EnteredDensity(it, DensityUnit.GRAM_PER_CUBIC_CM) }
            ),
            fluid = FluidContentSpec(
                fluidName = contentName,
                fluidDensity = contentSg?.let { EnteredDensity(it, DensityUnit.GRAM_PER_CUBIC_CM) }
            )
        )

        LegacyImportResult(
            tankDefinition = def,
            legacyComplimentFlag = compliment,
            migrationNotes = notes
        )
    }
}
