package com.sadaqayejariyah.app.data.sync

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * The offline outbox: one row per (competitionId, userId, epochDayLocal). Repeated offline
 * edits to the same local day collapse into a single row via [OnConflictStrategy.REPLACE] on
 * that composite key, instead of piling up duplicate pending submissions.
 *
 * [competitionId]/[userId] are the app's local Room ids (see CompetitionRepository/AuthRepository
 * for the local<->server id mapping); [competitionServerId] and [userServerId] are resolved and
 * cached here at write time so the sync worker doesn't need to re-resolve them (and can still
 * flush the outbox even if, e.g., the local user cache row was somehow removed).
 */
@Entity(tableName = "pending_submissions", primaryKeys = ["competitionId", "userId", "epochDayLocal"])
data class PendingSubmissionEntity(
    val competitionId: Long,
    val competitionServerId: String,
    val userId: Long,
    val userServerId: String,
    val epochDayLocal: Long,
    val count: Int,
    val clientSubmissionId: String,
    val createdAt: Long = System.currentTimeMillis(),
    /** Reason surfaced by the server the last time this row was rejected, if any. */
    val lastRejectionReason: String? = null,
)

@Dao
interface PendingSubmissionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PendingSubmissionEntity)

    /**
     * The not-yet-synced pending row for this (competition, user, day), if any. Callers building
     * an "unlimited" competition's next outbox write use this to accumulate [count] onto whatever
     * delta is still owed to the server, rather than [upsert] silently replacing it — see
     * CompetitionRepository.submitZikr.
     */
    @Query("SELECT * FROM pending_submissions WHERE competitionId = :competitionId AND userId = :userId AND epochDayLocal = :epochDayLocal")
    suspend fun getPending(competitionId: Long, userId: Long, epochDayLocal: Long): PendingSubmissionEntity?

    @Query("SELECT * FROM pending_submissions ORDER BY createdAt ASC")
    suspend fun getAll(): List<PendingSubmissionEntity>

    @Query("SELECT * FROM pending_submissions ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<PendingSubmissionEntity>>

    @Query("SELECT COUNT(*) FROM pending_submissions")
    fun observeCount(): Flow<Int>

    @Query("DELETE FROM pending_submissions WHERE competitionId = :competitionId AND userId = :userId AND epochDayLocal = :epochDayLocal")
    suspend fun delete(competitionId: Long, userId: Long, epochDayLocal: Long)

    @Query("UPDATE pending_submissions SET lastRejectionReason = :reason WHERE competitionId = :competitionId AND userId = :userId AND epochDayLocal = :epochDayLocal")
    suspend fun markRejected(competitionId: Long, userId: Long, epochDayLocal: Long, reason: String?)

    @Delete
    suspend fun deleteEntity(entity: PendingSubmissionEntity)
}
