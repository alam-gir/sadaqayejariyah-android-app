package com.example.sadaqayejariyah.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "zikr_items")
data class ZikrItem(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val arabicText: String? = null,
    val translation: String? = null,
    val isCustom: Boolean = false,
    val dailyTarget: Int = 0
)
