package com.sadaqayejariyah.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sadaqayejariyah.app.core.util.Country
import com.sadaqayejariyah.app.core.util.defaultCountry
import com.sadaqayejariyah.app.core.util.normalizedFullPhone
import com.sadaqayejariyah.app.data.repository.AuthRepository
import com.sadaqayejariyah.app.data.repository.AuthResult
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
    val resetCode: String = "",
    val newPassword: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    /** Non-error confirmation text (e.g. "reset request sent", "password changed — please log in"). */
    val info: String? = null,
)

/**
 * Registration always requires a password now (min 8 chars, enforced both here and server-side)
 * and login always checks it — the old "register with no password, log straight in on phone
 * alone" path was one of the audited security holes and has been removed entirely.
 */
@HiltViewModel
class LoginViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private fun fullPhone(): String = normalizedFullPhone(_uiState.value.country.dialCode, _uiState.value.phone)

    fun updateCountry(country: Country) { _uiState.value = _uiState.value.copy(country = country) }
    fun updatePhone(phone: String) { _uiState.value = _uiState.value.copy(phone = phone.filter { it.isDigit() }, error = null) }
    fun updatePassword(password: String) { _uiState.value = _uiState.value.copy(password = password, error = null) }
    fun updateName(name: String) { _uiState.value = _uiState.value.copy(name = name, error = null) }
    fun updateResetCode(code: String) { _uiState.value = _uiState.value.copy(resetCode = code.filter { it.isDigit() }, error = null) }
    fun updateNewPassword(pw: String) { _uiState.value = _uiState.value.copy(newPassword = pw, error = null) }

    fun goToLoginStep() {
        if (_uiState.value.phone.isBlank()) return
        _uiState.value = _uiState.value.copy(step = AuthStep.ENTER_PASSWORD, error = null, info = null)
    }

    fun goToRegisterStep() {
        if (_uiState.value.phone.isBlank()) return
        _uiState.value = _uiState.value.copy(step = AuthStep.REGISTER, error = null, info = null)
    }

    fun goToForgotPassword() { _uiState.value = _uiState.value.copy(step = AuthStep.FORGOT_PASSWORD, error = null, info = null) }
    fun backToPhoneEntry() { _uiState.value = AuthUiState(country = _uiState.value.country, phone = _uiState.value.phone) }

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
        if (state.password.length < 8) {
            _uiState.value = state.copy(error = "passwordTooShort")
            return
        }
        _uiState.value = state.copy(isLoading = true, error = null)
        viewModelScope.launch {
            when (val result = authRepository.register(state.name, fullPhone(), state.country.dialCode, state.country.iso, state.password)) {
                is AuthResult.Success -> { _uiState.value = _uiState.value.copy(isLoading = false); onSuccess() }
                is AuthResult.Failure -> _uiState.value = _uiState.value.copy(isLoading = false, error = result.messageKey)
            }
        }
    }

    /**
     * Never reveals whether the phone is registered and never returns a code to the client
     * (audited fix — the code is only ever readable by an admin, via the admin panel).
     */
    fun requestResetCode() {
        _uiState.value = _uiState.value.copy(isLoading = true, error = null)
        viewModelScope.launch {
            when (val result = authRepository.requestPasswordReset(fullPhone())) {
                is AuthResult.Success -> _uiState.value = _uiState.value.copy(isLoading = false, step = AuthStep.RESET_SENT)
                is AuthResult.Failure -> _uiState.value = _uiState.value.copy(isLoading = false, error = result.messageKey)
            }
        }
    }

    fun submitResetCode() {
        val state = _uiState.value
        if (state.resetCode.length != 6 || state.newPassword.isBlank()) return
        if (state.newPassword.length < 8) {
            _uiState.value = state.copy(error = "passwordTooShort")
            return
        }
        _uiState.value = state.copy(isLoading = true, error = null)
        viewModelScope.launch {
            when (val result = authRepository.confirmPasswordReset(fullPhone(), state.resetCode, state.newPassword)) {
                is AuthResult.Success -> {
                    // The confirm endpoint doesn't return tokens, so route back to a normal login
                    // with the new password rather than pretending we're signed in.
                    _uiState.value = AuthUiState(
                        country = state.country, phone = state.phone,
                        step = AuthStep.ENTER_PASSWORD, info = "passwordChangedPleaseLogin",
                    )
                }
                is AuthResult.Failure -> _uiState.value = _uiState.value.copy(isLoading = false, error = result.messageKey)
            }
        }
    }
}
