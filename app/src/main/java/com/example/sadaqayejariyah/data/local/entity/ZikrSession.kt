package com.example.sadaqayejariyah.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "zikr_sessions",
    foreignKeys = [
        ForeignKey(
            entity = ZikrItem::class,
            parentColumns = ["id"],
            childColumns = ["zikrItemId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("zikrItemId"), Index("epochDay")]
)
data class ZikrSession(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val zikrItemId: Long,
    val count: Int,
    val epochDay: Long, // LocalDate.toEpochDay() — used for daily aggregation / heatmap / streaks
    val timestamp: Long = System.currentTimeMillis(),
    val synced: Boolean = false,
)

/** Single-row table (id is always 1) tracking the user's overall dhikr streak + recovery window. */
@Entity(tableName = "streak_state")
data class StreakStateEntity(
    @PrimaryKey
    val id: Int = 1,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val lastActiveEpochDay: Long = 0,
    val recoveryDeadlineEpochDay: Long? = null,
    val recoveryTargetCount: Int = 100,
    val recoveryProgressCount: Int = 0,
)
