package com.example.sadaqayejariyah.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "blog_posts")
data class BlogPostEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val titleEn: String,
    val titleBn: String,
    val excerptEn: String = "",
    val excerptBn: String = "",
    val contentEn: String = "", // markdown
    val contentBn: String = "", // markdown
    val category: String = "faith", // quran_hadith | faith | lifestyle | stories
    val coverImageUri: String? = null,
    val author: String = "",
    val readTimeMinutes: Int = 4,
    val isPublished: Boolean = true,
    val likeCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "blog_bookmarks", primaryKeys = ["blogId", "userId"])
data class BlogBookmarkEntity(
    val blogId: Long,
    val userId: Long,
)
