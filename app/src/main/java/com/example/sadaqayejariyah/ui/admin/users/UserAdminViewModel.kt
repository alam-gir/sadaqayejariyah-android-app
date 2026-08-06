package com.example.sadaqayejariyah.ui.admin.users

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.sadaqayejariyah.data.local.entity.PasswordResetCodeEntity
import com.example.sadaqayejariyah.data.local.entity.UserEntity
import com.example.sadaqayejariyah.data.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class UserAdminListUiState(
    val query: String = "",
    val users: List<UserEntity> = emptyList(),
)

@HiltViewModel
class UserAdminListViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    val uiState = combine(authRepository.observeAllUsers(), _query) { users, query ->
        val filtered = if (query.isBlank()) users else users.filter {
            it.name.contains(query, ignoreCase = true) || it.phone.contains(query)
        }
        UserAdminListUiState(query, filtered)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserAdminListUiState())

    fun setQuery(q: String) { _query.value = q }

    fun setBlocked(userId: Long, blocked: Boolean) {
        viewModelScope.launch { authRepository.setBlocked(userId, blocked) }
    }
}

data class UserDetailUiState(
    val user: UserEntity? = null,
    val latestResetCode: PasswordResetCodeEntity? = null,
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
                val code = authRepository.latestResetCodeFor(userId)
                _uiState.value = UserDetailUiState(user, code)
            }
        }
    }

    fun setBlocked(blocked: Boolean) {
        viewModelScope.launch { authRepository.setBlocked(userId, blocked) }
    }

    fun generateResetCode() {
        viewModelScope.launch {
            val user = _uiState.value.user ?: return@launch
            authRepository.generateResetCode(user.phone)
            _uiState.value = _uiState.value.copy(latestResetCode = authRepository.latestResetCodeFor(userId))
        }
    }
}
