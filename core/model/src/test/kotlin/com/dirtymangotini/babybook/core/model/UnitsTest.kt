package com.dirtymangotini.babybook.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class UnitsTest {
    @Test
    fun poundsAndInchesConvertToMetricStorage() {
        assertEquals(4536L, Units.toMetricMilli(MeasurementType.WEIGHT, BigDecimal("10"), "lb"))
        assertEquals(25_400L, Units.toMetricMilli(MeasurementType.LENGTH, BigDecimal("10"), "in"))
        assertEquals(4250L, Units.toMetricMilli(MeasurementType.WEIGHT, BigDecimal("4.25"), "kg"))
        assertEquals(50_500L, Units.toMetricMilli(MeasurementType.HEAD, BigDecimal("50.5"), "cm"))
    }

    @Test
    fun displayConversionIsWithinOneGramAfterStorageRounding() {
        val lb = Units.fromMetricMilli(MeasurementType.WEIGHT, 4536L, "lb")
        assertTrue(lb.subtract(BigDecimal("10")).abs() < BigDecimal("0.001"))
        assertEquals("4.536", Units.metricText(4536L))
        assertEquals("50.5", Units.metricText(50_500L))
    }

    @Test
    fun rejectsUnknownUnitsAndImpossibleValues() {
        assertNull(Units.toMetricMilli(MeasurementType.WEIGHT, BigDecimal("4"), "cm"))
        assertNull(Units.toMetricMilli(MeasurementType.WEIGHT, BigDecimal("0.001"), "kg"))
        assertNull(Units.toMetricMilli(MeasurementType.LENGTH, BigDecimal("400"), "cm"))
    }
}
