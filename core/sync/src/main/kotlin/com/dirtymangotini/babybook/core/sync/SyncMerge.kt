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

object SyncMerge {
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
            .groupBy { it.recordId }
            .flatMap { (recordId, events) ->
                events.groupBy { it.parentEventId }
                    .filter { (parent, children) -> parent != null && children.size > 1 }
                    .map { (_, children) -> SyncConflict(recordId, children.sortedBy { it.eventId }) }
            }
        return SyncMergeResult(merged, conflicts)
    }
}
