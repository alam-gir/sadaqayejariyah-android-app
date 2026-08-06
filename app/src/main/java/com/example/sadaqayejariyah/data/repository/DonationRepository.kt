package com.example.sadaqayejariyah.data.repository

import com.example.sadaqayejariyah.data.local.dao.DonationDao
import com.example.sadaqayejariyah.data.local.entity.DonationMethodEntity
import com.example.sadaqayejariyah.data.local.entity.DonationSettingsEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DonationRepository @Inject constructor(
    private val donationDao: DonationDao,
) {
    fun observeSettings(): Flow<DonationSettingsEntity> = donationDao.observeSettings().map { it ?: DonationSettingsEntity() }
    fun observeActiveMethods(): Flow<List<DonationMethodEntity>> = donationDao.observeActiveMethods()
    fun observeAllMethods(): Flow<List<DonationMethodEntity>> = donationDao.observeAllMethods()

    suspend fun updateSettings(settings: DonationSettingsEntity) = donationDao.upsertSettings(settings)
    suspend fun addMethod(method: DonationMethodEntity): Long = donationDao.insertMethod(method)
    suspend fun updateMethod(method: DonationMethodEntity) = donationDao.updateMethod(method)
    suspend fun deleteMethod(method: DonationMethodEntity) = donationDao.deleteMethod(method)
}
