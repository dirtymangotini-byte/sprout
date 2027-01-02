package com.dirtymangotini.babybook.core.data

import androidx.room.withTransaction
import com.dirtymangotini.babybook.core.model.RecordTypes
import com.dirtymangotini.babybook.core.sync.SyncApplyResult
import com.dirtymangotini.babybook.core.sync.SyncEvent
import com.dirtymangotini.babybook.core.sync.SyncMerge
import com.dirtymangotini.babybook.core.sync.SyncStore
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.KSerializer
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Carer sharing store for the local Wi-Fi transport. It reads the full state with the same payload
 * as an encrypted backup and merges a phone's bundle with the plain Sprout rule.
 */
class SyncStoreImpl(
    private val db: AppDatabase,
    private val settings: SettingsStore,
    private val repository: BabyRepository,
) : SyncStore {
    private val dao = db.dao()
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun ensureLocalCarer(displayName: String): CarerEntity {
        val now = System.currentTimeMillis()
        val name = displayName.trim()
        val stored = settings.getLocalCarerId()?.let { id -> dao.allCarers().firstOrNull { it.id == id } }
        val carer = when {
            stored != null -> if (name.isNotEmpty() && stored.displayName != name) {
                stored.copy(displayName = name, updatedAt = now).also { dao.upsertCarer(it) }
            } else stored
            else -> {
                val existing = dao.firstCarer()
                if (existing != null) {
                    settings.setLocalCarerId(existing.id)
                    if (name.isNotEmpty() && existing.displayName != name) {
                        existing.copy(displayName = name, updatedAt = now).also { dao.upsertCarer(it) }
                    } else existing
                } else {
                    if (name.isEmpty()) throw IllegalArgumentException("carer name required")
                    CarerEntity(
                        id = uuidV7(now),
                        displayName = name,
                        role = "parent",
                        isPrimary = true,
                        createdAt = now,
                        updatedAt = now,
                    ).also {
                        dao.upsertCarer(it)
                        settings.setLocalCarerId(it.id)
                    }
                }
            }
        }
        settings.setLocalCarerId(carer.id)
        markLocalPrimary(carer.id)
        return carer
    }

    /** On this phone the local carer is primary so new entries are authored by them. Other phones keep their own choice. */
    private suspend fun markLocalPrimary(localId: String) {
        dao.allCarers().forEach { carer ->
            val wantPrimary = carer.id == localId
            if (carer.deletedAt == null && carer.isPrimary != wantPrimary) {
                dao.upsertCarer(carer.copy(isPrimary = wantPrimary))
            }
        }
    }

    /** Full local state for local Wi-Fi sharing: children, carers, all records and all change events. */
    override fun exportBundle(): String = runBlocking {
        json.encodeToString(BackupPayload.serializer(), repository.exportPayload())
    }

    /**
     * Merge a bundle from a paired phone using the plain Sprout rule:
     * - union by unique id: an entry already on this phone is kept once, and new entries are added;
     * - every entry keeps its author (details.createdBy and the change event's carerId/deviceId);
     * - no entry is dropped: every change event from both phones stays in the history;
     * - the newest change to the same record (createdAt, then eventId) is shown on both phones;
     * - concurrent edits to the same record keep both branches and are counted as conflicts;
     * - pairing again repeats the same merge, so nothing is duplicated.
     */
    override fun mergeBundle(bundleJson: String): SyncApplyResult = runBlocking { mergeSync(bundleJson) }

    private suspend fun mergeSync(bundleJson: String): SyncApplyResult {
        val payload = try {
            json.decodeFromString(BackupPayload.serializer(), bundleJson)
        } catch (e: Exception) {
            throw IllegalArgumentException("invalid sync bundle", e)
        }
        if (payload.formatVersion !in 1..2) throw IllegalArgumentException("unsupported sync bundle")
        var added = 0
        var updated = 0
        var conflicts = 0
        var total = 0
        db.withTransaction {
            val localEvents = dao.allEvents().map { it.toSyncEvent() }
            val remoteEvents = payload.events.map { it.toSyncEvent() }
            val plan = SyncMerge.plan(localEvents, remoteEvents)
            conflicts = plan.conflicts.size
            total = plan.merged.size
            val localIds = localEvents.map { it.eventId }.toSet()
            val newEvents = plan.merged.filter { it.eventId !in localIds }

            // Shared lists and rows that have no change event (older installs) come over as they are.
            dao.insertCarersIgnore(payload.carers)
            dao.insertChildCarersIgnore(payload.childCarers)
            dao.insertRegionHistoryIgnore(payload.regionHistory)
            dao.insertChildrenIgnore(payload.children)
            dao.insertBirthsIgnore(payload.births)
            dao.insertLogsIgnore(payload.logs)
            dao.insertMeasurementsIgnore(payload.measurements)
            dao.insertNotesIgnore(payload.notes)
            dao.insertAllergiesIgnore(payload.allergies)
            dao.insertHealthRecordsIgnore(payload.healthRecords)
            dao.insertAttachmentsIgnore(payload.attachments)
            dao.insertBatchesIgnore(payload.importBatches)
            dao.insertImportItemsIgnore(payload.importItems)
            dao.insertEventsIgnore(newEvents.map { it.toChangeEvent() })

            // Apply the deterministic winner for each record from the union of both change logs.
            plan.latestByRecord.values.forEach { winner ->
                when (applySyncWinner(winner)) {
                    SyncApplyOutcome.ADDED -> added++
                    SyncApplyOutcome.UPDATED -> updated++
                    SyncApplyOutcome.NONE -> Unit
                }
            }
            (settings.getLocalCarerId() ?: dao.firstCarer()?.id)?.let { markLocalPrimary(it) }
        }
        return SyncApplyResult(
            addedEntries = added,
            updatedEntries = updated,
            conflicts = conflicts,
            totalEntries = total,
        )
    }

    private enum class SyncApplyOutcome { NONE, ADDED, UPDATED }

    private suspend fun applySyncWinner(event: SyncEvent): SyncApplyOutcome {
        val payload = event.payloadJson
        if (payload.isBlank()) return SyncApplyOutcome.NONE
        return when (event.recordType) {
            RecordTypes.CHILD -> {
                val item = decodeSyncPayload(payload, ChildEntity.serializer()) ?: return SyncApplyOutcome.NONE
                val existing = dao.child(item.id)
                if (existing == item) return SyncApplyOutcome.NONE
                dao.upsertChild(item)
                if (existing == null) SyncApplyOutcome.ADDED else SyncApplyOutcome.UPDATED
            }
            RecordTypes.LOG -> {
                val item = decodeSyncPayload(payload, LogEntity.serializer()) ?: return SyncApplyOutcome.NONE
                val existing = dao.log(item.id)
                if (existing == item) return SyncApplyOutcome.NONE
                dao.upsertLog(item)
                if (existing == null) SyncApplyOutcome.ADDED else SyncApplyOutcome.UPDATED
            }
            RecordTypes.MEASUREMENT -> {
                val item = decodeSyncPayload(payload, MeasurementEntity.serializer()) ?: return SyncApplyOutcome.NONE
                val existing = dao.measurement(item.id)
                if (existing == item) return SyncApplyOutcome.NONE
                dao.upsertMeasurement(item)
                if (existing == null) SyncApplyOutcome.ADDED else SyncApplyOutcome.UPDATED
            }
            RecordTypes.NOTE -> {
                val item = decodeSyncPayload(payload, NoteEntity.serializer()) ?: return SyncApplyOutcome.NONE
                val existing = dao.note(item.id)
                if (existing == item) return SyncApplyOutcome.NONE
                dao.upsertNote(item)
                if (existing == null) SyncApplyOutcome.ADDED else SyncApplyOutcome.UPDATED
            }
            RecordTypes.ALLERGY -> {
                val item = decodeSyncPayload(payload, AllergyEntity.serializer()) ?: return SyncApplyOutcome.NONE
                val existing = dao.allAllergies().firstOrNull { it.id == item.id }
                if (existing == item) return SyncApplyOutcome.NONE
                dao.upsertAllergy(item)
                if (existing == null) SyncApplyOutcome.ADDED else SyncApplyOutcome.UPDATED
            }
            RecordTypes.HEALTH_RECORD -> {
                val item = decodeSyncPayload(payload, HealthRecordEntity.serializer()) ?: return SyncApplyOutcome.NONE
                val existing = dao.healthRecord(item.id)
                if (existing == item) return SyncApplyOutcome.NONE
                dao.upsertHealthRecord(item)
                if (existing == null) SyncApplyOutcome.ADDED else SyncApplyOutcome.UPDATED
            }
            RecordTypes.BIRTH -> {
                val item = decodeSyncPayload(payload, BirthEntity.serializer()) ?: return SyncApplyOutcome.NONE
                val existing = dao.allBirths().firstOrNull { it.id == item.id }
                if (existing == item) return SyncApplyOutcome.NONE
                dao.upsertBirth(item)
                if (existing == null) SyncApplyOutcome.ADDED else SyncApplyOutcome.UPDATED
            }
            else -> SyncApplyOutcome.NONE
        }
    }

    private fun <T> decodeSyncPayload(text: String, serializer: KSerializer<T>): T? =
        runCatching { json.decodeFromString(serializer, text) }.getOrNull()

    private fun ChangeEventEntity.toSyncEvent() = SyncEvent(
        eventId = eventId,
        childId = childId,
        recordId = recordId,
        recordType = recordType,
        eventType = eventType,
        parentEventId = parentEventId,
        payloadJson = payloadJson,
        createdAt = createdAt,
        deviceId = deviceId,
        carerId = carerId,
    )

    private fun SyncEvent.toChangeEvent() = ChangeEventEntity(
        eventId = eventId,
        childId = childId,
        recordId = recordId,
        recordType = recordType,
        eventType = eventType,
        payloadJson = payloadJson,
        createdAt = createdAt,
        deviceId = deviceId,
        carerId = carerId,
        parentEventId = parentEventId,
    )
}
