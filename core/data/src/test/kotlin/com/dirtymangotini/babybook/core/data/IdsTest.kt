package com.dirtymangotini.babybook.core.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IdsTest {
    @Test
    fun uuidVersionAndVariantBitsAreSet() {
        val id = uuidV7(1_700_000_000_000L)
        assertEquals(36, id.length)
        assertEquals('7', id[14])
        assertTrue(id[19] in listOf('8', '9', 'a', 'b'))
    }

    @Test
    fun idsAreUnique() {
        val set = List(2000) { uuidV7() }.toSet()
        assertEquals(2000, set.size)
    }

    @Test
    fun idsSortByTime() {
        val first = uuidV7(1_700_000_000_000L)
        val second = uuidV7(1_700_000_000_001L)
        assertTrue(first < second)
    }
}
