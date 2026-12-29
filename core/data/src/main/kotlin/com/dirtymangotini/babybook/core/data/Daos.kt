package com.dirtymangotini.babybook.core.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface BabyDao {
    // children
    @Query("SELECT * FROM children WHERE deletedAt IS NULL ORDER BY createdAt ASC")
    fun observeChildren(): Flow<List<ChildEntity>>

    @Query("SELECT * FROM children ORDER BY createdAt ASC")
    suspend fun allChildren(): List<ChildEntity>

    @Query("SELECT * FROM children WHERE id = :id LIMIT 1")
    suspend fun child(id: String): ChildEntity?

    @Upsert
    suspend fun upsertChild(child: ChildEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertChildrenIgnore(items: List<ChildEntity>)

    // carers
    @Query("SELECT * FROM carers WHERE deletedAt IS NULL ORDER BY isPrimary DESC, createdAt ASC")
    fun observeCarers(): Flow<List<CarerEntity>>

    @Query("SELECT * FROM carers WHERE deletedAt IS NULL ORDER BY isPrimary DESC, createdAt ASC LIMIT 1")
    suspend fun firstCarer(): CarerEntity?

    @Query("SELECT * FROM carers ORDER BY createdAt ASC")
    suspend fun allCarers(): List<CarerEntity>

    @Upsert
    suspend fun upsertCarer(carer: CarerEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCarersIgnore(items: List<CarerEntity>)

    @Query("SELECT * FROM child_carers")
    suspend fun allChildCarers(): List<ChildCarerEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertChildCarersIgnore(items: List<ChildCarerEntity>)

    // region history
    @Query("SELECT * FROM child_region_history WHERE childId = :childId ORDER BY changedAt ASC")
    suspend fun regionHistory(childId: String): List<ChildRegionHistoryEntity>

    @Query("SELECT * FROM child_region_history WHERE childId = :childId ORDER BY changedAt ASC")
    fun observeRegionHistory(childId: String): Flow<List<ChildRegionHistoryEntity>>

    @Query("SELECT * FROM child_region_history ORDER BY changedAt ASC")
    suspend fun allRegionHistory(): List<ChildRegionHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRegionHistoryIgnore(items: List<ChildRegionHistoryEntity>)

    // births
    @Query("SELECT * FROM births WHERE childId = :childId AND deletedAt IS NULL ORDER BY createdAt DESC LIMIT 1")
    fun observeBirth(childId: String): Flow<BirthEntity?>

    @Query("SELECT * FROM births WHERE childId = :childId AND deletedAt IS NULL ORDER BY createdAt DESC LIMIT 1")
    suspend fun birth(childId: String): BirthEntity?

    @Query("SELECT * FROM births ORDER BY createdAt ASC")
    suspend fun allBirths(): List<BirthEntity>

    @Upsert
    suspend fun upsertBirth(birth: BirthEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBirthsIgnore(items: List<BirthEntity>)

    // logs
    @Query("SELECT * FROM logs WHERE childId = :childId AND deletedAt IS NULL ORDER BY startedAt DESC, createdAt DESC")
    fun observeLogs(childId: String): Flow<List<LogEntity>>

    @Query("SELECT * FROM logs ORDER BY startedAt ASC")
    suspend fun allLogs(): List<LogEntity>

    @Query("SELECT * FROM logs WHERE id = :id LIMIT 1")
    suspend fun log(id: String): LogEntity?

    @Upsert
    suspend fun upsertLog(log: LogEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLogsIgnore(items: List<LogEntity>)

    // measurements
    @Query("SELECT * FROM measurements WHERE childId = :childId AND deletedAt IS NULL ORDER BY measuredAt DESC, createdAt DESC")
    fun observeMeasurements(childId: String): Flow<List<MeasurementEntity>>

    @Query("SELECT * FROM measurements ORDER BY measuredAt ASC")
    suspend fun allMeasurements(): List<MeasurementEntity>

    @Query("SELECT * FROM measurements WHERE id = :id LIMIT 1")
    suspend fun measurement(id: String): MeasurementEntity?

    @Upsert
    suspend fun upsertMeasurement(measurement: MeasurementEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMeasurementsIgnore(items: List<MeasurementEntity>)

    // notes
    @Query("SELECT * FROM notes WHERE childId = :childId AND deletedAt IS NULL ORDER BY pinned DESC, createdAt DESC")
    fun observeNotes(childId: String): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes ORDER BY createdAt ASC")
    suspend fun allNotes(): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
    suspend fun note(id: String): NoteEntity?

    @Upsert
    suspend fun upsertNote(note: NoteEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertNotesIgnore(items: List<NoteEntity>)

    // allergies
    @Query("SELECT * FROM allergies WHERE childId = :childId AND deletedAt IS NULL ORDER BY createdAt ASC")
    fun observeAllergies(childId: String): Flow<List<AllergyEntity>>

    @Query("SELECT * FROM allergies ORDER BY createdAt ASC")
    suspend fun allAllergies(): List<AllergyEntity>

    @Upsert
    suspend fun upsertAllergy(allergy: AllergyEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllergiesIgnore(items: List<AllergyEntity>)

    // health records: immunisations, screening, reviews and milestones
    @Query("SELECT * FROM health_records WHERE childId = :childId AND deletedAt IS NULL ORDER BY kind ASC, occurredDate DESC, createdAt DESC")
    fun observeHealthRecords(childId: String): Flow<List<HealthRecordEntity>>

    @Query("SELECT * FROM health_records ORDER BY createdAt ASC")
    suspend fun allHealthRecords(): List<HealthRecordEntity>

    @Query("SELECT * FROM health_records WHERE id = :id LIMIT 1")
    suspend fun healthRecord(id: String): HealthRecordEntity?

    @Upsert
    suspend fun upsertHealthRecord(item: HealthRecordEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertHealthRecordsIgnore(items: List<HealthRecordEntity>)

    // attachments (metadata only in this build)
    @Query("SELECT * FROM attachments ORDER BY createdAt ASC")
    suspend fun allAttachments(): List<AttachmentEntity>

    @Upsert
    suspend fun upsertAttachment(attachment: AttachmentEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAttachmentsIgnore(items: List<AttachmentEntity>)

    // imports
    @Query("SELECT * FROM import_batches ORDER BY importedAt DESC")
    fun observeImportBatches(): Flow<List<ImportBatchEntity>>

    @Query("SELECT * FROM import_batches ORDER BY importedAt ASC")
    suspend fun allImportBatches(): List<ImportBatchEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBatchesIgnore(items: List<ImportBatchEntity>)

    @Upsert
    suspend fun upsertBatch(batch: ImportBatchEntity)

    @Query("SELECT * FROM import_items WHERE batchId = :batchId")
    suspend fun importItems(batchId: String): List<ImportItemEntity>

    @Query("SELECT * FROM import_items ORDER BY batchId ASC, recordId ASC")
    suspend fun allImportItems(): List<ImportItemEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertImportItems(items: List<ImportItemEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertImportItemsIgnore(items: List<ImportItemEntity>)

    // change log
    @Query("SELECT * FROM change_events ORDER BY createdAt ASC, eventId ASC")
    suspend fun allEvents(): List<ChangeEventEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEvent(event: ChangeEventEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEventsIgnore(items: List<ChangeEventEntity>)
}
