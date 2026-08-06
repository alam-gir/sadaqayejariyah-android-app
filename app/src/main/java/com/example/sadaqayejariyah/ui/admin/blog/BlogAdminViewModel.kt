package com.example.sadaqayejariyah.ui.admin.blog

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.sadaqayejariyah.data.local.entity.BlogPostEntity
import com.example.sadaqayejariyah.data.repository.BlogRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class BlogAdminListViewModel @Inject constructor(
    private val blogRepository: BlogRepository,
) : ViewModel() {
    val posts = blogRepository.observeAllForAdmin().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun delete(post: BlogPostEntity) {
        viewModelScope.launch { blogRepository.delete(post) }
    }
}

@HiltViewModel
class BlogEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val blogRepository: BlogRepository,
) : ViewModel() {
    val blogId: Long? = savedStateHandle.get<Long>("blogId")?.takeIf { it > 0 }

    fun loadExisting(onLoaded: (BlogPostEntity) -> Unit) {
        val id = blogId ?: return
        viewModelScope.launch {
            blogRepository.getById(id)?.let(onLoaded)
        }
    }

    fun save(post: BlogPostEntity, onDone: () -> Unit) {
        viewModelScope.launch {
            if (blogId != null) blogRepository.update(post.copy(id = blogId)) else blogRepository.create(post)
            onDone()
        }
    }
}
