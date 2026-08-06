package com.example.sadaqayejariyah.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.ForeignKey
import androidx.room.Index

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
    indices = [Index("zikrItemId")]
)
data class ZikrSession(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val zikrItemId: Long,
    val count: Int,
    val date: Long, // timestamp
    val synced: Boolean = false
)
