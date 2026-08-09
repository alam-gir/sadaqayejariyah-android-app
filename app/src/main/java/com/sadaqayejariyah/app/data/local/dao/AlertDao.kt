package com.sadaqayejariyah.app.data.local.dao

import androidx.room.*
import com.sadaqayejariyah.app.data.local.entity.AlertEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AlertDao {
    @Query("SELECT * FROM alerts ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<AlertEntity>>

    @Query("SELECT * FROM alerts WHERE id = :id")
    fun observeById(id: Long): Flow<AlertEntity?>

    @Query("SELECT * FROM alerts WHERE id = :id")
    suspend fun getById(id: Long): AlertEntity?

    @Query("SELECT * FROM alerts WHERE serverId = :serverId LIMIT 1")
    suspend fun getByServerId(serverId: String): AlertEntity?

    @Insert
    suspend fun insert(entity: AlertEntity): Long

    @Update
    suspend fun update(entity: AlertEntity)

    @Delete
    suspend fun delete(entity: AlertEntity)
}
