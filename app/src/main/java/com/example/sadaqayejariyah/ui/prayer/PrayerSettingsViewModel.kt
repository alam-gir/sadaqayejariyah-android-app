package com.example.sadaqayejariyah.ui.prayer

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.sadaqayejariyah.core.util.GeoResult
import com.example.sadaqayejariyah.core.util.LocationHelper
import com.example.sadaqayejariyah.data.repository.LocationPref
import com.example.sadaqayejariyah.data.repository.PreferencesRepository
import com.example.sadaqayejariyah.notification.PrayerAlarmScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PrayerSettingsUiState(
    val cityName: String = "",
    val madhab: String = "hanafi",
    val calculationMethod: String = "karachi",
    val adhanTone: String = "default",
    val notificationsEnabled: Boolean = true,
)

@HiltViewModel
class PrayerSettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesRepository: PreferencesRepository,
    private val alarmScheduler: PrayerAlarmScheduler,
) : ViewModel() {

    val uiState = combine(
        preferencesRepository.location,
        preferencesRepository.madhab,
        preferencesRepository.calculationMethod,
        preferencesRepository.adhanTone,
        preferencesRepository.prayerNotificationsEnabled,
    ) { location, madhab, calc, tone, notif ->
        PrayerSettingsUiState(
            cityName = location.cityName,
            madhab = madhab,
            calculationMethod = calc,
            adhanTone = tone,
            notificationsEnabled = notif,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PrayerSettingsUiState())

    private val _citySearchQuery = MutableStateFlow("")
    val citySearchQuery: StateFlow<String> = _citySearchQuery.asStateFlow()

    private val _citySearchResults = MutableStateFlow<List<GeoResult>>(emptyList())
    val citySearchResults: StateFlow<List<GeoResult>> = _citySearchResults.asStateFlow()

    private val _isDetecting = MutableStateFlow(false)
    val isDetecting: StateFlow<Boolean> = _isDetecting.asStateFlow()

    fun setMadhab(value: String) = viewModelScope.launch { preferencesRepository.setMadhab(value); rescheduleAlarms() }
    fun setCalculationMethod(value: String) = viewModelScope.launch { preferencesRepository.setCalculationMethod(value); rescheduleAlarms() }
    fun setAdhanTone(value: String) = viewModelScope.launch { preferencesRepository.setAdhanTone(value) }
    fun setNotificationsEnabled(value: Boolean) = viewModelScope.launch { preferencesRepository.setPrayerNotificationsEnabled(value); rescheduleAlarms() }

    fun onCitySearchQueryChange(query: String) {
        _citySearchQuery.value = query
        if (query.length < 2) { _citySearchResults.value = emptyList(); return }
        viewModelScope.launch { _citySearchResults.value = LocationHelper.searchCity(context, query) }
    }

    fun selectCity(result: GeoResult) {
        viewModelScope.launch { preferencesRepository.setLocation(LocationPref(result.cityName, result.latitude, result.longitude)); rescheduleAlarms() }
        _citySearchResults.value = emptyList()
        _citySearchQuery.value = ""
    }

    fun detectLocation() = viewModelScope.launch {
        _isDetecting.value = true
        val result = LocationHelper.getCurrentLocation(context)
        if (result != null) preferencesRepository.setLocation(LocationPref(result.cityName, result.latitude, result.longitude))
        _isDetecting.value = false
        rescheduleAlarms()
    }

    private suspend fun rescheduleAlarms() {
        alarmScheduler.scheduleNext(context)
    }
}
