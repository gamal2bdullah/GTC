package com.gamaltankcalc.core.geometry

import com.gamaltankcalc.core.units.Angle
import kotlin.math.*

/**
 * Shared 3D right-handed coordinate transform between tank-local frame (xt, yt, zt)
 * and world frame (Xw, Yw, Zw) where +Yw is vertical upward against gravity.
 */
data class Point3D(val x: Double, val y: Double, val z: Double)

data class TankCoordinateTransform(
    val thetaRadians: Double
) {
    val cosTheta: Double = cos(thetaRadians)
    val sinTheta: Double = sin(thetaRadians)

    fun localToWorld(local: Point3D): Point3D = Point3D(
        x = local.x * cosTheta - local.y * sinTheta,
        y = local.x * sinTheta + local.y * cosTheta,
        z = local.z
    )

    fun worldToLocal(world: Point3D): Point3D = Point3D(
        x = world.x * cosTheta + world.y * sinTheta,
        y = -world.x * sinTheta + world.y * cosTheta,
        z = world.z
    )

    fun worldY(localX: Double, localY: Double): Double =
        localX * sinTheta + localY * cosTheta
}

/**
 * Resolved internal head profile in canonical SI (meters) attached to a circular shell of radius R.
 * Parameter `u` runs from `0.0` at the head outer tip/apex to `totalAxialDepth` at the shell weld plane.
 */
sealed class ResolvedHeadProfile {
    abstract val shellRadius: Double
    abstract val totalAxialDepth: Double

    abstract fun radiusAtFromTip(u: Double): Double
    abstract fun drDuAtFromTip(u: Double): Double
    abstract fun exactFullVolume(): Double
    abstract fun exactFullInternalSurfaceArea(): Double

    data class Flat(override val shellRadius: Double) : ResolvedHeadProfile() {
        override val totalAxialDepth: Double = 0.0
        override fun radiusAtFromTip(u: Double): Double = shellRadius
        override fun drDuAtFromTip(u: Double): Double = 0.0
        override fun exactFullVolume(): Double = 0.0
        override fun exactFullInternalSurfaceArea(): Double = PI * shellRadius * shellRadius
    }

    data class Hemispherical(override val shellRadius: Double) : ResolvedHeadProfile() {
        override val totalAxialDepth: Double = shellRadius
        override fun radiusAtFromTip(u: Double): Double {
            val uc = u.coerceIn(0.0, shellRadius)
            return sqrt((2.0 * shellRadius * uc - uc * uc).coerceAtLeast(0.0))
        }
        override fun drDuAtFromTip(u: Double): Double {
            val uc = u.coerceIn(1e-12, shellRadius)
            val r = radiusAtFromTip(uc)
            return if (r < 1e-12) 0.0 else (shellRadius - uc) / r
        }
        override fun exactFullVolume(): Double = (2.0 / 3.0) * PI * shellRadius * shellRadius * shellRadius
        override fun exactFullInternalSurfaceArea(): Double = 2.0 * PI * shellRadius * shellRadius
    }

    data class Ellipsoidal(
        override val shellRadius: Double,
        val semiAxisDepth: Double
    ) : ResolvedHeadProfile() {
        override val totalAxialDepth: Double = semiAxisDepth
        override fun radiusAtFromTip(u: Double): Double {
            val uc = u.coerceIn(0.0, semiAxisDepth)
            val xi = (semiAxisDepth - uc) / semiAxisDepth
            return shellRadius * sqrt((1.0 - xi * xi).coerceAtLeast(0.0))
        }
        override fun drDuAtFromTip(u: Double): Double {
            val uc = u.coerceIn(1e-12, semiAxisDepth)
            val xi = (semiAxisDepth - uc) / semiAxisDepth
            val denom = sqrt((1.0 - xi * xi).coerceAtLeast(1e-18))
            return (shellRadius / semiAxisDepth) * (xi / denom)
        }
        override fun exactFullVolume(): Double = (2.0 / 3.0) * PI * shellRadius * shellRadius * semiAxisDepth
        override fun exactFullInternalSurfaceArea(): Double {
            val r = shellRadius
            val c = semiAxisDepth
            return when {
                abs(c - r) <= 1e-11 * r -> 2.0 * PI * r * r
                c < r -> {
                    // Half oblate spheroid (fixes legacy TankCalc bug where c > r was truncated)
                    val e = sqrt(1.0 - (c * c) / (r * r))
                    val atanhE = 0.5 * ln((1.0 + e) / (1.0 - e))
                    PI * r * r * (1.0 + ((1.0 - e * e) / e) * atanhE)
                }
                else -> {
                    // Half prolate spheroid (c > r)
                    val e = sqrt(1.0 - (r * r) / (c * c))
                    PI * r * r * (1.0 + (c / (r * e)) * asin(e))
                }
            }
        }
    }

