package com.example.sadaqayejariyah.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val phone: String,
    val countryCode: String = "+880",
    val countryIso: String = "BD",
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
