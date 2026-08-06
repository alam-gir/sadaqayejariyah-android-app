package com.example.sadaqayejariyah.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.sadaqayejariyah.core.util.Country
import com.example.sadaqayejariyah.core.util.defaultCountry
import com.example.sadaqayejariyah.data.repository.AuthRepository
import com.example.sadaqayejariyah.data.repository.AuthResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class AuthStep {
    ENTER_PHONE, ENTER_PASSWORD, REGISTER, FORGOT_PASSWORD, RESET_SENT
}

data class AuthUiState(
    val step: AuthStep = AuthStep.ENTER_PHONE,
    val country: Country = defaultCountry(),
    val phone: String = "",
    val name: String = "",
    val password: String = "",
    val showPasswordFieldOnRegister: Boolean = false,
    val resetCode: String = "",
    val newPassword: String = "",
    val generatedResetCodeForDemo: String? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private fun fullPhone(): String = _uiState.value.country.dialCode + _uiState.value.phone.trim()

    fun updateCountry(country: Country) { _uiState.value = _uiState.value.copy(country = country) }
    fun updatePhone(phone: String) { _uiState.value = _uiState.value.copy(phone = phone.filter { it.isDigit() }, error = null) }
    fun updatePassword(password: String) { _uiState.value = _uiState.value.copy(password = password, error = null) }
    fun updateName(name: String) { _uiState.value = _uiState.value.copy(name = name, error = null) }
    fun toggleAddPassword() { _uiState.value = _uiState.value.copy(showPasswordFieldOnRegister = !_uiState.value.showPasswordFieldOnRegister) }
    fun updateResetCode(code: String) { _uiState.value = _uiState.value.copy(resetCode = code.filter { it.isDigit() }, error = null) }
    fun updateNewPassword(pw: String) { _uiState.value = _uiState.value.copy(newPassword = pw, error = null) }

    fun goToForgotPassword() { _uiState.value = _uiState.value.copy(step = AuthStep.FORGOT_PASSWORD, error = null) }
    fun backToPhoneEntry() { _uiState.value = AuthUiState(country = _uiState.value.country, phone = _uiState.value.phone) }

    fun checkPhone(onDirectLoginSuccess: () -> Unit) {
        val phone = _uiState.value.phone
        if (phone.isBlank()) return
        _uiState.value = _uiState.value.copy(isLoading = true, error = null)
        viewModelScope.launch {
            val user = authRepository.findByPhone(fullPhone())
            when {
                user == null -> {
                    _uiState.value = _uiState.value.copy(step = AuthStep.REGISTER, isLoading = false)
                }
                user.passwordHash != null -> {
                    _uiState.value = _uiState.value.copy(step = AuthStep.ENTER_PASSWORD, isLoading = false)
                }
                else -> {
                    // Registered but never set a password — log straight in, per spec.
                    when (val result = authRepository.login(fullPhone(), null)) {
                        is AuthResult.Success -> {
                            _uiState.value = _uiState.value.copy(isLoading = false)
                            onDirectLoginSuccess()
                        }
                        is AuthResult.Failure -> _uiState.value = _uiState.value.copy(isLoading = false, error = result.messageKey)
                    }
                }
            }
        }
    }

    fun login(onSuccess: () -> Unit) {
        val state = _uiState.value
        if (state.password.isBlank()) return
        _uiState.value = state.copy(isLoading = true, error = null)
        viewModelScope.launch {
            when (val result = authRepository.login(fullPhone(), state.password)) {
                is AuthResult.Success -> { _uiState.value = _uiState.value.copy(isLoading = false); onSuccess() }
                is AuthResult.Failure -> _uiState.value = _uiState.value.copy(isLoading = false, error = result.messageKey)
            }
        }
    }

    fun register(onSuccess: () -> Unit) {
        val state = _uiState.value
        if (state.name.isBlank()) return
        _uiState.value = state.copy(isLoading = true, error = null)
        viewModelScope.launch {
            val pwd = if (state.showPasswordFieldOnRegister) state.password.ifBlank { null } else null
            when (val result = authRepository.register(state.name, fullPhone(), state.country.dialCode, state.country.iso, pwd)) {
                is AuthResult.Success -> { _uiState.value = _uiState.value.copy(isLoading = false); onSuccess() }
                is AuthResult.Failure -> _uiState.value = _uiState.value.copy(isLoading = false, error = result.messageKey)
            }
        }
    }

    /** No SMS/OTP provider exists — the code is generated and shown to the admin in the Users panel to relay manually. */
    fun requestResetCode() {
        _uiState.value = _uiState.value.copy(isLoading = true, error = null)
        viewModelScope.launch {
            val code = authRepository.generateResetCode(fullPhone())
            if (code == null) {
                _uiState.value = _uiState.value.copy(isLoading = false, error = "userNotFound")
            } else {
                _uiState.value = _uiState.value.copy(isLoading = false, step = AuthStep.RESET_SENT, generatedResetCodeForDemo = code)
            }
        }
    }

    fun submitResetCode(onSuccess: () -> Unit) {
        val state = _uiState.value
        if (state.resetCode.length != 6 || state.newPassword.isBlank()) return
        _uiState.value = state.copy(isLoading = true, error = null)
        viewModelScope.launch {
            when (val result = authRepository.resetPassword(fullPhone(), state.resetCode, state.newPassword)) {
                is AuthResult.Success -> { _uiState.value = _uiState.value.copy(isLoading = false); onSuccess() }
                is AuthResult.Failure -> _uiState.value = _uiState.value.copy(isLoading = false, error = result.messageKey)
            }
        }
    }
}