    data class SphericalSegment(
        override val shellRadius: Double,
        val capDepth: Double,
        val crownSphereRadius: Double
    ) : ResolvedHeadProfile() {
        override val totalAxialDepth: Double = capDepth
        override fun radiusAtFromTip(u: Double): Double {
            val uc = u.coerceIn(0.0, capDepth)
            val dx = crownSphereRadius - uc
            return sqrt((crownSphereRadius * crownSphereRadius - dx * dx).coerceAtLeast(0.0))
        }
        override fun drDuAtFromTip(u: Double): Double {
            val uc = u.coerceIn(1e-12, capDepth)
            val r = radiusAtFromTip(uc)
            return if (r < 1e-12) 0.0 else (crownSphereRadius - uc) / r
        }
        override fun exactFullVolume(): Double =
            (PI * capDepth / 6.0) * (3.0 * shellRadius * shellRadius + capDepth * capDepth)
        override fun exactFullInternalSurfaceArea(): Double =
            2.0 * PI * crownSphereRadius * capDepth
    }

    data class Torispherical(
        override val shellRadius: Double,
        val crownRadius: Double,
        val knuckleRadius: Double,
        val straightFlange: Double
    ) : ResolvedHeadProfile() {
        val sinAlpha: Double = (shellRadius - knuckleRadius) / (crownRadius - knuckleRadius)
        val cosAlpha: Double = sqrt((1.0 - sinAlpha * sinAlpha).coerceAtLeast(0.0))
        val crownDepth: Double = crownRadius * (1.0 - cosAlpha)
        val knuckleDepth: Double = knuckleRadius * cosAlpha
        val dishDepth: Double = crownDepth + knuckleDepth
        override val totalAxialDepth: Double = dishDepth + straightFlange

        override fun radiusAtFromTip(u: Double): Double {
            val uc = u.coerceIn(0.0, totalAxialDepth)
            return when {
                uc <= crownDepth -> {
                    val dx = crownRadius - uc
                    sqrt((crownRadius * crownRadius - dx * dx).coerceAtLeast(0.0))
                }
                uc <= dishDepth -> {
                    val du = dishDepth - uc
                    (shellRadius - knuckleRadius) + sqrt((knuckleRadius * knuckleRadius - du * du).coerceAtLeast(0.0))
                }
                else -> shellRadius
            }
        }

        override fun drDuAtFromTip(u: Double): Double {
            val uc = u.coerceIn(1e-12, totalAxialDepth)
            return when {
                uc <= crownDepth -> {
                    val r = radiusAtFromTip(uc)
                    if (r < 1e-12) 0.0 else (crownRadius - uc) / r
                }
                uc <= dishDepth -> {
                    val du = dishDepth - uc
                    val radTerm = sqrt((knuckleRadius * knuckleRadius - du * du).coerceAtLeast(1e-18))
                    du / radTerm
                }
                else -> 0.0
            }
        }

        override fun exactFullVolume(): Double {
            // Exact volume of spherical cap of height crownDepth and sphere radius crownRadius:
            val crownBaseR = crownRadius * sinAlpha
            val vCrown = (PI * crownDepth / 6.0) * (3.0 * crownBaseR * crownBaseR + crownDepth * crownDepth)
            // Exact volume of toroidal knuckle zone: u in [crownDepth, dishDepth], let w = dishDepth - u in [0, knuckleDepth]
            // r(w) = c + sqrt(rk^2 - w^2), where c = R - rk, Hk = knuckleDepth = rk * cosAlpha
            // Integral_{0}^{Hk} pi * (c^2 + 2*c*sqrt(rk^2 - w^2) + rk^2 - w^2) dw
            val c = shellRadius - knuckleRadius
            val rk = knuckleRadius
            val hk = knuckleDepth
            val alpha = acos(cosAlpha.coerceIn(-1.0, 1.0))
            val halfPiMinusAlpha = (PI / 2.0) - alpha // since sin(halfPiMinusAlpha) = cosAlpha = hk / rk
            val integralSqrt = 0.5 * (hk * sqrt((rk * rk - hk * hk).coerceAtLeast(0.0)) + rk * rk * halfPiMinusAlpha)
            val vKnuckle = PI * (c * c * hk + 2.0 * c * integralSqrt + rk * rk * hk - (hk * hk * hk) / 3.0)
            val vFlange = PI * shellRadius * shellRadius * straightFlange
            return vCrown + vKnuckle + vFlange
        }

        override fun exactFullInternalSurfaceArea(): Double {
            // Spherical crown zone: 2 * pi * Rc * crownDepth
            val aCrown = 2.0 * PI * crownRadius * crownDepth
            // Toroidal knuckle zone: parameterize by phi in [alpha, pi/2], r(phi) = c + rk*sin(phi), ds = rk * dphi
            // Area = Integral_{alpha}^{pi/2} 2 * pi * (c + rk*sin(phi)) * rk dphi
            //      = 2 * pi * rk * [ c * (pi/2 - alpha) + rk * cos(alpha) ]
            val c = shellRadius - knuckleRadius
            val rk = knuckleRadius
            val alpha = acos(cosAlpha.coerceIn(-1.0, 1.0))
            val aKnuckle = 2.0 * PI * rk * (c * ((PI / 2.0) - alpha) + rk * cosAlpha)
            val aFlange = 2.0 * PI * shellRadius * straightFlange
            return aCrown + aKnuckle + aFlange
        }
    }

