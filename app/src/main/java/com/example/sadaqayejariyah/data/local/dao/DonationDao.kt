package com.example.sadaqayejariyah.data.local.dao

import androidx.room.*
import com.example.sadaqayejariyah.data.local.entity.DonationMethodEntity
import com.example.sadaqayejariyah.data.local.entity.DonationSettingsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DonationDao {
    @Query("SELECT * FROM donation_methods WHERE isActive = 1 ORDER BY sortOrder ASC")
    fun observeActiveMethods(): Flow<List<DonationMethodEntity>>

    @Query("SELECT * FROM donation_methods ORDER BY sortOrder ASC")
    fun observeAllMethods(): Flow<List<DonationMethodEntity>>

    @Query("SELECT COUNT(*) FROM donation_methods")
    suspend fun count(): Int

    @Insert
    suspend fun insertMethod(entity: DonationMethodEntity): Long

    @Update
    suspend fun updateMethod(entity: DonationMethodEntity)

    @Delete
    suspend fun deleteMethod(entity: DonationMethodEntity)

    @Query("SELECT * FROM donation_settings WHERE id = 1")
    fun observeSettings(): Flow<DonationSettingsEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(entity: DonationSettingsEntity)
}
