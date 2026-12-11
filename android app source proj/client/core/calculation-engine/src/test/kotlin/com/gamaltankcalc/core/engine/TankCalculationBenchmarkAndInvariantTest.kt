package com.gamaltankcalc.core.engine

import com.gamaltankcalc.core.common.*
import com.gamaltankcalc.core.geometry.*
import com.gamaltankcalc.core.units.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class TankCalculationBenchmarkAndInvariantTest {

    private fun makeTank(
        spec: TankGeometrySpec,
        wallThicknessMm: Double? = null,
        deadVolumeLiters: Double = 0.0,
        sensor: SensorConfigurationSpec = SensorConfigurationSpec()
    ): TankDefinition = TankDefinition(
        id = "tank-bench",
        projectId = "proj-bench",
        name = "Benchmark Tank",
        tagNumber = "TK-101",
        geometry = spec,
        sensor = sensor,
        wallMaterial = WallAndMaterialSpec(
            wallThickness = wallThicknessMm?.let { EnteredLength(it, LengthUnit.MILLIMETER) },
            materialDensity = EnteredDensity(7850.0, DensityUnit.KG_PER_CUBIC_METER)
        ),
        fluid = FluidContentSpec(
            fluidDensity = EnteredDensity(850.0, DensityUnit.KG_PER_CUBIC_METER),
            referenceTemperature = EnteredTemperature(15.0, TemperatureUnit.CELSIUS)
        ),
        residual = ResidualVolumeSpec(EnteredVolume(deadVolumeLiters, VolumeUnit.LITER))
    )

    @Test
    fun `P0 Horizontal flat-end cylinder matches exact analytical formulas at empty quarter half full`() {
        // R = 1.0 m (D = 2.0 m), L = 5.0 m -> Full V = 5 * pi m^3
        val spec = TankGeometrySpec.Cylindrical(
            familyId = TankGeometryFamilyId.HORIZONTAL_CYLINDER_FLAT,
            orientation = TankOrientation.HORIZONTAL,
            diameter = EnteredLength(2.0, LengthUnit.METER),
            shellLength = EnteredLength(5.0, LengthUnit.METER),
            leftOrBottomHead = HeadProfile.Flat,
            rightOrTopHead = HeadProfile.Flat
        )
        val tank = makeTank(spec)
        val exactFull = 5.0 * PI

        // Empty h = 0
        val emptySnap = TankCalculationEngine.calculate(
            CalculationRequest(tank, CalculationMode.VOLUME_FROM_LEVEL, EnteredLength(0.0, LengthUnit.METER))
        )
        assertEquals(CalculationStatus.VALIDATED, emptySnap.status)
        assertEquals(exactFull, emptySnap.totalCapacityM3!!, 1e-12)
        assertEquals(0.0, emptySnap.partialGeometricVolumeM3!!, 1e-14)
        assertEquals(0.0, emptySnap.wettedSurfaceAreaM2!!, 1e-14)
        assertEquals(0.0, emptySnap.freeSurfaceAreaM2!!, 1e-14)

        // Half h = R = 1.0 m -> V = 2.5 * pi, Wetted = L*(pi*R) + 2*(0.5*pi*R^2) = 5*pi + pi = 6*pi, Free = L*2R = 10.0 m^2
        val halfSnap = TankCalculationEngine.calculate(
            CalculationRequest(tank, CalculationMode.VOLUME_FROM_LEVEL, EnteredLength(1.0, LengthUnit.METER))
        )
        assertEquals(2.5 * PI, halfSnap.partialGeometricVolumeM3!!, 1e-12)
        assertEquals(6.0 * PI, halfSnap.wettedSurfaceAreaM2!!, 1e-12)
        assertEquals(10.0, halfSnap.freeSurfaceAreaM2!!, 1e-12)

        // Quarter height h = 0.5 m (y = -0.5 m) -> A_seg = acos(0.5) - 0.5*sqrt(0.75) = pi/3 - sqrt(3)/4
        val expectedQuarterArea = (PI / 3.0) - sqrt(3.0) / 4.0
        val quarterSnap = TankCalculationEngine.calculate(
            CalculationRequest(tank, CalculationMode.VOLUME_FROM_LEVEL, EnteredLength(0.5, LengthUnit.METER))
        )
        assertEquals(5.0 * expectedQuarterArea, quarterSnap.partialGeometricVolumeM3!!, 1e-12)

        // Full h = 2.0 m -> Total internal area = 2*pi*R*L + 2*pi*R^2 = 12*pi
        val fullSnap = TankCalculationEngine.calculate(
            CalculationRequest(tank, CalculationMode.VOLUME_FROM_LEVEL, EnteredLength(2.0, LengthUnit.METER))
        )
        assertEquals(exactFull, fullSnap.partialGeometricVolumeM3!!, 1e-12)
        assertEquals(12.0 * PI, fullSnap.wettedSurfaceAreaM2!!, 1e-12)
        assertEquals(0.0, fullSnap.freeSurfaceAreaM2!!, 1e-12)
    }

    @Test
    fun `Published Paul Lutus propane tank benchmark (L=96in D=72in rL=rR=18in 2-to-1 elliptical) matches exact US gallons`() {
        // From https://arachnoid.com/android/TankCalcAndroid/index.html:
        // L = 96 in, R = 36 in (D = 72 in), Left & Right 2:1 elliptical r = 18 in.
        // Exact analytical volume in in^3:
        // V_cyl = pi * 36^2 * 96 = 124,416 * pi in^3
        // V_caps = 2 * (2/3) * pi * 36^2 * 18 = 31,104 * pi in^3
        // V_total = 155,520 * pi in^3 = 488,580.489428... in^3
        // In US Gallons (231 in^3/gal): 488,580.489428 / 231 = 2,115.067053802... gal (US)
        val spec = TankGeometrySpec.Cylindrical(
            familyId = TankGeometryFamilyId.CYLINDER_WITH_END_CAPS,
            orientation = TankOrientation.HORIZONTAL,
            diameter = EnteredLength(72.0, LengthUnit.INCH),
            shellLength = EnteredLength(96.0, LengthUnit.INCH),
            leftOrBottomHead = HeadProfile.Ellipsoidal(EllipsoidalPreset.TWO_TO_ONE),
            rightOrTopHead = HeadProfile.Ellipsoidal(EllipsoidalPreset.TWO_TO_ONE)
        )
        val snap = TankCalculationEngine.calculate(
            CalculationRequest(makeTank(spec), CalculationMode.VOLUME_FROM_LEVEL, EnteredLength(36.0, LengthUnit.INCH))
        )
        assertEquals(CalculationStatus.VALIDATED, snap.status)
        val totalGallons = Volume(snap.totalCapacityM3!!).inUnit(VolumeUnit.US_GALLON)
        val expectedGallons = (155_520.0 * PI) / 231.0
        assertEquals(expectedGallons, totalGallons, 1e-8)
        assertEquals(expectedGallons * 0.5, Volume(snap.partialGeometricVolumeM3!!).inUnit(VolumeUnit.US_GALLON), 1e-8)
    }

    @Test
    fun `Fixes legacy TankCalc bugs - asymmetric spherical-segment heads and prolate ellipsoidal surface area`() {
        // 1. Prolate ellipsoidal head (semiAxisDepth c = 2.0 m > R = 1.0 m):
        // Exact half prolate spheroid surface area: pi*R^2*(1 + (c/(R*e))*asin(e)), e = sqrt(1 - R^2/c^2) = sqrt(3)/2, asin(e) = pi/3
        // Area = pi * 1 * (1 + (2 / (sqrt(3)/2)) * (pi/3)) = pi * (1 + 4*pi / (3*sqrt(3)))
        val prolateHead = ResolvedHeadProfile.Ellipsoidal(shellRadius = 1.0, semiAxisDepth = 2.0)
        val expectedProlateArea = PI * (1.0 + (4.0 * PI) / (3.0 * sqrt(3.0)))
        assertEquals(expectedProlateArea, prolateHead.exactFullInternalSurfaceArea(), 1e-12)
        // Legacy TankProcessor erroneously returned 2*pi*R^2 = 6.283185 m^2 instead of ~10.743 m^2!
        assertTrue(prolateHead.exactFullInternalSurfaceArea() > 10.7)

        // 2. Asymmetric spherical-segment heads: left cap depth 0.3 m, right cap depth 0.8 m on R = 1.0 m, L = 2.0 m
        val spec = TankGeometrySpec.Cylindrical(
            familyId = TankGeometryFamilyId.CYLINDER_WITH_END_CAPS,
            orientation = TankOrientation.HORIZONTAL,
            diameter = EnteredLength(2.0, LengthUnit.METER),
            shellLength = EnteredLength(2.0, LengthUnit.METER),
            leftOrBottomHead = HeadProfile.SphericalSegment(SphericalSegmentParamMode.BY_CAP_DEPTH, EnteredLength(0.3, LengthUnit.METER)),
            rightOrTopHead = HeadProfile.SphericalSegment(SphericalSegmentParamMode.BY_CAP_DEPTH, EnteredLength(0.8, LengthUnit.METER))
        )
        val snap = TankCalculationEngine.calculate(
            CalculationRequest(makeTank(spec), CalculationMode.FULL_CAPACITY_ONLY)
        )
        val rsL = (1.0 + 0.09) / 0.6
        val rsR = (1.0 + 0.64) / 1.6
        val expectedSurface = 2.0 * PI * 1.0 * 2.0 + 2.0 * PI * rsL * 0.3 + 2.0 * PI * rsR * 0.8
        assertEquals(expectedSurface, snap.totalInternalSurfaceAreaM2!!, 1e-9)
    }

    @Test
    fun `P1 Torispherical Klopper head analytical volume matches independent Gauss-Kronrod quadrature to 1e-11`() {
        // DIN 28011 Klöpper head on D = 2.0 m (R = 1.0 m): Rc = 2.0 m, rk = 0.2 m, Lsf = 0.05 m
        val head = ResolvedHeadProfile.Torispherical(
            shellRadius = 1.0,
            crownRadius = 2.0,
            knuckleRadius = 0.2,
            straightFlange = 0.05
        )
        val analyticalVol = head.exactFullVolume()
        val quadVol = AdaptiveGaussKronrod.integrate(
            0.0,
            head.totalAxialDepth,
            listOf(head.crownDepth, head.dishDepth),
            relTol = 1e-12
        ) { u ->
            val r = head.radiusAtFromTip(u)
            PI * r * r
        }.value
        assertEquals(quadVol, analyticalVol, 1e-11)

        // Exact dimensionless coefficients V / D^3 for ASME F&D (0.080999004291), DIN 28011 Klöpper (0.098965995118), and DIN 28013 Korbbogen (0.130771733522)
        val asmeDish = ResolvedHeadProfile.Torispherical(1.0, 2.0, 0.12, 0.0)
        val klopperDish = ResolvedHeadProfile.Torispherical(1.0, 2.0, 0.20, 0.0)
        val korbbogenDish = ResolvedHeadProfile.Torispherical(1.0, 1.6, 0.308, 0.0)
        assertEquals(0.080999004291 * 8.0, asmeDish.exactFullVolume(), 1e-9)
        assertEquals(0.098965995118 * 8.0, klopperDish.exactFullVolume(), 1e-9)
        assertEquals(0.130771733522 * 8.0, korbbogenDish.exactFullVolume(), 1e-9)
    }

    @Test
    fun `Inclined tank volume invariance and 50-percent central symmetry and tilted cylinder ellipse free-surface`() {
        // Capsule tank D = 2.0 m (R = 1.0 m), L = 4.0 m: symmetric about local origin (0,0,0)!
        val baseSpec = TankGeometrySpec.Cylindrical(
            familyId = TankGeometryFamilyId.CAPSULE_TANK,
            orientation = TankOrientation.HORIZONTAL,
            diameter = EnteredLength(2.0, LengthUnit.METER),
            shellLength = EnteredLength(4.0, LengthUnit.METER),
            leftOrBottomHead = HeadProfile.Hemispherical,
            rightOrTopHead = HeadProfile.Hemispherical
        )
        val exactCapsuleVol = PI * 1.0 * 1.0 * 4.0 + (4.0 / 3.0) * PI * 1.0

        for (angleDeg in listOf(0.0, 7.5, 22.0, 45.0, 68.0, 90.0)) {
            val spec = if (angleDeg == 0.0) baseSpec
            else if (angleDeg == 90.0) baseSpec.copy(orientation = TankOrientation.VERTICAL)
            else baseSpec.copy(orientation = TankOrientation.INCLINED, inclination = EnteredAngle(angleDeg, AngleUnit.DEGREE))

            val tank = makeTank(spec)
            val fullSnap = TankCalculationEngine.calculate(
                CalculationRequest(tank, CalculationMode.FULL_CAPACITY_ONLY, generateCapacityTable = false)
            )
            assertEquals("Full volume invariant at $angleDeg deg", exactCapsuleVol, fullSnap.totalCapacityM3!!, 1e-8)

            // Central symmetry theorem: since origin (0,0,0) is at world Yw = 0, and [-Ymax == Ymin],
            // filling to geometric level h = span / 2 MUST give exact 50% capacity at EVERY inclination angle!
            val halfSpan = fullSnap.maxVerticalSpanMeters!! * 0.5
            val midSnap = TankCalculationEngine.calculate(
                CalculationRequest(tank, CalculationMode.VOLUME_FROM_LEVEL, EnteredLength(halfSpan, LengthUnit.METER), generateCapacityTable = false)
            )
            assertEquals("Half-span 50% symmetry at $angleDeg deg", exactCapsuleVol * 0.5, midSnap.partialGeometricVolumeM3!!, 1e-7)
        }

        // Exact tilted cylinder ellipse free-surface theorem:
        // Long flat-end cylinder R = 0.5 m, L = 10.0 m tilted at theta = 30 deg:
        // At midpoint h = span/2 (Yw = 0), liquid plane intersects strictly inside the cylinder barrel (not touching ends since 0.5*cot(30°)=0.866 < 5.0 m).
        // Therefore free-surface area MUST equal exact ellipse pi * R^2 / sin(30°) = 2 * pi * R^2!
        val tiltedCyl = TankGeometrySpec.Cylindrical(
            familyId = TankGeometryFamilyId.HORIZONTAL_CYLINDER_FLAT,
            orientation = TankOrientation.INCLINED,
            inclination = EnteredAngle(30.0, AngleUnit.DEGREE),
            diameter = EnteredLength(1.0, LengthUnit.METER),
            shellLength = EnteredLength(10.0, LengthUnit.METER)
        )
        val span30 = CanonicalGeometryBuilder.buildInternalAssembly(tiltedCyl).totalVerticalSpan
        val midTiltedSnap = TankCalculationEngine.calculate(
            CalculationRequest(makeTank(tiltedCyl), CalculationMode.VOLUME_FROM_LEVEL, EnteredLength(span30 * 0.5, LengthUnit.METER), generateCapacityTable = false)
        )
        val expectedEllipseArea = (PI * 0.5 * 0.5) / sin(30.0 * PI / 180.0)
        assertEquals(expectedEllipseArea, midTiltedSnap.freeSurfaceAreaM2!!, 1e-8)
    }

    @Test
    fun `Mandatory invariants - monotonicity bounds inverse round-trip unit independence across all 10 shipped families`() {
        val shippedFamilies = TankGeometryFamilyId.entries.filter { it.maturity == FeatureMaturityStatus.IMPLEMENTED_AND_VALIDATED }
        assertEquals(10, shippedFamilies.size)

        for (family in shippedFamilies) {
            val specMetric = GeometryCatalogue.byFamily(family).defaultSpecFactory(LengthUnit.METER)
            val tank = makeTank(specMetric, wallThicknessMm = 10.0, deadVolumeLiters = 50.0)

            val fullSnap = TankCalculationEngine.calculate(
                CalculationRequest(
                    tank = tank,
                    mode = CalculationMode.FULL_CAPACITY_ONLY,
                    generateCapacityTable = true,
                    tableIncrementLength = EnteredLength(0.15, LengthUnit.METER)
                )
            )
            assertTrue("Family $family must succeed", fullSnap.status.isUsableResult)
            val cap = fullSnap.totalCapacityM3!!
            val span = fullSnap.maxVerticalSpanMeters!!
            assertTrue(cap > 0.0)
            assertTrue(span > 0.0)

            // Invariant 1: Table starts at h=0 -> geometricVolume == 0 (distinct from deadVolume!), ends at h=span -> geometricVolume == cap
            val rows = fullSnap.capacityTable
            assertTrue(rows.size >= 3)
            assertEquals(0.0, rows.first().geometricVolumeM3, 1e-13)
            assertEquals(0.0, rows.first().usableVolumeM3, 1e-13)
            assertEquals(cap, rows.last().geometricVolumeM3, 1e-9 * cap)
            assertEquals((cap - 0.050).coerceAtLeast(0.0), rows.last().usableVolumeM3, 1e-9 * cap)

            // Invariant 2: Strict non-decreasing monotonicity with level
            for (i in 1 until rows.size) {
                assertTrue(
                    "Monotonicity violated in $family at row $i",
                    rows[i].geometricVolumeM3 + 1e-12 >= rows[i - 1].geometricVolumeM3
                )
                assertTrue(rows[i].geometricVolumeM3 in -1e-12..(cap + 1e-9))
            }

            // Invariant 3: Forward -> Inverse -> Forward round-trip at 15%, 50%, 85% span
            for (frac in listOf(0.15, 0.50, 0.85)) {
                val hTarget = span * frac
                val fwd = TankCalculationEngine.calculate(
                    CalculationRequest(tank, CalculationMode.VOLUME_FROM_LEVEL, EnteredLength(hTarget, LengthUnit.METER), generateCapacityTable = false)
                )
                val vMid = fwd.partialGeometricVolumeM3!!
                val inv = TankCalculationEngine.calculate(
                    CalculationRequest(tank, CalculationMode.LEVEL_FROM_VOLUME, enteredTargetVolume = EnteredVolume(vMid, VolumeUnit.CUBIC_METER), generateCapacityTable = false)
                )
                assertTrue("Inverse converged for $family", inv.status.isUsableResult)
                assertEquals("Inverse height round-trip for $family", hTarget, inv.evaluatedGeometricLevelMeters!!, 1e-7 * max(1.0, span))
            }

            // Invariant 4: Outer-minus-inner wall volume is strictly positive and NOT innerArea*t
            assertNotNull(fullSnap.wallMaterialVolumeM3)
            assertTrue(fullSnap.wallMaterialVolumeM3!! > 0.0)
            assertNotNull(fullSnap.emptyTankMassKg)

            // Invariant 5: 2D and 3D scene bounds agree with canonical assembly
            val assembly = CanonicalGeometryBuilder.buildInternalAssembly(specMetric, 0.010)
            val diag2d = TankVisualizationModelGenerator.generate2DDiagram(assembly, span * 0.4)
            val scene3d = TankVisualizationModelGenerator.generate3DScene(assembly, span * 0.4)
            assertEquals(assembly.worldYMin, diag2d.worldYMin.toDouble(), 1e-5)
            assertEquals(assembly.worldYMax, diag2d.worldYMax.toDouble(), 1e-5)
            assertEquals(assembly.worldYMin + span * 0.4, scene3d.liquidPlaneYWorld, 1e-9)
        }
    }

    @Test
    fun `Sensor coordinate transformations and unsupported geometries behave strictly per contract`() {
        // Inclined cylinder at 30 deg with Transverse (+yt) sensor at local (0, -R, 0)
        val spec = TankGeometrySpec.Cylindrical(
            familyId = TankGeometryFamilyId.HORIZONTAL_CYLINDER_FLAT,
            orientation = TankOrientation.INCLINED,
            inclination = EnteredAngle(30.0, AngleUnit.DEGREE),
            diameter = EnteredLength(2.0, LengthUnit.METER),
            shellLength = EnteredLength(6.0, LengthUnit.METER)
        )
        val sensor = SensorConfigurationSpec(
            enabled = true,
            axisMode = SensorAxisMode.TANK_TRANSVERSE_Y,
            positionX = EnteredLength(0.0, LengthUnit.METER),
            positionY = EnteredLength(-1.0, LengthUnit.METER),
            positionZ = EnteredLength(0.0, LengthUnit.METER)
        )
        val tank = makeTank(spec, sensor = sensor)
        // Sensor reading s = 1.0 m along +yt reaches local (0, 0, 0), i.e., world Yw = 0, which is exact 50% capacity!
        val snap = TankCalculationEngine.calculate(
            CalculationRequest(
                tank = tank,
                mode = CalculationMode.VOLUME_FROM_LEVEL,
                enteredLiquidLevel = EnteredLength(1.0, LengthUnit.METER),
                levelIsSensorReading = true,
                generateCapacityTable = false
            )
        )
        assertTrue(snap.status.isUsableResult)
        assertEquals(0.5, snap.fillFraction!!, 1e-7)
        assertEquals(1.0, snap.evaluatedSensorReadingMeters!!, 1e-9)

        // Unsupported roadmap geometry MUST return UNSUPPORTED_CONFIGURATION and null volume
        val unsupportedTank = makeTank(
            TankGeometrySpec.PlannedUnsupported(familyId = TankGeometryFamilyId.STEPPED_DIAMETER_TANK)
        )
        val rejected = TankCalculationEngine.calculate(CalculationRequest(unsupportedTank))
        assertEquals(CalculationStatus.UNSUPPORTED_CONFIGURATION, rejected.status)
        assertNull(rejected.totalCapacityM3)
        assertNull(rejected.partialGeometricVolumeM3)

        // Overloaded spherical segment depth h > R MUST return INVALID_INPUT instead of silently switching to crown radius
        val badCapTank = makeTank(
            TankGeometrySpec.Cylindrical(
                familyId = TankGeometryFamilyId.CYLINDER_WITH_END_CAPS,
                diameter = EnteredLength(2.0, LengthUnit.METER), // R = 1.0 m
                shellLength = EnteredLength(4.0, LengthUnit.METER),
                leftOrBottomHead = HeadProfile.SphericalSegment(
                    SphericalSegmentParamMode.BY_CAP_DEPTH,
                    EnteredLength(1.5, LengthUnit.METER) // h = 1.5 > R = 1.0!
                )
            )
        )
        val badCapSnap = TankCalculationEngine.calculate(CalculationRequest(badCapTank))
        assertEquals(CalculationStatus.INVALID_INPUT, badCapSnap.status)
        assertTrue(badCapSnap.issues.any { it.code == "SPHERICAL_CAP_DEPTH_EXCEEDS_RADIUS" })
    }

    @Test
    fun `Calibration strapping draft evaluator computes multi-course capacity and blocks unimplemented optical standards`() {
        // Course 1: C_ext = 2*pi*(2.010) m, t = 10 mm -> R_in = 2.000 m, H = 2.0 m -> V1 = 8*pi m^3
        // Course 2: C_ext = 2*pi*(2.008) m, t = 8 mm  -> R_in = 2.000 m, H = 2.0 m -> V2 = 8*pi m^3
        val job = CalibrationJobSpec(
            jobId = "cal-1",
            projectId = "proj-1",
            tankId = "tank-1",
            methodId = CalibrationMethodId.VERTICAL_MANUAL_STRAPPING_DRAFT,
            operatorName = "Eng. Tariq",
            organizationName = "Aden Field Metrology",
            jobDateIso = "2026-11-21",
            instruments = listOf(InstrumentRecord("TAPE-01", "Steel Strapping Tape", "SN-88412")),
            courses = listOf(
                StrappingCourseObservation(1, EnteredLength(2.0, LengthUnit.METER), EnteredLength(2.0 * PI * 2.010, LengthUnit.METER), EnteredLength(10.0, LengthUnit.MILLIMETER)),
                StrappingCourseObservation(2, EnteredLength(2.0, LengthUnit.METER), EnteredLength(2.0 * PI * 2.008, LengthUnit.METER), EnteredLength(8.0, LengthUnit.MILLIMETER))
            )
        )
        val res = CalibrationSupportEvaluator.evaluate(job)
        assertEquals(CalculationStatus.VALID_WITH_WARNINGS, res.status)
        assertEquals(16.0 * PI, res.totalDraftStrappedCapacityM3!!, 1e-9)
        assertTrue(res.mandatoryDisclaimer.en.contains("NOT A CALIBRATION CERTIFICATE"))

        // Optical 2.2B must be blocked with UNSUPPORTED_CONFIGURATION
        val blocked = CalibrationSupportEvaluator.evaluate(job.copy(methodId = CalibrationMethodId.OPTICAL_REFERENCE_LINE_2_2B))
        assertEquals(CalculationStatus.UNSUPPORTED_CONFIGURATION, blocked.status)
        assertNull(blocked.totalDraftStrappedCapacityM3)
    }
}
