package com.sadaqayejariyah.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "competitions")
data class CompetitionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    /** Backend competition uuid. Null only for a not-yet-synced local row (shouldn't normally happen). */
    val serverId: String? = null,
    val titleEn: String,
    val titleBn: String,
    val shortDescEn: String = "",
    val shortDescBn: String = "",
    val descriptionEn: String = "",
    val descriptionBn: String = "",
    val imageUri: String? = null,
    // prizeEn/Bn, notesEn/Bn, collectiveTarget are local-only cosmetic fields with no server
    // equivalent in BACKEND_API_SPEC.md's `competitions` table — they are not sent to, or
    // returned by, the API, so they will not sync across devices/admins. Kept for backward
    // compatibility with the existing editor UI; see final report for this judgment call.
    val prizeEn: String = "",
    val prizeBn: String = "",
    val notesEn: String = "",
    val notesBn: String = "",
    val startDateEpochDay: Long,
    val endDateEpochDay: Long,
    val dailySubmissionLimit: String = "once", // "once" | "unlimited"
    val status: String = "active", // "active" | "draft" | "archived" — mirrors admin_state
    val allowLateSubmissions: Boolean = false,
    val lateGraceDays: Int = 0,
    val leaderboardVisibility: String = "public", // "public" | "participants_only" | "hidden"
    val minCountToAppear: Int = 0,
    val collectiveTarget: Long = 0,
    val createdBy: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    /** Whether the current device's logged-in user has joined this competition (server-confirmed). */
    val isJoined: Boolean = false,
    /** When this row was last refreshed from the network; 0 = never (seed/local-only data). */
    val syncedAt: Long = 0,
)

@Entity(tableName = "competition_participants", primaryKeys = ["competitionId", "userId"])
data class CompetitionParticipantEntity(
    val competitionId: Long,
    val userId: Long,
    val joinedAt: Long = System.currentTimeMillis(),
    val isBanned: Boolean = false,
)

@Entity(tableName = "competition_submissions")
data class CompetitionSubmissionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val serverId: String? = null,
    val competitionId: Long,
    val userId: Long,
    val epochDay: Long,
    val count: Int,
    val status: String = "approved", // "approved" | "pending" | "rejected"
    val submittedAt: Long = System.currentTimeMillis(),
    /** Set while this row is only known locally (outbox not yet accepted by the server). */
    val pendingSync: Boolean = false,
)

@Entity(tableName = "competition_corrections")
data class CompetitionCorrectionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val serverId: String? = null,
    val competitionId: Long,
    val userId: Long,
    val targetEpochDay: Long = 0,
    val type: String, // "add" | "subtract"
    val amount: Int,
    val reason: String,
    val status: String = "pending", // "pending" | "approved" | "rejected"
    val adminNote: String = "",
    val modifiedAmount: Int? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "competition_announcements")
data class CompetitionAnnouncementEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val serverId: String? = null,
    val competitionId: Long,
    val titleEn: String,
    val titleBn: String,
    val bodyEn: String,
    val bodyBn: String,
    val isPinned: Boolean = false,
    val sendPush: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

/**
 * Network-first read cache for a competition's leaderboard, replaced wholesale on every
 * successful fetch for a given (competitionId, period) and used as the offline fallback.
 */
@Entity(tableName = "competition_leaderboard_cache", primaryKeys = ["competitionId", "period", "userId"])
data class CompetitionLeaderboardEntryEntity(
    val competitionId: Long,
    val period: String, // "daily" | "weekly" | "all_time"
    val rank: Int,
    val userId: Long,
    val total: Int,
    val syncedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "competition_notes")
data class CompetitionNoteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val competitionId: Long,
    val startDateEpochDay: Long,
    val endDateEpochDay: Long,
    val contentEn: String,
    val contentBn: String,
    val createdAt: Long = System.currentTimeMillis(),
)
