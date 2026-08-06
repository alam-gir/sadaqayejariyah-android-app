package com.example.sadaqayejariyah.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "zikr_items")
data class ZikrItem(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val ownerUserId: Long? = null, // null = guest/local device profile
    val titleEn: String,
    val titleBn: String,
    val arabicText: String? = null,
    val translationEn: String? = null,
    val translationBn: String? = null,
    val isCustom: Boolean = false,
    val dailyTarget: Int = 100,
    val lifetimeTarget: Int = 100000,
    val colorKey: String = "green", // green | gold | amber | teal
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
)
