package com.dirtymangotini.babybook

import android.content.Context
import com.dirtymangotini.babybook.core.charts.GrowthStat
import com.dirtymangotini.babybook.core.charts.LmsMath
import com.dirtymangotini.babybook.core.charts.LmsRow
import com.dirtymangotini.babybook.core.charts.LmsTable
import com.dirtymangotini.babybook.core.data.ChildEntity
import com.dirtymangotini.babybook.core.data.MeasurementEntity
import com.dirtymangotini.babybook.core.model.AgeRules
import com.dirtymangotini.babybook.core.model.MeasurementType
import com.dirtymangotini.babybook.core.packs.ChartRef
import com.dirtymangotini.babybook.core.packs.RegionPack
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class ChartMeasure(val titleRes: Int, val measures: List<String>) {
    WEIGHT(R.string.chart_measure_weight, listOf("weightForAge")),
    LENGTH_HEIGHT(R.string.chart_measure_length_height, listOf("lengthForAge", "heightForAge")),
    HEAD(R.string.chart_measure_head, listOf("headForAge")),
}

fun chartMeasureFor(type: MeasurementType): ChartMeasure = when (type) {
    MeasurementType.WEIGHT -> ChartMeasure.WEIGHT
    MeasurementType.LENGTH, MeasurementType.HEIGHT -> ChartMeasure.LENGTH_HEIGHT
    MeasurementType.HEAD -> ChartMeasure.HEAD
}

object ChartDataStore {
    @Volatile
    private var cached: Map<String, LmsTable>? = null

    fun load(context: Context): Map<String, LmsTable> {
        cached?.let { return it }
        val text = context.applicationContext.assets.open("charts/lms.json")
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
        return parseTables(text).also { cached = it }
    }

    fun loadFromFile(file: File): Map<String, LmsTable> = parseTables(file.readText(Charsets.UTF_8))

    fun parseTables(text: String): Map<String, LmsTable> {
        val root = Json.parseToJsonElement(text).jsonObject
        val tables = root["tables"]?.jsonObject ?: return emptyMap()
        return tables.mapValues { (_, value) ->
            val obj = value.jsonObject
            val xUnit = obj["x"]?.jsonPrimitive?.content ?: "ageDays"
            val rows = obj["lms"]?.jsonArray.orEmpty().map { row ->
                val cells = row.jsonArray
                LmsRow(
                    x = cells[0].jsonPrimitive.double,
                    l = cells[1].jsonPrimitive.double,
                    m = cells[2].jsonPrimitive.double,
                    s = cells[3].jsonPrimitive.double,
                )
            }
            LmsTable(xUnit = xUnit, rows = rows)
        }
    }
}

object ChartResolver {
    private const val AGE_X = "ageDays"

    fun tableKey(chart: ChartRef): String = "${chart.sourceId}|${chart.measure}|${chart.sex}"

    fun sourceLabelRes(sourceId: String): Int? = when (sourceId) {
        "who-2006" -> R.string.chart_source_who2006
        "who-2007" -> R.string.chart_source_who2007
        "cdc-2000" -> R.string.chart_source_cdc2000
        else -> null
    }

    fun chartsFor(pack: RegionPack, sex: com.dirtymangotini.babybook.core.model.Sex, group: ChartMeasure): List<ChartRef> {
        val sexKey = when (sex) {
            com.dirtymangotini.babybook.core.model.Sex.FEMALE -> "female"
            com.dirtymangotini.babybook.core.model.Sex.MALE -> "male"
            com.dirtymangotini.babybook.core.model.Sex.UNKNOWN -> return emptyList()
        }
        return pack.growth.charts
            .filter { it.xAxis == AGE_X && it.sex == sexKey && it.measure in group.measures }
            .sortedWith(compareBy({ it.minAgeDays ?: 0 }, { it.maxAgeDays ?: 0 }))
    }

    fun availableMeasures(pack: RegionPack, tables: Map<String, LmsTable>, sex: com.dirtymangotini.babybook.core.model.Sex): List<ChartMeasure> =
        ChartMeasure.entries.filter { group -> chartsFor(pack, sex, group).any { tableKey(it) in tables } }

    data class ChartSegment(
        val chart: ChartRef,
        val table: LmsTable,
        val sourceId: String,
        val xMin: Double,
        val xMax: Double,
        val lineFractions: List<Double>,
    )

