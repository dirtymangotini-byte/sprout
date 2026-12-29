package com.dirtymangotini.babybook.core.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.dirtymangotini.babybook.core.model.LogType
import com.dirtymangotini.babybook.core.model.MeasurementType
import com.dirtymangotini.babybook.core.model.NoteType
import com.dirtymangotini.babybook.core.model.RecordSource
import com.dirtymangotini.babybook.core.model.Sex
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

class Converters {
    @TypeConverter fun sexToString(value: Sex): String = value.name
    @TypeConverter fun stringToSex(value: String): Sex = Sex.valueOf(value)
    @TypeConverter fun sourceToString(value: RecordSource): String = value.name
    @TypeConverter fun stringToSource(value: String): RecordSource = RecordSource.valueOf(value)
    @TypeConverter fun logTypeToString(value: LogType): String = value.name
    @TypeConverter fun stringToLogType(value: String): LogType = LogType.valueOf(value)
    @TypeConverter fun measurementTypeToString(value: MeasurementType): String = value.name
    @TypeConverter fun stringToMeasurementType(value: String): MeasurementType = MeasurementType.valueOf(value)
    @TypeConverter fun noteTypeToString(value: NoteType): String = value.name
    @TypeConverter fun stringToNoteType(value: String): NoteType = NoteType.valueOf(value)
}

@Database(
    entities = [
        ChildEntity::class,
        CarerEntity::class,
        ChildCarerEntity::class,
        ChildRegionHistoryEntity::class,
        BirthEntity::class,
        LogEntity::class,
        MeasurementEntity::class,
        NoteEntity::class,
        AllergyEntity::class,
        AttachmentEntity::class,
        ImportBatchEntity::class,
        ImportItemEntity::class,
        ChangeEventEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): BabyDao

    companion object {
        const val NAME = "babybook.db"

        init {
            System.loadLibrary("sqlcipher")
        }

        fun open(context: Context, key: ByteArray): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, NAME)
                .openHelperFactory(SupportOpenHelperFactory(key))
                .fallbackToDestructiveMigrationOnDowngrade()
                .build()
    }
}
