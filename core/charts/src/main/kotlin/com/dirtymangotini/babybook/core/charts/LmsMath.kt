package com.dirtymangotini.babybook.core.charts

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * One row of a published growth table. The table supplies l, m and s at each age or size.
 * The app never stores a centile. It calculates one from the raw measurement when shown.
 */
data class LmsRow(
    val x: Double,
    val l: Double,
    val m: Double,
    val s: Double,
)

object LmsMath {
    private const val MIN_L_FOR_POWER = 0.000001

    fun zScore(value: Double, row: LmsRow): Double? {
        if (value <= 0.0 || row.m <= 0.0 || row.s <= 0.0) return null
        return if (abs(row.l) < MIN_L_FOR_POWER) {
            ln(value / row.m) / row.s
        } else {
            ((value / row.m).pow(row.l) - 1.0) / (row.l * row.s)
        }
    }

    fun centile(z: Double): Double = 0.5 * (1.0 + erf(z / sqrt(2.0)))

    fun zForCentile(centile: Double): Double {
        require(centile > 0.0 && centile < 1.0) { "centile must be between 0 and 1" }
        return inverseNormalCdf(centile)
    }

    fun valueForCentile(row: LmsRow, centile: Double): Double? {
        if (row.m <= 0.0 || row.s <= 0.0) return null
        val z = zForCentile(centile)
        return if (abs(row.l) < MIN_L_FOR_POWER) {
            row.m * exp(row.s * z)
        } else {
            row.m * (1.0 + row.l * row.s * z).pow(1.0 / row.l)
        }
    }

    fun erf(x: Double): Double {
        val sign = if (x < 0) -1.0 else 1.0
        val ax = abs(x)
        val t = 1.0 / (1.0 + 0.3275911 * ax)
        val y = 1.0 - (((((1.061405429 * t - 1.453152027) * t) + 1.421413741) * t - 0.284496736) * t + 0.254829592) * t * exp(-ax * ax)
        return sign * y
    }

    /**
     * Acklam's inverse normal approximation. The result is refined with one Halley step.
     */
    private fun inverseNormalCdf(p: Double): Double {
        val a = doubleArrayOf(
            -3.969683028665376e+01,
            2.209460984245205e+02,
            -2.759285104469687e+02,
            1.383577518672690e+02,
            -3.066479806614716e+01,
            2.506628277459239e+00,
        )
        val b = doubleArrayOf(
            -5.447609879822406e+01,
            1.615858368580409e+02,
            -1.556989798598866e+02,
            6.680131188771972e+01,
            -1.328068155288572e+01,
        )
        val c = doubleArrayOf(
            -7.784894002430293e-03,
            -3.223964580411365e-01,
            -2.400758277161838e+00,
            -2.549732539343734e+00,
            4.374664141464968e+00,
            2.938163982698783e+00,
        )
        val d = doubleArrayOf(
            7.784695709041462e-03,
            3.224671290700398e-01,
            2.445134137142996e+00,
            3.754408661907416e+00,
        )
        val low = 0.02425
        val high = 1.0 - low
        var x = when {
            p < low -> {
                val q = sqrt(-2.0 * ln(p))
                (((((c[0] * q + c[1]) * q + c[2]) * q + c[3]) * q + c[4]) * q + c[5]) /
                    ((((d[0] * q + d[1]) * q + d[2]) * q + d[3]) * q + 1.0)
            }
            p <= high -> {
                val q = p - 0.5
                val r = q * q
                (((((a[0] * r + a[1]) * r + a[2]) * r + a[3]) * r + a[4]) * r + a[5]) * q /
                    (((((b[0] * r + b[1]) * r + b[2]) * r + b[3]) * r + b[4]) * r + 1.0)
            }
            else -> {
                val q = sqrt(-2.0 * ln(1.0 - p))
                -(((((c[0] * q + c[1]) * q + c[2]) * q + c[3]) * q + c[4]) * q + c[5]) /
                    ((((d[0] * q + d[1]) * q + d[2]) * q + d[3]) * q + 1.0)
            }
        }
        // One Halley refinement step improves the tails.
        val e = 0.5 * (1.0 + erf(x / sqrt(2.0))) - p
        val u = e * sqrt(2.0 * Math.PI) * exp(x * x / 2.0)
        x -= u / (1.0 + x * u / 2.0)
        return x
    }
}
