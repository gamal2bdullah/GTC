package com.gamaltankcalc.core.geometry

import kotlin.math.*

/**
 * Pure-domain 3D triangle mesh & 2D engineering diagram projection generated directly
 * from the validated [CanonicalTankAssembly] and shared [TankCoordinateTransform].
 *
 * Contract: Visual consumer ONLY — never used to derive engineering capacities.
 */
data class MeshTriangle(
    val p0: Point3D,
    val p1: Point3D,
    val p2: Point3D,
    val normal: Point3D
)

data class LineSegment3D(
    val start: Point3D,
    val end: Point3D,
    val tag: String = ""
)

data class TankScene3DModel(
    val shellTriangles: List<MeshTriangle>,
    val wireframeRings: List<LineSegment3D>,
    val liquidPlaneYWorld: Double,
    val worldYMin: Double,
    val worldYMax: Double,
    val boundingRadius: Double,
    val localAxesSegments: List<LineSegment3D>,
    val sensorSegment: LineSegment3D?
)

data class Point2D(val x: Float, val y: Float)

data class DiagramDimensionAnnotation(
    val start: Point2D,
    val end: Point2D,
    val label: String
)

data class Tank2DDiagramModel(
    val outlinePolygonWorldXY: List<Point2D>,
    val weldSeamSegmentsWorldXY: List<Pair<Point2D, Point2D>>,
    val liquidLevelWorldY: Float,
    val worldYMin: Float,
    val worldYMax: Float,
    val worldXMin: Float,
    val worldXMax: Float,
    val sensorLineWorldXY: Pair<Point2D, Point2D>?,
    val inclinationDegrees: Double,
    val dimensionLabels: List<DiagramDimensionAnnotation>
)

object TankVisualizationModelGenerator {

    fun generate2DDiagram(
        assembly: CanonicalTankAssembly,
        liquidHeightMeters: Double,
        sensorLocalOrigin: Point3D? = null,
        sensorLocalEnd: Point3D? = null,
        principalDimLabels: List<String> = emptyList()
    ): Tank2DDiagramModel {
        val transform = assembly.transform
        val outlineLocalUpper = mutableListOf<Point3D>()
        val outlineLocalLower = mutableListOf<Point3D>()
        val weldSeams = mutableListOf<Pair<Point2D, Point2D>>()

        when (assembly) {
            is CanonicalTankAssembly.AxisymmetricAssembly -> {
                val n = 96
                for (i in 0..n) {
                    val x = assembly.xMinLocal + (assembly.xMaxLocal - assembly.xMinLocal) * (i.toDouble() / n)
                    val r = assembly.radiusAtLocalX(x)
                    outlineLocalUpper += Point3D(x, r, 0.0)
                    outlineLocalLower += Point3D(x, -r, 0.0)
                }
                if (assembly.cylinderLength > 0.0) {
                    val hl = assembly.halfCylinder
                    val r = assembly.cylinderRadius
                    val lTop = transform.localToWorld(Point3D(-hl, r, 0.0))
                    val lBot = transform.localToWorld(Point3D(-hl, -r, 0.0))
                    val rTop = transform.localToWorld(Point3D(hl, r, 0.0))
                    val rBot = transform.localToWorld(Point3D(hl, -r, 0.0))
                    weldSeams += Point2D(lTop.x.toFloat(), lTop.y.toFloat()) to Point2D(lBot.x.toFloat(), lBot.y.toFloat())
                    weldSeams += Point2D(rTop.x.toFloat(), rTop.y.toFloat()) to Point2D(rBot.x.toFloat(), rBot.y.toFloat())
                }
            }
            is CanonicalTankAssembly.SphericalAssembly -> {
                val n = 72
                for (i in 0..n) {
                    val a = -PI / 2.0 + PI * (i.toDouble() / n)
                    val x = assembly.radius * sin(a)
                    val r = assembly.radius * cos(a)
                    outlineLocalUpper += Point3D(x, r, 0.0)
                    outlineLocalLower += Point3D(x, -r, 0.0)
                }
            }
            is CanonicalTankAssembly.RectangularAssembly -> {
                val hl = assembly.lengthX * 0.5
                val hh = assembly.heightY * 0.5
                outlineLocalUpper += Point3D(-hl, hh, 0.0)
                outlineLocalUpper += Point3D(hl, hh, 0.0)
                outlineLocalLower += Point3D(-hl, -hh, 0.0)
                outlineLocalLower += Point3D(hl, -hh, 0.0)
            }
            is CanonicalTankAssembly.OvalAssembly -> {
                val hl = assembly.shellLength * 0.5
                val hh = assembly.halfHeightY
                outlineLocalUpper += Point3D(-hl, hh, 0.0)
                outlineLocalUpper += Point3D(hl, hh, 0.0)
                outlineLocalLower += Point3D(-hl, -hh, 0.0)
                outlineLocalLower += Point3D(hl, -hh, 0.0)
            }
        }

        val fullPolyWorld = (outlineLocalUpper + outlineLocalLower.asReversed()).map { p ->
            val w = transform.localToWorld(p)
            Point2D(w.x.toFloat(), w.y.toFloat())
        }

        val xMin = fullPolyWorld.minOfOrNull { it.x } ?: -1f
        val xMax = fullPolyWorld.maxOfOrNull { it.x } ?: 1f
        val yMin = assembly.worldYMin.toFloat()
        val yMax = assembly.worldYMax.toFloat()
        val clampedLevelY = (assembly.worldYMin + liquidHeightMeters)
            .coerceIn(assembly.worldYMin, assembly.worldYMax)
            .toFloat()

        val sensorSeg = if (sensorLocalOrigin != null && sensorLocalEnd != null) {
            val s0 = transform.localToWorld(sensorLocalOrigin)
            val s1 = transform.localToWorld(sensorLocalEnd)
            Point2D(s0.x.toFloat(), s0.y.toFloat()) to Point2D(s1.x.toFloat(), s1.y.toFloat())
        } else null

        val annotations = mutableListOf<DiagramDimensionAnnotation>()
        if (principalDimLabels.isNotEmpty()) {
            annotations += DiagramDimensionAnnotation(
                start = Point2D(xMin, yMin),
                end = Point2D(xMax, yMin),
                label = principalDimLabels.first()
            )
            if (principalDimLabels.size >= 2) {
                annotations += DiagramDimensionAnnotation(
                    start = Point2D(xMax, yMin),
                    end = Point2D(xMax, yMax),
                    label = principalDimLabels[1]
                )
            }
        }

        return Tank2DDiagramModel(
            outlinePolygonWorldXY = fullPolyWorld,
            weldSeamSegmentsWorldXY = weldSeams,
            liquidLevelWorldY = clampedLevelY,
            worldYMin = yMin,
            worldYMax = yMax,
            worldXMin = xMin,
            worldXMax = xMax,
            sensorLineWorldXY = sensorSeg,
            inclinationDegrees = transform.thetaRadians * 180.0 / PI,
            dimensionLabels = annotations
        )
    }