    data class Conical(
        override val shellRadius: Double,
        val axialLength: Double,
        val truncationRadius: Double
    ) : ResolvedHeadProfile() {
        override val totalAxialDepth: Double = axialLength
        override fun radiusAtFromTip(u: Double): Double {
            val uc = u.coerceIn(0.0, axialLength)
            return truncationRadius + (shellRadius - truncationRadius) * (uc / axialLength)
        }
        override fun drDuAtFromTip(u: Double): Double =
            (shellRadius - truncationRadius) / axialLength

        override fun exactFullVolume(): Double =
            (PI * axialLength / 3.0) * (
                shellRadius * shellRadius +
                    shellRadius * truncationRadius +
                    truncationRadius * truncationRadius
                )

        override fun exactFullInternalSurfaceArea(): Double {
            val slant = hypot(axialLength, shellRadius - truncationRadius)
            val lateral = PI * (shellRadius + truncationRadius) * slant
            val endDisk = PI * truncationRadius * truncationRadius
            return lateral + endDisk
        }
    }
}

/**
 * Canonical resolved internal SI tank model + optional outer envelope for wall mass.
 */
sealed class CanonicalTankAssembly {
    abstract val familyId: TankGeometryFamilyId
    abstract val transform: TankCoordinateTransform
    abstract val worldYMin: Double
    abstract val worldYMax: Double
    val totalVerticalSpan: Double get() = worldYMax - worldYMin

    data class AxisymmetricAssembly(
        override val familyId: TankGeometryFamilyId,
        override val transform: TankCoordinateTransform,
        val cylinderRadius: Double,
        val cylinderLength: Double,
        val leftHead: ResolvedHeadProfile,
        val rightHead: ResolvedHeadProfile,
        override val worldYMin: Double,
        override val worldYMax: Double
    ) : CanonicalTankAssembly() {
        val halfCylinder: Double = cylinderLength * 0.5
        val xMinLocal: Double = -halfCylinder - leftHead.totalAxialDepth
        val xMaxLocal: Double = halfCylinder + rightHead.totalAxialDepth

        fun radiusAtLocalX(x: Double): Double = when {
            x < -halfCylinder -> leftHead.radiusAtFromTip(x - xMinLocal)
            x <= halfCylinder -> cylinderRadius
            else -> rightHead.radiusAtFromTip(xMaxLocal - x)
        }

        fun drDxAtLocalX(x: Double): Double = when {
            x < -halfCylinder -> leftHead.drDuAtFromTip(x - xMinLocal)
            x <= halfCylinder -> 0.0
            else -> -rightHead.drDuAtFromTip(xMaxLocal - x)
        }
    }

