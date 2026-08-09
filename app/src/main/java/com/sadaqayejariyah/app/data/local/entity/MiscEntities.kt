package com.sadaqayejariyah.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_notifications")
data class NotificationEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    /** Backend notification uuid. Null only for the (currently unused) purely-local-origin case. */
    val serverId: String? = null,
    val userId: Long?, // null = broadcast to all
    val titleEn: String,
    val titleBn: String,
    val bodyEn: String,
    val bodyBn: String,
    val type: String = "general", // prayer | competition | blog | correction | adjustment | alert | announcement | general
    /**
     * A literal Android navigation route string (e.g. "competition_detail/42"), or null —
     * NEVER a raw server type/entityId pair. Resolved once, at cache-write time, by
     * [com.sadaqayejariyah.app.notification.NotificationDeepLinks] (see BACKEND_API_SPEC.md's
     * "Notification triggers & deep-link contract").
     */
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
