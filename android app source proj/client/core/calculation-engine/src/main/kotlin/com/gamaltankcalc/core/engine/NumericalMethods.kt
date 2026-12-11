package com.gamaltankcalc.core.engine

import kotlin.math.abs
import kotlin.math.max

data class QuadratureResult(
    val value: Double,
    val estimatedError: Double,
    val functionEvaluations: Int,
    val converged: Boolean
)

/**
 * Deterministic Adaptive Gauss-Kronrod (G7-K15) numerical integrator with explicit
 * breakpoint splitting for piecewise-smooth tank profiles and free-surface pinch points.
 */
object AdaptiveGaussKronrod {

    // Positive Kronrod 15-point abscissae on [-1, 1] (symmetric)
    private val xgk = doubleArrayOf(
        0.9914553711208126,
        0.9491079123427585,
        0.8648644233597691,
        0.7415311855993945,
        0.5860872354676911,
        0.4058451513773972,
        0.2077849550078985,
        0.0000000000000000
    )

    // Kronrod 15-point weights corresponding to xgk
    private val wgk = doubleArrayOf(
        0.02293532201052922,
        0.06309209262997856,
        0.1047900103222502,
        0.1406532597155259,
        0.1690047266392679,
        0.1903505780647854,
        0.2044329400752989,
        0.2094821410847278
    )

    // Embedded Gauss 7-point weights at indices 1, 3, 5, 7 of xgk
    private val wg = doubleArrayOf(
        0.1294849661688697, // at xgk[1]
        0.2797053914892766, // at xgk[3]
        0.3818300505051189, // at xgk[5]
        0.4179591836734694  // at xgk[7] = 0
    )

    fun integrate(
        a: Double,
        b: Double,
        breakpoints: List<Double> = emptyList(),
        relTol: Double = 1.0e-10,
        absTol: Double = 1.0e-13,
        maxDepth: Int = 18,
        f: (Double) -> Double
    ): QuadratureResult {
        if (abs(b - a) <= 1e-16) {
            return QuadratureResult(0.0, 0.0, 0, true)
        }
        val sign = if (b >= a) 1.0 else -1.0
        val lo = minOf(a, b)
        val hi = maxOf(a, b)

        val sortedPoints = buildList {
            add(lo)
            for (bp in breakpoints) {
                if (bp.isFinite() && bp > lo + 1e-13 && bp < hi - 1e-13) add(bp)
            }
            add(hi)
        }.sorted()

        var totalVal = 0.0
        var totalErr = 0.0
        var totalEvals = 0
        var allConverged = true

        for (i in 0 until sortedPoints.size - 1) {
            val subA = sortedPoints[i]
            val subB = sortedPoints[i + 1]
            if (subB - subA <= 1e-15) continue
            val subTolFactor = (subB - subA) / (hi - lo)
            val subRes = adaptivePanel(
                a = subA,
                b = subB,
                relTol = relTol,
                absTol = max(absTol * subTolFactor, 1e-16),
                depth = 0,
                maxDepth = maxDepth,
                f = f
            )
            totalVal += subRes.value
            totalErr += subRes.estimatedError
            totalEvals += subRes.functionEvaluations
            if (!subRes.converged) allConverged = false
        }

        return QuadratureResult(
            value = sign * totalVal,
            estimatedError = totalErr,
            functionEvaluations = totalEvals,
            converged = allConverged && totalVal.isFinite()
        )
    }

    private fun adaptivePanel(
        a: Double,
        b: Double,
        relTol: Double,
        absTol: Double,
        depth: Int,
        maxDepth: Int,
        f: (Double) -> Double
    ): QuadratureResult {
        val (k15, err) = gk15Panel(a, b, f)
        val tol = max(absTol, relTol * abs(k15))
        if (!k15.isFinite() || !err.isFinite()) {
            return QuadratureResult(Double.NaN, Double.POSITIVE_INFINITY, 15, false)
        }
        if (err <= tol) {
            return QuadratureResult(k15, err, 15, true)
        }
        if (depth >= maxDepth || abs(b - a) <= 1e-14 * max(1.0, abs(a) + abs(b))) {
            // Accept if error is still within modest relaxed tolerance near sqrt singularities
            val acceptableNearSingularity = err <= max(absTol * 100.0, 1e-7 * max(1.0, abs(k15)))
            return QuadratureResult(k15, err, 15, acceptableNearSingularity)
        }
        val mid = 0.5 * (a + b)
        val left = adaptivePanel(a, mid, relTol, absTol * 0.5, depth + 1, maxDepth, f)
        val right = adaptivePanel(mid, b, relTol, absTol * 0.5, depth + 1, maxDepth, f)
        return QuadratureResult(
            value = left.value + right.value,
            estimatedError = left.estimatedError + right.estimatedError,
            functionEvaluations = 15 + left.functionEvaluations + right.functionEvaluations,
            converged = left.converged && right.converged
        )
    }

