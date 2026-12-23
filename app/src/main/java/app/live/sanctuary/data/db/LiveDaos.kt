package app.live.sanctuary.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import app.live.sanctuary.domain.CooldownStatus
import app.live.sanctuary.domain.TimeSlot
import app.live.sanctuary.domain.VerseTheme
import kotlinx.coroutines.flow.Flow

@Dao
interface GuardedAppDao {
    @Query("SELECT * FROM guarded_apps ORDER BY displayName ASC")
    fun observeAll(): Flow<List<GuardedAppEntity>>

    @Query("SELECT * FROM guarded_apps ORDER BY displayName ASC")
    suspend fun getAll(): List<GuardedAppEntity>

    @Query("SELECT * FROM guarded_apps WHERE packageName = :packageName LIMIT 1")
    suspend fun getByPackage(packageName: String): GuardedAppEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(app: GuardedAppEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(apps: List<GuardedAppEntity>)

    @Query("DELETE FROM guarded_apps WHERE packageName = :packageName")
    suspend fun deleteByPackage(packageName: String)

    @Query("DELETE FROM guarded_apps")
    suspend fun deleteAll()
}

@Dao
interface BlackoutScheduleDao {
    @Query("SELECT * FROM blackout_schedules ORDER BY id ASC")
    fun observeAll(): Flow<List<BlackoutScheduleEntity>>

    @Query("SELECT * FROM blackout_schedules ORDER BY id ASC")
    suspend fun getAll(): List<BlackoutScheduleEntity>

    @Query("SELECT * FROM blackout_schedules WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): BlackoutScheduleEntity?

    @Query("SELECT COUNT(*) FROM blackout_schedules")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(schedule: BlackoutScheduleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(schedules: List<BlackoutScheduleEntity>)

    @Query("UPDATE blackout_schedules SET isEnabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("DELETE FROM blackout_schedules WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM blackout_schedules")
    suspend fun deleteAll()
}

@Dao
interface BlockedDomainDao {
    @Query("SELECT * FROM blocked_domains ORDER BY domain ASC, pathPrefix ASC")
    fun observeAll(): Flow<List<BlockedDomainEntity>>

    @Query("SELECT * FROM blocked_domains WHERE isEnabled = 1 ORDER BY domain ASC")
    fun observeEnabled(): Flow<List<BlockedDomainEntity>>

    @Query("SELECT * FROM blocked_domains ORDER BY domain ASC, pathPrefix ASC")
    suspend fun getAll(): List<BlockedDomainEntity>

    @Query("SELECT COUNT(*) FROM blocked_domains")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(domain: BlockedDomainEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(domains: List<BlockedDomainEntity>)

    @Query("DELETE FROM blocked_domains WHERE domain = :domain AND pathPrefix = :pathPrefix")
    suspend fun delete(domain: String, pathPrefix: String)

    @Query("DELETE FROM blocked_domains")
    suspend fun deleteAll()
}

@Dao
interface UsageSessionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: UsageSessionEntity): Long

    @Query("SELECT COALESCE(SUM(durationSeconds), 0) FROM usage_sessions WHERE dateKey = :dateKey")
    fun observeTotalSecondsForDate(dateKey: String): Flow<Int>

    @Query("SELECT COALESCE(SUM(durationSeconds), 0) FROM usage_sessions WHERE dateKey = :dateKey")
    suspend fun getTotalSecondsForDate(dateKey: String): Int

    @Query(
        "SELECT dateKey, COALESCE(SUM(durationSeconds), 0) AS totalSeconds " +
            "FROM usage_sessions GROUP BY dateKey ORDER BY dateKey DESC LIMIT :limitDays"
    )
    fun observeDailyTotals(limitDays: Int = 90): Flow<List<DailyUsageTotalRow>>

    @Query(
        "SELECT dateKey, COALESCE(SUM(durationSeconds), 0) AS totalSeconds " +
            "FROM usage_sessions GROUP BY dateKey ORDER BY dateKey DESC"
    )
    suspend fun getAllDailyTotals(): List<DailyUsageTotalRow>
}

@Dao
interface RedirectWinDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(win: RedirectWinEntity): Long

    @Query("SELECT COUNT(*) FROM redirect_wins WHERE dateKey = :dateKey")
    fun observeCountForDate(dateKey: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM redirect_wins")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT * FROM redirect_wins ORDER BY timestampMs DESC LIMIT :limit")
    fun observeRecent(limit: Int = 20): Flow<List<RedirectWinEntity>>

    @Query("SELECT COUNT(*) FROM redirect_wins WHERE dateKey = :dateKey")
    suspend fun getCountForDate(dateKey: String): Int

    @Query("SELECT COUNT(*) FROM redirect_wins")
    suspend fun getTotalCount(): Int
}

@Dao
interface BibleRitualLogDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: BibleRitualLogEntity): Long

