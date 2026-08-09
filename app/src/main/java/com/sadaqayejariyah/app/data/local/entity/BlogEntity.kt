package com.sadaqayejariyah.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "blog_posts")
data class BlogPostEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    /**
     * Backend blog_posts uuid. Null only for a not-yet-synced local row (shouldn't normally
     * happen). Local rows keep the app's existing local Long [id] (same split as
     * CompetitionEntity.serverId) so the admin editor screens that bind directly to this entity
     * keep working unchanged.
     */
    val serverId: String? = null,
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
    /** Raw server user uuid of the admin who authored this post (display/audit only — nothing in the UI joins on it, so it's kept as the bare server id rather than mapped to a local directory row). */
    val createdBy: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    /** When this row was last refreshed from the network; 0 = never (seed/local-only data). */
    val syncedAt: Long = 0,
)

@Entity(tableName = "blog_bookmarks", primaryKeys = ["blogId", "userId"])
data class BlogBookmarkEntity(
    val blogId: Long,
    val userId: Long,
)
