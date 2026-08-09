package com.sadaqayejariyah.app.ui.blog

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sadaqayejariyah.app.data.local.entity.BlogPostEntity
import com.sadaqayejariyah.app.data.repository.AuthRepository
import com.sadaqayejariyah.app.data.repository.BlogRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BlogDetailUiState(
    val post: BlogPostEntity? = null,
    val related: List<BlogPostEntity> = emptyList(),
    val isBookmarked: Boolean = false,
    val userId: Long = 0L,
    val isLoading: Boolean = true,
)

private data class BlogDetailBase(
    val post: BlogPostEntity?,
    val all: List<BlogPostEntity>,
    val userId: Long,
    val isLoading: Boolean,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class BlogDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val blogRepository: BlogRepository,
    private val authRepository: AuthRepository,
) : ViewModel() {

    val blogId: Long = checkNotNull(savedStateHandle["blogId"])

    private val _isLoading = MutableStateFlow(true)

    val uiState = combine(
        blogRepository.observeById(blogId),
        blogRepository.observePublished(),
        authRepository.currentUser,
        _isLoading,
    ) { post, all, user, loading ->
        BlogDetailBase(post = post, all = all, userId = user?.id ?: 0L, isLoading = loading)
    }.flatMapLatest { base ->
        blogRepository.observeBookmarks(base.userId).map { bookmarks ->
            BlogDetailUiState(
                post = base.post,
                related = base.all.filter { it.id != blogId && it.category == base.post?.category }.take(3),
                isBookmarked = bookmarks.any { it.blogId == blogId },
                userId = base.userId,
                isLoading = base.isLoading,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BlogDetailUiState())

    init {
        viewModelScope.launch {
            _isLoading.value = true
            blogRepository.refreshById(blogId)
            val userId = authRepository.currentUser.first()?.id
            if (userId != null) blogRepository.refreshBookmarks(userId)
            _isLoading.value = false
        }
    }

    fun toggleBookmark() {
        viewModelScope.launch {
            val state = uiState.value
            blogRepository.toggleBookmark(blogId, state.userId, !state.isBookmarked)
        }
    }
}