    data class ChartSwitch(val x: Double, val fromSourceId: String, val toSourceId: String)

    data class PlottedPoint(
        val measurement: MeasurementEntity,
        val x: Double,
        val metricValue: Double,
        val displayValue: Double,
        val segmentIndex: Int,
        val zScore: Double?,
        val centile: Double?,
    )

    data class ChartGeometry(
        val group: ChartMeasure,
        val segments: List<ChartSegment>,
        val points: List<PlottedPoint>,
        val switch: ChartSwitch?,
        val correctedAgeUsed: Boolean,
        val pretermNotPlotted: Boolean,
        val notPlotted: Int,
    ) {
        val xMin: Double get() = segments.minOfOrNull { it.xMin } ?: 0.0
        val xMax: Double get() = segments.maxOfOrNull { it.xMax } ?: 1.0
    }

    fun metricValue(measurement: MeasurementEntity): Double = measurement.valueMilli / 1000.0

    fun displayFactor(group: ChartMeasure, imperial: Boolean): Double = when {
        !imperial -> 1.0
        group == ChartMeasure.WEIGHT -> 1.0 / 0.45359237
        else -> 1.0 / 2.54
    }

    fun segments(pack: RegionPack, tables: Map<String, LmsTable>, sex: com.dirtymangotini.babybook.core.model.Sex, group: ChartMeasure): List<ChartSegment> =
        chartsFor(pack, sex, group).mapNotNull { chart ->
            val table = tables[tableKey(chart)] ?: return@mapNotNull null
            val fractions = chart.lineSet.mapNotNull { it.toDoubleOrNull()?.div(100.0) }
                .filter { it > 0.0 && it < 1.0 }
                .ifEmpty { listOf(0.004, 0.02, 0.09, 0.25, 0.5, 0.75, 0.91, 0.98, 0.996) }
            ChartSegment(
                chart = chart,
                table = table,
                sourceId = chart.sourceId,
                xMin = (chart.minAgeDays?.toDouble() ?: table.minX),
                xMax = (chart.maxAgeDays?.toDouble() ?: table.maxX),
                lineFractions = fractions,
            )
        }

    fun measurementDate(measurement: MeasurementEntity): LocalDate {
        val zone = runCatching { ZoneId.of(measurement.timeZoneId) }.getOrDefault(ZoneId.systemDefault())
        return Instant.ofEpochMilli(measurement.measuredAt).atZone(zone).toLocalDate()
    }

    fun chartAgeDays(child: ChildEntity, onDate: LocalDate, correctionYears: Int): Long? {
        val dob = runCatching { LocalDate.parse(child.dateOfBirth) }.getOrNull() ?: return null
        val due = child.dueDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        return AgeRules.chartAgeDays(dob, due, child.gestationWeeks, onDate, correctionYears)
    }

    fun correctedAgeUsed(child: ChildEntity, today: LocalDate, correctionYears: Int): Boolean {
        if (correctionYears <= 0) return false
        val dob = runCatching { LocalDate.parse(child.dateOfBirth) }.getOrNull() ?: return false
        val due = child.dueDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        if (!AgeRules.isPreterm(dob, due, child.gestationWeeks)) return false
        val dueDate = AgeRules.dueDateFor(dob, due, child.gestationWeeks) ?: return false
        return today.isBefore(dueDate.plusYears(correctionYears.toLong()))
    }

