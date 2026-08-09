package com.sadaqayejariyah.app.data.repository

import com.sadaqayejariyah.app.data.local.dao.BlogDao
import com.sadaqayejariyah.app.data.local.entity.BlogBookmarkEntity
import com.sadaqayejariyah.app.data.local.entity.BlogPostEntity
import com.sadaqayejariyah.app.data.remote.ApiResult
import com.sadaqayejariyah.app.data.remote.ApiService
import com.sadaqayejariyah.app.data.remote.dto.BlogPostCreateRequestDto
import com.sadaqayejariyah.app.data.remote.dto.BlogPostDto
import com.sadaqayejariyah.app.data.remote.safeApiCall
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Blog posts are a network-first read cache on top of the local `blog_posts` Room table (see
 * BlogEntity.kt), following the exact pattern CompetitionRepository already established: fetch
 * from the API when online, upsert into the local cache, and always return a Room-backed [Flow]
 * so the UI keeps observing reactively — including the last-cached rows when offline. There is
 * no offline write-outbox for blog: only admins author posts, and (as already established by
 * CompetitionRepository's admin methods — create/update/archive/ban/adjust/etc.) admin actions
 * in this app require connectivity and fail loudly (a mapped [ApiResult] error) rather than
 * silently queueing or no-opping.
 *
 * Local rows keep the app's existing local Long id (see BlogPostEntity.serverId for the
 * local<->server id mapping) so the admin editor screens that bind directly to BlogPostEntity
 * fields keep working with minimal changes.
 */