    private inline fun gk15Panel(a: Double, b: Double, f: (Double) -> Double): Pair<Double, Double> {
        val center = 0.5 * (a + b)
        val halfLen = 0.5 * (b - a)
        val fCenter = f(center)
        var resGauss = wg[3] * fCenter
        var resKronrod = wgk[7] * fCenter

        for (j in 0 until 7) {
            val abscissa = halfLen * xgk[j]
            val f1 = f(center - abscissa)
            val f2 = f(center + abscissa)
            val fSum = f1 + f2
            resKronrod += wgk[j] * fSum
            if (j % 2 == 1) {
                resGauss += wg[j / 2] * fSum
            }
        }
        val iKronrod = resKronrod * halfLen
        val iGauss = resGauss * halfLen
        val err = abs(iKronrod - iGauss)
        return iKronrod to err
    }
}

data class RootSolveResult(
    val root: Double,
    val residual: Double,
    val iterations: Int,
    val converged: Boolean
)

/**
 * Safeguarded Brent-Dekker root-finding solver on a monotonic bracket [lower, upper].
 */
object BrentRootSolver {

    fun solve(
        lower: Double,
        upper: Double,
        xTol: Double = 1.0e-12,
        fTol: Double = 1.0e-12,
        maxIterations: Int = 120,
        f: (Double) -> Double
    ): RootSolveResult {
        var a = lower
        var b = upper
        var fa = f(a)
        var fb = f(b)

        if (!fa.isFinite() || !fb.isFinite()) {
            return RootSolveResult(Double.NaN, Double.POSITIVE_INFINITY, 0, false)
        }
        if (abs(fa) <= fTol) return RootSolveResult(a, abs(fa), 1, true)
        if (abs(fb) <= fTol) return RootSolveResult(b, abs(fb), 1, true)
        if ((fa > 0.0 && fb > 0.0) || (fa < 0.0 && fb < 0.0)) {
            return RootSolveResult(Double.NaN, minOf(abs(fa), abs(fb)), 2, false)
        }

        var c = a
        var fc = fa
        var d = b - a
        var e = d

        for (iter in 1..maxIterations) {
            if ((fb > 0.0 && fc > 0.0) || (fb < 0.0 && fc < 0.0)) {
                c = a
                fc = fa
                d = b - a
                e = d
            }
            if (abs(fc) < abs(fb)) {
                a = b; b = c; c = a
                fa = fb; fb = fc; fc = fa
            }

            val tol1 = 2.0 * 2.220446049250313e-16 * abs(b) + 0.5 * xTol
            val xm = 0.5 * (c - b)
            if (abs(xm) <= tol1 || abs(fb) <= fTol) {
                return RootSolveResult(b, abs(fb), iter, true)
            }

            if (abs(e) >= tol1 && abs(fa) > abs(fb)) {
                var p: Double
                var q: Double
                val s = fb / fa
                if (a == c) {
                    p = 2.0 * xm * s
                    q = 1.0 - s
                } else {
                    q = fa / fc
                    val r = fb / fc
                    p = s * (2.0 * xm * q * (q - r) - (b - a) * (r - 1.0))
                    q = (q - 1.0) * (r - 1.0) * (s - 1.0)
                }
                if (p > 0.0) q = -q
                p = abs(p)
                val min1 = 3.0 * xm * q - abs(tol1 * q)
                val min2 = abs(e * q)
                if (2.0 * p < minOf(min1, min2)) {
                    e = d
                    d = p / q
                } else {
                    d = xm
                    e = d
                }
            } else {
                d = xm
                e = d
            }

            a = b
            fa = fb
            b += if (abs(d) > tol1) d else if (xm >= 0.0) tol1 else -tol1
            fb = f(b)
            if (!fb.isFinite()) {
                return RootSolveResult(Double.NaN, Double.POSITIVE_INFINITY, iter, false)
            }
        }

        return RootSolveResult(b, abs(fb), maxIterations, false)
    }
}