    data class SphericalAssembly(
        override val familyId: TankGeometryFamilyId = TankGeometryFamilyId.SPHERICAL_TANK,
        override val transform: TankCoordinateTransform,
        val radius: Double
    ) : CanonicalTankAssembly() {
        override val worldYMin: Double = -radius
        override val worldYMax: Double = radius
    }

    data class RectangularAssembly(
        override val familyId: TankGeometryFamilyId = TankGeometryFamilyId.RECTANGULAR_TANK,
        override val transform: TankCoordinateTransform,
        val lengthX: Double,
        val widthZ: Double,
        val heightY: Double,
        override val worldYMin: Double,
        override val worldYMax: Double
    ) : CanonicalTankAssembly()

    data class OvalAssembly(
        override val familyId: TankGeometryFamilyId,
        override val transform: TankCoordinateTransform,
        val shape: OvalCrossSectionShape,
        val shellLength: Double,
        val halfWidthZ: Double,
        val halfHeightY: Double,
        override val worldYMin: Double,
        override val worldYMax: Double
    ) : CanonicalTankAssembly()
}

object CanonicalGeometryBuilder {

    fun resolveEffectiveInclinationRadians(spec: TankGeometrySpec): Double = when (spec.orientation) {
        TankOrientation.HORIZONTAL -> 0.0
        TankOrientation.VERTICAL -> PI / 2.0
        TankOrientation.INCLINED -> spec.inclination.toCanonical().radians
    }

    fun resolveHeadProfile(head: HeadProfile, internalShellRadius: Double, wallOffset: Double = 0.0): ResolvedHeadProfile {
        val r = internalShellRadius + wallOffset
        val d = 2.0 * r
        return when (head) {
            HeadProfile.Flat -> ResolvedHeadProfile.Flat(r)
            HeadProfile.Hemispherical -> ResolvedHeadProfile.Hemispherical(r)
            is HeadProfile.Ellipsoidal -> {
                val baseDepth = when (head.preset) {
                    EllipsoidalPreset.TWO_TO_ONE -> internalShellRadius * 0.5
                    EllipsoidalPreset.CUSTOM_SEMI_AXIS -> head.customSemiAxisDepth?.toCanonical()?.meters ?: (internalShellRadius * 0.5)
                }
                ResolvedHeadProfile.Ellipsoidal(r, baseDepth + wallOffset)
            }
            is HeadProfile.SphericalSegment -> {
                val pMeters = head.parameter.toCanonical().meters
                val (hBase, rsBase) = when (head.paramMode) {
                    SphericalSegmentParamMode.BY_CAP_DEPTH -> {
                        val h = pMeters
                        val rs = (internalShellRadius * internalShellRadius + h * h) / (2.0 * h)
                        h to rs
                    }
                    SphericalSegmentParamMode.BY_CROWN_RADIUS -> {
                        val rs = pMeters
                        val h = rs - sqrt((rs * rs - internalShellRadius * internalShellRadius).coerceAtLeast(0.0))
                        h to rs
                    }
                }
                if (wallOffset == 0.0) {
                    ResolvedHeadProfile.SphericalSegment(r, hBase, rsBase)
                } else {
                    val rsOut = rsBase + wallOffset
                    val hOut = rsOut - sqrt((rsOut * rsOut - r * r).coerceAtLeast(0.0))
                    ResolvedHeadProfile.SphericalSegment(r, hOut, rsOut)
                }
            }
            is HeadProfile.Torispherical -> {
                val baseD = 2.0 * internalShellRadius
                val rcBase = head.preset.crownOverDiameter?.let { it * baseD }
                    ?: head.customCrownRadius?.toCanonical()?.meters
                    ?: baseD
                val rkBase = head.preset.knuckleOverDiameter?.let { it * baseD }
                    ?: head.customKnuckleRadius?.toCanonical()?.meters
                    ?: (0.10 * baseD)
                val sf = head.straightFlange.toCanonical().meters
                ResolvedHeadProfile.Torispherical(
                    shellRadius = r,
                    crownRadius = rcBase + wallOffset,
                    knuckleRadius = rkBase + wallOffset,
                    straightFlange = sf
                )
            }
            is HeadProfile.Conical -> {
                val h = head.axialLength.toCanonical().meters
                val r0 = head.truncationRadius.toCanonical().meters
                val r0Adjusted = if (r0 > 0.0) r0 + wallOffset else 0.0
                ResolvedHeadProfile.Conical(
                    shellRadius = r,
                    axialLength = h + if (r0 == 0.0) wallOffset else 0.0,
                    truncationRadius = r0Adjusted
                )
            }
        }
    }

