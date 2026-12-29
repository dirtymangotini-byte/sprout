package com.dirtymangotini.babybook.core.exchange

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class CsvCodecTest {
    @Test
    fun parsesQuotedCommasNewlinesAndBom() {
        val parsed = CsvCodec.parse("\uFEFFname,note\r\n\"Mango, Jr\",\"line one\nline two\"\r\n\r\nA,plain\r\n")
        assertEquals(3, parsed.size)
        assertEquals(listOf("name", "note"), parsed[0])
        assertEquals(listOf("Mango, Jr", "line one\nline two"), parsed[1])
        assertEquals(listOf("A", "plain"), parsed[2])
    }

    @Test
    fun parsesEscapedQuotes() {
        assertEquals(listOf(listOf("a", "say \"hi\"")), CsvCodec.parse("a,\"say \"\"hi\"\"\""))
    }

    @Test
    fun escapeProtectsFormulasAndQuotes() {
        assertEquals("'=1+1", CsvCodec.escape("=1+1"))
        assertEquals("\"a,b\"", CsvCodec.escape("a,b"))
        assertEquals("\"a\"\"b\"", CsvCodec.escape("a\"b"))
    }

    @Test
    fun autoMapsCommonHeaders() {
        val map = CsvImport.autoMap(listOf("Date and time", "Amount (ml)", "Comment"), CsvTarget.FEED)
        assertEquals(0, map[CsvField.OCCURRED_AT])
        assertEquals(1, map[CsvField.AMOUNT_ML])
        assertEquals(2, map[CsvField.NOTE])
    }

    @Test
    fun unknownHeadersStayUnmapped() {
        val map = CsvImport.autoMap(listOf("col1", "col2"), CsvTarget.FEED)
        assertNull(map[CsvField.OCCURRED_AT])
        assertNull(map[CsvField.AMOUNT_ML])
    }

    @Test
    fun parsesSeveralDateShapes() {
        val zone = ZoneId.of("Europe/London")
        assertEquals(0L, CsvImport.parseDateTime("1970-01-01T00:00:00Z", zone))
        assertEquals(
            CsvImport.startOfDay(LocalDate.of(2026, 12, 29), zone),
            CsvImport.parseDateTime("2026-12-29 08:15", zone)!!.let { CsvImport.startOfDay(CsvImport.millisecondsToLocalDate(it, zone), zone) },
        )
        assertTrue(CsvImport.parseDateTime("29/12/2026 08:15", zone)!! > 0)
        assertNull(CsvImport.parseDateTime("not a date", zone))
    }
}
