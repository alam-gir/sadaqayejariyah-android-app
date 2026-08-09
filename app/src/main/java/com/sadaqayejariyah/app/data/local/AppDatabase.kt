package com.sadaqayejariyah.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.sadaqayejariyah.app.data.local.dao.*
import com.sadaqayejariyah.app.data.local.entity.*
import com.sadaqayejariyah.app.data.sync.PendingSubmissionDao
import com.sadaqayejariyah.app.data.sync.PendingSubmissionEntity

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
        CompetitionLeaderboardEntryEntity::class,
        PendingSubmissionEntity::class,
        BlogPostEntity::class,
        BlogBookmarkEntity::class,
        DonationMethodEntity::class,
        DonationSettingsEntity::class,
        NotificationEntity::class,
        AppConfigEntity::class,
        AlertEntity::class,
    ],
    version = 5,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun zikrDao(): ZikrDao
    abstract fun zikrSessionDao(): ZikrSessionDao
    abstract fun streakDao(): StreakDao
    abstract fun competitionDao(): CompetitionDao
    abstract fun pendingSubmissionDao(): PendingSubmissionDao
    abstract fun blogDao(): BlogDao
    abstract fun donationDao(): DonationDao
    abstract fun notificationDao(): NotificationDao
    abstract fun appConfigDao(): AppConfigDao
    abstract fun alertDao(): AlertDao
}
