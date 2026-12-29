package com.dirtymangotini.babybook

import com.dirtymangotini.babybook.core.charts.LmsTable
import com.dirtymangotini.babybook.core.data.ChildEntity
import com.dirtymangotini.babybook.core.data.MeasurementEntity
import com.dirtymangotini.babybook.core.data.RecordDetails
import com.dirtymangotini.babybook.core.model.MeasurementType
import com.dirtymangotini.babybook.core.model.Sex
import com.dirtymangotini.babybook.core.packs.PackCodec
import com.dirtymangotini.babybook.core.packs.RegionPack
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

object TestFixtures {
    fun assetsDir(): File {
        val candidates = listOf(
            File("src/main/assets"),
            File("app/src/main/assets"),
        )
        return candidates.firstOrNull { it.isDirectory } ?: error("assets directory not found")
    }

    fun pack(id: String): RegionPack =
        PackCodec.decode(File(assetsDir(), "packs/$id/pack.json").readText(Charsets.UTF_8))

    fun tables(): Map<String, LmsTable> =
        ChartDataStore.loadFromFile(File(assetsDir(), "charts/lms.json"))

    fun child(
        sex: Sex = Sex.FEMALE,
        dob: String = "2025-01-01",
        dueDate: String? = null,
        gestationWeeks: Int? = null,
        regionId: String = "uk-eng",
    ): ChildEntity = ChildEntity(
        id = "child-1",
        childId = "child-1",
        details = RecordDetails(createdAt = 1L, updatedAt = 1L),
        firstName = "Ada",
        surname = "Test",
        sex = sex,
        dateOfBirth = dob,
        dueDate = dueDate,
        gestationWeeks = gestationWeeks,
        regionId = regionId,
    )

    fun measurement(
        id: String,
        type: MeasurementType,
        date: LocalDate,
        valueMilli: Long,
        timeZone: ZoneId = ZoneId.systemDefault(),
    ): MeasurementEntity = MeasurementEntity(
        id = id,
        childId = "child-1",
        details = RecordDetails(createdAt = 1L, updatedAt = 1L),
        sessionId = "s-$id",
        type = type,
        valueMilli = valueMilli,
        inputValue = (valueMilli / 1000.0).toString(),
        inputUnit = if (type == MeasurementType.WEIGHT) "kg" else "cm",
        measuredAt = date.atStartOfDay(timeZone).toInstant().toEpochMilli(),
        timeZoneId = timeZone.id,
    )
}
