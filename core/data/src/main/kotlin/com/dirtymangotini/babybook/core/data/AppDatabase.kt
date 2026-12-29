package com.dirtymangotini.babybook.core.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.dirtymangotini.babybook.core.model.LogType
import com.dirtymangotini.babybook.core.model.MeasurementType
import com.dirtymangotini.babybook.core.model.NoteType
import com.dirtymangotini.babybook.core.model.RecordKind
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
    @TypeConverter fun recordKindToString(value: RecordKind): String = value.name
    @TypeConverter fun stringToRecordKind(value: String): RecordKind = RecordKind.valueOf(value)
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
        HealthRecordEntity::class,
        AttachmentEntity::class,
        ImportBatchEntity::class,
        ImportItemEntity::class,
        ChangeEventEntity::class,
    ],
    version = 2,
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
                .addMigrations(MIGRATION_1_2)
                .fallbackToDestructiveMigrationOnDowngrade()
                .build()

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `health_records` (" +
                        "`id` TEXT NOT NULL, `childId` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, `createdBy` TEXT, `updatedAt` INTEGER NOT NULL, " +
                        "`source` TEXT NOT NULL, `regionAtEntry` TEXT, `packVersion` TEXT, " +
                        "`note` TEXT NOT NULL, `deletedAt` INTEGER, `importBatchId` TEXT, " +
                        "`importApp` TEXT, `importOriginal` TEXT, `kind` TEXT NOT NULL, " +
                        "`itemId` TEXT NOT NULL, `itemTitle` TEXT NOT NULL, `done` INTEGER NOT NULL, " +
                        "`occurredDate` TEXT, `reason` TEXT NOT NULL, `notes` TEXT NOT NULL, " +
                        "PRIMARY KEY(`id`))",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_health_records_childId` ON `health_records` (`childId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_health_records_kind` ON `health_records` (`kind`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_health_records_deletedAt` ON `health_records` (`deletedAt`)")
            }
        }
    }
}
