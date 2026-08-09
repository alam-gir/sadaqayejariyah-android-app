package com.sadaqayejariyah.app.data.remote.dto

import kotlinx.serialization.Serializable

/**
 * Mirrors `alerts` (BACKEND_API_SPEC.md § Alert endpoints / data model) plus the server-computed
 * `state` field (`computeAlertState()` — scheduled | active | expired | inactive). Bare responses
 * only, per the spec's "Response shape convention" section.
 */
@Serializable
data class AlertDto(
    val id: String,
    val title: String? = null,
    val message: String? = null,
    val imageUrl: String? = null,
    val frequency: String = "once", // once | daily
    val startAt: String, // ISO 8601 timestamp (date + time)
    val endAt: String? = null, // null = shows until manually deactivated
    val isActive: Boolean = true,
    val state: String? = null, // scheduled | active | expired | inactive (computed, admin-only responses)
    val createdBy: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)

@Serializable
data class AlertCreateRequestDto(
    val title: String? = null,
    val message: String? = null,
    val imageUrl: String? = null,
    val frequency: String = "once",
    val startAt: String,
    val endAt: String? = null,
    val isActive: Boolean? = null,
)

@Serializable
data class AlertDismissRequestDto(val dontShowAgain: Boolean)

@Serializable
data class ImageUploadResponseDto(val url: String)
