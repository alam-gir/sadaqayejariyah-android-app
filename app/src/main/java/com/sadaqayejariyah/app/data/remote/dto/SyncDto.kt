package com.sadaqayejariyah.app.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class BatchSubmissionItemDto(
    val competitionId: String,
    val epochDayLocal: Long,
    val count: Int,
    val clientSubmissionId: String,
)

@Serializable
data class BatchSubmissionRequestDto(
    val submissions: List<BatchSubmissionItemDto>,
)

@Serializable
data class BatchSubmissionResultItemDto(
    val clientSubmissionId: String,
    val status: String, // accepted | rejected
    val reason: String? = null,
)

@Serializable
data class BatchSubmissionResponseDto(
    val results: List<BatchSubmissionResultItemDto> = emptyList(),
)

@Serializable
data class SyncPullResponseDto(
    val competitions: List<CompetitionDto> = emptyList(),
    val announcements: List<AnnouncementDto> = emptyList(),
    val serverTime: String? = null,
)

@Serializable
data class ErrorEnvelopeDto(
    val error: ErrorBodyDto,
)

@Serializable
data class ErrorBodyDto(
    val code: String? = null,
    val message: String = "",
)
