package com.sadaqayejariyah.app.data.local.dao

import androidx.room.*
import com.sadaqayejariyah.app.data.local.entity.*
import kotlinx.coroutines.flow.Flow

data class LeaderboardRow(val userId: Long, val total: Int)

@Dao
interface CompetitionDao {
    // --- Competitions ---
    @Query("SELECT * FROM competitions WHERE status != 'archived' ORDER BY startDateEpochDay DESC")
    fun observeAll(): Flow<List<CompetitionEntity>>

    @Query("SELECT * FROM competitions ORDER BY startDateEpochDay DESC")
    fun observeAllIncludingArchived(): Flow<List<CompetitionEntity>>

    @Query("SELECT * FROM competitions WHERE id = :id")
    fun observeById(id: Long): Flow<CompetitionEntity?>

    @Query("SELECT * FROM competitions WHERE id = :id")
    suspend fun getById(id: Long): CompetitionEntity?

    @Query("SELECT * FROM competitions WHERE serverId = :serverId LIMIT 1")
    suspend fun getByServerId(serverId: String): CompetitionEntity?

    @Insert
    suspend fun insert(entity: CompetitionEntity): Long

    @Update
    suspend fun update(entity: CompetitionEntity)

    @Delete
    suspend fun delete(entity: CompetitionEntity)

    // --- Participants ---
    @Query("SELECT * FROM competition_participants WHERE competitionId = :competitionId")
    fun observeParticipants(competitionId: Long): Flow<List<CompetitionParticipantEntity>>

    @Query("SELECT * FROM competition_participants WHERE competitionId = :competitionId AND userId = :userId LIMIT 1")
    suspend fun getParticipant(competitionId: Long, userId: Long): CompetitionParticipantEntity?

    @Query("SELECT COUNT(*) FROM competition_participants WHERE competitionId = :competitionId")
    fun observeParticipantCount(competitionId: Long): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun join(entity: CompetitionParticipantEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertParticipant(entity: CompetitionParticipantEntity)

    @Query("DELETE FROM competition_participants WHERE competitionId = :competitionId")
    suspend fun clearParticipants(competitionId: Long)

    @Query("UPDATE competition_participants SET isBanned = :banned WHERE competitionId = :competitionId AND userId = :userId")
    suspend fun setBanned(competitionId: Long, userId: Long, banned: Boolean)

    // --- Submissions ---
    @Query("SELECT * FROM competition_submissions WHERE competitionId = :competitionId AND userId = :userId ORDER BY epochDay DESC")
    fun observeUserSubmissions(competitionId: Long, userId: Long): Flow<List<CompetitionSubmissionEntity>>

    @Query("SELECT * FROM competition_submissions WHERE competitionId = :competitionId AND userId = :userId AND epochDay = :epochDay LIMIT 1")
    suspend fun getSubmissionForDay(competitionId: Long, userId: Long, epochDay: Long): CompetitionSubmissionEntity?

    @Insert
    suspend fun insertSubmission(entity: CompetitionSubmissionEntity): Long

    @Update
    suspend fun updateSubmission(entity: CompetitionSubmissionEntity)

    @Query("SELECT * FROM competition_submissions WHERE competitionId = :competitionId ORDER BY submittedAt DESC")
    fun observeAllSubmissions(competitionId: Long): Flow<List<CompetitionSubmissionEntity>>

    @Query("SELECT * FROM competition_submissions WHERE competitionId = :competitionId AND epochDay = :epochDay ORDER BY submittedAt DESC")
    fun observeSubmissionsForDay(competitionId: Long, epochDay: Long): Flow<List<CompetitionSubmissionEntity>>

    @Query("SELECT COUNT(*) FROM competition_submissions WHERE competitionId = :competitionId")
    fun observeTotalSubmissionCount(competitionId: Long): Flow<Int>

    @Query("SELECT COALESCE(SUM(count),0) FROM competition_submissions WHERE competitionId = :competitionId AND status = 'approved'")
    fun observeCollectiveTotal(competitionId: Long): Flow<Int>

    @Query("SELECT userId, SUM(count) as total FROM competition_submissions WHERE competitionId = :competitionId AND status = 'approved' AND epochDay BETWEEN :from AND :to GROUP BY userId ORDER BY total DESC")
    suspend fun leaderboard(competitionId: Long, from: Long, to: Long): List<LeaderboardRow>

    @Query("SELECT epochDay, SUM(count) as total FROM competition_submissions WHERE competitionId = :competitionId AND status='approved' GROUP BY epochDay ORDER BY epochDay ASC")
    suspend fun dailyTotals(competitionId: Long): List<DayCount>

    // --- Corrections ---
    @Query("SELECT * FROM competition_corrections WHERE competitionId = :competitionId ORDER BY createdAt DESC")
    fun observeCorrections(competitionId: Long): Flow<List<CompetitionCorrectionEntity>>

    @Query("SELECT * FROM competition_corrections WHERE competitionId = :competitionId AND status = 'pending' ORDER BY createdAt DESC")
    fun observePendingCorrections(competitionId: Long): Flow<List<CompetitionCorrectionEntity>>

    @Query("SELECT * FROM competition_corrections WHERE competitionId = :competitionId AND userId = :userId ORDER BY createdAt DESC")
    fun observeUserCorrections(competitionId: Long, userId: Long): Flow<List<CompetitionCorrectionEntity>>

    @Insert
    suspend fun insertCorrection(entity: CompetitionCorrectionEntity): Long

    @Update
    suspend fun updateCorrection(entity: CompetitionCorrectionEntity)

    @Query("SELECT * FROM competition_corrections WHERE serverId = :serverId LIMIT 1")
    suspend fun findCorrectionByServerId(serverId: String): CompetitionCorrectionEntity?

    // --- Announcements ---
    @Query("SELECT * FROM competition_announcements WHERE competitionId = :competitionId ORDER BY isPinned DESC, createdAt DESC")
    fun observeAnnouncements(competitionId: Long): Flow<List<CompetitionAnnouncementEntity>>

    @Insert
    suspend fun insertAnnouncement(entity: CompetitionAnnouncementEntity): Long

    @Update
    suspend fun updateAnnouncement(entity: CompetitionAnnouncementEntity)

    @Delete
    suspend fun deleteAnnouncement(entity: CompetitionAnnouncementEntity)

    @Query("SELECT * FROM competition_announcements WHERE serverId = :serverId LIMIT 1")
    suspend fun findAnnouncementByServerId(serverId: String): CompetitionAnnouncementEntity?

    // --- Notes ---
    @Query("SELECT * FROM competition_notes WHERE competitionId = :competitionId ORDER BY startDateEpochDay DESC")
    fun observeNotes(competitionId: Long): Flow<List<CompetitionNoteEntity>>

    @Insert
    suspend fun insertNote(entity: CompetitionNoteEntity): Long

    @Update
    suspend fun updateNote(entity: CompetitionNoteEntity)

    @Delete
    suspend fun deleteNote(entity: CompetitionNoteEntity)

    // --- Leaderboard cache (network-first read cache, replaced wholesale on each refresh) ---
    @Query("DELETE FROM competition_leaderboard_cache WHERE competitionId = :competitionId AND period = :period")
    suspend fun clearLeaderboardCache(competitionId: Long, period: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLeaderboardEntries(entries: List<CompetitionLeaderboardEntryEntity>)

    @Query("SELECT * FROM competition_leaderboard_cache WHERE competitionId = :competitionId AND period = :period ORDER BY rank ASC")
    suspend fun getLeaderboardCache(competitionId: Long, period: String): List<CompetitionLeaderboardEntryEntity>
}
