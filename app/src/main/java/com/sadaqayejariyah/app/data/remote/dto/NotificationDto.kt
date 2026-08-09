package com.sadaqayejariyah.app.data.remote.dto

import kotlinx.serialization.Serializable

/**
 * Mirrors `notifications` (BACKEND_API_SPEC.md § data model / § Notification endpoints) plus the
 * server-computed `isRead` (joined against `notification_reads` for the caller). `entityId` is a
 * bare server UUID (competition or blog post id) — see "Notification triggers & deep-link
 * contract" in the spec: the client (not this DTO) is responsible for resolving it to a local
 * screen, via [com.sadaqayejariyah.app.notification.NotificationDeepLinks].
 */
@Serializable
data class NotificationDto(
    val id: String,
    val type: String = "general", // competition | blog | correction | adjustment | alert | announcement | general
    val titleEn: String,
    val titleBn: String,
    val bodyEn: String,
    val bodyBn: String,
    val entityId: String? = null,
    val isRead: Boolean = false,
    val createdAt: String? = null,
)

/**
 * `GET /api/notifications` composite response — one of the spec's explicitly-listed exceptions
 * to the "bare response" convention, same shape as the admin user list.
 */
@Serializable
data class NotificationListResponseDto(
    val notifications: List<NotificationDto> = emptyList(),
    val page: Int = 1,
    val pageSize: Int = 20,
    val total: Int = 0,
    val totalPages: Int = 0,
)

@Serializable
data class RegisterDeviceTokenRequestDto(
    val token: String,
    val platform: String? = "android",
)
