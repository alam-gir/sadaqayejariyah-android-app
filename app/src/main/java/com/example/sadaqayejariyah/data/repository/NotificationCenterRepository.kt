package com.example.sadaqayejariyah.data.repository

import com.example.sadaqayejariyah.data.local.dao.NotificationDao
import com.example.sadaqayejariyah.data.local.entity.NotificationEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationCenterRepository @Inject constructor(
    private val notificationDao: NotificationDao,
) {
    fun observeForUser(userId: Long?): Flow<List<NotificationEntity>> = notificationDao.observeForUser(userId)
    fun observeUnreadCount(userId: Long?): Flow<Int> = notificationDao.observeUnreadCount(userId)
    suspend fun markRead(id: Long) = notificationDao.markRead(id)
    suspend fun markAllRead(userId: Long?) = notificationDao.markAllRead(userId)
    suspend fun create(entity: NotificationEntity): Long = notificationDao.insert(entity)
}
