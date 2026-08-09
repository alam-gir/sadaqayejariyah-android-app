package com.sadaqayejariyah.app.ui.admin.users

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sadaqayejariyah.app.data.local.entity.UserEntity
import com.sadaqayejariyah.app.data.remote.ApiResult
import com.sadaqayejariyah.app.data.remote.actionErrorMessage
import com.sadaqayejariyah.app.data.repository.AdminResetCodeInfo
import com.sadaqayejariyah.app.data.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class UserAdminListUiState(
    val query: String = "",
    val users: List<UserEntity> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
)

@OptIn(kotlinx.coroutines.FlowPreview::class)
@HiltViewModel
class UserAdminListViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    private val _errorMessage = MutableStateFlow<String?>(null)

    val uiState = combine(authRepository.observeAllUsers(), _query, _isLoading, _errorMessage) { users, query, loading, error ->
        val filtered = if (query.isBlank()) users else users.filter {
            it.name.contains(query, ignoreCase = true) || it.phone.contains(query)
        }
        UserAdminListUiState(query, filtered, loading, error)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserAdminListUiState())

    init {
        refresh()
        // Debounced server-side search as the admin types, on top of the instant local filter above.
        viewModelScope.launch {
            _query.debounce(400).collect { q -> refresh(q) }
        }
    }

    fun setQuery(q: String) { _query.value = q }

    fun refresh(search: String? = null) {
        viewModelScope.launch {
            _isLoading.value = true
            val result = authRepository.refreshAllUsersFromServer(search)
            _errorMessage.value = if (result is ApiResult.Success) null else result.actionErrorMessage()
            _isLoading.value = false
        }
    }

    fun setBlocked(userId: Long, blocked: Boolean) {
        viewModelScope.launch {
            val result = authRepository.setBlocked(userId, blocked)
            if (result !is ApiResult.Success) _errorMessage.value = result.actionErrorMessage()
        }
    }

    fun clearError() { _errorMessage.value = null }
}

data class UserDetailUiState(
    val user: UserEntity? = null,
    val resetCode: AdminResetCodeInfo? = null,
    val isLoadingResetCode: Boolean = false,
    val errorMessage: String? = null,
)

@HiltViewModel
class UserDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val authRepository: AuthRepository,
) : ViewModel() {

    val userId: Long = checkNotNull(savedStateHandle["userId"])

    private val _uiState = MutableStateFlow(UserDetailUiState())
    val uiState: StateFlow<UserDetailUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            authRepository.observeAllUsers().collect { users ->
                val user = users.firstOrNull { it.id == userId }
                _uiState.value = _uiState.value.copy(user = user)
            }
        }
    }

    fun setBlocked(blocked: Boolean) {
        viewModelScope.launch {
            val result = authRepository.setBlocked(userId, blocked)
            if (result !is ApiResult.Success) _uiState.value = _uiState.value.copy(errorMessage = result.actionErrorMessage())
        }
    }

    /** The only place a pending reset code is readable — admin looks it up here to relay it manually. */
    fun fetchResetCode() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoadingResetCode = true)
            when (val result = authRepository.fetchAdminResetCode(userId)) {
                is ApiResult.Success -> _uiState.value = _uiState.value.copy(resetCode = result.data, isLoadingResetCode = false)
                else -> _uiState.value = _uiState.value.copy(isLoadingResetCode = false, errorMessage = result.actionErrorMessage())
            }
        }
    }

    fun clearError() { _uiState.value = _uiState.value.copy(errorMessage = null) }
}
