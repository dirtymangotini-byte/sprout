package com.dirtymangotini.babybook.core.packs

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.net.URI
import java.time.LocalDate
import java.time.format.DateTimeParseException

object PackCodec {
    private val json = Json {
        ignoreUnknownKeys = false
        isLenient = false
    }

    fun decode(text: String): RegionPack = try {
        json.decodeFromString(RegionPack.serializer(), text)
    } catch (error: SerializationException) {
        throw PackValidationException(listOf("invalid pack json: ${error.message}"))
    } catch (error: IllegalArgumentException) {
        throw PackValidationException(listOf("invalid pack json: ${error.message}"))
    }
}

object PackValidator {
    private val REQUIRED_LANGS = listOf("en", "en-US", "es", "fr", "de", "pl", "ur", "ar")
    private val idPattern = Regex("[a-z0-9]+(?:-[a-z0-9]+)*")
    private val datePattern = Regex("\\d{4}-\\d{2}-\\d{2}")
    private val allowedChartPrefixes = listOf("who2006", "who2007", "cdc2000")
    private val bannedChartFragments = listOf("uk-who", "uk_who", "ukwho", "uk1990", "uk-1990")
    private val allowedMeasures = setOf(
        "weightForAge", "lengthForAge", "heightForAge", "headForAge", "bmiForAge",
        "weightForLength", "weightForHeight",
    )
    private val allowedXAxis = setOf("ageDays", "lengthCm", "heightCm")
    private val allowedSex = setOf("male", "female")
    private val allowedPageSize = setOf("a4", "letter")
    private val allowedUnits = setOf("metric", "imperial")
    private val allowedConsistency = setOf(
        "runny", "soft", "formed", "hardPellets", "watery", "mucusParentReport", "bloodParentReport",
    )