    /**
     * Builds the canonical internal assembly (converting from EXTERNAL dimensions if specified)
     * and optionally an outer envelope assembly for exact outer-minus-inner wall volume calculation.
     */
    fun buildInternalAssembly(spec: TankGeometrySpec, wallThicknessMeters: Double = 0.0): CanonicalTankAssembly {
        val theta = resolveEffectiveInclinationRadians(spec)
        val transform = TankCoordinateTransform(theta)
        val externalOffset = if (spec.dimensionBasis == DimensionBasis.EXTERNAL) wallThicknessMeters else 0.0

        return when (spec) {
            is TankGeometrySpec.Cylindrical -> {
                val rIn = spec.diameter.toCanonical().meters * 0.5 - externalOffset
                val flatSubtract = (if (spec.leftOrBottomHead == HeadProfile.Flat) externalOffset else 0.0) +
                    (if (spec.rightOrTopHead == HeadProfile.Flat) externalOffset else 0.0)
                val lIn = spec.shellLength.toCanonical().meters - flatSubtract
                val left = resolveHeadProfile(spec.leftOrBottomHead, rIn, 0.0)
                val right = resolveHeadProfile(spec.rightOrTopHead, rIn, 0.0)
                val (yMin, yMax) = computeAxisymmetricWorldYBounds(lIn, rIn, left, right, transform)
                CanonicalTankAssembly.AxisymmetricAssembly(
                    familyId = spec.familyId,
                    transform = transform,
                    cylinderRadius = rIn,
                    cylinderLength = lIn,
                    leftHead = left,
                    rightHead = right,
                    worldYMin = yMin,
                    worldYMax = yMax
                )
            }
            is TankGeometrySpec.Spherical -> {
                val rIn = spec.diameter.toCanonical().meters * 0.5 - externalOffset
                CanonicalTankAssembly.SphericalAssembly(
                    familyId = spec.familyId,
                    transform = transform,
                    radius = rIn
                )
            }
            is TankGeometrySpec.Rectangular -> {
                val lx = spec.length.toCanonical().meters - 2.0 * externalOffset
                val wz = spec.width.toCanonical().meters - 2.0 * externalOffset
                val hy = spec.height.toCanonical().meters - 2.0 * externalOffset
                val halfSpanY = 0.5 * lx * abs(transform.sinTheta) + 0.5 * hy * abs(transform.cosTheta)
                CanonicalTankAssembly.RectangularAssembly(
                    familyId = spec.familyId,
                    transform = transform,
                    lengthX = lx,
                    widthZ = wz,
                    heightY = hy,
                    worldYMin = -halfSpanY,
                    worldYMax = halfSpanY
                )
            }
            is TankGeometrySpec.Oval -> {
                val lx = spec.shellLength.toCanonical().meters - 2.0 * externalOffset
                val a = spec.horizontalWidth.toCanonical().meters * 0.5 - externalOffset
                val b = spec.verticalHeight.toCanonical().meters * 0.5 - externalOffset
                val halfSpanY = 0.5 * lx * abs(transform.sinTheta) + b * abs(transform.cosTheta)
                CanonicalTankAssembly.OvalAssembly(
                    familyId = spec.familyId,
                    transform = transform,
                    shape = spec.shape,
                    shellLength = lx,
                    halfWidthZ = a,
                    halfHeightY = b,
                    worldYMin = -halfSpanY,
                    worldYMax = halfSpanY
                )
            }
            is TankGeometrySpec.PlannedUnsupported -> {
                throw IllegalArgumentException("Unsupported geometry family: ${spec.familyId}")
            }
        }
    }

