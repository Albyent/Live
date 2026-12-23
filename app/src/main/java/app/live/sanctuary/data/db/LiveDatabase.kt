package app.live.sanctuary.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import app.live.sanctuary.domain.AppCategory
import app.live.sanctuary.domain.BibleRitualMethod
import app.live.sanctuary.domain.BlackoutKind
import app.live.sanctuary.domain.CooldownStatus
import app.live.sanctuary.domain.TimeSlot
import app.live.sanctuary.domain.VaultMutationType
import app.live.sanctuary.domain.VerseTheme

class LiveTypeConverters {
    @TypeConverter
    fun fromAppCategory(value: AppCategory): String = value.name

    @TypeConverter
    fun toAppCategory(value: String): AppCategory =
        runCatching { AppCategory.valueOf(value) }.getOrDefault(AppCategory.OTHER)

    @TypeConverter
    fun fromBlackoutKind(value: BlackoutKind): String = value.name

    @TypeConverter
    fun toBlackoutKind(value: String): BlackoutKind =
        runCatching { BlackoutKind.valueOf(value) }.getOrDefault(BlackoutKind.FOCUS)

    @TypeConverter
    fun fromTimeSlot(value: TimeSlot): String = value.name

    @TypeConverter
    fun toTimeSlot(value: String): TimeSlot =
        runCatching { TimeSlot.valueOf(value) }.getOrDefault(TimeSlot.ANY)

    @TypeConverter
    fun fromVerseTheme(value: VerseTheme): String = value.name

    @TypeConverter
    fun toVerseTheme(value: String): VerseTheme =
        runCatching { VerseTheme.valueOf(value) }.getOrDefault(VerseTheme.PRESENCE)

    @TypeConverter
    fun fromBibleRitualMethod(value: BibleRitualMethod): String = value.name

    @TypeConverter
    fun toBibleRitualMethod(value: String): BibleRitualMethod =
        runCatching { BibleRitualMethod.valueOf(value) }.getOrDefault(BibleRitualMethod.BIBLE_APP)

    @TypeConverter
    fun fromVaultMutationType(value: VaultMutationType): String = value.name

    @TypeConverter
    fun toVaultMutationType(value: String): VaultMutationType =
        runCatching { VaultMutationType.valueOf(value) }.getOrDefault(VaultMutationType.RAISE_BUDGET)

    @TypeConverter
    fun fromCooldownStatus(value: CooldownStatus): String = value.name

    @TypeConverter
    fun toCooldownStatus(value: String): CooldownStatus =
        runCatching { CooldownStatus.valueOf(value) }.getOrDefault(CooldownStatus.PENDING)
}

@Database(
    entities = [
        GuardedAppEntity::class,
        BlackoutScheduleEntity::class,
        BlockedDomainEntity::class,
        UsageSessionEntity::class,
        RedirectWinEntity::class,
        BibleRitualLogEntity::class,
        LiveActionEntity::class,
        ScriptureVerseEntity::class,
        VaultCooldownEntity::class
    ],
    version = 2,
    exportSchema = true
)
@TypeConverters(LiveTypeConverters::class)
abstract class LiveDatabase : RoomDatabase() {

    abstract fun guardedAppDao(): GuardedAppDao
    abstract fun blackoutScheduleDao(): BlackoutScheduleDao
    abstract fun blockedDomainDao(): BlockedDomainDao
    abstract fun usageSessionDao(): UsageSessionDao
    abstract fun redirectWinDao(): RedirectWinDao
    abstract fun bibleRitualLogDao(): BibleRitualLogDao
    abstract fun liveActionDao(): LiveActionDao
    abstract fun scriptureVerseDao(): ScriptureVerseDao
    abstract fun vaultCooldownDao(): VaultCooldownDao

    companion object {
        private const val DATABASE_NAME = "live_sanctuary.db"

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE bible_ritual_logs ADD COLUMN reflectionNote TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        @Volatile
        private var INSTANCE: LiveDatabase? = null

        fun getInstance(context: Context): LiveDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LiveDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }

        fun createInMemory(context: Context): LiveDatabase {
            return Room.inMemoryDatabaseBuilder(
                context.applicationContext,
                LiveDatabase::class.java
            )
                .allowMainThreadQueries()
                .build()
        }
    }
}
