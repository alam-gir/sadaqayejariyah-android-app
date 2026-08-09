package com.sadaqayejariyah.app.data.repository

import com.sadaqayejariyah.app.data.local.dao.AlertDao
import com.sadaqayejariyah.app.data.local.entity.AlertEntity
import com.sadaqayejariyah.app.data.remote.ApiResult
import com.sadaqayejariyah.app.data.remote.ApiService
import com.sadaqayejariyah.app.data.remote.dto.AlertCreateRequestDto
import com.sadaqayejariyah.app.data.remote.dto.AlertDismissRequestDto
import com.sadaqayejariyah.app.data.remote.dto.AlertDto
import com.sadaqayejariyah.app.data.remote.map
import com.sadaqayejariyah.app.data.remote.safeApiCall
import kotlinx.coroutines.flow.Flow
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import java.time.Instant
import java.util.Collections
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Alerts are admin-authored popup broadcasts (BACKEND_API_SPEC.md § Alert endpoints). Two very
 * different read paths live here on purpose:
 *
 *  - The admin's history list (`GET /api/admin/alerts`) is a network-first read cache on top of
 *    Room ([AlertEntity]/[AlertDao]) — exactly [BlogRepository]'s pattern. Admin mutations
 *    (create/update/deactivate/delete) require connectivity and surface [ApiResult] errors
 *    rather than silently no-opping, mirroring [CompetitionRepository]'s admin methods.
 *  - The user-facing "what's eligible to show me right now" check (`GET /api/alerts/active`) is
 *    deliberately NOT cached locally: eligibility depends on server-side dismissal state
 *    (alert_dismissals) that only the server can evaluate, so there's nothing meaningful to show
 *    from a stale local copy if there's no connectivity to check against.
 *
 * Session-suppression: if the dismiss API call fails (e.g. offline), we still don't want the
 * popup to immediately reappear on the next in-app navigation within the same process lifetime.
 * A plain in-memory `Set<String>` on this singleton is enough for that — it's intentionally NOT
 * persisted (no Room table, no DataStore): it only needs to survive for the lifetime of this
 * process (matches "session" as used by the popup host, which itself only checks once per app
 * session/resume), and a real Room table would need its own cleanup/expiry logic for something
 * that's supposed to reset on every fresh launch anyway. When connectivity returns, the next
 * `GET /api/alerts/active` call is the real source of truth and reconciles this away regardless.
 */
