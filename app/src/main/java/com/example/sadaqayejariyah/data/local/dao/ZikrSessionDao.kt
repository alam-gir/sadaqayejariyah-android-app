package com.example.sadaqayejariyah.data.local.dao

import androidx.room.*
import com.example.sadaqayejariyah.data.local.entity.StreakStateEntity
import com.example.sadaqayejariyah.data.local.entity.ZikrSession
import kotlinx.coroutines.flow.Flow

data class DayCount(val epochDay: Long, val total: Int)

@Dao
interface ZikrSessionDao {
    @Query("SELECT * FROM zikr_sessions WHERE zikrItemId = :zikrId ORDER BY timestamp DESC")
    fun getSessionsForZikr(zikrId: Long): Flow<List<ZikrSession>>

    @Insert
    suspend fun insertSession(session: ZikrSession): Long

    @Query("SELECT COALESCE(SUM(count), 0) FROM zikr_sessions WHERE zikrItemId = :zikrId")
    fun getTotalCountForZikr(zikrId: Long): Flow<Int>

    @Query("SELECT COALESCE(SUM(count), 0) FROM zikr_sessions WHERE zikrItemId = :zikrId AND epochDay = :epochDay")
    fun getCountForZikrOnDay(zikrId: Long, epochDay: Long): Flow<Int>

    @Query("SELECT COALESCE(SUM(count), 0) FROM zikr_sessions WHERE zikrItemId = :zikrId AND epochDay = :epochDay")
    suspend fun getCountForZikrOnDaySync(zikrId: Long, epochDay: Long): Int

    @Query("SELECT COALESCE(SUM(count), 0) FROM zikr_sessions WHERE epochDay = :epochDay")
    fun getTotalCountOnDay(epochDay: Long): Flow<Int>

    @Query("SELECT COALESCE(SUM(count), 0) FROM zikr_sessions")
    fun getTotalCountAllTime(): Flow<Int>

    @Query("SELECT epochDay, SUM(count) as total FROM zikr_sessions WHERE zikrItemId = :zikrId AND epochDay BETWEEN :from AND :to GROUP BY epochDay")
    suspend fun getDailyTotalsForZikr(zikrId: Long, from: Long, to: Long): List<DayCount>

    @Query("SELECT epochDay, SUM(count) as total FROM zikr_sessions WHERE epochDay BETWEEN :from AND :to GROUP BY epochDay")
    suspend fun getDailyTotalsAll(from: Long, to: Long): List<DayCount>

    @Query("DELETE FROM zikr_sessions WHERE zikrItemId = :zikrId AND epochDay = :epochDay")
    suspend fun clearDay(zikrId: Long, epochDay: Long)

    @Query("SELECT DISTINCT epochDay FROM zikr_sessions ORDER BY epochDay DESC")
    suspend fun getDistinctActiveDays(): List<Long>
}

@Dao
interface StreakDao {
    @Query("SELECT * FROM streak_state WHERE id = 1")
    fun observe(): Flow<StreakStateEntity?>

    @Query("SELECT * FROM streak_state WHERE id = 1")
    suspend fun get(): StreakStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(state: StreakStateEntity)
}
