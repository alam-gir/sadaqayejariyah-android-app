package com.sadaqayejariyah.app.data.local.entity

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
    indices = [Index("zikrItemId"), Index("epochDay"), Index("userId")]
)
data class ZikrSession(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    /**
     * Local user id (matches UserEntity.id — see AuthRepository). `0` is the reserved "guest"
     * bucket for counts recorded while signed out, so a device shared between accounts never
     * shows one person's tasbih counts to another (previously this table carried no user
     * association at all).
     */
    val userId: Long = 0,
    val zikrItemId: Long,
    val count: Int,
    val epochDay: Long, // LocalDate.toEpochDay() — used for daily aggregation / heatmap / streaks
    val timestamp: Long = System.currentTimeMillis(),
    val synced: Boolean = false,
)

/** Per-user row tracking that user's overall dhikr streak + recovery window (`0` = guest bucket). */
@Entity(tableName = "streak_state")
data class StreakStateEntity(
    @PrimaryKey
    val userId: Long = 0,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val lastActiveEpochDay: Long = 0,
    val recoveryDeadlineEpochDay: Long? = null,
    val recoveryTargetCount: Int = 100,
    val recoveryProgressCount: Int = 0,
)
