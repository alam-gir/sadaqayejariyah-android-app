package com.sadaqayejariyah.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    /**
     * The backend's user uuid. Local rows are still keyed by [id] (a stable local Long) so the
     * rest of the app's foreign keys (zikr sessions, competition submissions, etc.) don't need
     * to change — [serverId] is the join key used whenever the app talks to the API. Null only
     * for rows that predate the backend integration (should not occur post-migration, since the
     * database uses fallbackToDestructiveMigration).
     */
    val serverId: String? = null,
    val name: String,
    val phone: String,
    val countryCode: String = "+880",
    val countryIso: String = "BD",
    /** Unused for backend-authenticated accounts (the server owns password hashing/verification). */
    val passwordHash: String? = null,
    val role: String = "user", // "user" | "admin"
    val isBlocked: Boolean = false,
    val avatarUri: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "password_reset_codes")
data class PasswordResetCodeEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val userId: Long,
    val code: String,
    val createdAt: Long = System.currentTimeMillis(),
    val expiresAt: Long,
    val used: Boolean = false,
)