    fun generate3DScene(
        assembly: CanonicalTankAssembly,
        liquidHeightMeters: Double,
        axialSlices: Int = 44,
        radialSegments: Int = 36,
        sensorLocalOrigin: Point3D? = null,
        sensorLocalEnd: Point3D? = null
    ): TankScene3DModel {
        val transform = assembly.transform
        val triangles = mutableListOf<MeshTriangle>()
        val wireLines = mutableListOf<LineSegment3D>()

        when (assembly) {
            is CanonicalTankAssembly.AxisymmetricAssembly -> {
                buildRevolvedMesh(
                    xMin = assembly.xMinLocal,
                    xMax = assembly.xMaxLocal,
                    radiusFn = assembly::radiusAtLocalX,
                    transform = transform,
                    axialSlices = axialSlices,
                    radialSegments = radialSegments,
                    outTriangles = triangles,
                    outWireframe = wireLines
                )
            }
            is CanonicalTankAssembly.SphericalAssembly -> {
                val r = assembly.radius
                buildRevolvedMesh(
                    xMin = -r,
                    xMax = r,
                    radiusFn = { x -> sqrt((r * r - x * x).coerceAtLeast(0.0)) },
                    transform = transform,
                    axialSlices = axialSlices,
                    radialSegments = radialSegments,
                    outTriangles = triangles,
                    outWireframe = wireLines
                )
            }
            is CanonicalTankAssembly.RectangularAssembly -> {
                buildBoxMesh(
                    lx = assembly.lengthX,
                    hy = assembly.heightY,
                    wz = assembly.widthZ,
                    transform = transform,
                    outTriangles = triangles,
                    outWireframe = wireLines
                )
            }
            is CanonicalTankAssembly.OvalAssembly -> {
                buildOvalMesh(
                    assembly = assembly,
                    axialSlices = 24,
                    radialSegments = radialSegments,
                    outTriangles = triangles,
                    outWireframe = wireLines
                )
            }
        }

        val maxCoord = triangles.asSequence()
            .flatMap { sequenceOf(it.p0, it.p1, it.p2) }
            .maxOfOrNull { hypot(hypot(it.x, it.y), it.z) }
            ?.coerceAtLeast(0.1) ?: 1.0

        val axisLen = maxCoord * 0.65
        val originW = transform.localToWorld(Point3D(0.0, 0.0, 0.0))
        val axes = listOf(
            LineSegment3D(originW, transform.localToWorld(Point3D(axisLen, 0.0, 0.0)), "xt"),
            LineSegment3D(originW, transform.localToWorld(Point3D(0.0, axisLen, 0.0)), "yt"),
            LineSegment3D(originW, transform.localToWorld(Point3D(0.0, 0.0, axisLen)), "zt"),
            LineSegment3D(Point3D(0.0, assembly.worldYMin, 0.0), Point3D(0.0, assembly.worldYMax, 0.0), "Yw")
        )

        val sensorSeg = if (sensorLocalOrigin != null && sensorLocalEnd != null) {
            LineSegment3D(
                transform.localToWorld(sensorLocalOrigin),
                transform.localToWorld(sensorLocalEnd),
                "sensor"
            )
        } else null

        val liquidPlaneY = (assembly.worldYMin + liquidHeightMeters)
            .coerceIn(assembly.worldYMin, assembly.worldYMax)

        return TankScene3DModel(
            shellTriangles = triangles,
            wireframeRings = wireLines,
            liquidPlaneYWorld = liquidPlaneY,
            worldYMin = assembly.worldYMin,
            worldYMax = assembly.worldYMax,
            boundingRadius = maxCoord,
            localAxesSegments = axes,
            sensorSegment = sensorSeg
        )
    }

