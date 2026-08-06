package com.example.sadaqayejariyah.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.sadaqayejariyah.data.local.dao.*
import com.example.sadaqayejariyah.data.local.entity.*

@Database(
    entities = [
        UserEntity::class,
        PasswordResetCodeEntity::class,
        ZikrItem::class,
        ZikrSession::class,
        StreakStateEntity::class,
        CompetitionEntity::class,
        CompetitionParticipantEntity::class,
        CompetitionSubmissionEntity::class,
        CompetitionCorrectionEntity::class,
        CompetitionAnnouncementEntity::class,
        CompetitionNoteEntity::class,
        BlogPostEntity::class,
        BlogBookmarkEntity::class,
        DonationMethodEntity::class,
        DonationSettingsEntity::class,
        NotificationEntity::class,
        AppConfigEntity::class,
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun zikrDao(): ZikrDao
    abstract fun zikrSessionDao(): ZikrSessionDao
    abstract fun streakDao(): StreakDao
    abstract fun competitionDao(): CompetitionDao
    abstract fun blogDao(): BlogDao
    abstract fun donationDao(): DonationDao
    abstract fun notificationDao(): NotificationDao
    abstract fun appConfigDao(): AppConfigDao
}
