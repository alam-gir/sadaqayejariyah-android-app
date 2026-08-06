package com.example.sadaqayejariyah.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.sadaqayejariyah.data.local.entity.ZikrItem
import kotlinx.coroutines.flow.Flow

@Dao
interface ZikrDao {
    @Query("SELECT * FROM zikr_items")
    fun getAllZikrItems(): Flow<List<ZikrItem>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertZikrItem(item: ZikrItem): Long

    @Query("SELECT * FROM zikr_items WHERE id = :id")
    suspend fun getZikrItemById(id: Long): ZikrItem?
}
