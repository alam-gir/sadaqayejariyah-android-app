package com.example.sadaqayejariyah.ui.blog

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.sadaqayejariyah.data.local.entity.BlogPostEntity
import com.example.sadaqayejariyah.data.repository.AuthRepository
import com.example.sadaqayejariyah.data.repository.BlogRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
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
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class BlogDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val blogRepository: BlogRepository,
    authRepository: AuthRepository,
) : ViewModel() {

    val blogId: Long = checkNotNull(savedStateHandle["blogId"])

    val uiState = combine(
        blogRepository.observeById(blogId),
        blogRepository.observePublished(),
        authRepository.currentUser,
    ) { post, all, user ->
        val userId = user?.id ?: 0L
        Triple(post, all, userId)
    }.flatMapLatest { (post, all, userId) ->
        blogRepository.observeBookmarks(userId).map { bookmarks ->
            BlogDetailUiState(
                post = post,
                related = all.filter { it.id != blogId && it.category == post?.category }.take(3),
                isBookmarked = bookmarks.any { it.blogId == blogId },
                userId = userId,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BlogDetailUiState())

    fun toggleBookmark() {
        viewModelScope.launch {
            val state = uiState.value
            blogRepository.toggleBookmark(blogId, state.userId, !state.isBookmarked)
        }
    }
}
