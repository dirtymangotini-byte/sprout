package com.dirtymangotini.babybook.core.model

import java.math.BigDecimal
import java.math.RoundingMode

object Units {
    const val KG = "kg"
    const val LB = "lb"
    const val CM = "cm"
    const val IN = "in"

    private val LB_IN_MILLI_KG = BigDecimal("453.59237")
    private val IN_IN_MILLI_CM = BigDecimal("2540")
    private val THOUSAND = BigDecimal("1000")

    fun canonicalMetricUnit(type: MeasurementType): String = when (type) {
        MeasurementType.WEIGHT -> KG
        else -> CM
    }

    fun unitFor(type: MeasurementType, imperial: Boolean): String = when (type) {
        MeasurementType.WEIGHT -> if (imperial) LB else KG
        else -> if (imperial) IN else CM
    }

    fun unitsFor(type: MeasurementType): List<String> = when (type) {
        MeasurementType.WEIGHT -> listOf(KG, LB)
        else -> listOf(CM, IN)
    }

    /**
     * Stores thousandths of the metric display unit. Weight is stored in thousandths
     * of a kilogram (grams). Length and head are stored in thousandths of a centimetre.
     * Returns null for an unknown unit or a value outside a sane range.
     */
    fun toMetricMilli(type: MeasurementType, value: BigDecimal, unit: String): Long? {
        if (value <= BigDecimal.ZERO) return null
        val normalized = unit.trim().lowercase()
        val milli: BigDecimal = when (type) {
            MeasurementType.WEIGHT -> when (normalized) {
                KG -> value.multiply(THOUSAND)
                LB -> value.multiply(LB_IN_MILLI_KG)
                else -> return null
            }
            else -> when (normalized) {
                CM -> value.multiply(THOUSAND)
                IN -> value.multiply(IN_IN_MILLI_CM)
                else -> return null
            }
        }
        val rounded = milli.setScale(0, RoundingMode.HALF_UP)
        if (rounded <= BigDecimal.ZERO) return null
        val longValue = rounded.toLong()
        return if (isSane(type, longValue)) longValue else null
    }

    private fun isSane(type: MeasurementType, milli: Long): Boolean = when (type) {
        MeasurementType.WEIGHT -> milli in 300L..250_000L
        else -> milli in 20_000L..250_000L
    }

    fun fromMetricMilli(type: MeasurementType, milli: Long, unit: String): BigDecimal {
        val mg = BigDecimal.valueOf(milli)
        return when (unit.trim().lowercase()) {
            KG -> mg.movePointLeft(3).stripTrailingZeros()
            LB -> mg.divide(LB_IN_MILLI_KG, 4, RoundingMode.HALF_UP).stripTrailingZeros()
            CM -> mg.movePointLeft(3).stripTrailingZeros()
            IN -> mg.divide(IN_IN_MILLI_CM, 4, RoundingMode.HALF_UP).stripTrailingZeros()
            else -> mg.movePointLeft(3).stripTrailingZeros()
        }
    }

    fun metricText(milli: Long): String {
        val text = BigDecimal.valueOf(milli).movePointLeft(3).stripTrailingZeros().toPlainString()
        return if (text == "-0") "0" else text
    }

    fun displayValue(type: MeasurementType, milli: Long, imperial: Boolean): BigDecimal {
        val unit = unitFor(type, imperial)
        return fromMetricMilli(type, milli, unit).stripTrailingZeros().let {
            if (it.scale() < 0) it.setScale(0) else it
        }
    }
}
