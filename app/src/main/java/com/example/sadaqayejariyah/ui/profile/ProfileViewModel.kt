package com.example.sadaqayejariyah.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.sadaqayejariyah.data.local.entity.UserEntity
import com.example.sadaqayejariyah.data.repository.AuthRepository
import com.example.sadaqayejariyah.data.repository.CompetitionRepository
import com.example.sadaqayejariyah.data.repository.PreferencesRepository
import com.example.sadaqayejariyah.data.repository.ThemeMode
import com.example.sadaqayejariyah.data.repository.ZikrRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileUiState(
    val user: UserEntity? = null,
    val dayStreak: Int = 0,
    val totalZikrs: Int = 0,
    val zikrsTracked: Int = 0,
    val competitionsWon: Int = 0,
    val language: com.example.sadaqayejariyah.core.localization.Lang = com.example.sadaqayejariyah.core.localization.Lang.EN,
    val themeMode: ThemeMode = ThemeMode.AUTO,
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val preferencesRepository: PreferencesRepository,
    private val zikrRepository: ZikrRepository,
    private val competitionRepository: CompetitionRepository,
) : ViewModel() {

    val uiState = combine(
        authRepository.currentUser,
        zikrRepository.observeStreak(),
        zikrRepository.observeAllTimeTotal(),
        zikrRepository.observeAll(),
        preferencesRepository.language,
    ) { user, streak, total, zikrItems, lang ->
        ProfileUiState(
            user = user,
            dayStreak = streak?.currentStreak ?: 0,
            totalZikrs = total,
            zikrsTracked = zikrItems.size,
            language = lang,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ProfileUiState())

    fun logout() {
        viewModelScope.launch { authRepository.logout() }
    }
}