    fun validate(pack: RegionPack): List<String> {
        val errors = mutableListOf<String>()
        if (pack.schemaVersion != 1) errors += "unsupported schemaVersion ${pack.schemaVersion}"
        if (!idPattern.matches(pack.id)) errors += "pack id must use lower-case letters, digits and hyphens"
        if (pack.name.englishOrEmpty().isBlank()) errors += "pack name needs an english value"
        if (pack.version.isBlank()) errors += "pack version is missing"
        checkDate(pack.effectiveFrom, "effectiveFrom", errors)
        if (pack.labels.nappy.englishOrEmpty().isBlank()) errors += "label nappy is missing"
        if (pack.labels.centile.englishOrEmpty().isBlank()) errors += "label centile is missing"
        if (pack.labels.healthProfessional.englishOrEmpty().isBlank()) errors += "label health professional is missing"
        if (pack.labels.recordBook.englishOrEmpty().isBlank()) errors += "label record book is missing"
        if (pack.units.defaultSystem !in allowedUnits) errors += "units.defaultSystem must be metric or imperial"

        val sources = pack.sources.associateBy { it.id }
        if (pack.sources.isEmpty()) errors += "pack needs at least one source"
        checkDuplicates(pack.sources.map { it.id }, "source", errors)
        pack.sources.forEach { source ->
            if (source.id.isBlank()) errors += "source id is missing"
            if (source.title.isBlank()) errors += "source ${source.id} needs a title"
            if (source.publisher.isBlank()) errors += "source ${source.id} needs a publisher"
            checkUrl(source.url, "source ${source.id}", errors)
            checkDate(source.sourceDate, "source ${source.id} sourceDate", errors)
            checkDate(source.reviewDate, "source ${source.id} reviewDate", errors)
        }

        val sourceRef = { id: String -> sources[id] }
        fun checkSourceIds(ids: List<String>, owner: String) {
            if (ids.isEmpty()) errors += "$owner has no source"
            ids.forEach { if (sourceRef(it) == null) errors += "$owner refers to missing source $it" }
        }

        fun checkSchedule(list: List<ScheduleItem>, owner: String) {
            checkDuplicates(list.map { it.id }, owner, errors)
            list.forEach { item ->
                val label = "$owner/${item.id}"
                if (item.title.englishOrEmpty().isBlank()) errors += "$label needs a title"
                checkAgeRange(item.ageRange, label, errors)
                checkSourceIds(item.sourceIds, label)
                checkDate(item.reviewDate, "$label reviewDate", errors)
                item.cohortRule?.let { rule ->
                    rule.bornOnOrAfter?.let { checkDate(it, "$label cohortRule.bornOnOrAfter", errors) }
                    rule.bornBefore?.let { checkDate(it, "$label cohortRule.bornBefore", errors) }
                    if (rule.minDose != null && rule.minDose < 1) errors += "$label cohortRule.minDose must be positive"
                }
            }
        }
        checkSchedule(pack.reviews, "reviews")
        checkSchedule(pack.immunisations, "immunisations")
        checkSchedule(pack.screening, "screening")
        checkSchedule(pack.vitaminD, "vitaminD")

        if (pack.reviewCorrectionRules.any { it.years !in 0..2 || it.maxGestationWeeks !in 22..43 }) {
            errors += "reviewCorrectionRules need gestation 22 to 43 weeks and years 0 to 2"
        }
        checkDuplicates(pack.reviewCorrectionRules.map { "${it.maxGestationWeeks}" }, "reviewCorrectionRule", errors)

        checkDuplicates(pack.milestones.map { it.id }, "milestone group", errors)
        pack.milestones.forEach { group ->
            val label = "milestones/${group.id}"
            if (group.title.englishOrEmpty().isBlank()) errors += "$label needs a title"
            checkAgeRange(group.ageRange, label, errors)
            checkSourceIds(group.sourceIds, label)
            checkDate(group.reviewDate, "$label reviewDate", errors)
            if (group.items.isEmpty()) errors += "$label has no items"
            checkDuplicates(group.items.map { it.id }, "$label item", errors)
            group.items.forEach { item ->
                if (item.label.englishOrEmpty().isBlank()) errors += "$label/${item.id} needs a label"
                if (item.sourceIds.isNotEmpty()) checkSourceIds(item.sourceIds, "$label/${item.id}")
            }
        }

        checkDuplicates(pack.guides.map { it.id }, "guide", errors)
        pack.guides.forEach { guide ->
            val label = "guides/${guide.id}"
            if (guide.title.englishOrEmpty().isBlank()) errors += "$label needs a title"
            if (guide.body.englishOrEmpty().isBlank()) errors += "$label needs a body"
            checkSourceIds(guide.sourceIds, label)
            checkDate(guide.reviewDate, "$label reviewDate", errors)
        }

        checkSignposts(pack.signposts, "signpost", errors)
        checkSignposts(pack.growth.links, "growth link", errors)
        checkDuplicates(pack.growth.links.map { it.id }, "growth link", errors)

        checkGrowth(pack, sources, errors)

        if (pack.milestones.any { it.disclaimer.englishOrEmpty().isNotBlank() }.not() && pack.milestones.isNotEmpty()) {
            errors += "milestones need a disclaimer"
        }

        checkPoo(pack, sources, errors)

        if (pack.emergency.number.isBlank()) errors += "emergency number is missing"
        if (pack.emergency.wording.englishOrEmpty().isBlank()) errors += "emergency wording is missing"
        checkUrl(pack.emergency.link, "emergency link", errors)

        if (pack.export.pageSize !in allowedPageSize) errors += "export.pageSize must be a4 or letter"
        if (pack.export.title.englishOrEmpty().isBlank()) errors += "export title is missing"
        if (pack.export.disclaimer.englishOrEmpty().isBlank()) errors += "export disclaimer is missing"

        // Every non-empty localized text must have all 8 languages.
        val seenTexts = mutableSetOf<Int>()
        fun checkLocalized(o: Any?) {
            if (o is Map<*, *>) {
                val keys = o.keys
                val values = o.values
                if (keys.isNotEmpty() && keys.all { it is String } && values.all { it is String } &&
                    keys.all { it in REQUIRED_LANGS }) {
                    val text = o as Map<String, String>
                    if (text.isNotEmpty()) {
                        val id = text.hashCode()
                        if (id !in seenTexts) {
                            seenTexts += id
                            REQUIRED_LANGS.forEach { lang ->
                                if (text[lang].isNullOrBlank()) {
                                    errors += "localized text is missing translation for $lang: ${text["en"] ?: text.values.firstOrNull().orEmpty()}"
                                }
                            }
                        }
                    }
                }
                o.values.forEach { checkLocalized(it) }
            } else if (o is List<*>) {
                o.forEach { checkLocalized(it) }
            }
        }
        checkLocalized(pack)
        return errors.distinct()
    }

    fun validateOrThrow(pack: RegionPack) {
        val errors = validate(pack)
        if (errors.isNotEmpty()) throw PackValidationException(errors)
    }

    private fun normalizedSourceId(id: String): String = id.lowercase().replace("-", "").replace("_", "")

