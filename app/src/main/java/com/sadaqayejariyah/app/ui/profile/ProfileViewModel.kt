package com.sadaqayejariyah.app.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sadaqayejariyah.app.data.local.entity.UserEntity
import com.sadaqayejariyah.app.data.repository.AuthRepository
import com.sadaqayejariyah.app.data.repository.AuthResult
import com.sadaqayejariyah.app.data.repository.CompetitionRepository
import com.sadaqayejariyah.app.data.repository.GUEST_USER_ID
import com.sadaqayejariyah.app.data.repository.PreferencesRepository
import com.sadaqayejariyah.app.data.repository.ThemeMode
import com.sadaqayejariyah.app.data.repository.ZikrRepository
import com.sadaqayejariyah.app.core.util.normalizedFullPhone
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileUiState(
    val user: UserEntity? = null,
    val dayStreak: Int = 0,
    val totalZikrs: Int = 0,
    val zikrsTracked: Int = 0,
    val competitionsWon: Int = 0,
    val language: com.sadaqayejariyah.app.core.localization.Lang = com.sadaqayejariyah.app.core.localization.Lang.EN,
    val themeMode: ThemeMode = ThemeMode.AUTO,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val preferencesRepository: PreferencesRepository,
    private val zikrRepository: ZikrRepository,
    private val competitionRepository: CompetitionRepository,
) : ViewModel() {

    val uiState = authRepository.currentUser.flatMapLatest { user ->
        val userId = user?.id ?: GUEST_USER_ID
        combine(
            zikrRepository.observeStreak(userId),
            zikrRepository.observeAllTimeTotal(userId),
            zikrRepository.observeAll(),
            preferencesRepository.language,
        ) { streak, total, zikrItems, lang ->
            ProfileUiState(
                user = user,
                dayStreak = streak?.currentStreak ?: 0,
                totalZikrs = total,
                zikrsTracked = zikrItems.size,
                language = lang,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ProfileUiState())

    fun logout() {
        viewModelScope.launch { authRepository.logout() }
    }

    fun updateProfile(name: String, avatarUri: String?, onResult: (AuthResult) -> Unit) {
        val userId = uiState.value.user?.id ?: return
        viewModelScope.launch { onResult(authRepository.updateProfile(userId, name, avatarUri)) }
    }

    /** [newLocalNumber] is just the digits after the user's existing dial code — country isn't changeable here. */
    fun changePhone(newLocalNumber: String, onResult: (AuthResult) -> Unit) {
        val user = uiState.value.user ?: return
        viewModelScope.launch { onResult(authRepository.changePhone(user.id, normalizedFullPhone(user.countryCode, newLocalNumber))) }
    }

    /** No SMS/OTP provider exists — always resolves to a generic message, never reveals whether the phone exists. */
    fun requestPasswordResetCode(onSent: () -> Unit) {
        val user = uiState.value.user ?: return
        viewModelScope.launch {
            authRepository.requestPasswordReset(user.phone)
            onSent()
        }
    }

    fun submitPasswordReset(code: String, newPassword: String, onResult: (AuthResult) -> Unit) {
        val user = uiState.value.user ?: return
        viewModelScope.launch {
            onResult(authRepository.confirmPasswordReset(user.phone, code, newPassword))
        }
    }
}
