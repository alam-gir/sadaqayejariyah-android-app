package com.sadaqayejariyah.app.ui.donation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sadaqayejariyah.app.data.local.entity.DonationMethodEntity
import com.sadaqayejariyah.app.data.local.entity.DonationSettingsEntity
import com.sadaqayejariyah.app.data.repository.DonationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class DonationUiState(
    val settings: DonationSettingsEntity = DonationSettingsEntity(),
    val methods: List<DonationMethodEntity> = emptyList(),
)

@HiltViewModel
class DonationViewModel @Inject constructor(
    donationRepository: DonationRepository,
) : ViewModel() {
    val uiState = combine(donationRepository.observeSettings(), donationRepository.observeActiveMethods()) { settings, methods ->
        DonationUiState(settings, methods)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DonationUiState())
}
