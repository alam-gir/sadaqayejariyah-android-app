package com.sadaqayejariyah.app.ui.admin.blog

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sadaqayejariyah.app.data.local.entity.BlogPostEntity
import com.sadaqayejariyah.app.data.remote.actionErrorMessage
import com.sadaqayejariyah.app.data.remote.map
import com.sadaqayejariyah.app.data.repository.BlogRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class BlogAdminListViewModel @Inject constructor(
    private val blogRepository: BlogRepository,
) : ViewModel() {
    val posts = blogRepository.observeAllForAdmin().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            _isLoading.value = true
            blogRepository.refresh()
            _isLoading.value = false
        }
    }

    /** Admin-only, requires connectivity — see BlogRepository.delete; surfaces a clear error instead of silently no-opping when offline. */
    fun delete(post: BlogPostEntity) {
        viewModelScope.launch {
            val result = blogRepository.delete(post)
            _errorMessage.value = result.actionErrorMessage()
        }
    }

    fun clearError() { _errorMessage.value = null }
}

@HiltViewModel
class BlogEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val blogRepository: BlogRepository,
) : ViewModel() {
    val blogId: Long? = savedStateHandle.get<Long>("blogId")?.takeIf { it > 0 }

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun loadExisting(onLoaded: (BlogPostEntity) -> Unit) {
        val id = blogId ?: return
        viewModelScope.launch {
            blogRepository.getById(id)?.let(onLoaded)
        }
    }

    /** Admin-only create/update — requires connectivity (see BlogRepository); [onDone] only fires on success, otherwise the error is surfaced via [errorMessage]. */
    fun save(post: BlogPostEntity, onDone: () -> Unit) {
        viewModelScope.launch {
            val result = if (blogId != null) {
                blogRepository.update(post.copy(id = blogId))
            } else {
                blogRepository.create(post).map { }
            }
            val error = result.actionErrorMessage()
            if (error == null) onDone() else _errorMessage.value = error
        }
    }

    fun clearError() { _errorMessage.value = null }
}