    private fun computeAxisymmetricWorldYBounds(
        cylinderLength: Double,
        cylinderRadius: Double,
        leftHead: ResolvedHeadProfile,
        rightHead: ResolvedHeadProfile,
        transform: TankCoordinateTransform
    ): Pair<Double, Double> {
        val halfL = cylinderLength * 0.5
        val xMin = -halfL - leftHead.totalAxialDepth
        val xMax = halfL + rightHead.totalAxialDepth
        val c = abs(transform.cosTheta)
        val s = transform.sinTheta

        // Sample dense stations plus exact critical break points and refine extrema with golden-section search
        val criticalX = mutableListOf(xMin, -halfL, 0.0, halfL, xMax)
        if (leftHead is ResolvedHeadProfile.Torispherical) {
            criticalX += (xMin + leftHead.crownDepth)
            criticalX += (xMin + leftHead.dishDepth)
        }
        if (rightHead is ResolvedHeadProfile.Torispherical) {
            criticalX += (xMax - rightHead.crownDepth)
            criticalX += (xMax - rightHead.dishDepth)
        }
        val samples = 1024
        for (i in 0..samples) {
            criticalX += xMin + (xMax - xMin) * (i.toDouble() / samples)
        }
        criticalX.sort()

        fun rAt(x: Double): Double = when {
            x < -halfL -> leftHead.radiusAtFromTip(x - xMin)
            x <= halfL -> cylinderRadius
            else -> rightHead.radiusAtFromTip(xMax - x)
        }

        var yMin = Double.POSITIVE_INFINITY
        var yMax = Double.NEGATIVE_INFINITY
        var minIdx = 0
        var maxIdx = 0
        for (i in criticalX.indices) {
            val x = criticalX[i]
            val r = rAt(x)
            val lo = x * s - r * c
            val hi = x * s + r * c
            if (lo < yMin) { yMin = lo; minIdx = i }
            if (hi > yMax) { yMax = hi; maxIdx = i }
        }

        // Golden-section local refinement to 1e-13 m around minIdx and maxIdx
        val loBracketA = criticalX[(minIdx - 1).coerceAtLeast(0)]
        val loBracketB = criticalX[(minIdx + 1).coerceAtMost(criticalX.lastIndex)]
        yMin = min(yMin, goldenSectionMin(loBracketA, loBracketB) { x -> x * s - rAt(x) * c })

        val hiBracketA = criticalX[(maxIdx - 1).coerceAtLeast(0)]
        val hiBracketB = criticalX[(maxIdx + 1).coerceAtMost(criticalX.lastIndex)]
        yMax = max(yMax, -goldenSectionMin(hiBracketA, hiBracketB) { x -> -(x * s + rAt(x) * c) })

        return yMin to yMax
    }

    private inline fun goldenSectionMin(a0: Double, b0: Double, f: (Double) -> Double): Double {
        var a = a0
        var b = b0
        if (b - a < 1e-14) return min(f(a), f(b))
        val invPhi = (sqrt(5.0) - 1.0) / 2.0
        var c = b - invPhi * (b - a)
        var d = a + invPhi * (b - a)
        var fc = f(c)
        var fd = f(d)
        repeat(64) {
            if (b - a < 1e-13) return min(fc, fd)
            if (fc < fd) {
                b = d
                d = c
                fd = fc
                c = b - invPhi * (b - a)
                fc = f(c)
            } else {
                a = c
                c = d
                fc = fd
                d = a + invPhi * (b - a)
                fd = f(d)
            }
        }
        return min(fc, fd)
    }
}