    private fun buildRevolvedMesh(
        xMin: Double,
        xMax: Double,
        radiusFn: (Double) -> Double,
        transform: TankCoordinateTransform,
        axialSlices: Int,
        radialSegments: Int,
        outTriangles: MutableList<MeshTriangle>,
        outWireframe: MutableList<LineSegment3D>
    ) {
        val rings = Array(axialSlices + 1) { i ->
            val x = xMin + (xMax - xMin) * (i.toDouble() / axialSlices)
            val r = radiusFn(x)
            Array(radialSegments + 1) { j ->
                val phi = 2.0 * PI * (j.toDouble() / radialSegments)
                val localP = Point3D(x, r * cos(phi), r * sin(phi))
                transform.localToWorld(localP)
            }
        }

        for (i in 0 until axialSlices) {
            for (j in 0 until radialSegments) {
                val p00 = rings[i][j]
                val p10 = rings[i + 1][j]
                val p11 = rings[i + 1][j + 1]
                val p01 = rings[i][j + 1]
                val n1 = computeNormal(p00, p10, p11)
                val n2 = computeNormal(p00, p11, p01)
                outTriangles += MeshTriangle(p00, p10, p11, n1)
                outTriangles += MeshTriangle(p00, p11, p01, n2)
            }
            if (i % 4 == 0 || i == axialSlices - 1) {
                for (j in 0 until radialSegments) {
                    outWireframe += LineSegment3D(rings[i][j], rings[i][j + 1], "ring")
                }
            }
        }
        // Close flat ends if radius at xMin or xMax > 1e-6
        val rStart = radiusFn(xMin)
        if (rStart > 1e-6) {
            val centerStart = transform.localToWorld(Point3D(xMin, 0.0, 0.0))
            for (j in 0 until radialSegments) {
                val a = rings[0][j + 1]
                val b = rings[0][j]
                outTriangles += MeshTriangle(centerStart, a, b, computeNormal(centerStart, a, b))
            }
        }
        val rEnd = radiusFn(xMax)
        if (rEnd > 1e-6) {
            val centerEnd = transform.localToWorld(Point3D(xMax, 0.0, 0.0))
            for (j in 0 until radialSegments) {
                val a = rings[axialSlices][j]
                val b = rings[axialSlices][j + 1]
                outTriangles += MeshTriangle(centerEnd, a, b, computeNormal(centerEnd, a, b))
            }
        }
    }

