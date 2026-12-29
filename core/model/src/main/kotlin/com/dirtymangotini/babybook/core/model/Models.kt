package com.dirtymangotini.babybook.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class Sex { FEMALE, MALE, UNKNOWN }

@Serializable
enum class RecordSource { PARENT, CLINICIAN, OTHER, IMPORTED }

@Serializable
enum class LogType {
    BREAST_FEED,
    BOTTLE_FEED,
    EXPRESSED_FEED,
    SOLIDS,
    NAPPY_WET,
    NAPPY_DIRTY,
    NAPPY_BOTH,
    SLEEP,
    PUMPING,
    MEDICINE,
    VITAMIN_D,
    TEMPERATURE,
}

@Serializable
enum class MeasurementType {
    WEIGHT,
    LENGTH,
    HEIGHT,
    HEAD,
}

@Serializable
enum class NoteType { HEALTH_VISITOR, GP, PEDIATRICIAN, GENERAL }

@Serializable
enum class RecordKind { IMMUNISATION, SCREENING, REVIEW, MILESTONE }

object RecordTypes {
    const val CHILD = "child"
    const val CARER = "carer"
    const val CHILD_CARER = "child_carer"
    const val REGION_HISTORY = "region_history"
    const val BIRTH = "birth"
    const val LOG = "log"
    const val MEASUREMENT = "measurement"
    const val NOTE = "note"
    const val ALLERGY = "allergy"
    const val HEALTH_RECORD = "health_record"
    const val IMPORT_BATCH = "import_batch"
}

object EventTypes {
    const val CREATED = "created"
    const val UPDATED = "updated"
    const val DELETED = "deleted"
    const val IMPORTED = "imported"
}
