package com.sadaqayejariyah.app.data.remote.dto

import kotlinx.serialization.Serializable

/**
 * Mirrors `competitions` + the canonical computed `state` field (computeCompetitionState()
 * in BACKEND_API_SPEC.md). `isParticipant` is a client-convenience field we asked the backend
 * to embed on list/detail responses (judgment call — not spelled out verbatim in the spec's
 * table but implied as needed by "each with computed state"); if the deployed backend omits
 * it, it will just deserialize as null and the client falls back to its own participants cache.
 */
@Serializable
data class CompetitionDto(
    val id: String,
    val title: String,
    val description: String? = null,
    val bannerImageUrl: String? = null,
    val adminState: String, // draft | active | archived
    val state: String, // draft | upcoming | live | ended | archived (computed)
    val startDate: String, // ISO date
    val endDate: String, // ISO date
    val dailySubmissionLimit: String = "once", // once | unlimited
    val allowLateSubmissions: Boolean = false,
    val lateGraceDays: Int = 0,
    val minCountToAppear: Int? = null,
    val leaderboardVisibility: String = "public", // public | participants_only | hidden
    val createdBy: String? = null,
    val isParticipant: Boolean? = null,
)

@Serializable
data class CompetitionCreateRequestDto(
    val title: String,
    val description: String? = null,
    val bannerImageUrl: String? = null,
    val startDate: String,
    val endDate: String,
    val dailySubmissionLimit: String = "once",
    val allowLateSubmissions: Boolean = false,
    val lateGraceDays: Int = 0,
    val minCountToAppear: Int? = null,
    val leaderboardVisibility: String = "public",
    val adminState: String = "draft",
)

@Serializable
data class ParticipantDto(
    val userId: String,
    val name: String,
    val phone: String? = null,
    val isBanned: Boolean = false,
    val joinedAt: String? = null,
)

@Serializable
data class BanRequestDto(val banned: Boolean)

@Serializable
data class SubmissionDto(
    val id: String,
    val competitionId: String,
    val userId: String,
    val epochDay: Long,
    val count: Int,
    val source: String = "user", // user | admin_adjustment
    val clientSubmissionId: String? = null,
)

@Serializable
data class SubmitRequestDto(
    val epochDayLocal: Long? = null,
    val count: Int,
    val clientSubmissionId: String,
)

@Serializable
data class AdjustRequestDto(
    val userId: String,
    val epochDay: Long,
    val newCount: Int,
    val reason: String? = null,
)

@Serializable
data class LeaderboardEntryDto(
    val rank: Int,
    val userId: String,
    val name: String,
    val avatarUrl: String? = null,
    val total: Int,
)

@Serializable
data class CorrectionDto(
    val id: String,
    val competitionId: String,
    val userId: String,
    val userName: String? = null,
    val targetEpochDay: Long,
    val type: String, // add | subtract
    val amount: Int,
    val reason: String,
    val status: String = "pending", // pending | approved | rejected
    val modifiedAmount: Int? = null,
    val adminNote: String? = null,
    val createdAt: String? = null,
)

@Serializable
data class CorrectionCreateRequestDto(
    val targetEpochDay: Long,
    val type: String,
    val amount: Int,
    val reason: String,
)

@Serializable
data class CorrectionApproveRequestDto(val modifiedAmount: Int? = null)

@Serializable
data class CorrectionRejectRequestDto(val reason: String)

@Serializable
data class AnnouncementDto(
    val id: String,
    val competitionId: String,
    val title: String,
    val body: String,
    val sendPush: Boolean = false,
    val createdAt: String? = null,
)

@Serializable
data class AnnouncementCreateRequestDto(
    val title: String,
    val body: String,
    val sendPush: Boolean = false,
)
