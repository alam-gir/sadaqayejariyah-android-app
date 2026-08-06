package com.example.sadaqayejariyah.di

import android.content.Context
import androidx.room.Room
import com.example.sadaqayejariyah.data.local.AppDatabase
import com.example.sadaqayejariyah.data.local.dao.ZikrDao
import com.example.sadaqayejariyah.data.local.dao.ZikrSessionDao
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
        ).build()
    }

    @Provides
    fun provideZikrDao(db: AppDatabase): ZikrDao {
        return db.zikrDao()
    }

    @Provides
    fun provideZikrSessionDao(db: AppDatabase): ZikrSessionDao {
        return db.zikrSessionDao()
    }
}
