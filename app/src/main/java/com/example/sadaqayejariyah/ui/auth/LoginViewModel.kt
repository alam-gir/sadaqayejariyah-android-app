package com.example.sadaqayejariyah.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.sadaqayejariyah.data.remote.UserRepository
import com.example.sadaqayejariyah.data.repository.PreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class AuthStep {
    ENTER_PHONE,
    ENTER_PASSWORD,
    REGISTER
}

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val userRepository: UserRepository,
    private val preferencesRepository: PreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun updatePhone(phone: String) {
        _uiState.value = _uiState.value.copy(phone = phone)
    }

    fun updatePassword(password: String) {
        _uiState.value = _uiState.value.copy(password = password)
    }

    fun updateName(name: String) {
        _uiState.value = _uiState.value.copy(name = name)
    }

    fun checkPhone() {
        val phone = _uiState.value.phone
        if (phone.isBlank()) return

        _uiState.value = _uiState.value.copy(isLoading = true, error = null)
        viewModelScope.launch {
            try {
                val exists = userRepository.checkUserExists(phone)
                if (exists) {
                    _uiState.value = _uiState.value.copy(step = AuthStep.ENTER_PASSWORD, isLoading = false)
                } else {
                    _uiState.value = _uiState.value.copy(step = AuthStep.REGISTER, isLoading = false)
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false, error = "Database error: ${e.message}")
            }
        }
    }

    fun login(onSuccess: () -> Unit) {
        val state = _uiState.value
        if (state.password.isBlank()) return

        _uiState.value = state.copy(isLoading = true, error = null)
        viewModelScope.launch {
            try {
                val user = userRepository.loginUser(state.phone, state.password)
                if (user != null) {
                    preferencesRepository.setUserRole(user.role)
                    onSuccess()
                } else {
                    _uiState.value = _uiState.value.copy(isLoading = false, error = "Invalid credentials")
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false, error = "Login failed: ${e.message}")
            }
        }
    }

    fun register(onSuccess: () -> Unit) {
        val state = _uiState.value
        if (state.name.isBlank()) return

        _uiState.value = state.copy(isLoading = true, error = null)
        viewModelScope.launch {
            try {
                // Password can be empty for registration (optional in prompt)
                val pwd = state.password.ifBlank { null }
                val user = userRepository.registerUser(state.name, state.phone, pwd)
                if (user != null) {
                    preferencesRepository.setUserRole(user.role)
                    onSuccess()
                } else {
                    _uiState.value = _uiState.value.copy(isLoading = false, error = "Registration failed")
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false, error = "Registration error: ${e.message}")
            }
        }
    }
}

data class AuthUiState(
    val step: AuthStep = AuthStep.ENTER_PHONE,
    val phone: String = "",
    val name: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val error: String? = null
)
