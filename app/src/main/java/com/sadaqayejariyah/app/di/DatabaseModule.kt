package com.sadaqayejariyah.app.di

import android.content.Context
import androidx.room.Room
import com.sadaqayejariyah.app.data.local.AppDatabase
import com.sadaqayejariyah.app.data.local.dao.*
import com.sadaqayejariyah.app.data.sync.PendingSubmissionDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext appContext: Context): AppDatabase {
        return Room.databaseBuilder(
            appContext,
            AppDatabase::class.java,
            "sadaqaye_jariyah_db"
        )
            // Pre-release app, no user data worth preserving yet — never crash on a
            // schema mismatch from an old install, just rebuild the local database.
            .fallbackToDestructiveMigration()
            .build()
    }

    @Provides fun provideUserDao(db: AppDatabase): UserDao = db.userDao()
    @Provides fun provideZikrDao(db: AppDatabase): ZikrDao = db.zikrDao()
    @Provides fun provideZikrSessionDao(db: AppDatabase): ZikrSessionDao = db.zikrSessionDao()
    @Provides fun provideStreakDao(db: AppDatabase): StreakDao = db.streakDao()
    @Provides fun provideCompetitionDao(db: AppDatabase): CompetitionDao = db.competitionDao()
    @Provides fun providePendingSubmissionDao(db: AppDatabase): PendingSubmissionDao = db.pendingSubmissionDao()
    @Provides fun provideBlogDao(db: AppDatabase): BlogDao = db.blogDao()
    @Provides fun provideDonationDao(db: AppDatabase): DonationDao = db.donationDao()
    @Provides fun provideNotificationDao(db: AppDatabase): NotificationDao = db.notificationDao()
    @Provides fun provideAppConfigDao(db: AppDatabase): AppConfigDao = db.appConfigDao()
    @Provides fun provideAlertDao(db: AppDatabase): AlertDao = db.alertDao()
}
