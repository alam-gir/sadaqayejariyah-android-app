package com.example.sadaqayejariyah.data.local.dao

import androidx.room.*
import com.example.sadaqayejariyah.data.local.entity.ZikrItem
import kotlinx.coroutines.flow.Flow

@Dao
interface ZikrDao {
    @Query("SELECT * FROM zikr_items ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<ZikrItem>>

    @Query("SELECT * FROM zikr_items WHERE id = :id")
    suspend fun getById(id: Long): ZikrItem?

    @Query("SELECT * FROM zikr_items WHERE id = :id")
    fun observeById(id: Long): Flow<ZikrItem?>

    @Query("SELECT COUNT(*) FROM zikr_items")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: ZikrItem): Long

    @Update
    suspend fun update(item: ZikrItem)

    @Delete
    suspend fun delete(item: ZikrItem)
}
