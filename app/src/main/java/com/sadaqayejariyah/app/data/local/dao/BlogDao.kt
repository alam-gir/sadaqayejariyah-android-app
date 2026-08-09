package com.sadaqayejariyah.app.data.local.dao

import androidx.room.*
import com.sadaqayejariyah.app.data.local.entity.BlogBookmarkEntity
import com.sadaqayejariyah.app.data.local.entity.BlogPostEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BlogDao {
    @Query("SELECT * FROM blog_posts WHERE isPublished = 1 ORDER BY createdAt DESC")
    fun observePublished(): Flow<List<BlogPostEntity>>

    @Query("SELECT * FROM blog_posts ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<BlogPostEntity>>

    @Query("SELECT * FROM blog_posts WHERE id = :id")
    fun observeById(id: Long): Flow<BlogPostEntity?>

    @Query("SELECT * FROM blog_posts WHERE id = :id")
    suspend fun getById(id: Long): BlogPostEntity?

    @Query("SELECT * FROM blog_posts WHERE serverId = :serverId LIMIT 1")
    suspend fun getByServerId(serverId: String): BlogPostEntity?

    @Query("SELECT COUNT(*) FROM blog_posts")
    suspend fun count(): Int

    @Insert
    suspend fun insert(entity: BlogPostEntity): Long

    @Update
    suspend fun update(entity: BlogPostEntity)

    @Delete
    suspend fun delete(entity: BlogPostEntity)

    @Query("SELECT * FROM blog_bookmarks WHERE userId = :userId")
    fun observeBookmarks(userId: Long): Flow<List<BlogBookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addBookmark(entity: BlogBookmarkEntity)

    @Delete
    suspend fun removeBookmark(entity: BlogBookmarkEntity)

    @Query("DELETE FROM blog_bookmarks WHERE userId = :userId")
    suspend fun clearBookmarks(userId: Long)
}
