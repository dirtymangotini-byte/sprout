package com.dirtymangotini.babybook.core.data

import android.content.Context
import androidx.room.withTransaction
import com.dirtymangotini.babybook.core.model.EventTypes
import com.dirtymangotini.babybook.core.model.LogType
import com.dirtymangotini.babybook.core.model.MeasurementType
import com.dirtymangotini.babybook.core.model.NoteType
import com.dirtymangotini.babybook.core.model.RecordKind
import com.dirtymangotini.babybook.core.model.RecordSource
import com.dirtymangotini.babybook.core.model.RecordTypes
import com.dirtymangotini.babybook.core.model.Sex
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class BabyRepository(
    @Suppress("UNUSED_PARAMETER") context: Context,
    private val db: AppDatabase,
    private val settings: SettingsStore,
) {
    private val dao = db.dao()
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val children: Flow<List<ChildEntity>> = dao.observeChildren()
    val carers: Flow<List<CarerEntity>> = dao.observeCarers()
    val importBatches: Flow<List<ImportBatchEntity>> = dao.observeImportBatches()

    fun observeLogs(childId: String): Flow<List<LogEntity>> = dao.observeLogs(childId)
    fun observeMeasurements(childId: String): Flow<List<MeasurementEntity>> = dao.observeMeasurements(childId)
    fun observeNotes(childId: String): Flow<List<NoteEntity>> = dao.observeNotes(childId)
    fun observeAllergies(childId: String): Flow<List<AllergyEntity>> = dao.observeAllergies(childId)
    fun observeHealthRecords(childId: String): Flow<List<HealthRecordEntity>> = dao.observeHealthRecords(childId)
    fun observeBirth(childId: String): Flow<BirthEntity?> = dao.observeBirth(childId)
    fun regionHistoryFlow(childId: String): Flow<List<ChildRegionHistoryEntity>> = dao.observeRegionHistory(childId)

    suspend fun child(id: String): ChildEntity? = dao.child(id)
    suspend fun regionHistory(childId: String): List<ChildRegionHistoryEntity> = dao.regionHistory(childId)
    suspend fun log(id: String): LogEntity? = dao.log(id)
    suspend fun note(id: String): NoteEntity? = dao.note(id)
    suspend fun measurement(id: String): MeasurementEntity? = dao.measurement(id)

    // ---------------------------------------------------------------- children

    suspend fun createChild(
        firstName: String,
        surname: String,
        sex: Sex,
        dateOfBirth: String,
        dueDate: String?,
        gestationWeeks: Int?,
        regionId: String?,
        packVersion: String?,
        trackTo18: Boolean,
        carerName: String,
        effectiveFrom: String,
    ): String {
        val now = System.currentTimeMillis()
        val device = settings.deviceId()
        val childId = uuidV7(now)
        db.withTransaction {
            var carer = dao.firstCarer()
            if (carer == null) {
                val carerId = uuidV7(now)
                carer = CarerEntity(
                    id = carerId,
                    displayName = carerName.trim(),
                    role = "parent",
                    isPrimary = true,
                    createdAt = now,
                    updatedAt = now,
                )
                dao.upsertCarer(carer)
            }
            val actor = carer.id
            val child = ChildEntity(
                id = childId,
                childId = childId,
                details = RecordDetails(
                    createdAt = now,
                    createdBy = actor,
                    updatedAt = now,
                    source = RecordSource.PARENT,
                    regionAtEntry = regionId,
                    packVersion = packVersion,
                ),
                firstName = firstName.trim(),
                surname = surname.trim(),
                sex = sex,
                dateOfBirth = dateOfBirth,
                dueDate = dueDate,
                gestationWeeks = gestationWeeks,
                regionId = regionId,
                trackTo18 = trackTo18,
            )
            dao.upsertChild(child)
            dao.insertChildCarersIgnore(listOf(ChildCarerEntity(childId, actor, now)))
            if (regionId != null) {
                dao.insertRegionHistoryIgnore(
                    listOf(
                        ChildRegionHistoryEntity(
                            id = uuidV7(now),
                            childId = childId,
                            regionId = regionId,
                            packVersion = packVersion.orEmpty(),
                            effectiveFrom = effectiveFrom,
                            changedAt = now,
                        ),
                    ),
                )
            }
            dao.insertEvent(event(device, actor, childId, childId, RecordTypes.CHILD, EventTypes.CREATED, childJson(child), now))
        }
        return childId
    }

    suspend fun updateChild(
        child: ChildEntity,
        firstName: String,
        surname: String,
        sex: Sex,
        dateOfBirth: String,
        dueDate: String?,
        gestationWeeks: Int?,
        newRegionId: String?,
        newPackVersion: String?,
        trackTo18: Boolean,
        effectiveFrom: String,
    ) {
        val now = System.currentTimeMillis()
        val device = settings.deviceId()
        db.withTransaction {
            val actor = dao.firstCarer()?.id
            val regionChanged = child.regionId != newRegionId
            val updated = child.copy(
                firstName = firstName.trim(),
                surname = surname.trim(),
                sex = sex,
                dateOfBirth = dateOfBirth,
                dueDate = dueDate,
                gestationWeeks = gestationWeeks,
                regionId = newRegionId,
                trackTo18 = trackTo18,
                details = child.details.copy(
                    updatedAt = now,
                    createdBy = child.details.createdBy ?: actor,
                    regionAtEntry = newRegionId,
                    packVersion = newPackVersion,
                ),
            )
            dao.upsertChild(updated)
            if (regionChanged && newRegionId != null) {
                dao.insertRegionHistoryIgnore(
                    listOf(
                        ChildRegionHistoryEntity(
                            id = uuidV7(now),
                            childId = child.id,
                            regionId = newRegionId,
                            packVersion = newPackVersion.orEmpty(),
                            effectiveFrom = effectiveFrom,
                            changedAt = now,
                        ),
                    ),
                )
            }
            dao.insertEvent(event(device, actor, child.id, child.id, RecordTypes.CHILD, EventTypes.UPDATED, childJson(updated), now))
        }
    }

    suspend fun deleteChild(childId: String) {
        val now = System.currentTimeMillis()
        val device = settings.deviceId()
        db.withTransaction {
            val actor = dao.firstCarer()?.id
            val child = dao.child(childId) ?: return@withTransaction
            deleteLogsFor(childId, now, device, actor)
            deleteMeasurementsFor(childId, now, device, actor)
            deleteNotesFor(childId, now, device, actor)
            deleteAllergiesFor(childId, now, device, actor)
            deleteHealthRecordsFor(childId, now, device, actor)
            deleteBirthFor(childId, now, device, actor)
            deleteAttachmentsFor(childId, now, device, actor)
            val deleted = child.copy(details = child.details.copy(deletedAt = now, updatedAt = now))
            dao.upsertChild(deleted)
            dao.insertEvent(event(device, actor, childId, childId, RecordTypes.CHILD, EventTypes.DELETED, childJson(deleted), now))
        }
    }

    private suspend fun deleteLogsFor(childId: String, now: Long, device: String, actor: String?) {
        dao.allLogs().filter { it.childId == childId && it.details.deletedAt == null }.forEach { item ->
            val deleted = item.copy(details = item.details.copy(deletedAt = now, updatedAt = now))
            dao.upsertLog(deleted)
            dao.insertEvent(event(device, actor, childId, item.id, RecordTypes.LOG, EventTypes.DELETED, logJson(deleted), now))
        }
    }

    private suspend fun deleteMeasurementsFor(childId: String, now: Long, device: String, actor: String?) {
        dao.allMeasurements().filter { it.childId == childId && it.details.deletedAt == null }.forEach { item ->
            val deleted = item.copy(details = item.details.copy(deletedAt = now, updatedAt = now))
            dao.upsertMeasurement(deleted)
            dao.insertEvent(event(device, actor, childId, item.id, RecordTypes.MEASUREMENT, EventTypes.DELETED, measurementJson(deleted), now))
        }
    }

    private suspend fun deleteNotesFor(childId: String, now: Long, device: String, actor: String?) {
        dao.allNotes().filter { it.childId == childId && it.details.deletedAt == null }.forEach { item ->
            val deleted = item.copy(details = item.details.copy(deletedAt = now, updatedAt = now))
            dao.upsertNote(deleted)
            dao.insertEvent(event(device, actor, childId, item.id, RecordTypes.NOTE, EventTypes.DELETED, noteJson(deleted), now))
        }
    }

    private suspend fun deleteAllergiesFor(childId: String, now: Long, device: String, actor: String?) {
        dao.allAllergies().filter { it.childId == childId && it.details.deletedAt == null }.forEach { item ->
            val deleted = item.copy(details = item.details.copy(deletedAt = now, updatedAt = now))
            dao.upsertAllergy(deleted)
            dao.insertEvent(event(device, actor, childId, item.id, RecordTypes.ALLERGY, EventTypes.DELETED, allergyJson(deleted), now))
        }
    }

    private suspend fun deleteHealthRecordsFor(childId: String, now: Long, device: String, actor: String?) {
        dao.allHealthRecords().filter { it.childId == childId && it.details.deletedAt == null }.forEach { item ->
            val deleted = item.copy(details = item.details.copy(deletedAt = now, updatedAt = now))
            dao.upsertHealthRecord(deleted)
            dao.insertEvent(event(device, actor, childId, item.id, RecordTypes.HEALTH_RECORD, EventTypes.DELETED, healthRecordJson(deleted), now))
        }
    }

    private suspend fun deleteBirthFor(childId: String, now: Long, device: String, actor: String?) {
        dao.allBirths().filter { it.childId == childId && it.details.deletedAt == null }.forEach { item ->
            val deleted = item.copy(details = item.details.copy(deletedAt = now, updatedAt = now))
            dao.upsertBirth(deleted)
            dao.insertEvent(event(device, actor, childId, item.id, RecordTypes.BIRTH, EventTypes.DELETED, birthJson(deleted), now))
        }
    }

    private suspend fun deleteAttachmentsFor(childId: String, now: Long, device: String, actor: String?) {
        dao.allAttachments().filter { it.childId == childId && it.details.deletedAt == null }.forEach { item ->
            val deleted = item.copy(details = item.details.copy(deletedAt = now, updatedAt = now))
            dao.upsertAttachment(deleted)
            dao.insertEvent(event(device, actor, childId, item.id, "attachment", EventTypes.DELETED, json.encodeToString(item), now))
        }
    }

    // ---------------------------------------------------------------- logs

    suspend fun addLog(
        child: ChildEntity,
        type: LogType,
        startedAt: Long,
        endedAt: Long? = null,
        amountMl: Int? = null,
        side: String? = null,
        text: String = "",
        timeZoneId: String,
        packVersion: String?,
        importBatchId: String? = null,
        importApp: String? = null,
        importOriginal: String? = null,
    ): String {
        val now = System.currentTimeMillis()
        val device = settings.deviceId()
        val id = uuidV7(now)
        db.withTransaction {
            val actor = dao.firstCarer()?.id
            val entity = LogEntity(
                id = id,
                childId = child.id,
                details = RecordDetails(
                    createdAt = now,
                    createdBy = actor,
                    updatedAt = now,
                    source = if (importBatchId != null) RecordSource.IMPORTED else RecordSource.PARENT,
                    regionAtEntry = child.regionId,
                    packVersion = packVersion,
                    importBatchId = importBatchId,
                    importApp = importApp,
                    importOriginal = importOriginal,
                ),
                type = type,
                startedAt = startedAt,
                endedAt = endedAt,
                timeZoneId = timeZoneId,
                amountMl = amountMl,
                side = side,
                logDetails = text.trim(),
            )
            dao.upsertLog(entity)
            val eventType = if (importBatchId != null) EventTypes.IMPORTED else EventTypes.CREATED
            dao.insertEvent(event(device, actor, child.id, id, RecordTypes.LOG, eventType, logJson(entity), now))
        }
        return id
    }

    suspend fun deleteLog(id: String) {
        val now = System.currentTimeMillis()
        val device = settings.deviceId()
        db.withTransaction {
            val item = dao.log(id) ?: return@withTransaction
            if (item.details.deletedAt != null) return@withTransaction
            val deleted = item.copy(details = item.details.copy(deletedAt = now, updatedAt = now))
            dao.upsertLog(deleted)
            dao.insertEvent(event(device, dao.firstCarer()?.id, item.childId, id, RecordTypes.LOG, EventTypes.DELETED, logJson(deleted), now))
        }
    }

    suspend fun restoreLog(id: String) {
        val now = System.currentTimeMillis()
        val device = settings.deviceId()
        db.withTransaction {
            val item = dao.log(id) ?: return@withTransaction
            if (item.details.deletedAt == null) return@withTransaction
            val restored = item.copy(details = item.details.copy(deletedAt = null, updatedAt = now))
            dao.upsertLog(restored)
            dao.insertEvent(event(device, dao.firstCarer()?.id, item.childId, id, RecordTypes.LOG, EventTypes.UPDATED, logJson(restored), now))
        }
    }

    // ---------------------------------------------------------------- measurements

    suspend fun addMeasurement(
        child: ChildEntity,
        type: MeasurementType,
        valueMilli: Long,
        inputValue: String,
        inputUnit: String,
        measuredAt: Long,
        timeZoneId: String,
        sessionId: String = uuidV7(),
        packVersion: String?,
        importBatchId: String? = null,
        importApp: String? = null,
        importOriginal: String? = null,
    ): String {
        val now = System.currentTimeMillis()
        val device = settings.deviceId()
        val id = uuidV7(now)
        db.withTransaction {
            val actor = dao.firstCarer()?.id
            val entity = MeasurementEntity(
                id = id,
                childId = child.id,
                details = RecordDetails(
                    createdAt = now,
                    createdBy = actor,
                    updatedAt = now,
                    source = if (importBatchId != null) RecordSource.IMPORTED else RecordSource.PARENT,
                    regionAtEntry = child.regionId,
                    packVersion = packVersion,
                    importBatchId = importBatchId,
                    importApp = importApp,
                    importOriginal = importOriginal,
                ),
                sessionId = sessionId,
                type = type,
                valueMilli = valueMilli,
                inputValue = inputValue,
                inputUnit = inputUnit,
                measuredAt = measuredAt,
                timeZoneId = timeZoneId,
            )
            dao.upsertMeasurement(entity)
            val eventType = if (importBatchId != null) EventTypes.IMPORTED else EventTypes.CREATED
            dao.insertEvent(event(device, actor, child.id, id, RecordTypes.MEASUREMENT, eventType, measurementJson(entity), now))
        }
        return id
    }

    suspend fun deleteMeasurement(id: String) {
        val now = System.currentTimeMillis()
        val device = settings.deviceId()
        db.withTransaction {
            val item = dao.measurement(id) ?: return@withTransaction
            if (item.details.deletedAt != null) return@withTransaction
            val deleted = item.copy(details = item.details.copy(deletedAt = now, updatedAt = now))
            dao.upsertMeasurement(deleted)
            dao.insertEvent(event(device, dao.firstCarer()?.id, item.childId, id, RecordTypes.MEASUREMENT, EventTypes.DELETED, measurementJson(deleted), now))
        }
    }

    suspend fun restoreMeasurement(id: String) {
        val now = System.currentTimeMillis()
        val device = settings.deviceId()
        db.withTransaction {
            val item = dao.measurement(id) ?: return@withTransaction
            if (item.details.deletedAt == null) return@withTransaction
            val restored = item.copy(details = item.details.copy(deletedAt = null, updatedAt = now))
            dao.upsertMeasurement(restored)
            dao.insertEvent(event(device, dao.firstCarer()?.id, item.childId, id, RecordTypes.MEASUREMENT, EventTypes.UPDATED, measurementJson(restored), now))
        }
    }

    // ---------------------------------------------------------------- notes and allergies

    suspend fun addNote(
        child: ChildEntity,
        type: NoteType,
        body: String,
        includeInExport: Boolean,
        pinned: Boolean,
        packVersion: String?,
        importBatchId: String? = null,
        importApp: String? = null,
        importOriginal: String? = null,
        createdAtOverride: Long? = null,
    ): String {
        val now = System.currentTimeMillis()
        val device = settings.deviceId()
        val id = uuidV7(now)
        db.withTransaction {
            val actor = dao.firstCarer()?.id
            val entity = NoteEntity(
                id = id,
                childId = child.id,
                details = RecordDetails(
                    createdAt = createdAtOverride ?: now,
                    createdBy = actor,
                    updatedAt = now,
                    source = if (importBatchId != null) RecordSource.IMPORTED else RecordSource.PARENT,
                    regionAtEntry = child.regionId,
                    packVersion = packVersion,
                    importBatchId = importBatchId,
                    importApp = importApp,
                    importOriginal = importOriginal,
                ),
                type = type,
                body = body.trim(),
                includeInExport = includeInExport,
                pinned = pinned,
            )
            dao.upsertNote(entity)
            val eventType = if (importBatchId != null) EventTypes.IMPORTED else EventTypes.CREATED
            dao.insertEvent(event(device, actor, child.id, id, RecordTypes.NOTE, eventType, noteJson(entity), now))
        }
        return id
    }

    suspend fun deleteNote(id: String) {
        val now = System.currentTimeMillis()
        val device = settings.deviceId()
        db.withTransaction {
            val item = dao.note(id) ?: return@withTransaction
            if (item.details.deletedAt != null) return@withTransaction
            val deleted = item.copy(details = item.details.copy(deletedAt = now, updatedAt = now))
            dao.upsertNote(deleted)
            dao.insertEvent(event(device, dao.firstCarer()?.id, item.childId, id, RecordTypes.NOTE, EventTypes.DELETED, noteJson(deleted), now))
        }
    }

    suspend fun restoreNote(id: String) {
        val now = System.currentTimeMillis()
        val device = settings.deviceId()
        db.withTransaction {
            val item = dao.note(id) ?: return@withTransaction
            if (item.details.deletedAt == null) return@withTransaction
            val restored = item.copy(details = item.details.copy(deletedAt = null, updatedAt = now))
            dao.upsertNote(restored)
            dao.insertEvent(event(device, dao.firstCarer()?.id, item.childId, id, RecordTypes.NOTE, EventTypes.UPDATED, noteJson(restored), now))
        }
    }

    suspend fun addAllergy(
        child: ChildEntity,
        allergen: String,
        allergyType: String,
        reaction: String,
        severity: String,
        onsetDate: String?,
        confirmedByParent: Boolean,
        actionPlan: String,
        packVersion: String?,
    ): String {
        val now = System.currentTimeMillis()
        val device = settings.deviceId()
        val id = uuidV7(now)
        db.withTransaction {
            val actor = dao.firstCarer()?.id
            val entity = AllergyEntity(
                id = id,
                childId = child.id,
                details = RecordDetails(
                    createdAt = now,
                    createdBy = actor,
                    updatedAt = now,
                    source = RecordSource.PARENT,
                    regionAtEntry = child.regionId,
                    packVersion = packVersion,
                ),
                allergen = allergen.trim(),
                allergyType = allergyType.trim(),
                reaction = reaction.trim(),
                severity = severity.trim(),
                onsetDate = onsetDate,
                confirmedByParent = confirmedByParent,
                actionPlan = actionPlan.trim(),
            )
            dao.upsertAllergy(entity)
            dao.insertEvent(event(device, actor, child.id, id, RecordTypes.ALLERGY, EventTypes.CREATED, allergyJson(entity), now))
        }
        return id
    }

    suspend fun deleteAllergy(id: String) {
        val now = System.currentTimeMillis()
        val device = settings.deviceId()
        db.withTransaction {
            val item = dao.allAllergies().firstOrNull { it.id == id } ?: return@withTransaction
            if (item.details.deletedAt != null) return@withTransaction
            val deleted = item.copy(details = item.details.copy(deletedAt = now, updatedAt = now))
            dao.upsertAllergy(deleted)
            dao.insertEvent(event(device, dao.firstCarer()?.id, item.childId, id, RecordTypes.ALLERGY, EventTypes.DELETED, allergyJson(deleted), now))
        }
    }

    suspend fun restoreAllergy(id: String) {
        val now = System.currentTimeMillis()
        val device = settings.deviceId()
        db.withTransaction {
            val item = dao.allAllergies().firstOrNull { it.id == id } ?: return@withTransaction
            if (item.details.deletedAt == null) return@withTransaction
            val restored = item.copy(details = item.details.copy(deletedAt = null, updatedAt = now))
            dao.upsertAllergy(restored)
            dao.insertEvent(event(device, dao.firstCarer()?.id, item.childId, id, RecordTypes.ALLERGY, EventTypes.UPDATED, allergyJson(restored), now))
        }
    }

    // ---------------------------------------------------------------- health records

    suspend fun saveHealthRecord(
        child: ChildEntity,
        existingId: String?,
        kind: RecordKind,
        itemId: String,
        itemTitle: String,
        done: Boolean,
        occurredDate: String?,
        reason: String,
        notes: String,
        packVersion: String?,
    ): String {
        val now = System.currentTimeMillis()
        val device = settings.deviceId()
        val existing = existingId?.let { dao.healthRecord(it) }
        val id = existing?.id ?: uuidV7(now)
        db.withTransaction {
            val actor = dao.firstCarer()?.id
            val details = existing?.details?.copy(
                updatedAt = now,
                regionAtEntry = child.regionId,
                packVersion = packVersion,
            ) ?: RecordDetails(
                createdAt = now,
                createdBy = actor,
                updatedAt = now,
                source = RecordSource.PARENT,
                regionAtEntry = child.regionId,
                packVersion = packVersion,
            )
            val entity = HealthRecordEntity(
                id = id,
                childId = child.id,
                details = details,
                kind = kind,
                itemId = itemId,
                itemTitle = itemTitle.trim(),
                done = done,
                occurredDate = occurredDate,
                reason = reason.trim(),
                notes = notes.trim(),
            )
            dao.upsertHealthRecord(entity)
            val eventType = if (existing == null) EventTypes.CREATED else EventTypes.UPDATED
            dao.insertEvent(event(device, actor, child.id, id, RecordTypes.HEALTH_RECORD, eventType, healthRecordJson(entity), now))
        }
        return id
    }

    suspend fun deleteHealthRecord(id: String) {
        val now = System.currentTimeMillis()
        val device = settings.deviceId()
        db.withTransaction {
            val item = dao.healthRecord(id) ?: return@withTransaction
            if (item.details.deletedAt != null) return@withTransaction
            val deleted = item.copy(details = item.details.copy(deletedAt = now, updatedAt = now))
            dao.upsertHealthRecord(deleted)
            dao.insertEvent(event(device, dao.firstCarer()?.id, item.childId, id, RecordTypes.HEALTH_RECORD, EventTypes.DELETED, healthRecordJson(deleted), now))
        }
    }

    suspend fun restoreHealthRecord(id: String) {
        val now = System.currentTimeMillis()
        val device = settings.deviceId()
        db.withTransaction {
            val item = dao.healthRecord(id) ?: return@withTransaction
            if (item.details.deletedAt == null) return@withTransaction
            val restored = item.copy(details = item.details.copy(deletedAt = null, updatedAt = now))
            dao.upsertHealthRecord(restored)
            dao.insertEvent(event(device, dao.firstCarer()?.id, item.childId, id, RecordTypes.HEALTH_RECORD, EventTypes.UPDATED, healthRecordJson(restored), now))
        }
    }

    suspend fun saveBirth(
        child: ChildEntity,
        birthPlace: String,
        gestationWeeksAtBirth: Int?,
        deliveryType: String,
        firstFeed: String,
        feedingAtDischarge: String,
        dischargeDate: String?,
        newbornExamNotes: String,
        pulseOximetry: String,
        vitaminK: String,
        packVersion: String?,
    ): String {
        val now = System.currentTimeMillis()
        val device = settings.deviceId()
        db.withTransaction {
            val actor = dao.firstCarer()?.id
            val existing = dao.birth(child.id)
            val id = existing?.id ?: uuidV7(now)
            val details = existing?.details?.copy(
                updatedAt = now,
                regionAtEntry = child.regionId,
                packVersion = packVersion,
            ) ?: RecordDetails(
                createdAt = now,
                createdBy = actor,
                updatedAt = now,
                source = RecordSource.PARENT,
                regionAtEntry = child.regionId,
                packVersion = packVersion,
            )
            val entity = BirthEntity(
                id = id,
                childId = child.id,
                details = details,
                birthPlace = birthPlace.trim(),
                gestationWeeksAtBirth = gestationWeeksAtBirth,
                deliveryType = deliveryType.trim(),
                firstFeed = firstFeed.trim(),
                feedingAtDischarge = feedingAtDischarge.trim(),
                dischargeDate = dischargeDate,
                newbornExamNotes = newbornExamNotes.trim(),
                pulseOximetry = pulseOximetry.trim(),
                vitaminK = vitaminK.trim(),
            )
            dao.upsertBirth(entity)
            val eventType = if (existing == null) EventTypes.CREATED else EventTypes.UPDATED
            dao.insertEvent(event(device, actor, child.id, id, RecordTypes.BIRTH, eventType, birthJson(entity), now))
            return@withTransaction id
        }.let { }
        return dao.birth(child.id)?.id.orEmpty()
    }

    // ---------------------------------------------------------------- csv import batches

    suspend fun startImportBatch(appName: String, fileName: String, target: String): String {
        val now = System.currentTimeMillis()
        val id = uuidV7(now)
        dao.insertBatchesIgnore(listOf(ImportBatchEntity(id, appName.trim(), fileName, now, 0, target)))
        return id
    }

    suspend fun finishImportBatch(batchId: String, recordCount: Int) {
        val existing = dao.allImportBatches().firstOrNull { it.id == batchId } ?: return
        dao.upsertBatch(existing.copy(recordCount = recordCount))
    }

    suspend fun addImportItem(batchId: String, recordId: String, recordType: String) {
        dao.insertImportItemsIgnore(listOf(ImportItemEntity(batchId, recordId, recordType)))
    }

    suspend fun undoImportBatch(batchId: String): Int {
        val now = System.currentTimeMillis()
        val device = settings.deviceId()
        var undone = 0
        db.withTransaction {
            val actor = dao.firstCarer()?.id
            dao.importItems(batchId).forEach { item ->
                when (item.recordType) {
                    RecordTypes.LOG -> dao.log(item.recordId)?.let { original ->
                        if (original.details.deletedAt == null) {
                            val deleted = original.copy(details = original.details.copy(deletedAt = now, updatedAt = now))
                            dao.upsertLog(deleted)
                            dao.insertEvent(event(device, actor, original.childId, original.id, RecordTypes.LOG, EventTypes.DELETED, logJson(deleted), now))
                            undone++
                        }
                    }
                    RecordTypes.MEASUREMENT -> dao.measurement(item.recordId)?.let { original ->
                        if (original.details.deletedAt == null) {
                            val deleted = original.copy(details = original.details.copy(deletedAt = now, updatedAt = now))
                            dao.upsertMeasurement(deleted)
                            dao.insertEvent(event(device, actor, original.childId, original.id, RecordTypes.MEASUREMENT, EventTypes.DELETED, measurementJson(deleted), now))
                            undone++
                        }
                    }
                    RecordTypes.NOTE -> dao.note(item.recordId)?.let { original ->
                        if (original.details.deletedAt == null) {
                            val deleted = original.copy(details = original.details.copy(deletedAt = now, updatedAt = now))
                            dao.upsertNote(deleted)
                            dao.insertEvent(event(device, actor, original.childId, original.id, RecordTypes.NOTE, EventTypes.DELETED, noteJson(deleted), now))
                            undone++
                        }
                    }
                    else -> Unit
                }
            }
        }
        return undone
    }

    // ---------------------------------------------------------------- backup export and import

    suspend fun exportPayload(): BackupPayload = BackupPayload(
        exportedAt = System.currentTimeMillis(),
        children = dao.allChildren(),
        carers = dao.allCarers(),
        childCarers = dao.allChildCarers(),
        regionHistory = dao.allRegionHistory(),
        births = dao.allBirths(),
        logs = dao.allLogs(),
        measurements = dao.allMeasurements(),
        notes = dao.allNotes(),
        allergies = dao.allAllergies(),
        healthRecords = dao.allHealthRecords(),
        attachments = dao.allAttachments(),
        importBatches = dao.allImportBatches(),
        importItems = dao.allImportItems(),
        events = dao.allEvents(),
    )

    suspend fun importBackup(payload: BackupPayload, mode: BackupImportMode): BackupImportSummary {
        if (payload.formatVersion !in 1..2) throw IllegalArgumentException("unsupported backup format")
        val allExistingIds = dao.allChildren().map { it.id }.toSet()
        val addedChildren = payload.children.count { it.id !in allExistingIds }
        var copiedChildren = 0
        var records = 0

        if (mode == BackupImportMode.MERGE) {
            db.withTransaction {
                dao.insertChildrenIgnore(payload.children)
                dao.insertCarersIgnore(payload.carers)
                dao.insertChildCarersIgnore(payload.childCarers)
                dao.insertRegionHistoryIgnore(payload.regionHistory)
                dao.insertBirthsIgnore(payload.births)
                dao.insertLogsIgnore(payload.logs)
                dao.insertMeasurementsIgnore(payload.measurements)
                dao.insertNotesIgnore(payload.notes)
                dao.insertAllergiesIgnore(payload.allergies)
                dao.insertHealthRecordsIgnore(payload.healthRecords)
                dao.insertAttachmentsIgnore(payload.attachments)
                dao.insertBatchesIgnore(payload.importBatches)
                dao.insertImportItemsIgnore(payload.importItems)
                dao.insertEventsIgnore(payload.events)
            }
            records = payload.recordCount
            return BackupImportSummary(addedChildren = addedChildren, copiedChildren = 0, records = records)
        }

        val copiedOldIds = payload.children.map { it.id }.filter { it in allExistingIds }.toSet()
        val childMap = copiedOldIds.associateWith { uuidV7() }
        val recordMap = mutableMapOf<String, String>()
        val sessionMap = mutableMapOf<String, String>()
        copiedOldIds.forEach { old -> recordMap["${RecordTypes.CHILD}:$old"] = childMap.getValue(old) }

        fun mapChild(old: String): String = childMap[old] ?: old
        fun mappedId(type: String, oldId: String, oldChildId: String): String {
            if (oldChildId !in childMap) return oldId
            return recordMap.getOrPut("$type:$oldId") { uuidV7() }
        }

        val children = payload.children.map { child ->
            val newChildId = childMap[child.id]
            if (newChildId == null) child else child.copy(
                id = newChildId,
                childId = newChildId,
                details = child.details.copy(regionAtEntry = child.regionId),
            )
        }
        val regionHistory = payload.regionHistory.map { item ->
            if (item.childId !in childMap) item else {
                val newId = mappedId(RecordTypes.REGION_HISTORY, item.id, item.childId)
                item.copy(id = newId, childId = mapChild(item.childId))
            }
        }
        val births = payload.births.map { item ->
            if (item.childId !in childMap) item else {
                val newId = mappedId(RecordTypes.BIRTH, item.id, item.childId)
                item.copy(id = newId, childId = mapChild(item.childId))
            }
        }
        val logs = payload.logs.map { item ->
            if (item.childId !in childMap) item else {
                val newId = mappedId(RecordTypes.LOG, item.id, item.childId)
                item.copy(
                    id = newId,
                    childId = mapChild(item.childId),
                    details = item.details.copy(importBatchId = null),
                )
            }
        }
        val measurements = payload.measurements.map { item ->
            if (item.childId !in childMap) item else {
                val newId = mappedId(RecordTypes.MEASUREMENT, item.id, item.childId)
                val sessionKey = "${item.childId}:${item.sessionId}"
                val newSession = sessionMap.getOrPut(sessionKey) { uuidV7() }
                item.copy(
                    id = newId,
                    childId = mapChild(item.childId),
                    sessionId = newSession,
                    details = item.details.copy(importBatchId = null),
                )
            }
        }
        val notes = payload.notes.map { item ->
            if (item.childId !in childMap) item else {
                val newId = mappedId(RecordTypes.NOTE, item.id, item.childId)
                item.copy(id = newId, childId = mapChild(item.childId), details = item.details.copy(importBatchId = null))
            }
        }
        val allergies = payload.allergies.map { item ->
            if (item.childId !in childMap) item else {
                val newId = mappedId(RecordTypes.ALLERGY, item.id, item.childId)
                item.copy(id = newId, childId = mapChild(item.childId))
            }
        }
        val healthRecords = payload.healthRecords.map { item ->
            if (item.childId !in childMap) item else {
                val newId = mappedId(RecordTypes.HEALTH_RECORD, item.id, item.childId)
                item.copy(id = newId, childId = mapChild(item.childId))
            }
        }
        val attachments = payload.attachments.map { item ->
            if (item.childId !in childMap) item else {
                val newId = mappedId("attachment", item.id, item.childId)
                item.copy(id = newId, childId = mapChild(item.childId))
            }
        }
        val childCarers = payload.childCarers.map { link ->
            if (link.childId !in childMap) link else link.copy(childId = mapChild(link.childId))
        }
        val importItems = payload.importItems.mapNotNull { item ->
            val mapped = recordMap["${item.recordType}:${item.recordId}"]
            if (mapped != null) null else item
        }

        val eventIdMap = payload.events.filter { it.childId in childMap }.associate { it.eventId to uuidV7() }
        val events = payload.events.map { ev ->
            val newChildId = childMap[ev.childId] ?: return@map ev
            val oldChildId = ev.childId
            val newRecordId = if (ev.recordType == RecordTypes.CHILD && ev.recordId == oldChildId) {
                newChildId
            } else {
                recordMap["${ev.recordType}:${ev.recordId}"] ?: ev.recordId
            }
            ev.copy(
                eventId = eventIdMap.getValue(ev.eventId),
                childId = newChildId,
                recordId = newRecordId,
                parentEventId = ev.parentEventId?.let { eventIdMap[it] ?: it },
            )
        }

        db.withTransaction {
            dao.insertChildrenIgnore(children)
            dao.insertCarersIgnore(payload.carers)
            dao.insertChildCarersIgnore(childCarers)
            dao.insertRegionHistoryIgnore(regionHistory)
            dao.insertBirthsIgnore(births)
            dao.insertLogsIgnore(logs)
            dao.insertMeasurementsIgnore(measurements)
            dao.insertNotesIgnore(notes)
            dao.insertAllergiesIgnore(allergies)
            dao.insertHealthRecordsIgnore(healthRecords)
            dao.insertAttachmentsIgnore(attachments)
            dao.insertBatchesIgnore(payload.importBatches)
            dao.insertImportItemsIgnore(importItems)
            dao.insertEventsIgnore(events)
        }
        copiedChildren = copiedOldIds.size
        records = payload.recordCount
        return BackupImportSummary(addedChildren = addedChildren, copiedChildren = copiedChildren, records = records)
    }

    // ---------------------------------------------------------------- helpers

    private fun event(
        deviceId: String,
        carerId: String?,
        childId: String,
        recordId: String,
        recordType: String,
        eventType: String,
        payloadJson: String,
        now: Long,
        parentEventId: String? = null,
    ) = ChangeEventEntity(
        eventId = uuidV7(now),
        childId = childId,
        recordId = recordId,
        recordType = recordType,
        eventType = eventType,
        payloadJson = payloadJson,
        createdAt = now,
        deviceId = deviceId,
        carerId = carerId,
        parentEventId = parentEventId,
    )

    private fun childJson(child: ChildEntity): String = json.encodeToString(ChildEntity.serializer(), child)
    private fun logJson(log: LogEntity): String = json.encodeToString(LogEntity.serializer(), log)
    private fun measurementJson(item: MeasurementEntity): String = json.encodeToString(MeasurementEntity.serializer(), item)
    private fun noteJson(note: NoteEntity): String = json.encodeToString(NoteEntity.serializer(), note)
    private fun allergyJson(item: AllergyEntity): String = json.encodeToString(AllergyEntity.serializer(), item)
    private fun healthRecordJson(item: HealthRecordEntity): String = json.encodeToString(HealthRecordEntity.serializer(), item)
    private fun birthJson(item: BirthEntity): String = json.encodeToString(BirthEntity.serializer(), item)
}
