package com.example.sadaqayejariyah.data.repository

import com.example.sadaqayejariyah.core.util.todayEpochDay
import com.example.sadaqayejariyah.data.local.dao.CompetitionDao
import com.example.sadaqayejariyah.data.local.dao.DayCount
import com.example.sadaqayejariyah.data.local.dao.LeaderboardRow
import com.example.sadaqayejariyah.data.local.entity.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

enum class LeaderboardPeriod { DAILY, WEEKLY, ALL_TIME }

sealed class SubmitResult {
    object Success : SubmitResult()
    object AlreadySubmittedToday : SubmitResult()
    object NotActive : SubmitResult()
}

@Singleton
class CompetitionRepository @Inject constructor(
    private val dao: CompetitionDao,
) {
    fun observeActive(): Flow<List<CompetitionEntity>> = dao.observeAll()
    fun observeAllForAdmin(): Flow<List<CompetitionEntity>> = dao.observeAllIncludingArchived()
    fun observeById(id: Long): Flow<CompetitionEntity?> = dao.observeById(id)
    suspend fun getById(id: Long) = dao.getById(id)

    suspend fun create(entity: CompetitionEntity): Long = dao.insert(entity)
    suspend fun update(entity: CompetitionEntity) = dao.update(entity)
    suspend fun archive(entity: CompetitionEntity) = dao.update(entity.copy(status = "archived"))
    suspend fun delete(entity: CompetitionEntity) = dao.delete(entity)

    fun observeParticipants(competitionId: Long) = dao.observeParticipants(competitionId)
    fun observeParticipantCount(competitionId: Long) = dao.observeParticipantCount(competitionId)
    suspend fun isParticipant(competitionId: Long, userId: Long) = dao.getParticipant(competitionId, userId) != null
    suspend fun join(competitionId: Long, userId: Long) = dao.join(CompetitionParticipantEntity(competitionId, userId))
    suspend fun setBanned(competitionId: Long, userId: Long, banned: Boolean) = dao.setBanned(competitionId, userId, banned)

    fun observeUserSubmissions(competitionId: Long, userId: Long) = dao.observeUserSubmissions(competitionId, userId)
    fun observeAllSubmissions(competitionId: Long) = dao.observeAllSubmissions(competitionId)
    fun observeTotalSubmissionCount(competitionId: Long) = dao.observeTotalSubmissionCount(competitionId)
    fun observeCollectiveTotal(competitionId: Long) = dao.observeCollectiveTotal(competitionId)
    fun observeSubmissionsForToday(competitionId: Long) = dao.observeSubmissionsForDay(competitionId, todayEpochDay())

    suspend fun submitZikr(competition: CompetitionEntity, userId: Long, count: Int): SubmitResult {
        if (competition.status != "active") return SubmitResult.NotActive
        val today = todayEpochDay()
        if (competition.dailySubmissionLimit == "once") {
            val existing = dao.getSubmissionForDay(competition.id, userId, today)
            if (existing != null) return SubmitResult.AlreadySubmittedToday
        }
        dao.insertSubmission(
            CompetitionSubmissionEntity(
                competitionId = competition.id,
                userId = userId,
                epochDay = today,
                count = count,
            )
        )
        return SubmitResult.Success
    }

    suspend fun leaderboard(competitionId: Long, period: LeaderboardPeriod): List<LeaderboardRow> {
        val today = todayEpochDay()
        val from = when (period) {
            LeaderboardPeriod.DAILY -> today
            LeaderboardPeriod.WEEKLY -> today - 6
            LeaderboardPeriod.ALL_TIME -> Long.MIN_VALUE
        }
        return dao.leaderboard(competitionId, from, today).sortedByDescending { it.total }
    }

    suspend fun dailyTotals(competitionId: Long): List<DayCount> = dao.dailyTotals(competitionId)

    fun observeCorrections(competitionId: Long) = dao.observeCorrections(competitionId)
    fun observePendingCorrections(competitionId: Long) = dao.observePendingCorrections(competitionId)
    fun observeUserCorrections(competitionId: Long, userId: Long) = dao.observeUserCorrections(competitionId, userId)

    /** Directly sets a user's submission count for today (admin manual adjustment). */
    suspend fun adjustSubmissionForToday(competitionId: Long, userId: Long, newCount: Int) {
        val today = todayEpochDay()
        val existing = dao.getSubmissionForDay(competitionId, userId, today)
        if (existing != null) {
            dao.updateSubmission(existing.copy(count = newCount.coerceAtLeast(0)))
        } else {
            dao.insertSubmission(CompetitionSubmissionEntity(competitionId = competitionId, userId = userId, epochDay = today, count = newCount.coerceAtLeast(0)))
        }
    }

    suspend fun requestCorrection(competitionId: Long, userId: Long, type: String, amount: Int, reason: String) {
        dao.insertCorrection(
            CompetitionCorrectionEntity(competitionId = competitionId, userId = userId, type = type, amount = amount, reason = reason)
        )
    }

    /** Approves a correction and applies it to the user's most recent submission in this competition. */
    suspend fun approveCorrection(correction: CompetitionCorrectionEntity, modifiedAmount: Int?) {
        val amount = modifiedAmount ?: correction.amount
        val submissions = dao.observeUserSubmissions(correction.competitionId, correction.userId)
        // Apply to today's (or latest) submission; if none exists yet, create one.
        val today = todayEpochDay()
        val existing = dao.getSubmissionForDay(correction.competitionId, correction.userId, today)
        val delta = if (correction.type == "add") amount else -amount
        if (existing != null) {
            dao.updateSubmission(existing.copy(count = (existing.count + delta).coerceAtLeast(0)))
        } else {
            dao.insertSubmission(
                CompetitionSubmissionEntity(
                    competitionId = correction.competitionId,
                    userId = correction.userId,
                    epochDay = today,
                    count = delta.coerceAtLeast(0),
                )
            )
        }
        dao.updateCorrection(correction.copy(status = "approved", modifiedAmount = modifiedAmount))
    }

    suspend fun rejectCorrection(correction: CompetitionCorrectionEntity, reason: String) {
        dao.updateCorrection(correction.copy(status = "rejected", adminNote = reason))
    }

    fun observeAnnouncements(competitionId: Long) = dao.observeAnnouncements(competitionId)
    suspend fun createAnnouncement(entity: CompetitionAnnouncementEntity) = dao.insertAnnouncement(entity)
    suspend fun updateAnnouncement(entity: CompetitionAnnouncementEntity) = dao.updateAnnouncement(entity)
    suspend fun deleteAnnouncement(entity: CompetitionAnnouncementEntity) = dao.deleteAnnouncement(entity)

    fun observeNotes(competitionId: Long) = dao.observeNotes(competitionId)
    suspend fun createNote(entity: CompetitionNoteEntity) = dao.insertNote(entity)
    suspend fun updateNote(entity: CompetitionNoteEntity) = dao.updateNote(entity)
    suspend fun deleteNote(entity: CompetitionNoteEntity) = dao.deleteNote(entity)
}

fun competitionStatusLabel(entity: CompetitionEntity, today: Long): String = when {
    entity.status == "draft" -> "draft"
    entity.status == "archived" -> "archived"
    today < entity.startDateEpochDay -> "upcoming"
    today > entity.endDateEpochDay -> "ended"
    else -> "live"
}