    private fun buildBoxMesh(
        lx: Double,
        hy: Double,
        wz: Double,
        transform: TankCoordinateTransform,
        outTriangles: MutableList<MeshTriangle>,
        outWireframe: MutableList<LineSegment3D>
    ) {
        val hx = lx * 0.5
        val hh = hy * 0.5
        val hz = wz * 0.5
        val v = arrayOf(
            Point3D(-hx, -hh, -hz),
            Point3D(hx, -hh, -hz),
            Point3D(hx, hh, -hz),
            Point3D(-hx, hh, -hz),
            Point3D(-hx, -hh, hz),
            Point3D(hx, -hh, hz),
            Point3D(hx, hh, hz),
            Point3D(-hx, hh, hz)
        ).map { transform.localToWorld(it) }

        val faces = arrayOf(
            intArrayOf(0, 2, 1, 0, 3, 2),
            intArrayOf(4, 5, 6, 4, 6, 7),
            intArrayOf(0, 1, 5, 0, 5, 4),
            intArrayOf(3, 6, 2, 3, 7, 6),
            intArrayOf(0, 4, 7, 0, 7, 3),
            intArrayOf(1, 2, 6, 1, 6, 5)
        )
        for (f in faces) {
            outTriangles += MeshTriangle(v[f[0]], v[f[1]], v[f[2]], computeNormal(v[f[0]], v[f[1]], v[f[2]]))
            outTriangles += MeshTriangle(v[f[3]], v[f[4]], v[f[5]], computeNormal(v[f[3]], v[f[4]], v[f[5]]))
        }
        val edges = arrayOf(
            0 to 1, 1 to 2, 2 to 3, 3 to 0,
            4 to 5, 5 to 6, 6 to 7, 7 to 4,
            0 to 4, 1 to 5, 2 to 6, 3 to 7
        )
        for ((a, b) in edges) {
            outWireframe += LineSegment3D(v[a], v[b], "box")
        }
    }

    private fun buildOvalMesh(
        assembly: CanonicalTankAssembly.OvalAssembly,
        axialSlices: Int,
        radialSegments: Int,
        outTriangles: MutableList<MeshTriangle>,
        outWireframe: MutableList<LineSegment3D>
    ) {
        val hl = assembly.shellLength * 0.5
        val a = assembly.halfWidthZ
        val b = assembly.halfHeightY

        fun crossSectionPoint(phi: Double): Pair<Double, Double> {
            return when (assembly.shape) {
                OvalCrossSectionShape.TRUE_ELLIPSE -> (b * cos(phi)) to (a * sin(phi))
                OvalCrossSectionShape.STADIUM_OBROUND -> {
                    if (a >= b) {
                        val r = b
                        val straightHalf = a - r
                        val zRaw = sin(phi)
                        val y = r * cos(phi)
                        val z = r * zRaw + (if (zRaw >= 0) straightHalf else -straightHalf)
                        y to z
                    } else {
                        val r = a
                        val straightHalf = b - r
                        val yRaw = cos(phi)
                        val z = r * sin(phi)
                        val y = r * yRaw + (if (yRaw >= 0) straightHalf else -straightHalf)
                        y to z
                    }
                }
            }
        }

        val rings = Array(axialSlices + 1) { i ->
            val x = -hl + assembly.shellLength * (i.toDouble() / axialSlices)
            Array(radialSegments + 1) { j ->
                val phi = 2.0 * PI * (j.toDouble() / radialSegments)
                val (y, z) = crossSectionPoint(phi)
                assembly.transform.localToWorld(Point3D(x, y, z))
            }
        }

        for (i in 0 until axialSlices) {
            for (j in 0 until radialSegments) {
                val p00 = rings[i][j]
                val p10 = rings[i + 1][j]
                val p11 = rings[i + 1][j + 1]
                val p01 = rings[i][j + 1]
                outTriangles += MeshTriangle(p00, p10, p11, computeNormal(p00, p10, p11))
                outTriangles += MeshTriangle(p00, p11, p01, computeNormal(p00, p11, p01))
            }
            if (i % 6 == 0 || i == axialSlices - 1) {
                for (j in 0 until radialSegments) {
                    outWireframe += LineSegment3D(rings[i][j], rings[i][j + 1], "ring")
                }
            }
        }
        val c0 = assembly.transform.localToWorld(Point3D(-hl, 0.0, 0.0))
        val c1 = assembly.transform.localToWorld(Point3D(hl, 0.0, 0.0))
        for (j in 0 until radialSegments) {
            outTriangles += MeshTriangle(c0, rings[0][j + 1], rings[0][j], computeNormal(c0, rings[0][j + 1], rings[0][j]))
            outTriangles += MeshTriangle(c1, rings[axialSlices][j], rings[axialSlices][j + 1], computeNormal(c1, rings[axialSlices][j], rings[axialSlices][j + 1]))
        }
    }

    private fun computeNormal(a: Point3D, b: Point3D, c: Point3D): Point3D {
        val ux = b.x - a.x
        val uy = b.y - a.y
        val uz = b.z - a.z
        val vx = c.x - a.x
        val vy = c.y - a.y
        val vz = c.z - a.z
        val nx = uy * vz - uz * vy
        val ny = uz * vx - ux * vz
        val nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz)
        return if (len < 1e-14) Point3D(0.0, 1.0, 0.0) else Point3D(nx / len, ny / len, nz / len)
    }
}
