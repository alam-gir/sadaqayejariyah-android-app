package com.example.sadaqayejariyah.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.sadaqayejariyah.core.localization.Lang
import com.example.sadaqayejariyah.data.repository.PreferencesRepository
import com.example.sadaqayejariyah.data.repository.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val language: Lang = Lang.EN,
    val themeMode: ThemeMode = ThemeMode.AUTO,
    val prayerNotifs: Boolean = true,
    val competitionNotifs: Boolean = true,
    val blogNotifs: Boolean = true,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
) : ViewModel() {

    val uiState = combine(
        preferencesRepository.language,
        preferencesRepository.themeMode,
        preferencesRepository.prayerNotificationsEnabled,
        preferencesRepository.competitionNotificationsEnabled,
        preferencesRepository.blogNotificationsEnabled,
    ) { lang, theme, prayer, comp, blog ->
        SettingsUiState(lang, theme, prayer, comp, blog)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsUiState())

    fun setLanguage(lang: Lang) = viewModelScope.launch { preferencesRepository.setLanguage(lang) }
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    fun setPrayerNotifs(v: Boolean) = viewModelScope.launch { preferencesRepository.setPrayerNotificationsEnabled(v) }
    fun setCompetitionNotifs(v: Boolean) = viewModelScope.launch { preferencesRepository.setCompetitionNotificationsEnabled(v) }
    fun setBlogNotifs(v: Boolean) = viewModelScope.launch { preferencesRepository.setBlogNotificationsEnabled(v) }
}