    private fun checkGrowth(pack: RegionPack, sources: Map<String, PackSource>, errors: MutableList<String>) {
        val growth = pack.growth
        if (growth.charts.isEmpty()) {
            errors += "growth needs at least one chart"
        }
        if (growth.correctionWindowYears !in 0..2) errors += "growth.correctionWindowYears must be 0 to 2"
        checkDuplicates(growth.charts.map { it.id }, "chart", errors)
        if (growth.charts.isNotEmpty()) {
            if (growth.notice.englishOrEmpty().isBlank()) errors += "growth notice is missing"
            if (growth.banner.englishOrEmpty().isBlank()) errors += "growth banner is missing"
        }
        growth.charts.forEach { chart ->
            val label = "chart/${chart.id}"
            val lowerId = chart.id.lowercase()
            if (bannedChartFragments.any { lowerId.contains(it) }) {
                errors += "$label is a licensed uk chart and must not ship in this pack"
            }
            if (allowedChartPrefixes.none { lowerId.startsWith(it) }) {
                errors += "$label has an unknown measure"
            }
            if (chart.measure !in allowedMeasures) errors += "$label has an unknown measure"
            if (chart.xAxis !in allowedXAxis) errors += "$label has an unknown x axis"
            if (chart.sex !in allowedSex) errors += "$label needs a sex-specific chart"
            if (chart.sourceId.isBlank() || sources[chart.sourceId] == null) errors += "$label has a missing source"
            val source = sources[chart.sourceId]
            if (source != null && allowedChartPrefixes.none { normalizedSourceId(source.id).startsWith(it) }) {
                errors += "$label source ${source.id} is not a free who or cdc source"
            }
            if (chart.xAxis == "ageDays") {
                val min = chart.minAgeDays
                val max = chart.maxAgeDays
                if (min == null || max == null) {
                    errors += "$label needs a complete age range"
                } else if (min < 0 || max <= min) {
                    errors += "$label has an invalid age range"
                }
            } else {
                val min = chart.minX
                val max = chart.maxX
                if (min == null || max == null || min <= 0.0 || max <= min) errors += "$label needs a complete size range"
            }
            if (chart.lineSet.isEmpty()) errors += "$label has no line set"
            if (chart.lineSet.any { it.toDoubleOrNull() == null || it.toDouble() <= 0.0 || it.toDouble() >= 100.0 }) {
                errors += "$label has an invalid centile line"
            }
        }
    }

    private fun checkPoo(pack: RegionPack, sources: Map<String, PackSource>, errors: MutableList<String>) {
        val poo = pack.poo
        val hasContent = poo.colourWords.isNotEmpty() || poo.signpostColours.isNotEmpty() ||
            poo.consistencyOptions.isNotEmpty() || poo.disclaimer.isNotEmpty() || poo.signpost.isNotEmpty()
        if (!hasContent) return
        val allowedColours = setOf("brown", "green", "yellow", "black", "red", "paleOrWhite", "notSure")
        if (poo.colourWords.isEmpty()) errors += "poo.colourWords is empty"
        poo.colourWords.forEach { if (it !in allowedColours) errors += "poo colour word $it is not supported" }
        poo.signpostColours.forEach {
            if (it !in setOf("black", "red", "paleOrWhite")) errors += "poo signpost colour $it is not supported"
        }
        poo.consistencyOptions.forEach { if (it !in allowedConsistency) errors += "poo consistency $it is not supported" }
        if (poo.consistencyOptions.isEmpty()) errors += "poo consistency options is empty"
        if (poo.disclaimer.englishOrEmpty().isBlank()) errors += "poo disclaimer is missing"
        if (poo.signpost.englishOrEmpty().isBlank()) errors += "poo signpost is missing"
        if (poo.reviewDate == null) errors += "poo reviewDate is missing" else checkDate(poo.reviewDate, "poo reviewDate", errors)
        if (poo.sourceIds.isEmpty()) errors += "poo has no source"
        poo.sourceIds.forEach { if (sources[it] == null) errors += "poo refers to missing source $it" }
    }

    private fun checkSignposts(list: List<Signpost>, owner: String, errors: MutableList<String>) {
        checkDuplicates(list.map { it.id }, owner, errors)
        list.forEach { link ->
            val label = "$owner/${link.id}"
            if (link.title.englishOrEmpty().isBlank()) errors += "$label needs a title"
            checkUrl(link.url, label, errors)
            checkDate(link.reviewDate, "$label reviewDate", errors)
        }
    }

    private fun checkAgeRange(range: AgeRange?, owner: String, errors: MutableList<String>) {
        if (range == null) {
            errors += "$owner has no age range"
            return
        }
        val min = range.minDays
        val max = range.maxDays
        if (min == null && max == null) {
            errors += "$owner has no age range"
            return
        }
        if (min != null && min < 0) errors += "$owner has a negative age range"
        if (max != null && max < 0) errors += "$owner has a negative age range"
        if (min != null && max != null && max < min) errors += "$owner has a reversed age range"
    }

    private fun checkDuplicates(ids: List<String>, owner: String, errors: MutableList<String>) {
        ids.groupingBy { it }.eachCount().filter { it.value > 1 }.keys.forEach {
            errors += "duplicate $owner id $it"
        }
    }

    private fun checkDate(value: String, owner: String, errors: MutableList<String>) {
        if (!datePattern.matches(value)) {
            errors += "$owner must be an iso date"
            return
        }
        try {
            LocalDate.parse(value)
        } catch (_: DateTimeParseException) {
            errors += "$owner has no valid date"
        }
    }

    private fun checkUrl(value: String, owner: String, errors: MutableList<String>) {
        if (!value.startsWith("https://")) {
            errors += "$owner must be an https link"
            return
        }
        try {
            val uri = URI(value)
            if (uri.host.isNullOrBlank()) errors += "$owner is not a full link"
        } catch (_: Exception) {
            errors += "$owner is not a valid link"
        }
    }
}
