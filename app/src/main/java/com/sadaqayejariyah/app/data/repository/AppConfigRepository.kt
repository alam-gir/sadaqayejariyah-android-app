package com.sadaqayejariyah.app.data.repository

import com.sadaqayejariyah.app.data.local.dao.AppConfigDao
import com.sadaqayejariyah.app.data.local.entity.AppConfigEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppConfigRepository @Inject constructor(
    private val appConfigDao: AppConfigDao,
) {
    fun observe(): Flow<AppConfigEntity> = appConfigDao.observe().map { it ?: AppConfigEntity() }
    suspend fun update(entity: AppConfigEntity) = appConfigDao.upsert(entity)
}
