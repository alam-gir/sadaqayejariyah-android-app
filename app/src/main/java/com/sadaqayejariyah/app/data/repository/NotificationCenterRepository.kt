package com.sadaqayejariyah.app.data.repository

import com.sadaqayejariyah.app.data.local.dao.NotificationDao
import com.sadaqayejariyah.app.data.local.entity.NotificationEntity
import com.sadaqayejariyah.app.data.remote.ApiResult
import com.sadaqayejariyah.app.data.remote.ApiService
import com.sadaqayejariyah.app.data.remote.dto.NotificationDto
import com.sadaqayejariyah.app.data.remote.safeApiCall
import com.sadaqayejariyah.app.notification.NotificationDeepLinks
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Network-first read cache on top of the local `app_notifications` Room table (see
 * [NotificationEntity]/[NotificationDao]), following the exact pattern [BlogRepository]/
 * [AlertRepository] already established: fetch from `GET /api/notifications`, upsert into the
 * local cache (mapping the server UUID to the local Long id via [NotificationEntity.serverId],
 * same as everywhere else), and always return a Room-backed [Flow] so the UI keeps observing
 * reactively — including whatever was last cached when offline.
 *
 * Cached rows are scoped to whichever local user was logged in when [refresh] ran: the server
 * already filters `GET /api/notifications` down to "targeted at me or broadcast", but the DTO
 * itself doesn't say which — writing every row with `userId = <that user's local id>` (never
 * null) is what keeps a second account logging in on the same device from seeing the first
 * account's targeted rows, while still matching [NotificationDao.observeForUser]'s
 * `userId IS NULL OR userId = :userId` filter correctly for the user who actually fetched them.
 */
@Singleton
class NotificationCenterRepository @Inject constructor(
    private val notificationDao: NotificationDao,
    private val apiService: ApiService,
    private val authRepository: AuthRepository,
    private val deepLinks: NotificationDeepLinks,
) {
    fun observeForUser(userId: Long?): Flow<List<NotificationEntity>> = notificationDao.observeForUser(userId)
    fun observeUnreadCount(userId: Long?): Flow<Int> = notificationDao.observeUnreadCount(userId)

    suspend fun refresh(userId: Long?, page: Int = 1, pageSize: Int = 50): ApiResult<Unit> {
        val result = safeApiCall { apiService.listNotifications(page = page, pageSize = pageSize) }
        authRepository.handleUnauthorizedIfNeeded(result)
        if (result is ApiResult.Success) {
            result.data.notifications.forEach { upsert(it, userId) }
        }
        return result.toUnit()
    }

    /** Calls the API, then updates the local cache — optimistic on network failure so the tap still feels instant; a later [refresh] reconciles against the server's real state. */
    suspend fun markRead(id: Long) {
        val entity = notificationDao.getById(id)
        val serverId = entity?.serverId
        if (serverId != null) {
            val result = safeApiCall { apiService.markNotificationRead(serverId) }
            authRepository.handleUnauthorizedIfNeeded(result)
        }
        notificationDao.markRead(id)
    }

    suspend fun markAllRead(userId: Long?) {
        val result = safeApiCall { apiService.markAllNotificationsRead() }
        authRepository.handleUnauthorizedIfNeeded(result)
        notificationDao.markAllRead(userId)
    }

    /**
     * Called by the FCM service to reflect an incoming push in the Notification Center
     * immediately, before the next full [refresh] — upserts by `serverId` (the push's
     * `notificationId`) so a subsequent [refresh] doesn't create a duplicate row for the same
     * server notification.
     */
    suspend fun upsertFromPush(entity: NotificationEntity): Long {
        val existing = entity.serverId?.let { notificationDao.getByServerId(it) }
        return if (existing != null) {
            val merged = entity.copy(id = existing.id, isRead = existing.isRead || entity.isRead)
            notificationDao.update(merged)
            existing.id
        } else {
            notificationDao.insert(entity)
        }
    }

    private suspend fun upsert(dto: NotificationDto, userId: Long?): Long {
        val existing = notificationDao.getByServerId(dto.id)
        val route = deepLinks.resolve(dto.type, dto.entityId)
        val entity = NotificationEntity(
            id = existing?.id ?: 0,
            serverId = dto.id,
            userId = userId,
            titleEn = dto.titleEn,
            titleBn = dto.titleBn,
            bodyEn = dto.bodyEn,
            bodyBn = dto.bodyBn,
            type = dto.type,
            deepLink = route,
            isRead = dto.isRead,
            createdAt = parseIsoOrFallback(dto.createdAt, existing?.createdAt),
        )
        return if (existing != null) {
            notificationDao.update(entity)
            existing.id
        } else {
            notificationDao.insert(entity)
        }
    }

    private fun parseIsoOrFallback(iso: String?, fallback: Long?): Long =
        iso?.let { runCatching { java.time.Instant.parse(it).toEpochMilli() }.getOrNull() }
            ?: fallback
            ?: System.currentTimeMillis()
}

private fun <T> ApiResult<T>.toUnit(): ApiResult<Unit> = when (this) {
    is ApiResult.Success -> ApiResult.Success(Unit)
    is ApiResult.KnownError -> this
    is ApiResult.NetworkError -> this
    is ApiResult.UnknownError -> this
}
