package com.sadaqayejariyah.app.ui.blog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sadaqayejariyah.app.data.local.entity.BlogPostEntity
import com.sadaqayejariyah.app.data.repository.BlogRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BlogListUiState(
    val category: String = "all",
    val posts: List<BlogPostEntity> = emptyList(),
    val isLoading: Boolean = true,
)

@HiltViewModel
class BlogListViewModel @Inject constructor(
    private val blogRepository: BlogRepository,
) : ViewModel() {

    private val _category = MutableStateFlow("all")
    val category: StateFlow<String> = _category.asStateFlow()

    private val _isLoading = MutableStateFlow(true)

    val uiState = combine(blogRepository.observePublished(), _category, _isLoading) { posts, category, loading ->
        BlogListUiState(
            category = category,
            posts = if (category == "all") posts else posts.filter { it.category == category },
            isLoading = loading,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BlogListUiState())

    init { refresh() }

    fun setCategory(category: String) { _category.value = category }

    fun refresh() {
        viewModelScope.launch {
            _isLoading.value = true
            blogRepository.refresh()
            _isLoading.value = false
        }
    }
}
