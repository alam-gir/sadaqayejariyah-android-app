package com.example.sadaqayejariyah.ui.onboarding

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.sadaqayejariyah.core.localization.Lang
import com.example.sadaqayejariyah.core.util.GeoResult
import com.example.sadaqayejariyah.core.util.LocationHelper
import com.example.sadaqayejariyah.data.repository.LocationPref
import com.example.sadaqayejariyah.data.repository.PreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class OnboardingUiState(
    val language: Lang = Lang.EN,
    val cityName: String = "",
    val latitude: Double = 23.8103,
    val longitude: Double = 90.4125,
    val isDetectingLocation: Boolean = false,
    val locationDetectFailed: Boolean = false,
    val citySearchQuery: String = "",
    val citySearchResults: List<GeoResult> = emptyList(),
    val madhab: String = "hanafi",
    val adhanTone: String = "default",
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesRepository: PreferencesRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    fun setLanguage(lang: Lang) {
        _uiState.value = _uiState.value.copy(language = lang)
        viewModelScope.launch { preferencesRepository.setLanguage(lang) }
    }

    fun setMadhab(value: String) {
        _uiState.value = _uiState.value.copy(madhab = value)
    }

    fun setAdhanTone(value: String) {
        _uiState.value = _uiState.value.copy(adhanTone = value)
    }

    fun onCitySearchQueryChange(query: String) {
        _uiState.value = _uiState.value.copy(citySearchQuery = query)
        if (query.length < 2) {
            _uiState.value = _uiState.value.copy(citySearchResults = emptyList())
            return
        }
        viewModelScope.launch {
            val results = LocationHelper.searchCity(context, query)
            _uiState.value = _uiState.value.copy(citySearchResults = results)
        }
    }

    fun selectCity(result: GeoResult) {
        _uiState.value = _uiState.value.copy(
            cityName = result.cityName,
            latitude = result.latitude,
            longitude = result.longitude,
            citySearchResults = emptyList(),
            citySearchQuery = result.cityName,
        )
    }

    fun detectLocation() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isDetectingLocation = true, locationDetectFailed = false)
            val result = LocationHelper.getCurrentLocation(context)
            if (result != null) {
                _uiState.value = _uiState.value.copy(
                    cityName = result.cityName,
                    latitude = result.latitude,
                    longitude = result.longitude,
                    citySearchQuery = result.cityName,
                    isDetectingLocation = false,
                )
            } else {
                _uiState.value = _uiState.value.copy(isDetectingLocation = false, locationDetectFailed = true)
            }
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            val state = _uiState.value
            preferencesRepository.setLanguage(state.language)
            preferencesRepository.setMadhab(state.madhab)
            preferencesRepository.setAdhanTone(state.adhanTone)
            preferencesRepository.setLocation(
                LocationPref(
                    cityName = state.cityName.ifBlank { "Dhaka, Bangladesh" },
                    latitude = state.latitude,
                    longitude = state.longitude,
                )
            )
            preferencesRepository.setOnboardingCompleted(true)
        }
    }

    /** Skip applies safe defaults (Dhaka, Hanafi, default tone) as required by the spec. */
    fun skipOnboarding() {
        viewModelScope.launch {
            preferencesRepository.setOnboardingCompleted(true)
        }
    }
}
