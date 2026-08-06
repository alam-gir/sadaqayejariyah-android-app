package com.example.sadaqayejariyah.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "competitions")
data class CompetitionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val titleEn: String,
    val titleBn: String,
    val shortDescEn: String = "",
    val shortDescBn: String = "",
    val descriptionEn: String = "",
    val descriptionBn: String = "",
    val imageUri: String? = null,
    val prizeEn: String = "",
    val prizeBn: String = "",
    val notesEn: String = "",
    val notesBn: String = "",
    val startDateEpochDay: Long,
    val endDateEpochDay: Long,
    val dailySubmissionLimit: String = "once", // "once" | "unlimited"
    val status: String = "active", // "active" | "draft" | "archived"
    val allowLateSubmissions: Boolean = false,
    val leaderboardVisibility: String = "public", // "public" | "private"
    val minCountToAppear: Int = 0,
    val collectiveTarget: Long = 0,
    val createdBy: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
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
    val competitionId: Long,
    val userId: Long,
    val epochDay: Long,
    val count: Int,
    val status: String = "approved", // "approved" | "pending" | "rejected"
    val submittedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "competition_corrections")
data class CompetitionCorrectionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val competitionId: Long,
    val userId: Long,
    val type: String, // "add" | "remove"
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
    val competitionId: Long,
    val titleEn: String,
    val titleBn: String,
    val bodyEn: String,
    val bodyBn: String,
    val isPinned: Boolean = false,
    val sendPush: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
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
