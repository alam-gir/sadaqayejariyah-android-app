package com.example.sadaqayejariyah.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.sadaqayejariyah.data.local.dao.ZikrDao
import com.example.sadaqayejariyah.data.local.dao.ZikrSessionDao
import com.example.sadaqayejariyah.data.local.entity.ZikrItem
import com.example.sadaqayejariyah.data.local.entity.ZikrSession

@Database(
    entities = [ZikrItem::class, ZikrSession::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun zikrDao(): ZikrDao
    abstract fun zikrSessionDao(): ZikrSessionDao
}
