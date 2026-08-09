package com.sadaqayejariyah.app.data.local.dao

import androidx.room.*
import com.sadaqayejariyah.app.data.local.entity.StreakStateEntity
import com.sadaqayejariyah.app.data.local.entity.ZikrSession
import kotlinx.coroutines.flow.Flow

data class DayCount(val epochDay: Long, val total: Int)

@Dao
interface ZikrSessionDao {
    @Query("SELECT * FROM zikr_sessions WHERE userId = :userId AND zikrItemId = :zikrId ORDER BY timestamp DESC")
    fun getSessionsForZikr(userId: Long, zikrId: Long): Flow<List<ZikrSession>>

    @Insert
    suspend fun insertSession(session: ZikrSession): Long

    @Query("SELECT COALESCE(SUM(count), 0) FROM zikr_sessions WHERE userId = :userId AND zikrItemId = :zikrId")
    fun getTotalCountForZikr(userId: Long, zikrId: Long): Flow<Int>

    @Query("SELECT COALESCE(SUM(count), 0) FROM zikr_sessions WHERE userId = :userId AND zikrItemId = :zikrId AND epochDay = :epochDay")
    fun getCountForZikrOnDay(userId: Long, zikrId: Long, epochDay: Long): Flow<Int>

    @Query("SELECT COALESCE(SUM(count), 0) FROM zikr_sessions WHERE userId = :userId AND zikrItemId = :zikrId AND epochDay = :epochDay")
    suspend fun getCountForZikrOnDaySync(userId: Long, zikrId: Long, epochDay: Long): Int

    @Query("SELECT COALESCE(SUM(count), 0) FROM zikr_sessions WHERE userId = :userId AND epochDay = :epochDay")
    fun getTotalCountOnDay(userId: Long, epochDay: Long): Flow<Int>

    @Query("SELECT COALESCE(SUM(count), 0) FROM zikr_sessions WHERE userId = :userId")
    fun getTotalCountAllTime(userId: Long): Flow<Int>

    /** Admin/global aggregate across every user's zikr counts — used by admin analytics only. */
    @Query("SELECT COALESCE(SUM(count), 0) FROM zikr_sessions")
    fun getTotalCountAllTimeAllUsers(): Flow<Int>

    @Query("SELECT epochDay, SUM(count) as total FROM zikr_sessions WHERE userId = :userId AND zikrItemId = :zikrId AND epochDay BETWEEN :from AND :to GROUP BY epochDay")
    suspend fun getDailyTotalsForZikr(userId: Long, zikrId: Long, from: Long, to: Long): List<DayCount>

    @Query("SELECT epochDay, SUM(count) as total FROM zikr_sessions WHERE userId = :userId AND epochDay BETWEEN :from AND :to GROUP BY epochDay")
    suspend fun getDailyTotalsAll(userId: Long, from: Long, to: Long): List<DayCount>

    @Query("DELETE FROM zikr_sessions WHERE userId = :userId AND zikrItemId = :zikrId AND epochDay = :epochDay")
    suspend fun clearDay(userId: Long, zikrId: Long, epochDay: Long)

    @Query("SELECT DISTINCT epochDay FROM zikr_sessions WHERE userId = :userId ORDER BY epochDay DESC")
    suspend fun getDistinctActiveDays(userId: Long): List<Long>
}

@Dao
interface StreakDao {
    @Query("SELECT * FROM streak_state WHERE userId = :userId")
    fun observe(userId: Long): Flow<StreakStateEntity?>

    @Query("SELECT * FROM streak_state WHERE userId = :userId")
    suspend fun get(userId: Long): StreakStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(state: StreakStateEntity)
}
