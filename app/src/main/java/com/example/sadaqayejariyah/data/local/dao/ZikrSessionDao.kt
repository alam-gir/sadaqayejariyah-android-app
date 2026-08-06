package com.example.sadaqayejariyah.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.sadaqayejariyah.data.local.entity.ZikrSession
import kotlinx.coroutines.flow.Flow

@Dao
interface ZikrSessionDao {
    @Query("SELECT * FROM zikr_sessions WHERE zikrItemId = :zikrId ORDER BY date DESC")
    fun getSessionsForZikr(zikrId: Long): Flow<List<ZikrSession>>

    @Insert
    suspend fun insertSession(session: ZikrSession): Long

    @Query("SELECT SUM(count) FROM zikr_sessions WHERE zikrItemId = :zikrId")
    fun getTotalCountForZikr(zikrId: Long): Flow<Int?>
}
