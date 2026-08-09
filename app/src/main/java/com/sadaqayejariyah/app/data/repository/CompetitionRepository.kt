package com.sadaqayejariyah.app.data.repository

import com.sadaqayejariyah.app.core.util.todayEpochDay
import com.sadaqayejariyah.app.data.local.dao.CompetitionDao
import com.sadaqayejariyah.app.data.local.dao.DayCount
import com.sadaqayejariyah.app.data.local.dao.LeaderboardRow
import com.sadaqayejariyah.app.data.local.dao.UserDao
import com.sadaqayejariyah.app.data.local.entity.*
import com.sadaqayejariyah.app.data.remote.ApiResult
import com.sadaqayejariyah.app.data.remote.ApiService
import com.sadaqayejariyah.app.data.remote.dto.*
import com.sadaqayejariyah.app.data.remote.safeApiCall
import com.sadaqayejariyah.app.data.sync.PendingSubmissionDao
import com.sadaqayejariyah.app.data.sync.PendingSubmissionEntity
import com.sadaqayejariyah.app.data.sync.SyncScheduler
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

enum class LeaderboardPeriod { DAILY, WEEKLY, ALL_TIME }

sealed class SubmitResult {
    object Success : SubmitResult()
    object AlreadySubmittedToday : SubmitResult()
    object NotActive : SubmitResult()
}

/**
 * Competitions/participants/leaderboard/corrections/announcements are network-first read
 * caches on top of the existing Room tables (see CompetitionEntities.kt): fetch when online,
 * replace the local cache, return it; fall back to the last cached rows when offline. Zikr
 * submissions go through the offline outbox (see the data/sync package) instead — the user always sees
 * their own submission reflected instantly, synced in the background.
 *
 * Local rows keep the app's existing local Long ids (see UserEntity/CompetitionEntity.serverId
 * for the local<->server id mapping) so admin screens that were written against "a Room table of
 * users" keep working unchanged; every server user referenced by a competition response is
 * upserted into the local `users` table as a lightweight directory entry.
 */
