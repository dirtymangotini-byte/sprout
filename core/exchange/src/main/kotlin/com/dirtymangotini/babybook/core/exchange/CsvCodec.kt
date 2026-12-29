package com.dirtymangotini.babybook.core.exchange

import com.dirtymangotini.babybook.core.data.BackupPayload
import com.dirtymangotini.babybook.core.model.LogType
import com.dirtymangotini.babybook.core.model.Units
import java.time.Instant

object CsvCodec {
    fun escape(value: String): String {
        val safe = if (value.isNotEmpty() && value[0] in charArrayOf('=', '+', '-', '@', '\t', '\r')) "'$value" else value
        return if (safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"" + safe.replace("\"", "\"\"") + "\""
        } else {
            safe
        }
    }

    fun row(values: List<String>): String = values.joinToString(",") { escape(it) }

    /**
     * Rfc 4180 style parser. Handles quoted fields, commas and newlines in quotes, a
     * utf-8 bom, crlf and lf. Returns rows with the same cell count as the header where
     * possible, padding short rows with empty text.
     */
    fun parse(text: String): List<List<String>> {
        val source = text.removePrefix("\uFEFF")
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var index = 0
        while (index < source.length) {
            val c = source[index]
            if (inQuotes) {
                if (c == '"') {
                    if (index + 1 < source.length && source[index + 1] == '"') {
                        cell.append('"')
                        index++
                    } else {
                        inQuotes = false
                    }
                } else {
                    cell.append(c)
                }
            } else {
                when (c) {
                    '"' -> if (cell.isEmpty()) inQuotes = true else cell.append(c)
                    ',' -> {
                        row.add(cell.toString())
                        cell.setLength(0)
                    }
                    '\r' -> {
                        if (index + 1 < source.length && source[index + 1] == '\n') index++
                        row.add(cell.toString())
                        cell.setLength(0)
                        rows.add(row)
                        row = mutableListOf()
                    }
                    '\n' -> {
                        row.add(cell.toString())
                        cell.setLength(0)
                        rows.add(row)
                        row = mutableListOf()
                    }
                    else -> cell.append(c)
                }
            }
            index++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) {
            row.add(cell.toString())
            rows.add(row)
        }
        return rows.filter { cells -> cells.any { it.isNotBlank() } }
    }
}

object CsvExport {
    const val HEADER = "record_type,child_id,child_name,occurred_at,time_zone,detail,amount_ml,value_metric,unit_metric,source,note"

    fun build(payload: BackupPayload, childIds: Set<String>): String {
        val children = payload.children.associateBy { it.id }
        val out = StringBuilder()
        out.append(HEADER).append('\n')
        payload.logs
            .filter { it.childId in childIds && it.details.deletedAt == null }
            .sortedBy { it.startedAt }
            .forEach { log ->
                val child = children[log.childId]
                out.append(
                    CsvCodec.row(
                        listOf(
                            logTypeName(log.type),
                            log.childId,
                            childName(child?.firstName.orEmpty(), child?.surname.orEmpty()),
                            Instant.ofEpochMilli(log.startedAt).toString(),
                            log.timeZoneId,
                            log.side.orEmpty(),
                            log.amountMl?.toString().orEmpty(),
                            "",
                            "",
                            log.details.source.name.lowercase(),
                            log.logDetails.ifBlank { log.details.note },
                        ),
                    ),
                ).append('\n')
            }
        payload.measurements
            .filter { it.childId in childIds && it.details.deletedAt == null }
            .sortedBy { it.measuredAt }
            .forEach { item ->
                val child = children[item.childId]
                out.append(
                    CsvCodec.row(
                        listOf(
                            "growth",
                            item.childId,
                            childName(child?.firstName.orEmpty(), child?.surname.orEmpty()),
                            Instant.ofEpochMilli(item.measuredAt).toString(),
                            item.timeZoneId,
                            item.type.name.lowercase(),
                            "",
                            Units.metricText(item.valueMilli),
                            Units.canonicalMetricUnit(item.type),
                            item.details.source.name.lowercase(),
                            item.details.note,
                        ),
                    ),
                ).append('\n')
            }
        payload.notes
            .filter { it.childId in childIds && it.details.deletedAt == null }
            .sortedBy { it.details.createdAt }
            .forEach { note ->
                val child = children[note.childId]
                out.append(
                    CsvCodec.row(
                        listOf(
                            "note",
                            note.childId,
                            childName(child?.firstName.orEmpty(), child?.surname.orEmpty()),
                            Instant.ofEpochMilli(note.details.createdAt).toString(),
                            "",
                            note.type.name.lowercase(),
                            "",
                            "",
                            "",
                            note.details.source.name.lowercase(),
                            note.body,
                        ),
                    ),
                ).append('\n')
            }
        return out.toString()
    }

    private fun childName(first: String, surname: String): String = "$first $surname".trim()

    private fun logTypeName(type: LogType): String = when (type) {
        LogType.BREAST_FEED, LogType.BOTTLE_FEED, LogType.EXPRESSED_FEED, LogType.SOLIDS, LogType.PUMPING -> "feed"
        LogType.NAPPY_WET, LogType.NAPPY_DIRTY, LogType.NAPPY_BOTH -> "nappy"
        LogType.SLEEP -> "sleep"
        LogType.MEDICINE -> "medicine"
        LogType.VITAMIN_D -> "vitamin_d"
        LogType.TEMPERATURE -> "temperature"
    }
}
