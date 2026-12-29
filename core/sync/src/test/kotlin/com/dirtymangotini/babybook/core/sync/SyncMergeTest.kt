package com.dirtymangotini.babybook.core.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncMergeTest {
    private fun event(id: String, parent: String? = null, createdAt: Long = 1L) = SyncEvent(
        eventId = id,
        childId = "child-1",
        recordId = "record-1",
        recordType = "log",
        eventType = "updated",
        parentEventId = parent,
        createdAt = createdAt,
        deviceId = "device",
    )

    @Test
    fun mergesByEventIdWithoutDuplicates() {
        val a = event("a", createdAt = 1)
        val b = event("b", parent = "a", createdAt = 2)
        val result = SyncMerge.merge(listOf(a, b), listOf(a, b))
        assertEquals(listOf("a", "b"), result.merged.map { it.eventId })
        assertTrue(result.conflicts.isEmpty())
    }

    @Test
    fun keepsBothConcurrentEditsAndReportsAConflict() {
        val base = event("base", createdAt = 1)
        val left = event("left", parent = "base", createdAt = 2)
        val right = event("right", parent = "base", createdAt = 3)
        val result = SyncMerge.merge(listOf(base, left), listOf(right))
        assertEquals(3, result.merged.size)
        assertEquals(1, result.conflicts.size)
        assertEquals(setOf("left", "right"), result.conflicts.first().branches.map { it.eventId }.toSet())
    }

    @Test
    fun neverDropsAnEventWhenTheRemoteSetIsOlder() {
        val older = event("a", createdAt = 1)
        val newer = event("b", createdAt = 5)
        val result = SyncMerge.merge(listOf(newer), listOf(older))
        assertEquals(setOf("a", "b"), result.merged.map { it.eventId }.toSet())
    }
}
