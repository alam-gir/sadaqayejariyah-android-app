package com.example.sadaqayejariyah.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_notifications")
data class NotificationEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val userId: Long?, // null = broadcast to all
    val titleEn: String,
    val titleBn: String,
    val bodyEn: String,
    val bodyBn: String,
    val type: String = "general", // prayer | competition | blog | general
    val deepLink: String? = null,
    val isRead: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

/** Single-row local app configuration — the seam for a future backend-driven remote config. */
@Entity(tableName = "app_config")
data class AppConfigEntity(
    @PrimaryKey
    val id: Int = 1,
    val minSupportedVersionCode: Int = 1,
    val latestVersionCode: Int = 1,
    val updateMessageEn: String = "A new version of the app is available.",
    val updateMessageBn: String = "অ্যাপের একটি নতুন সংস্করণ উপলব্ধ।",
    val updateUrl: String = "",
)
