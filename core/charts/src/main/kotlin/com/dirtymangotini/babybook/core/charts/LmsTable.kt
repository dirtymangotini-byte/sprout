package com.dirtymangotini.babybook.core.charts

import kotlin.math.max
import kotlin.math.min

/**
 * A published LMS table for one chart (source, measure and sex). The rows are
 * sorted by x. The app interpolates between rows and calculates centiles and
 * z-scores from L, M and S. No centile value is stored.
 */
data class LmsTable(
    val xUnit: String,
    val rows: List<LmsRow>,
) {
    private val sorted: List<LmsRow> = rows.sortedBy { it.x }

    val minX: Double get() = sorted.firstOrNull()?.x ?: 0.0
    val maxX: Double get() = sorted.lastOrNull()?.x ?: 0.0

    /**
     * Returns the LMS row at [x]. Inside the table the values are interpolated
     * linearly between the two nearest rows. A point just outside the table end
     * (within two row steps) uses the nearest end row, so a chart range that
     * starts or ends on a whole year still has a value.
     */
    fun rowAt(x: Double): LmsRow? {
        if (sorted.isEmpty()) return null
        if (sorted.size == 1) {
            return if (kotlin.math.abs(x - sorted[0].x) <= 62.0) sorted[0] else null
        }
        val first = sorted.first()
        val last = sorted.last()
        val firstStep = sorted[1].x - first.x
        val lastStep = last.x - sorted[sorted.size - 2].x
        if (x < first.x) {
            return if (first.x - x <= max(firstStep, 31.0) * 2.0) first else null
        }
        if (x > last.x) {
            return if (x - last.x <= max(lastStep, 31.0) * 2.0) last else null
        }
        var low = 0
        var high = sorted.size - 1
        while (low <= high) {
            val mid = (low + high) ushr 1
            val row = sorted[mid]
            when {
                row.x == x -> return row
                row.x < x -> low = mid + 1
                else -> high = mid - 1
            }
        }
        val upper = sorted[min(low, sorted.size - 1)]
        val lower = sorted[max(high, 0)]
        val span = upper.x - lower.x
        if (span <= 0.0) return lower
        val t = (x - lower.x) / span
        return LmsRow(
            x = x,
            l = lower.l + (upper.l - lower.l) * t,
            m = lower.m + (upper.m - lower.m) * t,
            s = lower.s + (upper.s - lower.s) * t,
        )
    }

    fun zScore(value: Double, x: Double): Double? {
        val row = rowAt(x) ?: return null
        return LmsMath.zScore(value, row)
    }

    /** Centile as a fraction from 0 to 1, or null when the table has no row at [x]. */
    fun centile(value: Double, x: Double): Double? {
        val z = zScore(value, x) ?: return null
        return LmsMath.centile(z)
    }

    fun valueForCentile(x: Double, centile: Double): Double? {
        val row = rowAt(x) ?: return null
        return LmsMath.valueForCentile(row, centile)
    }
}

data class GrowthStat(
    val zScore: Double,
    val centile: Double,
)
