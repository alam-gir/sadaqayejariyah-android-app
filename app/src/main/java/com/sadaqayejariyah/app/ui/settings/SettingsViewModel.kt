package com.sadaqayejariyah.app.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sadaqayejariyah.app.core.localization.Lang
import com.sadaqayejariyah.app.data.repository.PreferencesRepository
import com.sadaqayejariyah.app.data.repository.ThemeMode
import com.sadaqayejariyah.app.notification.PrayerAlarmScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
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
    // false on Android 12+ when the app hasn't been granted exact-alarm scheduling; prayer
    // reminders still fire in that case (via an inexact fallback) but with less precision.
    val exactAlarmsAvailable: Boolean = true,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    private val exactAlarmsAvailable = MutableStateFlow(PrayerAlarmScheduler.canScheduleExactAlarms(context))

    val uiState = combine(
        preferencesRepository.language,
        preferencesRepository.themeMode,
        preferencesRepository.prayerNotificationsEnabled,
        preferencesRepository.competitionNotificationsEnabled,
        preferencesRepository.blogNotificationsEnabled,
        exactAlarmsAvailable,
    ) { values ->
        SettingsUiState(
            language = values[0] as Lang,
            themeMode = values[1] as ThemeMode,
            prayerNotifs = values[2] as Boolean,
            competitionNotifs = values[3] as Boolean,
            blogNotifs = values[4] as Boolean,
            exactAlarmsAvailable = values[5] as Boolean,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsUiState())

    fun setLanguage(lang: Lang) = viewModelScope.launch { preferencesRepository.setLanguage(lang) }
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    fun setPrayerNotifs(v: Boolean) = viewModelScope.launch { preferencesRepository.setPrayerNotificationsEnabled(v) }
    fun setCompetitionNotifs(v: Boolean) = viewModelScope.launch { preferencesRepository.setCompetitionNotificationsEnabled(v) }
    fun setBlogNotifs(v: Boolean) = viewModelScope.launch { preferencesRepository.setBlogNotificationsEnabled(v) }

    /** Re-checks exact-alarm availability, e.g. after the user returns from the system settings screen. */
    fun refreshExactAlarmAvailability() {
        exactAlarmsAvailable.value = PrayerAlarmScheduler.canScheduleExactAlarms(context)
    }
}
