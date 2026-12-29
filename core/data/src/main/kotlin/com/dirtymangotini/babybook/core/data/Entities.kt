package com.dirtymangotini.babybook.core.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.dirtymangotini.babybook.core.model.LogType
import com.dirtymangotini.babybook.core.model.MeasurementType
import com.dirtymangotini.babybook.core.model.NoteType
import com.dirtymangotini.babybook.core.model.RecordKind
import com.dirtymangotini.babybook.core.model.RecordSource
import com.dirtymangotini.babybook.core.model.Sex
import kotlinx.serialization.Serializable

@Serializable
data class RecordDetails(
    val createdAt: Long = 0L,
    val createdBy: String? = null,
    val updatedAt: Long = 0L,
    val source: RecordSource = RecordSource.PARENT,
    val regionAtEntry: String? = null,
    val packVersion: String? = null,
    val note: String = "",
    val deletedAt: Long? = null,
    val importBatchId: String? = null,
    val importApp: String? = null,
    val importOriginal: String? = null,
)

@Serializable
@Entity(tableName = "children", indices = [Index("childId"), Index("deletedAt")])
data class ChildEntity(
    @PrimaryKey val id: String,
    val childId: String,
    @Embedded val details: RecordDetails = RecordDetails(),
    val firstName: String,
    val surname: String = "",
    val sex: Sex = Sex.UNKNOWN,
    val dateOfBirth: String,
    val dueDate: String? = null,
    val gestationWeeks: Int? = null,
    val regionId: String? = null,
    val trackTo18: Boolean = false,
    val photoPath: String? = null,
)

@Serializable
@Entity(tableName = "carers", indices = [Index("deletedAt")])
data class CarerEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val role: String = "parent",
    val contact: String = "",
    val active: Boolean = true,
    val isPrimary: Boolean = false,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null,
)

@Serializable
@Entity(tableName = "child_carers", primaryKeys = ["childId", "carerId"])
data class ChildCarerEntity(
    val childId: String,
    val carerId: String,
    val createdAt: Long = 0L,
)

@Serializable
@Entity(tableName = "child_region_history", indices = [Index("childId")])
data class ChildRegionHistoryEntity(
    @PrimaryKey val id: String,
    val childId: String,
    val regionId: String,
    val packVersion: String,
    val effectiveFrom: String,
    val changedAt: Long,
)

@Serializable
@Entity(tableName = "births", indices = [Index("childId")])
data class BirthEntity(
    @PrimaryKey val id: String,
    val childId: String,
    @Embedded val details: RecordDetails = RecordDetails(),
    val birthPlace: String = "",
    val gestationWeeksAtBirth: Int? = null,
    val deliveryType: String = "",
    val firstFeed: String = "",
    val feedingAtDischarge: String = "",
    val dischargeDate: String? = null,
    val newbornExamNotes: String = "",
    val pulseOximetry: String = "",
    val vitaminK: String = "",
)

@Serializable
@Entity(tableName = "logs", indices = [Index("childId"), Index("startedAt"), Index("deletedAt")])
data class LogEntity(
    @PrimaryKey val id: String,
    val childId: String,
    @Embedded val details: RecordDetails = RecordDetails(),
    val type: LogType,
    val startedAt: Long,
    val endedAt: Long? = null,
    val timeZoneId: String,
    val amountMl: Int? = null,
    val side: String? = null,
    val logDetails: String = "",
    val nappyColour: String? = null,
    val nappyConsistency: String? = null,
)

@Serializable
@Entity(tableName = "measurements", indices = [Index("childId"), Index("type"), Index("measuredAt"), Index("deletedAt")])
data class MeasurementEntity(
    @PrimaryKey val id: String,
    val childId: String,
    @Embedded val details: RecordDetails = RecordDetails(),
    val sessionId: String,
    val type: MeasurementType,
    /** thousandths of the metric display unit. see Units in core:model. */
    val valueMilli: Long,
    val inputValue: String,
    val inputUnit: String,
    val measuredAt: Long,
    val timeZoneId: String,
    val measuredBy: String = "",
)

