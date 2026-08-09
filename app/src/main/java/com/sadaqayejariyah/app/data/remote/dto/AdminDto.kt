package com.sadaqayejariyah.app.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class AdminUserListResponseDto(
    val users: List<UserDto> = emptyList(),
    val total: Int = 0,
    val page: Int = 1,
)

@Serializable
data class BlockUserRequestDto(val blocked: Boolean)

/**
 * Only ever readable through this admin-only endpoint, per BACKEND_API_SPEC.md.
 * Matches the backend's actual (unwrapped) response shape exactly — verified against
 * a running instance, not just the spec prose: GET .../reset-codes returns this object
 * directly (200) when a pending code exists, or 404 NOT_FOUND when none does.
 */
@Serializable
data class ResetCodeDto(
    val code: String,
    val expiresAt: String,
    val isExpired: Boolean = false,
    val createdAt: String? = null,
)