    @Query("SELECT * FROM bible_ritual_logs ORDER BY completedAtMs DESC")
    fun observeAll(): Flow<List<BibleRitualLogEntity>>

    @Query("SELECT * FROM bible_ritual_logs WHERE dateKey = :dateKey ORDER BY completedAtMs DESC")
    fun observeForDate(dateKey: String): Flow<List<BibleRitualLogEntity>>

    @Query("SELECT * FROM bible_ritual_logs ORDER BY completedAtMs DESC")
    suspend fun getAll(): List<BibleRitualLogEntity>

    @Query(
        "SELECT EXISTS(SELECT 1 FROM bible_ritual_logs " +
            "WHERE dateKey = :dateKey AND isMorning = 1 AND completed = 1)"
    )
    suspend fun isMorningCompleted(dateKey: String): Boolean

    @Query(
        "SELECT EXISTS(SELECT 1 FROM bible_ritual_logs " +
            "WHERE dateKey = :dateKey AND isMorning = 0 AND completed = 1)"
    )
    suspend fun isEveningCompleted(dateKey: String): Boolean

    @Query(
        "SELECT reflectionNote FROM bible_ritual_logs " +
            "WHERE dateKey = :dateKey AND reflectionNote != '' " +
            "ORDER BY completedAtMs DESC LIMIT 1"
    )
    fun observeLatestReflectionForDate(dateKey: String): Flow<String?>
}

@Dao
interface LiveActionDao {
    @Query("SELECT * FROM live_actions ORDER BY isCustom DESC, id ASC")
    fun observeAll(): Flow<List<LiveActionEntity>>

    @Query("SELECT * FROM live_actions WHERE isEnabled = 1 ORDER BY isCustom DESC, id ASC")
    fun observeEnabled(): Flow<List<LiveActionEntity>>

    @Query(
        "SELECT * FROM live_actions WHERE isEnabled = 1 AND (timeSlot = :slot OR timeSlot = 'ANY') " +
            "ORDER BY isCustom DESC, id ASC"
    )
    fun observeForSlot(slot: TimeSlot): Flow<List<LiveActionEntity>>

    @Query("SELECT * FROM live_actions ORDER BY id ASC")
    suspend fun getAll(): List<LiveActionEntity>

    @Query("SELECT COUNT(*) FROM live_actions")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(action: LiveActionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(actions: List<LiveActionEntity>)

    @Query("DELETE FROM live_actions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM live_actions")
    suspend fun deleteAll()
}

@Dao
interface ScriptureVerseDao {
    @Query("SELECT * FROM scripture_verses ORDER BY isFavorite DESC, id ASC")
    fun observeAll(): Flow<List<ScriptureVerseEntity>>

    @Query("SELECT * FROM scripture_verses WHERE theme = :theme ORDER BY isFavorite DESC, id ASC")
    fun observeByTheme(theme: VerseTheme): Flow<List<ScriptureVerseEntity>>

    @Query("SELECT * FROM scripture_verses ORDER BY id ASC")
    suspend fun getAll(): List<ScriptureVerseEntity>

    @Query("SELECT COUNT(*) FROM scripture_verses")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(verse: ScriptureVerseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(verses: List<ScriptureVerseEntity>)

    @Query("UPDATE scripture_verses SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("DELETE FROM scripture_verses WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM scripture_verses")
    suspend fun deleteAll()
}

@Dao
interface VaultCooldownDao {
    @Query("SELECT * FROM vault_cooldowns ORDER BY requestedAtMs DESC")
    fun observeAll(): Flow<List<VaultCooldownEntity>>

    @Query("SELECT * FROM vault_cooldowns WHERE status = :status ORDER BY unlocksAtMs ASC")
    fun observeByStatus(status: CooldownStatus = CooldownStatus.PENDING): Flow<List<VaultCooldownEntity>>

    @Query("SELECT * FROM vault_cooldowns WHERE status = :status ORDER BY unlocksAtMs ASC")
    suspend fun getByStatus(status: CooldownStatus = CooldownStatus.PENDING): List<VaultCooldownEntity>

    @Query("SELECT * FROM vault_cooldowns WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): VaultCooldownEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(cooldown: VaultCooldownEntity): Long

    @Update
    suspend fun update(cooldown: VaultCooldownEntity)

    @Query("UPDATE vault_cooldowns SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: Long, status: CooldownStatus)
}
