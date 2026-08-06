package com.example.sadaqayejariyah.ui.qibla

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.sadaqayejariyah.data.repository.LocationPref
import com.example.sadaqayejariyah.data.repository.PreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class QiblaViewModel @Inject constructor(
    preferencesRepository: PreferencesRepository,
) : ViewModel() {
    val location: StateFlow<LocationPref> = preferencesRepository.location
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LocationPref("Dhaka, Bangladesh", 23.8103, 90.4125))
}
