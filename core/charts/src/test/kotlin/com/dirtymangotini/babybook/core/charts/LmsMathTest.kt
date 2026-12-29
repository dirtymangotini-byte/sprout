package com.dirtymangotini.babybook.core.charts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LmsMathTest {
    @Test
    fun zScoreWithPositiveL() {
        val row = LmsRow(12.0, l = 1.0, m = 10.0, s = 0.1)
        assertEquals(0.0, LmsMath.zScore(10.0, row)!!, 1e-9)
        assertEquals(1.0, LmsMath.zScore(11.0, row)!!, 1e-9)
        assertEquals(-1.0, LmsMath.zScore(9.0, row)!!, 1e-9)
    }

    @Test
    fun zScoreWithLNearZeroUsesLog() {
        val row = LmsRow(12.0, l = 0.0, m = 10.0, s = 0.1)
        assertEquals(0.953101798, LmsMath.zScore(11.0, row)!!, 1e-6)
    }

    @Test
    fun centileMatchesTheNormalCurve() {
        assertEquals(0.5, LmsMath.centile(0.0), 1e-6)
        assertEquals(0.8413447, LmsMath.centile(1.0), 1e-6)
        assertEquals(0.9750021, LmsMath.centile(1.959964), 1e-5)
    }

    @Test
    fun zForCentileMatchesCommonLines() {
        assertEquals(0.0, LmsMath.zForCentile(0.5), 1e-6)
        assertEquals(1.8807936, LmsMath.zForCentile(0.97), 1e-5)
        assertEquals(-1.8807936, LmsMath.zForCentile(0.03), 1e-5)
    }

    @Test
    fun valueForCentileInvertsTheZScore() {
        val row = LmsRow(12.0, l = 1.0, m = 10.0, s = 0.1)
        assertEquals(11.0, LmsMath.valueForCentile(row, LmsMath.centile(1.0))!!, 1e-6)
    }

    @Test
    fun rejectsInvalidInputs() {
        assertNull(LmsMath.zScore(0.0, LmsRow(1.0, 0.0, 10.0, 0.1)))
        assertNull(LmsMath.zScore(5.0, LmsRow(1.0, 0.0, 0.0, 0.1)))
    }
}
