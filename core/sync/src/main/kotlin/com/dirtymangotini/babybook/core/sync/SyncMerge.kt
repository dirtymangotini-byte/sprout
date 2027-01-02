package com.dirtymangotini.babybook.core.sync

import kotlinx.serialization.Serializable

@Serializable
data class SyncEvent(
    val eventId: String,
    val childId: String,
    val recordId: String,
    val recordType: String,
    val eventType: String,
    val parentEventId: String? = null,
    val payloadJson: String = "",
    val createdAt: Long,
    val deviceId: String,
    val carerId: String? = null,
)

@Serializable
data class SyncEnvelope(
    val formatVersion: Int = 1,
    val childId: String,
    val senderDeviceId: String,
    val events: List<SyncEvent>,
)

data class SyncConflict(
    val recordId: String,
    val branches: List<SyncEvent>,
)

data class SyncMergeResult(
    val merged: List<SyncEvent>,
    val conflicts: List<SyncConflict>,
)

/**
 * The deterministic result of merging two phones' change logs.
 *
 * [latestByRecord] holds one winner per `recordType:recordId`, keyed by the full record key.
 * The winner is the event with the highest (createdAt, eventId). Every other event is still
 * kept in [merged] and both sides of a concurrent edit are listed in [conflicts].
 */
data class SyncPlan(
    val merged: List<SyncEvent>,
    val conflicts: List<SyncConflict>,
    val latestByRecord: Map<String, SyncEvent>,
)

object SyncMerge {
    fun recordKey(event: SyncEvent): String = "${event.recordType}:${event.recordId}"

    /**
     * Merge by event id and never drop an event. When two events point at the same
     * parent for one record, both stay and are reported as a conflict for the parent
     * to resolve. Nothing is overwritten here.
     */
    fun merge(local: List<SyncEvent>, remote: List<SyncEvent>): SyncMergeResult {
        val byId = LinkedHashMap<String, SyncEvent>()
        (local + remote).forEach { event ->
            val existing = byId[event.eventId]
            if (existing == null || event.createdAt < existing.createdAt) byId[event.eventId] = event
        }
        val merged = byId.values.sortedWith(compareBy<SyncEvent> { it.createdAt }.thenBy { it.eventId })

        val conflicts = merged
            .groupBy { recordKey(it) }
            .flatMap { (_, events) ->
                events.groupBy { it.parentEventId }
                    .filter { (parent, children) -> parent != null && children.size > 1 }
                    .map { (_, children) ->
                        SyncConflict(recordId = events.first().recordId, branches = children.sortedBy { it.eventId })
                    }
            }
        return SyncMergeResult(merged, conflicts)
    }

    /**
     * Plan the merge using the plain Sprout rule:
     * - union all events, one copy per eventId, so pairing again never duplicates anything;
     * - keep every event and every author in the history;
     * - the newest (createdAt, eventId) event for a record is the copy shown on both phones;
     * - concurrent edits to the same record keep both branches and are reported as conflicts.
     */
    fun plan(local: List<SyncEvent>, remote: List<SyncEvent>): SyncPlan {
        val result = merge(local, remote)
        val latest = result.merged
            .groupBy { recordKey(it) }
            .mapValues { (_, events) ->
                events.maxWithOrNull(compareBy<SyncEvent> { it.createdAt }.thenBy { it.eventId })!!
            }
        return SyncPlan(merged = result.merged, conflicts = result.conflicts, latestByRecord = latest)
    }
}