@Singleton
class CompetitionRepository @Inject constructor(
    private val dao: CompetitionDao,
    private val userDao: UserDao,
    private val apiService: ApiService,
    private val authRepository: AuthRepository,
    private val pendingSubmissionDao: PendingSubmissionDao,
    private val syncScheduler: SyncScheduler,
) {
    // --- Local-cache reads (offline-safe; content is whatever was last successfully synced) ---
    fun observeActive(): Flow<List<CompetitionEntity>> = dao.observeAll()
    fun observeAllForAdmin(): Flow<List<CompetitionEntity>> = dao.observeAllIncludingArchived()
    fun observeById(id: Long): Flow<CompetitionEntity?> = dao.observeById(id)
    suspend fun getById(id: Long) = dao.getById(id)

    fun observeParticipants(competitionId: Long) = dao.observeParticipants(competitionId)
    fun observeParticipantCount(competitionId: Long) = dao.observeParticipantCount(competitionId)
    suspend fun isParticipant(competitionId: Long, userId: Long) = dao.getParticipant(competitionId, userId) != null

    fun observeUserSubmissions(competitionId: Long, userId: Long) = dao.observeUserSubmissions(competitionId, userId)
    fun observeAllSubmissions(competitionId: Long) = dao.observeAllSubmissions(competitionId)
    fun observeTotalSubmissionCount(competitionId: Long) = dao.observeTotalSubmissionCount(competitionId)
    fun observeCollectiveTotal(competitionId: Long) = dao.observeCollectiveTotal(competitionId)
    fun observeSubmissionsForToday(competitionId: Long) = dao.observeSubmissionsForDay(competitionId, todayEpochDay())

    fun observeCorrections(competitionId: Long) = dao.observeCorrections(competitionId)
    fun observePendingCorrections(competitionId: Long) = dao.observePendingCorrections(competitionId)
    fun observeUserCorrections(competitionId: Long, userId: Long) = dao.observeUserCorrections(competitionId, userId)

    fun observeAnnouncements(competitionId: Long) = dao.observeAnnouncements(competitionId)
    fun observeNotes(competitionId: Long) = dao.observeNotes(competitionId)

    // --- Network-first refresh triggers — ViewModels call these and observe the Flows above for content ---

    suspend fun refreshCompetitions(): ApiResult<Unit> {
        val result = safeApiCall { apiService.listCompetitions() }
        authRepository.handleUnauthorizedIfNeeded(result)
        if (result is ApiResult.Success) {
            result.data.forEach { upsertCompetition(it) }
        }
        return result.toUnit()
    }

    suspend fun refreshCompetitionDetail(competitionId: Long): ApiResult<Unit> {
        val serverId = dao.getById(competitionId)?.serverId ?: return ApiResult.UnknownError(null)
        val result = safeApiCall { apiService.getCompetition(serverId) }
        authRepository.handleUnauthorizedIfNeeded(result)
        if (result is ApiResult.Success) upsertCompetition(result.data)
        return result.toUnit()
    }

    suspend fun refreshParticipants(competitionId: Long): ApiResult<Unit> {
        val serverId = dao.getById(competitionId)?.serverId ?: return ApiResult.UnknownError(null)
        val result = safeApiCall { apiService.getParticipants(serverId) }
        authRepository.handleUnauthorizedIfNeeded(result)
        if (result is ApiResult.Success) {
            dao.clearParticipants(competitionId)
            result.data.forEach { p ->
                val localUserId = localUserIdFor(p.userId, p.name, p.phone)
                dao.upsertParticipant(
                    CompetitionParticipantEntity(
                        competitionId = competitionId,
                        userId = localUserId,
                        isBanned = p.isBanned,
                        joinedAt = parseIsoOrNow(p.joinedAt),
                    )
                )
            }
        }
        return result.toUnit()
    }

    /** Own submissions only — `/submissions/me` is the only submissions-read endpoint the spec exposes. */
    suspend fun refreshMySubmissions(competitionId: Long): ApiResult<Unit> {
        val comp = dao.getById(competitionId) ?: return ApiResult.UnknownError(null)
        val serverId = comp.serverId ?: return ApiResult.UnknownError(null)
        val result = safeApiCall { apiService.mySubmissions(serverId) }
        authRepository.handleUnauthorizedIfNeeded(result)
        if (result is ApiResult.Success) {
            result.data.forEach { sub ->
                val localUserId = localUserIdFor(sub.userId, null, null)
                val existing = dao.getSubmissionForDay(competitionId, localUserId, sub.epochDay)
                val entity = CompetitionSubmissionEntity(
                    id = existing?.id ?: 0,
                    serverId = sub.id,
                    competitionId = competitionId,
                    userId = localUserId,
                    epochDay = sub.epochDay,
                    count = sub.count,
                    pendingSync = false,
                )
                if (existing != null) dao.updateSubmission(entity) else dao.insertSubmission(entity)
            }
        }
        return result.toUnit()
    }

    suspend fun refreshCorrections(competitionId: Long): ApiResult<Unit> {
        val serverId = dao.getById(competitionId)?.serverId ?: return ApiResult.UnknownError(null)
        val result = safeApiCall { apiService.listCorrections(serverId) }
        authRepository.handleUnauthorizedIfNeeded(result)
        if (result is ApiResult.Success) {
            result.data.forEach { c ->
                val localUserId = localUserIdFor(c.userId, c.userName, null)
                val existing = dao.findCorrectionByServerId(c.id)
                val entity = CompetitionCorrectionEntity(
                    id = existing?.id ?: 0,
                    serverId = c.id,
                    competitionId = competitionId,
                    userId = localUserId,
                    targetEpochDay = c.targetEpochDay,
                    type = c.type,
                    amount = c.amount,
                    reason = c.reason,
                    status = c.status,
                    adminNote = c.adminNote ?: "",
                    modifiedAmount = c.modifiedAmount,
                    createdAt = parseIsoOrNow(c.createdAt),
                )
                if (existing != null) dao.updateCorrection(entity) else dao.insertCorrection(entity)
            }
        }
        return result.toUnit()
    }

    suspend fun refreshAnnouncements(competitionId: Long): ApiResult<Unit> {
        val serverId = dao.getById(competitionId)?.serverId ?: return ApiResult.UnknownError(null)
        val result = safeApiCall { apiService.listAnnouncements(serverId) }
        authRepository.handleUnauthorizedIfNeeded(result)
        if (result is ApiResult.Success) {
            result.data.forEach { a ->
                val existing = dao.findAnnouncementByServerId(a.id)
                val entity = CompetitionAnnouncementEntity(
                    id = existing?.id ?: 0,
                    serverId = a.id,
                    competitionId = competitionId,
                    titleEn = a.title,
                    titleBn = a.title,
                    bodyEn = a.body,
                    bodyBn = a.body,
                    sendPush = a.sendPush,
                    createdAt = parseIsoOrNow(a.createdAt),
                )
                if (existing != null) dao.updateAnnouncement(entity) else dao.insertAnnouncement(entity)
            }
        }
        return result.toUnit()
    }

    /** Network-first with a cache fallback; also refreshes the cache as a side effect when online. */
    suspend fun leaderboard(competitionId: Long, period: LeaderboardPeriod): List<LeaderboardRow> {
        val periodParam = period.toWireValue()
        val serverId = dao.getById(competitionId)?.serverId
        if (serverId != null) {
            val result = safeApiCall { apiService.leaderboard(serverId, periodParam) }
            authRepository.handleUnauthorizedIfNeeded(result)
            if (result is ApiResult.Success) {
                dao.clearLeaderboardCache(competitionId, periodParam)
                dao.insertLeaderboardEntries(
                    result.data.map { entry ->
                        val localUserId = localUserIdFor(entry.userId, entry.name, null)
                        CompetitionLeaderboardEntryEntity(
                            competitionId = competitionId,
                            period = periodParam,
                            rank = entry.rank,
                            userId = localUserId,
                            total = entry.total,
                        )
                    }
                )
            }
        }
        val cached = dao.getLeaderboardCache(competitionId, periodParam)
        if (cached.isNotEmpty()) return cached.map { LeaderboardRow(it.userId, it.total) }

        // Nothing ever synced (e.g. first launch offline) — best-effort local aggregate over
        // whatever submissions this device happens to have cached.
        val today = todayEpochDay()
        val from = when (period) {
            LeaderboardPeriod.DAILY -> today
            LeaderboardPeriod.WEEKLY -> today - 6
            LeaderboardPeriod.ALL_TIME -> Long.MIN_VALUE
        }
        return dao.leaderboard(competitionId, from, today).sortedByDescending { it.total }
    }

    suspend fun dailyTotals(competitionId: Long): List<DayCount> = dao.dailyTotals(competitionId)

    // --- Join / submit (user actions — submit is optimistic + offline-outbox) ---

    suspend fun join(competitionId: Long, userId: Long): ApiResult<Unit> {
        val serverId = dao.getById(competitionId)?.serverId ?: return ApiResult.UnknownError(null)
        val result = safeApiCall { apiService.joinCompetition(serverId) }
        authRepository.handleUnauthorizedIfNeeded(result)
        if (result is ApiResult.Success) {
            dao.join(CompetitionParticipantEntity(competitionId, userId))
            dao.getById(competitionId)?.let { dao.update(it.copy(isJoined = true)) }
        }
        return result.toUnit()
    }

    /**
     * Optimistic + offline-first: writes the local cache row and the outbox row synchronously,
     * then kicks the sync worker — never blocks on network. [competition] must be the local
     * cached entity (used only for the once/unlimited + live-state gating already done locally).
     *
     * What [count] means depends on `competition.dailySubmissionLimit` (see BACKEND_API_SPEC.md
     * § "Daily submission limit semantics" for the full reasoning):
     *  - `"once"`: [count] is the caller's total for today, written once. A second call for the
     *    same day never reaches this far — the check above returns [SubmitResult.AlreadySubmittedToday]
     *    first. The server enforces this too (409 ALREADY_SUBMITTED_TODAY) as the multi-device
     *    backstop for whatever this purely-local check can't see (a submission already made from
     *    another device today).
     *  - `"unlimited"`: [count] is an INCREMENT — "how many just now" — not a replacement total.
     *    It's added to both the locally cached display total and the not-yet-synced outbox delta,
     *    matching the server's atomic `count = count + $new`. Two submissions of 33 today must
     *    show 66, online or offline, synced or not.
     */
    suspend fun submitZikr(competition: CompetitionEntity, userId: Long, count: Int): SubmitResult {
        val today = todayEpochDay()
        if (competitionStatusLabel(competition, today) != "live") return SubmitResult.NotActive

        val isUnlimited = competition.dailySubmissionLimit == "unlimited"
        val existing = dao.getSubmissionForDay(competition.id, userId, today)
        if (existing != null && !isUnlimited) return SubmitResult.AlreadySubmittedToday

        val newDisplayCount = if (isUnlimited) (existing?.count ?: 0) + count else count
        val entity = CompetitionSubmissionEntity(
            id = existing?.id ?: 0,
            serverId = existing?.serverId,
            competitionId = competition.id,
            userId = userId,
            epochDay = today,
            count = newDisplayCount,
            pendingSync = true,
        )
        if (existing != null) dao.updateSubmission(entity) else dao.insertSubmission(entity)

        val competitionServerId = competition.serverId
        val userServerId = userDao.findById(userId)?.serverId
        if (competitionServerId != null && userServerId != null) {
            // For "unlimited", accumulate onto whatever delta this day's outbox row already owes
            // the server — [upsert] replaces by (competitionId,userId,epochDayLocal), so without
            // this a second offline submission the same day would overwrite the first one's
            // pending delta instead of adding to it, silently losing it once synced.
            val newPendingCount = if (isUnlimited) {
                val existingPending = pendingSubmissionDao.getPending(competition.id, userId, today)
                (existingPending?.count ?: 0) + count
            } else {
                count
            }
            pendingSubmissionDao.upsert(
                PendingSubmissionEntity(
                    competitionId = competition.id,
                    competitionServerId = competitionServerId,
                    userId = userId,
                    userServerId = userServerId,
                    epochDayLocal = today,
                    count = newPendingCount,
                    clientSubmissionId = UUID.randomUUID().toString(),
                )
            )
            syncScheduler.requestImmediateSync()
        }
        return SubmitResult.Success
    }

    suspend fun requestCorrection(competitionId: Long, userId: Long, type: String, amount: Int, reason: String): ApiResult<Unit> {
        val serverId = dao.getById(competitionId)?.serverId ?: return ApiResult.UnknownError(null)
        val targetEpochDay = todayEpochDay()
        val result = safeApiCall {
            apiService.createCorrection(serverId, CorrectionCreateRequestDto(targetEpochDay, type, amount, reason))
        }
        authRepository.handleUnauthorizedIfNeeded(result)
        if (result is ApiResult.Success) {
            dao.insertCorrection(
                CompetitionCorrectionEntity(
                    serverId = result.data.id,
                    competitionId = competitionId,
                    userId = userId,
                    targetEpochDay = targetEpochDay,
                    type = type,
                    amount = amount,
                    reason = reason,
                )
            )
        }
        return result.toUnit()
    }

    // --- Admin actions — require connectivity, called directly, no offline queueing ---

    suspend fun create(entity: CompetitionEntity): ApiResult<Long> {
        val result = safeApiCall { apiService.createCompetition(entity.toCreateRequest()) }
        authRepository.handleUnauthorizedIfNeeded(result)
        return when (result) {
            is ApiResult.Success -> ApiResult.Success(upsertCompetition(result.data))
            is ApiResult.KnownError -> result
            is ApiResult.NetworkError -> result
            is ApiResult.UnknownError -> result
        }
    }

    suspend fun update(entity: CompetitionEntity): ApiResult<Unit> {
        val serverId = entity.serverId ?: return ApiResult.UnknownError(null)
        val result = safeApiCall { apiService.updateCompetition(serverId, entity.toCreateRequest()) }
        authRepository.handleUnauthorizedIfNeeded(result)
        if (result is ApiResult.Success) upsertCompetition(result.data, preserveLocalOnly = entity)
        return result.toUnit()
    }

    suspend fun archive(entity: CompetitionEntity): ApiResult<Unit> {
        val serverId = entity.serverId ?: return ApiResult.UnknownError(null)
        val result = safeApiCall { apiService.archiveCompetition(serverId) }
        authRepository.handleUnauthorizedIfNeeded(result)
        if (result is ApiResult.Success) upsertCompetition(result.data, preserveLocalOnly = entity)
        return result.toUnit()
    }

    /** No DELETE endpoint in the spec (only archive) — removes the local cache row only. */
    suspend fun delete(entity: CompetitionEntity) = dao.delete(entity)

    suspend fun setBanned(competitionId: Long, userId: Long, banned: Boolean): ApiResult<Unit> {
        val competitionServerId = dao.getById(competitionId)?.serverId ?: return ApiResult.UnknownError(null)
        val userServerId = userDao.findById(userId)?.serverId ?: return ApiResult.UnknownError(null)
        val result = safeApiCall { apiService.banParticipant(competitionServerId, userServerId, BanRequestDto(banned)) }
        authRepository.handleUnauthorizedIfNeeded(result)
        if (result is ApiResult.Success) dao.setBanned(competitionId, userId, banned)
        return result.toUnit()
    }

    /** Admin manual score override — `newCount` replaces (not adds to) the target day's count. */
    suspend fun adjustSubmissionForToday(competitionId: Long, userId: Long, newCount: Int, reason: String? = null): ApiResult<Unit> {
        val competitionServerId = dao.getById(competitionId)?.serverId ?: return ApiResult.UnknownError(null)
        val userServerId = userDao.findById(userId)?.serverId ?: return ApiResult.UnknownError(null)
        val today = todayEpochDay()
        val result = safeApiCall {
            apiService.adminAdjustSubmission(competitionServerId, AdjustRequestDto(userServerId, today, newCount.coerceAtLeast(0), reason))
        }
        authRepository.handleUnauthorizedIfNeeded(result)
        if (result is ApiResult.Success) {
            val existing = dao.getSubmissionForDay(competitionId, userId, today)
            val entity = CompetitionSubmissionEntity(
                id = existing?.id ?: 0, serverId = result.data.id, competitionId = competitionId,
                userId = userId, epochDay = today, count = newCount.coerceAtLeast(0),
            )
            if (existing != null) dao.updateSubmission(entity) else dao.insertSubmission(entity)
        }
        return result.toUnit()
    }

    suspend fun approveCorrection(correction: CompetitionCorrectionEntity, modifiedAmount: Int?): ApiResult<Unit> {
        val competitionServerId = dao.getById(correction.competitionId)?.serverId ?: return ApiResult.UnknownError(null)
        val correctionServerId = correction.serverId ?: return ApiResult.UnknownError(null)
        val result = safeApiCall {
            apiService.approveCorrection(competitionServerId, correctionServerId, CorrectionApproveRequestDto(modifiedAmount))
        }
        authRepository.handleUnauthorizedIfNeeded(result)
        if (result is ApiResult.Success) {
            dao.updateCorrection(correction.copy(status = "approved", modifiedAmount = modifiedAmount))
        }
        return result.toUnit()
    }

    suspend fun rejectCorrection(correction: CompetitionCorrectionEntity, reason: String): ApiResult<Unit> {
        val competitionServerId = dao.getById(correction.competitionId)?.serverId ?: return ApiResult.UnknownError(null)
        val correctionServerId = correction.serverId ?: return ApiResult.UnknownError(null)
        val result = safeApiCall {
            apiService.rejectCorrection(competitionServerId, correctionServerId, CorrectionRejectRequestDto(reason))
        }
        authRepository.handleUnauthorizedIfNeeded(result)
        if (result is ApiResult.Success) {
            dao.updateCorrection(correction.copy(status = "rejected", adminNote = reason))
        }
        return result.toUnit()
    }

    suspend fun createAnnouncement(entity: CompetitionAnnouncementEntity): ApiResult<Unit> {
        val competitionServerId = dao.getById(entity.competitionId)?.serverId ?: return ApiResult.UnknownError(null)
        val result = safeApiCall {
            apiService.createAnnouncement(competitionServerId, AnnouncementCreateRequestDto(entity.titleEn, entity.bodyEn, entity.sendPush))
        }
        authRepository.handleUnauthorizedIfNeeded(result)
        if (result is ApiResult.Success) {
            dao.insertAnnouncement(entity.copy(serverId = result.data.id))
        }
        return result.toUnit()
    }

    suspend fun deleteAnnouncement(entity: CompetitionAnnouncementEntity): ApiResult<Unit> {
        val competitionServerId = dao.getById(entity.competitionId)?.serverId ?: return ApiResult.UnknownError(null)
        val announcementServerId = entity.serverId ?: run {
            // Never synced (shouldn't normally happen) — just drop it locally.
            dao.deleteAnnouncement(entity)
            return ApiResult.Success(Unit)
        }
        val result = safeApiCall { apiService.deleteAnnouncement(competitionServerId, announcementServerId) }
        authRepository.handleUnauthorizedIfNeeded(result)
        if (result is ApiResult.Success) dao.deleteAnnouncement(entity)
        return result.toUnit()
    }

    // --- Notes: admin-only local scratch pad, not part of the v1 API (see BACKEND_API_SPEC.md — no note endpoints defined) ---
    suspend fun createNote(entity: CompetitionNoteEntity) = dao.insertNote(entity)
    suspend fun updateNote(entity: CompetitionNoteEntity) = dao.updateNote(entity)
    suspend fun deleteNote(entity: CompetitionNoteEntity) = dao.deleteNote(entity)

    // --- Mapping helpers ---

    private suspend fun upsertCompetition(dto: CompetitionDto, preserveLocalOnly: CompetitionEntity? = null): Long {
        val existing = preserveLocalOnly ?: dao.getByServerId(dto.id)
        val start = runCatching { LocalDate.parse(dto.startDate).toEpochDay() }.getOrDefault(existing?.startDateEpochDay ?: todayEpochDay())
        val end = runCatching { LocalDate.parse(dto.endDate).toEpochDay() }.getOrDefault(existing?.endDateEpochDay ?: todayEpochDay())
        val entity = CompetitionEntity(
            id = existing?.id ?: 0,
            serverId = dto.id,
            titleEn = dto.title,
            titleBn = dto.title,
            shortDescEn = existing?.shortDescEn ?: "",
            shortDescBn = existing?.shortDescBn ?: "",
            descriptionEn = dto.description ?: "",
            descriptionBn = dto.description ?: "",
            imageUri = dto.bannerImageUrl,
            prizeEn = existing?.prizeEn ?: "",
            prizeBn = existing?.prizeBn ?: "",
            notesEn = existing?.notesEn ?: "",
            notesBn = existing?.notesBn ?: "",
            startDateEpochDay = start,
            endDateEpochDay = end,
            dailySubmissionLimit = dto.dailySubmissionLimit,
            status = dto.adminState,
            allowLateSubmissions = dto.allowLateSubmissions,
            lateGraceDays = dto.lateGraceDays,
            leaderboardVisibility = dto.leaderboardVisibility,
            minCountToAppear = dto.minCountToAppear ?: 0,
            collectiveTarget = existing?.collectiveTarget ?: 0,
            createdBy = existing?.createdBy,
            createdAt = existing?.createdAt ?: System.currentTimeMillis(),
            isJoined = dto.isParticipant ?: existing?.isJoined ?: false,
            syncedAt = System.currentTimeMillis(),
        )
        return if (existing != null && existing.id != 0L) {
            dao.update(entity)
            existing.id
        } else {
            dao.insert(entity)
        }
    }

    private fun CompetitionEntity.toCreateRequest() = CompetitionCreateRequestDto(
        title = titleEn,
        description = descriptionEn,
        bannerImageUrl = imageUri,
        startDate = LocalDate.ofEpochDay(startDateEpochDay).toString(),
        endDate = LocalDate.ofEpochDay(endDateEpochDay).toString(),
        dailySubmissionLimit = dailySubmissionLimit,
        allowLateSubmissions = allowLateSubmissions,
        lateGraceDays = lateGraceDays,
        minCountToAppear = minCountToAppear.takeIf { it > 0 },
        leaderboardVisibility = leaderboardVisibility,
        adminState = status,
    )

    /** Finds-or-creates the local directory row for a server user id, so admin/leaderboard/participant screens can join against a stable local Long id exactly as before. */
    private suspend fun localUserIdFor(serverUserId: String, name: String?, phone: String?): Long {
        val existing = userDao.findByServerId(serverUserId)
        if (existing != null) return existing.id
        val saved = authRepository.upsertLocalUser(
            UserDto(id = serverUserId, phone = phone ?: "", name = name ?: "Unknown", role = "user", isBlocked = false),
            null, null,
        )
        return saved.id
    }

    private fun parseIsoOrNow(iso: String?): Long = iso?.let { runCatching { java.time.Instant.parse(it).toEpochMilli() }.getOrNull() }
        ?: System.currentTimeMillis()
}

private fun LeaderboardPeriod.toWireValue(): String = when (this) {
    LeaderboardPeriod.DAILY -> "daily"
    LeaderboardPeriod.WEEKLY -> "weekly"
    LeaderboardPeriod.ALL_TIME -> "all_time"
}

private fun <T> ApiResult<T>.toUnit(): ApiResult<Unit> = when (this) {
    is ApiResult.Success -> ApiResult.Success(Unit)
    is ApiResult.KnownError -> this
    is ApiResult.NetworkError -> this
    is ApiResult.UnknownError -> this
}

/**
 * Canonical competition state, mirroring computeCompetitionState() in BACKEND_API_SPEC.md —
 * used both for local submission gating and display while relying on the cached row (the
 * authoritative version of this lives server-side; this is the offline-safe approximation).
 */
fun competitionStatusLabel(entity: CompetitionEntity, today: Long): String = when {
    entity.status == "draft" -> "draft"
    entity.status == "archived" -> "archived"
    today < entity.startDateEpochDay -> "upcoming"
    today > entity.endDateEpochDay + (if (entity.allowLateSubmissions) entity.lateGraceDays else 0) -> "ended"
    else -> "live"
}
