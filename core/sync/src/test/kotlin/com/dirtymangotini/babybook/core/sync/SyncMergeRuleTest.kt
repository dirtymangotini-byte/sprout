package com.dirtymangotini.babybook.core.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncMergeRuleTest {
    private fun event(
        id: String,
        recordId: String = "record-1",
        recordType: String = "log",
        parent: String? = null,
        createdAt: Long = 1L,
        deviceId: String = "phone-a",
        carerId: String? = "carer-a",
        payload: String = id,
    ) = SyncEvent(
        eventId = id,
        childId = "child-1",
        recordId = recordId,
        recordType = recordType,
        eventType = "created",
        parentEventId = parent,
        payloadJson = payload,
        createdAt = createdAt,
        deviceId = deviceId,
        carerId = carerId,
    )

    @Test
    fun keepsEveryEntryAndAuthorFromBothPhones() {
        val local = listOf(
            event("a1", recordId = "feed-1", createdAt = 10, deviceId = "phone-a", carerId = "mum"),
            event("a2", recordId = "nappy-1", createdAt = 20, deviceId = "phone-a", carerId = "mum"),
        )
        val remote = listOf(
            event("b1", recordId = "feed-2", createdAt = 30, deviceId = "phone-b", carerId = "dad"),
            event("b2", recordId = "sleep-1", createdAt = 40, deviceId = "phone-b", carerId = "dad"),
        )
        val plan = SyncMerge.plan(local, remote)
        assertEquals(setOf("feed-1", "nappy-1", "feed-2", "sleep-1"), plan.latestByRecord.values.map { it.recordId }.toSet())
        assertEquals(4, plan.merged.size)
        assertEquals("mum", plan.latestByRecord.getValue("log:feed-1").carerId)
        assertEquals("dad", plan.latestByRecord.getValue("log:feed-2").carerId)
        assertTrue(plan.conflicts.isEmpty())
    }

    @Test
    fun pairingAgainNeverDuplicatesAnEntry() {
        val local = listOf(event("a1", recordId = "feed-1"))
        val remote = listOf(event("b1", recordId = "feed-2", createdAt = 2, deviceId = "phone-b", carerId = "dad"))
        val first = SyncMerge.plan(local, remote)
        val second = SyncMerge.plan(first.merged, remote)
        val third = SyncMerge.plan(local, first.merged)
        assertEquals(first.merged, second.merged)
        assertEquals(first.merged, third.merged)
        assertEquals(2, second.merged.size)
        assertEquals(2, second.latestByRecord.size)
    }

    @Test
    fun mergeOrderDoesNotChangeTheResult() {
        val a = listOf(event("e1", recordId = "r1", createdAt = 1), event("e2", recordId = "r2", createdAt = 3))
        val b = listOf(event("e3", recordId = "r1", createdAt = 2, deviceId = "phone-b", carerId = "dad"))
        val ab = SyncMerge.plan(a, b)
        val ba = SyncMerge.plan(b, a)
        assertEquals(ab.merged.map { it.eventId }, ba.merged.map { it.eventId })
        assertEquals("e3", ab.latestByRecord.getValue("log:r1").eventId)
        assertEquals("e3", ba.latestByRecord.getValue("log:r1").eventId)
    }

    @Test
    fun concurrentEditKeepsBothVersionsAndPicksTheNewestDeterministically() {
        val base = event("base", parent = null, createdAt = 1)
        val left = event("left", parent = "base", createdAt = 2, deviceId = "phone-a", carerId = "mum")
        val right = event("right", parent = "base", createdAt = 5, deviceId = "phone-b", carerId = "dad")
        val plan = SyncMerge.plan(listOf(base, left), listOf(right))
        assertEquals(listOf("base", "left", "right"), plan.merged.map { it.eventId })
        assertEquals("right", plan.latestByRecord.getValue("log:record-1").eventId)
        assertEquals(1, plan.conflicts.size)
        assertEquals(setOf("left", "right"), plan.conflicts.first().branches.map { it.eventId }.toSet())
        assertTrue(plan.merged.map { it.eventId }.containsAll(listOf("base", "left", "right")))
        val other = SyncMerge.plan(listOf(base, right), listOf(left))
        assertEquals(plan.latestByRecord.getValue("log:record-1"), other.latestByRecord.getValue("log:record-1"))
    }

    @Test
    fun sameTimestampIsBrokenByEventIdOnBothPhones() {
        val a = event("event-a", createdAt = 7, deviceId = "phone-a")
        val b = event("event-b", createdAt = 7, deviceId = "phone-b", carerId = "dad")
        val ab = SyncMerge.plan(listOf(a), listOf(b))
        val ba = SyncMerge.plan(listOf(b), listOf(a))
        assertEquals("event-b", ab.latestByRecord.getValue("log:record-1").eventId)
        assertEquals("event-b", ba.latestByRecord.getValue("log:record-1").eventId)
    }

    @Test
    fun eventsOfDifferentTypesStaySeparateRecords() {
        val child = event("child-event", recordId = "same-id", recordType = "child", createdAt = 1)
        val log = event("log-event", recordId = "same-id", recordType = "log", createdAt = 2)
        val plan = SyncMerge.plan(listOf(child), listOf(log))
        assertEquals(setOf("child:same-id", "log:same-id"), plan.latestByRecord.keys)
        assertEquals("child-event", plan.latestByRecord.getValue("child:same-id").eventId)
        assertEquals("log-event", plan.latestByRecord.getValue("log:same-id").eventId)
    }
}
