package com.example.sadaqayejariyah.data.local.dao

import androidx.room.*
import com.example.sadaqayejariyah.data.local.entity.AppConfigEntity
import com.example.sadaqayejariyah.data.local.entity.NotificationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NotificationDao {
    @Query("SELECT * FROM app_notifications WHERE userId IS NULL OR userId = :userId ORDER BY createdAt DESC")
    fun observeForUser(userId: Long?): Flow<List<NotificationEntity>>

    @Query("SELECT COUNT(*) FROM app_notifications WHERE (userId IS NULL OR userId = :userId) AND isRead = 0")
    fun observeUnreadCount(userId: Long?): Flow<Int>

    @Insert
    suspend fun insert(entity: NotificationEntity): Long

    @Query("UPDATE app_notifications SET isRead = 1 WHERE id = :id")
    suspend fun markRead(id: Long)

    @Query("UPDATE app_notifications SET isRead = 1 WHERE userId IS NULL OR userId = :userId")
    suspend fun markAllRead(userId: Long?)
}

@Dao
interface AppConfigDao {
    @Query("SELECT * FROM app_config WHERE id = 1")
    fun observe(): Flow<AppConfigEntity?>

    @Query("SELECT * FROM app_config WHERE id = 1")
    suspend fun get(): AppConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AppConfigEntity)
}
