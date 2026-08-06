package com.example.sadaqayejariyah.data.repository

import com.example.sadaqayejariyah.data.local.dao.BlogDao
import com.example.sadaqayejariyah.data.local.entity.BlogBookmarkEntity
import com.example.sadaqayejariyah.data.local.entity.BlogPostEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BlogRepository @Inject constructor(
    private val blogDao: BlogDao,
) {
    fun observePublished(): Flow<List<BlogPostEntity>> = blogDao.observePublished()
    fun observeAllForAdmin(): Flow<List<BlogPostEntity>> = blogDao.observeAll()
    fun observeById(id: Long): Flow<BlogPostEntity?> = blogDao.observeById(id)
    suspend fun getById(id: Long): BlogPostEntity? = blogDao.getById(id)

    suspend fun create(post: BlogPostEntity): Long = blogDao.insert(post)
    suspend fun update(post: BlogPostEntity) = blogDao.update(post.copy(updatedAt = System.currentTimeMillis()))
    suspend fun delete(post: BlogPostEntity) = blogDao.delete(post)

    fun observeBookmarks(userId: Long): Flow<List<BlogBookmarkEntity>> = blogDao.observeBookmarks(userId)
    suspend fun toggleBookmark(blogId: Long, userId: Long, bookmarked: Boolean) {
        if (bookmarked) blogDao.addBookmark(BlogBookmarkEntity(blogId, userId))
        else blogDao.removeBookmark(BlogBookmarkEntity(blogId, userId))
    }
}
