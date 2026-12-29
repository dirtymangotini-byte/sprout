package com.dirtymangotini.babybook.core.charts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LmsTableTest {
    private val table = LmsTable(
        xUnit = "ageDays",
        rows = listOf(
            LmsRow(0.0, 0.35, 3.3, 0.146),
            LmsRow(30.0, 0.2, 4.2, 0.137),
            LmsRow(60.0, 0.1, 5.1, 0.130),
        ),
    )

    @Test
    fun interpolatesBetweenRows() {
        val row = table.rowAt(15.0)!!
        assertEquals(0.275, row.l, 1e-9)
        assertEquals(3.75, row.m, 1e-9)
        assertEquals(0.1415, row.s, 1e-9)
    }

    @Test
    fun meanValueGivesZeroZAndHalfCentile() {
        val z = table.zScore(3.75, 15.0)!!
        assertEquals(0.0, z, 1e-6)
        val centile = table.centile(3.75, 15.0)!!
        assertEquals(0.5, centile, 1e-4)
    }

    @Test
    fun centileLineValuesRoundTrip() {
        val p50 = table.valueForCentile(30.0, 0.5)!!
        assertEquals(4.2, p50, 1e-6)
        val p2 = table.valueForCentile(30.0, 0.02)!!
        val lowCentile = table.centile(p2, 30.0)!!
        assertEquals(0.02, lowCentile, 1e-3)
        val p997 = table.valueForCentile(30.0, 0.996)!!
        val highCentile = table.centile(p997, 30.0)!!
        assertEquals(0.996, highCentile, 1e-3)
    }

    @Test
    fun outsideRangeByTwoStepsUsesEndRow() {
        assertNotNull(table.rowAt(-40.0))
        assertNull(table.rowAt(-200.0))
        assertNotNull(table.rowAt(115.0))
        assertNull(table.rowAt(400.0))
        assertTrue(table.rowAt(1000.0) == null)
    }

    @Test
    fun invalidValueHasNoZScore() {
        assertNull(table.zScore(0.0, 30.0))
        assertNull(table.zScore(-1.0, 30.0))
    }
}