    fun geometry(
        pack: RegionPack,
        tables: Map<String, LmsTable>,
        child: ChildEntity,
        measurements: List<MeasurementEntity>,
        group: ChartMeasure,
        imperial: Boolean,
        today: LocalDate = LocalDate.now(),
    ): ChartGeometry? {
        val segments = segments(pack, tables, child.sex, group)
        if (segments.isEmpty()) return null
        val factor = displayFactor(group, imperial)
        var notPlotted = 0
        val points = measurements
            .filter { chartMeasureFor(it.type) == group }
            .sortedBy { it.measuredAt }
            .mapNotNull { measurement ->
                val date = measurementDate(measurement)
                val ageDays = chartAgeDays(child, date, pack.growth.correctionWindowYears)
                if (ageDays == null) {
                    notPlotted++
                    return@mapNotNull null
                }
                val index = segments.indexOfFirst { ageDays >= it.xMin && ageDays <= it.xMax }
                if (index < 0) {
                    notPlotted++
                    return@mapNotNull null
                }
                val segment = segments[index]
                val metric = metricValue(measurement)
                val z = segment.table.zScore(metric, ageDays.toDouble())
                PlottedPoint(
                    measurement = measurement,
                    x = ageDays.toDouble(),
                    metricValue = metric,
                    displayValue = metric * factor,
                    segmentIndex = index,
                    zScore = z,
                    centile = z?.let { LmsMath.centile(it) },
                )
            }
        val switch = segments.zipWithNext()
            .firstOrNull { (first, second) -> first.sourceId != second.sourceId }
            ?.let { (_, second) -> ChartSwitch(second.xMin, segments[(segments.indexOf(second) - 1)].sourceId, second.sourceId) }
        val dob = runCatching { LocalDate.parse(child.dateOfBirth) }.getOrNull()
        val due = child.dueDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val pretermNotPlotted = dob != null && AgeRules.isPreterm(dob, due, child.gestationWeeks) &&
            measurements.any { chartMeasureFor(it.type) == group && chartAgeDays(child, measurementDate(it), pack.growth.correctionWindowYears) == null }
        return ChartGeometry(
            group = group,
            segments = segments,
            points = points,
            switch = switch,
            correctedAgeUsed = correctedAgeUsed(child, today, pack.growth.correctionWindowYears),
            pretermNotPlotted = pretermNotPlotted,
            notPlotted = notPlotted,
        )
    }

    fun joinAcross(segments: List<ChartSegment>, first: PlottedPoint, second: PlottedPoint): Boolean {
        if (first.segmentIndex == second.segmentIndex) return true
        val a = segments.getOrNull(first.segmentIndex)?.sourceId ?: return false
        val b = segments.getOrNull(second.segmentIndex)?.sourceId ?: return false
        // WHO 2006 and WHO 2007 are the same standard family. WHO and CDC are not joined.
        return a.startsWith("who-") && b.startsWith("who-")
    }

    fun growthStat(
        pack: RegionPack,
        tables: Map<String, LmsTable>,
        child: ChildEntity,
        measurement: MeasurementEntity,
    ): GrowthStat? {
        val group = chartMeasureFor(measurement.type)
        val segments = segments(pack, tables, child.sex, group)
        if (segments.isEmpty()) return null
        val date = measurementDate(measurement)
        val ageDays = chartAgeDays(child, date, pack.growth.correctionWindowYears) ?: return null
        val segment = segments.firstOrNull { ageDays >= it.xMin && ageDays <= it.xMax } ?: return null
        val z = segment.table.zScore(metricValue(measurement), ageDays.toDouble()) ?: return null
        return GrowthStat(zScore = z, centile = LmsMath.centile(z))
    }

    fun curveValues(segment: ChartSegment, fraction: Double, samples: Int = 96): List<Pair<Double, Double>> {
        if (samples < 2) return emptyList()
        val result = ArrayList<Pair<Double, Double>>(samples + 1)
        for (i in 0..samples) {
            val x = segment.xMin + (segment.xMax - segment.xMin) * i / samples
            val value = segment.table.valueForCentile(x, fraction) ?: continue
            result += x to value
        }
        return result
    }
}

fun centileLineLabelRes(fraction: Double): Int {
    val pct = fraction * 100.0
    return when {
        kotlin.math.abs(pct - 0.4) < 0.05 -> R.string.chart_line_0_4
        kotlin.math.abs(pct - 2.0) < 0.05 -> R.string.chart_line_2
        kotlin.math.abs(pct - 9.0) < 0.05 -> R.string.chart_line_9
        kotlin.math.abs(pct - 25.0) < 0.05 -> R.string.chart_line_25
        kotlin.math.abs(pct - 50.0) < 0.05 -> R.string.chart_line_50
        kotlin.math.abs(pct - 75.0) < 0.05 -> R.string.chart_line_75
        kotlin.math.abs(pct - 91.0) < 0.05 -> R.string.chart_line_91
        kotlin.math.abs(pct - 98.0) < 0.05 -> R.string.chart_line_98
        kotlin.math.abs(pct - 99.6) < 0.05 -> R.string.chart_line_99_6
        else -> R.string.chart_line_50
    }
}