@Singleton
class BlogRepository @Inject constructor(
    private val blogDao: BlogDao,
    private val apiService: ApiService,
    private val authRepository: AuthRepository,
) {
    // --- Local-cache reads (offline-safe; content is whatever was last successfully synced) ---
    fun observePublished(): Flow<List<BlogPostEntity>> = blogDao.observePublished()
    fun observeAllForAdmin(): Flow<List<BlogPostEntity>> = blogDao.observeAll()
    fun observeById(id: Long): Flow<BlogPostEntity?> = blogDao.observeById(id)
    suspend fun getById(id: Long): BlogPostEntity? = blogDao.getById(id)

    // --- Network-first refresh triggers — ViewModels call these and observe the Flows above for content ---

    /** Non-admin callers get published-only per the spec's visibility rule; admins get everything — both from the same `GET /api/blog`, server-side filtered by role. */
    suspend fun refresh(): ApiResult<Unit> {
        val result = safeApiCall { apiService.listBlogPosts() }
        authRepository.handleUnauthorizedIfNeeded(result)
        if (result is ApiResult.Success) {
            result.data.forEach { upsert(it) }
        }
        return result.toUnit()
    }

    suspend fun refreshById(id: Long): ApiResult<Unit> {
        val serverId = blogDao.getById(id)?.serverId ?: return ApiResult.UnknownError(null)
        val result = safeApiCall { apiService.getBlogPost(serverId) }
        authRepository.handleUnauthorizedIfNeeded(result)
        if (result is ApiResult.Success) upsert(result.data)
        return result.toUnit()
    }

    // --- Admin actions — require connectivity, called directly, no offline queueing ---

    suspend fun create(post: BlogPostEntity): ApiResult<Long> {
        val result = safeApiCall { apiService.createBlogPost(post.toCreateRequest()) }
        authRepository.handleUnauthorizedIfNeeded(result)
        return when (result) {
            is ApiResult.Success -> ApiResult.Success(upsert(result.data))
            is ApiResult.KnownError -> result
            is ApiResult.NetworkError -> result
            is ApiResult.UnknownError -> result
        }
    }

    suspend fun update(post: BlogPostEntity): ApiResult<Unit> {
        val serverId = post.serverId ?: return ApiResult.UnknownError(null)
        val result = safeApiCall { apiService.updateBlogPost(serverId, post.toCreateRequest()) }
        authRepository.handleUnauthorizedIfNeeded(result)
        if (result is ApiResult.Success) upsert(result.data, preserveLocalOnly = post)
        return result.toUnit()
    }

    suspend fun delete(post: BlogPostEntity): ApiResult<Unit> {
        val serverId = post.serverId ?: run {
            // Never synced (shouldn't normally happen) — just drop it locally.
            blogDao.delete(post)
            return ApiResult.Success(Unit)
        }
        val result = safeApiCall { apiService.deleteBlogPost(serverId) }
        authRepository.handleUnauthorizedIfNeeded(result)
        if (result is ApiResult.Success) blogDao.delete(post)
        return result.toUnit()
    }

    // --- Bookmarks: called directly when online (not queued offline — bookmarking is low-stakes
    // and infrequent, consistent with how this app already treats admin actions as needing
    // connectivity); the current user's bookmark set is cached locally so observeBookmarks still
    // works offline for whatever was last synced. ---

    fun observeBookmarks(userId: Long): Flow<List<BlogBookmarkEntity>> = blogDao.observeBookmarks(userId)

    suspend fun refreshBookmarks(userId: Long): ApiResult<Unit> {
        val result = safeApiCall { apiService.listBlogBookmarks() }
        authRepository.handleUnauthorizedIfNeeded(result)
        if (result is ApiResult.Success) {
            blogDao.clearBookmarks(userId)
            result.data.forEach { serverBlogId ->
                // The bookmarks endpoint deliberately returns bare ids only (see spec) — it
                // relies on the post itself already being cached from a prior `refresh()`. If a
                // bookmarked post isn't locally known yet (e.g. bookmarks refreshed before the
                // list), it's silently skipped this round rather than fabricating a placeholder
                // row with no title; a subsequent refresh() + refreshBookmarks() will pick it up.
                val localId = blogDao.getByServerId(serverBlogId)?.id ?: return@forEach
                blogDao.addBookmark(BlogBookmarkEntity(localId, userId))
            }
        }
        return result.toUnit()
    }

    suspend fun toggleBookmark(blogId: Long, userId: Long, bookmarked: Boolean): ApiResult<Unit> {
        val serverId = blogDao.getById(blogId)?.serverId ?: return ApiResult.UnknownError(null)
        val result = if (bookmarked) {
            safeApiCall { apiService.addBlogBookmark(serverId) }
        } else {
            safeApiCall { apiService.removeBlogBookmark(serverId) }
        }
        authRepository.handleUnauthorizedIfNeeded(result)
        if (result is ApiResult.Success) {
            if (bookmarked) blogDao.addBookmark(BlogBookmarkEntity(blogId, userId))
            else blogDao.removeBookmark(BlogBookmarkEntity(blogId, userId))
        }
        return result.toUnit()
    }

    // --- Mapping helpers ---

    private suspend fun upsert(dto: BlogPostDto, preserveLocalOnly: BlogPostEntity? = null): Long {
        val existing = preserveLocalOnly ?: blogDao.getByServerId(dto.id)
        val entity = BlogPostEntity(
            id = existing?.id ?: 0,
            serverId = dto.id,
            titleEn = dto.titleEn,
            titleBn = dto.titleBn,
            excerptEn = dto.excerptEn,
            excerptBn = dto.excerptBn,
            contentEn = dto.contentEn,
            contentBn = dto.contentBn,
            category = dto.category,
            coverImageUri = dto.coverImageUrl,
            author = dto.author,
            readTimeMinutes = dto.readTimeMinutes,
            isPublished = dto.isPublished,
            likeCount = dto.likeCount,
            createdBy = dto.createdBy ?: existing?.createdBy,
            createdAt = parseIsoOrFallback(dto.createdAt, existing?.createdAt),
            updatedAt = parseIsoOrFallback(dto.updatedAt, existing?.updatedAt),
            syncedAt = System.currentTimeMillis(),
        )
        return if (existing != null && existing.id != 0L) {
            blogDao.update(entity)
            existing.id
        } else {
            blogDao.insert(entity)
        }
    }

    private fun BlogPostEntity.toCreateRequest() = BlogPostCreateRequestDto(
        titleEn = titleEn,
        titleBn = titleBn,
        excerptEn = excerptEn,
        excerptBn = excerptBn,
        contentEn = contentEn,
        contentBn = contentBn,
        category = category,
        coverImageUrl = coverImageUri,
        author = author,
        readTimeMinutes = readTimeMinutes,
        isPublished = isPublished,
    )

    private fun parseIsoOrFallback(iso: String?, fallback: Long?): Long =
        iso?.let { runCatching { java.time.Instant.parse(it).toEpochMilli() }.getOrNull() }
            ?: fallback
            ?: System.currentTimeMillis()
}

private fun <T> ApiResult<T>.toUnit(): ApiResult<Unit> = when (this) {
    is ApiResult.Success -> ApiResult.Success(Unit)
    is ApiResult.KnownError -> this
    is ApiResult.NetworkError -> this
    is ApiResult.UnknownError -> this
}
