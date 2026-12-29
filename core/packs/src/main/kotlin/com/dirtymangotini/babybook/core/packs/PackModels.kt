package com.dirtymangotini.babybook.core.packs

import kotlinx.serialization.Serializable

typealias LocalizedText = Map<String, String>

fun LocalizedText.resolve(tag: String): String {
    val normalized = tag.replace('_', '-')
    val language = normalized.substringBefore('-')
    return this[normalized]?.takeIf { it.isNotBlank() }
        ?: this[language]?.takeIf { it.isNotBlank() }
        ?: this["en"]?.takeIf { it.isNotBlank() }
        ?: values.firstOrNull { it.isNotBlank() }.orEmpty()
}

fun LocalizedText.englishOrEmpty(): String = this["en"].orEmpty()

@Serializable
data class RegionPack(
    val schemaVersion: Int = 1,
    val id: String,
    val name: LocalizedText,
    val version: String,
    val effectiveFrom: String,
    val labels: PackLabels,
    val units: PackUnits = PackUnits(),
    val sources: List<PackSource> = emptyList(),
    val reviews: List<ScheduleItem> = emptyList(),
    val reviewCorrectionRules: List<ReviewCorrectionRule> = emptyList(),
    val immunisations: List<ScheduleItem> = emptyList(),
    val screening: List<ScheduleItem> = emptyList(),
    val milestones: List<MilestoneGroup> = emptyList(),
    val vitaminD: List<ScheduleItem> = emptyList(),
    val guides: List<GuideItem> = emptyList(),
    val signposts: List<Signpost> = emptyList(),
    val growth: GrowthInfo = GrowthInfo(),
    val poo: PooInfo = PooInfo(),
    val emergency: EmergencyInfo,
    val export: ExportInfo,
)

@Serializable
data class PackLabels(
    val nappy: LocalizedText,
    val centile: LocalizedText,
    val healthProfessional: LocalizedText,
    val recordBook: LocalizedText,
)

@Serializable
data class PackUnits(val defaultSystem: String = "metric")

@Serializable
data class PackSource(
    val id: String,
    val title: String,
    val publisher: String,
    val url: String,
    val sourceDate: String,
    val reviewDate: String,
)

@Serializable
data class AgeRange(
    val minDays: Int? = null,
    val maxDays: Int? = null,
    val label: LocalizedText = emptyMap(),
)

@Serializable
data class CohortRule(
    val bornOnOrAfter: String? = null,
    val bornBefore: String? = null,
    val minDose: Int? = null,
    val description: String? = null,
)

@Serializable
data class ScheduleItem(
    val id: String,
    val title: LocalizedText,
    val ageRange: AgeRange? = null,
    val details: LocalizedText = emptyMap(),
    val questions: List<LocalizedText> = emptyList(),
    val cohortRule: CohortRule? = null,
    val sourceIds: List<String> = emptyList(),
    val reviewDate: String = "",
)

@Serializable
data class MilestoneItem(
    val id: String,
    val label: LocalizedText,
    val sourceIds: List<String> = emptyList(),
)

@Serializable
data class MilestoneGroup(
    val id: String,
    val title: LocalizedText,
    val ageRange: AgeRange? = null,
    val items: List<MilestoneItem> = emptyList(),
    val disclaimer: LocalizedText = emptyMap(),
    val sourceIds: List<String> = emptyList(),
    val reviewDate: String = "",
)

@Serializable
data class GuideItem(
    val id: String,
    val title: LocalizedText,
    val body: LocalizedText,
    val sourceIds: List<String> = emptyList(),
    val reviewDate: String = "",
)

@Serializable
data class Signpost(
    val id: String,
    val title: LocalizedText,
    val url: String,
    val description: LocalizedText = emptyMap(),
    val reviewDate: String = "",
)

@Serializable
data class GrowthInfo(
    val charts: List<ChartRef> = emptyList(),
    val notice: LocalizedText = emptyMap(),
    val banner: LocalizedText = emptyMap(),
    val links: List<Signpost> = emptyList(),
    val correctionWindowYears: Int = 2,
)

@Serializable
data class ChartRef(
    val id: String,
    val measure: String,
    val xAxis: String,
    val sex: String,
    val minAgeDays: Int? = null,
    val maxAgeDays: Int? = null,
    val minX: Double? = null,
    val maxX: Double? = null,
    val sourceId: String = "",
    val lineSet: List<String> = emptyList(),
    val label: LocalizedText = emptyMap(),
    val startsAt50WeeksPma: Boolean = true,
)

@Serializable
data class PooInfo(
    val colourWords: List<String> = emptyList(),
    val signpostColours: List<String> = emptyList(),
    val consistencyOptions: List<String> = emptyList(),
    val disclaimer: LocalizedText = emptyMap(),
    val signpost: LocalizedText = emptyMap(),
    val reviewDate: String? = null,
    val sourceIds: List<String> = emptyList(),
)

@Serializable
data class EmergencyInfo(
    val number: String,
    val wording: LocalizedText,
    val link: String,
)

@Serializable
data class ExportInfo(
    val pageSize: String,
    val title: LocalizedText,
    val disclaimer: LocalizedText,
)

@Serializable
data class ReviewCorrectionRule(
    val maxGestationWeeks: Int,
    val years: Int,
)

data class NextReview(
    val item: ScheduleItem,
    val windowStart: java.time.LocalDate,
    val windowEnd: java.time.LocalDate?,
    val usesCorrectedAge: Boolean,
)

class PackValidationException(val errors: List<String>) :
    IllegalArgumentException(errors.joinToString(separator = "; "))
