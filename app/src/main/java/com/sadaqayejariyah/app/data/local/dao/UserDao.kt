package com.sadaqayejariyah.app.data.local.dao

import androidx.room.*
import com.sadaqayejariyah.app.data.local.entity.PasswordResetCodeEntity
import com.sadaqayejariyah.app.data.local.entity.UserEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM users WHERE phone = :phone LIMIT 1")
    suspend fun findByPhone(phone: String): UserEntity?

    @Query("SELECT * FROM users WHERE id = :id")
    suspend fun findById(id: Long): UserEntity?

    @Query("SELECT * FROM users WHERE serverId = :serverId LIMIT 1")
    suspend fun findByServerId(serverId: String): UserEntity?

    @Query("SELECT * FROM users WHERE id = :id")
    fun observeById(id: Long): Flow<UserEntity?>

    @Query("SELECT * FROM users ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<UserEntity>>

    @Query("SELECT COUNT(*) FROM users")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(user: UserEntity): Long

    @Update
    suspend fun update(user: UserEntity)

    @Query("UPDATE users SET isBlocked = :blocked WHERE id = :id")
    suspend fun setBlocked(id: Long, blocked: Boolean)

    @Query("UPDATE users SET passwordHash = :hash WHERE id = :id")
    suspend fun setPasswordHash(id: Long, hash: String?)

    @Query("UPDATE users SET phone = :phone WHERE id = :id")
    suspend fun setPhone(id: Long, phone: String)

    @Query("UPDATE users SET name = :name, avatarUri = :avatarUri WHERE id = :id")
    suspend fun updateProfile(id: Long, name: String, avatarUri: String?)

    @Insert
    suspend fun insertResetCode(code: PasswordResetCodeEntity): Long

    @Query("SELECT * FROM password_reset_codes WHERE userId = :userId AND used = 0 ORDER BY createdAt DESC LIMIT 1")
    suspend fun latestResetCodeFor(userId: Long): PasswordResetCodeEntity?

    @Query("SELECT * FROM password_reset_codes WHERE userId = :userId AND code = :code AND used = 0 ORDER BY createdAt DESC LIMIT 1")
    suspend fun findValidResetCode(userId: Long, code: String): PasswordResetCodeEntity?

    @Update
    suspend fun updateResetCode(code: PasswordResetCodeEntity)
}