@Singleton
class AlertRepository @Inject constructor(
    private val alertDao: AlertDao,
    private val apiService: ApiService,
    private val authRepository: AuthRepository,
) {
    /** Alert ids shown-and-dismissed already this app process — see class doc. */
    private val sessionSuppressed: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())

    fun isSuppressedThisSession(alertId: String): Boolean = sessionSuppressed.contains(alertId)

    // --- Local-cache reads (admin history; offline-safe) ---
    fun observeAllForAdmin(): Flow<List<AlertEntity>> = alertDao.observeAll()
    fun observeById(id: Long): Flow<AlertEntity?> = alertDao.observeById(id)
    suspend fun getById(id: Long): AlertEntity? = alertDao.getById(id)

    suspend fun refreshAdminList(): ApiResult<Unit> {
        val result = safeApiCall { apiService.adminListAlerts() }
        authRepository.handleUnauthorizedIfNeeded(result)
        if (result is ApiResult.Success) {
            result.data.forEach { upsert(it) }
        }
        return result.toUnit()
    }

    // --- User-facing eligibility check — plain network call, no local cache (see class doc) ---
    suspend fun fetchActiveAlerts(): ApiResult<List<AlertDto>> {
        val result = safeApiCall { apiService.activeAlerts() }
        authRepository.handleUnauthorizedIfNeeded(result)
        return result.map { list -> list.filterNot { sessionSuppressed.contains(it.id) } }
    }

    /** Always resolves to a definite outcome for the caller (queue advances either way); on failure the alert is session-suppressed so it doesn't loop, but the failure is still reported. */
    suspend fun dismiss(alertId: String, dontShowAgain: Boolean): ApiResult<Unit> {
        val result = safeApiCall { apiService.dismissAlert(alertId, AlertDismissRequestDto(dontShowAgain)) }
        authRepository.handleUnauthorizedIfNeeded(result)
        if (result !is ApiResult.Success) {
            sessionSuppressed.add(alertId)
        }
        return result.toUnit()
    }

    // --- Admin CRUD — require connectivity, called directly, no offline queueing (mirrors BlogRepository) ---

    suspend fun create(entity: AlertEntity): ApiResult<Long> {
        val result = safeApiCall { apiService.adminCreateAlert(entity.toCreateRequest()) }
        authRepository.handleUnauthorizedIfNeeded(result)
        return when (result) {
            is ApiResult.Success -> ApiResult.Success(upsert(result.data))
            is ApiResult.KnownError -> result
            is ApiResult.NetworkError -> result
            is ApiResult.UnknownError -> result
        }
    }

    suspend fun update(entity: AlertEntity): ApiResult<Unit> {
        val serverId = entity.serverId ?: return ApiResult.UnknownError(null)
        val result = safeApiCall { apiService.adminUpdateAlert(serverId, entity.toCreateRequest()) }
        authRepository.handleUnauthorizedIfNeeded(result)
        if (result is ApiResult.Success) upsert(result.data, preserveLocalOnly = entity)
        return result.toUnit()
    }

    suspend fun deactivate(entity: AlertEntity): ApiResult<Unit> {
        val serverId = entity.serverId ?: return ApiResult.UnknownError(null)
        val result = safeApiCall { apiService.adminDeactivateAlert(serverId) }
        authRepository.handleUnauthorizedIfNeeded(result)
        if (result is ApiResult.Success) upsert(result.data, preserveLocalOnly = entity)
        return result.toUnit()
    }

    suspend fun delete(entity: AlertEntity): ApiResult<Unit> {
        val serverId = entity.serverId ?: run {
            // Never synced (e.g. an unsaved "use as template" draft) — just drop it locally.
            alertDao.delete(entity)
            return ApiResult.Success(Unit)
        }
        val result = safeApiCall { apiService.adminDeleteAlert(serverId) }
        authRepository.handleUnauthorizedIfNeeded(result)
        if (result is ApiResult.Success) alertDao.delete(entity)
        return result.toUnit()
    }

    // --- Image upload (generic endpoint; used by the alert image picker) ---

    suspend fun uploadImage(file: File): ApiResult<String> {
        val requestBody = file.asRequestBody("image/jpeg".toMediaType())
        val part = MultipartBody.Part.createFormData("image", file.name, requestBody)
        val result = safeApiCall { apiService.uploadImage(part) }
        authRepository.handleUnauthorizedIfNeeded(result)
        return result.map { it.url }
    }

    // --- Mapping helpers ---

    private suspend fun upsert(dto: AlertDto, preserveLocalOnly: AlertEntity? = null): Long {
        val existing = preserveLocalOnly ?: alertDao.getByServerId(dto.id)
        val entity = AlertEntity(
            id = existing?.id ?: 0,
            serverId = dto.id,
            title = dto.title ?: "",
            message = dto.message ?: "",
            imageUrl = dto.imageUrl,
            frequency = dto.frequency,
            startAtMillis = parseIsoOrFallback(dto.startAt, existing?.startAtMillis) ?: System.currentTimeMillis(),
            endAtMillis = dto.endAt?.let { parseIsoOrFallback(it, null) },
            isActive = dto.isActive,
            state = dto.state ?: existing?.state ?: "scheduled",
            createdBy = dto.createdBy ?: existing?.createdBy,
            createdAt = parseIsoOrFallback(dto.createdAt, existing?.createdAt) ?: System.currentTimeMillis(),
            updatedAt = parseIsoOrFallback(dto.updatedAt, existing?.updatedAt) ?: System.currentTimeMillis(),
            syncedAt = System.currentTimeMillis(),
        )
        return if (existing != null && existing.id != 0L) {
            alertDao.update(entity)
            existing.id
        } else {
            alertDao.insert(entity)
        }
    }

    private fun AlertEntity.toCreateRequest() = AlertCreateRequestDto(
        title = title.ifBlank { null },
        message = message.ifBlank { null },
        imageUrl = imageUrl,
        frequency = frequency,
        startAt = Instant.ofEpochMilli(startAtMillis).toString(),
        endAt = endAtMillis?.let { Instant.ofEpochMilli(it).toString() },
        isActive = isActive,
    )

    private fun parseIsoOrFallback(iso: String?, fallback: Long?): Long? =
        iso?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() } ?: fallback
}

private fun <T> ApiResult<T>.toUnit(): ApiResult<Unit> = when (this) {
    is ApiResult.Success -> ApiResult.Success(Unit)
    is ApiResult.KnownError -> this
    is ApiResult.NetworkError -> this
    is ApiResult.UnknownError -> this
}