@Serializable
@Entity(tableName = "notes", indices = [Index("childId"), Index("deletedAt")])
data class NoteEntity(
    @PrimaryKey val id: String,
    val childId: String,
    @Embedded val details: RecordDetails = RecordDetails(),
    val type: NoteType,
    val body: String,
    val includeInExport: Boolean = true,
    val pinned: Boolean = false,
)

@Serializable
@Entity(tableName = "allergies", indices = [Index("childId"), Index("deletedAt")])
data class AllergyEntity(
    @PrimaryKey val id: String,
    val childId: String,
    @Embedded val details: RecordDetails = RecordDetails(),
    val allergen: String,
    val allergyType: String = "",
    val reaction: String = "",
    val severity: String = "",
    val onsetDate: String? = null,
    val confirmedByParent: Boolean = false,
    val actionPlan: String = "",
)

@Serializable
@Entity(tableName = "health_records", indices = [Index("childId"), Index("kind"), Index("deletedAt")])
data class HealthRecordEntity(
    @PrimaryKey val id: String,
    val childId: String,
    @Embedded val details: RecordDetails = RecordDetails(),
    val kind: RecordKind,
    val itemId: String,
    val itemTitle: String,
    /** given, done, attended or reached. */
    val done: Boolean = false,
    val occurredDate: String? = null,
    val reason: String = "",
    val notes: String = "",
)

@Serializable
@Entity(tableName = "attachments", indices = [Index("childId"), Index("linkedRecordId"), Index("deletedAt")])
data class AttachmentEntity(
    @PrimaryKey val id: String,
    val childId: String,
    @Embedded val details: RecordDetails = RecordDetails(),
    val fileRef: String,
    val mime: String,
    val sizeBytes: Long,
    val sha256: String,
    val label: String = "",
    val linkedRecordId: String? = null,
    val includeInExport: Boolean = false,
    val isPooPhoto: Boolean = false,
)

@Serializable
@Entity(tableName = "import_batches")
data class ImportBatchEntity(
    @PrimaryKey val id: String,
    val appName: String,
    val fileName: String,
    val importedAt: Long,
    val recordCount: Int,
    val target: String,
)

@Serializable
@Entity(tableName = "import_items", primaryKeys = ["batchId", "recordId"], indices = [Index("batchId")])
data class ImportItemEntity(
    val batchId: String,
    val recordId: String,
    val recordType: String,
)

@Serializable
@Entity(tableName = "change_events", indices = [Index("childId"), Index("recordId")])
data class ChangeEventEntity(
    @PrimaryKey val eventId: String,
    val childId: String,
    val recordId: String,
    val recordType: String,
    val eventType: String,
    val payloadJson: String,
    val createdAt: Long,
    val deviceId: String,
    val carerId: String? = null,
    val parentEventId: String? = null,
)

@Serializable
data class BackupPayload(
    val formatVersion: Int = 2,
    val exportedAt: Long,
    val children: List<ChildEntity> = emptyList(),
    val carers: List<CarerEntity> = emptyList(),
    val childCarers: List<ChildCarerEntity> = emptyList(),
    val regionHistory: List<ChildRegionHistoryEntity> = emptyList(),
    val births: List<BirthEntity> = emptyList(),
    val logs: List<LogEntity> = emptyList(),
    val measurements: List<MeasurementEntity> = emptyList(),
    val notes: List<NoteEntity> = emptyList(),
    val allergies: List<AllergyEntity> = emptyList(),
    val healthRecords: List<HealthRecordEntity> = emptyList(),
    val attachments: List<AttachmentEntity> = emptyList(),
    val importBatches: List<ImportBatchEntity> = emptyList(),
    val importItems: List<ImportItemEntity> = emptyList(),
    val events: List<ChangeEventEntity> = emptyList(),
) {
    val recordCount: Int
        get() = births.size + logs.size + measurements.size + notes.size + allergies.size + healthRecords.size + attachments.size
}

enum class BackupImportMode { MERGE, KEEP_BOTH }

data class BackupImportSummary(
    val addedChildren: Int,
    val copiedChildren: Int,
    val records: Int,
)
