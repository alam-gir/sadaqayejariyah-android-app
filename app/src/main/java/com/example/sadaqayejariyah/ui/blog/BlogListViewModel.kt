package com.example.sadaqayejariyah.ui.blog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.sadaqayejariyah.data.local.entity.BlogPostEntity
import com.example.sadaqayejariyah.data.repository.BlogRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class BlogListUiState(
    val category: String = "all",
    val posts: List<BlogPostEntity> = emptyList(),
)

@HiltViewModel
class BlogListViewModel @Inject constructor(
    blogRepository: BlogRepository,
) : ViewModel() {

    private val _category = MutableStateFlow("all")
    val category: StateFlow<String> = _category.asStateFlow()

    val uiState = combine(blogRepository.observePublished(), _category) { posts, category ->
        BlogListUiState(
            category = category,
            posts = if (category == "all") posts else posts.filter { it.category == category },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BlogListUiState())

    fun setCategory(category: String) { _category.value = category }
}
