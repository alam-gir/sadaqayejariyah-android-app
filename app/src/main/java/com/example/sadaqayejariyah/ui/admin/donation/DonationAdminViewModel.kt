package com.example.sadaqayejariyah.ui.admin.donation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.sadaqayejariyah.data.local.entity.DonationMethodEntity
import com.example.sadaqayejariyah.data.local.entity.DonationSettingsEntity
import com.example.sadaqayejariyah.data.repository.DonationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DonationAdminUiState(
    val settings: DonationSettingsEntity = DonationSettingsEntity(),
    val methods: List<DonationMethodEntity> = emptyList(),
)

@HiltViewModel
class DonationAdminViewModel @Inject constructor(
    private val donationRepository: DonationRepository,
) : ViewModel() {

    val uiState = combine(donationRepository.observeSettings(), donationRepository.observeAllMethods()) { settings, methods ->
        DonationAdminUiState(settings, methods)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DonationAdminUiState())

    fun updateSettings(settings: DonationSettingsEntity) {
        viewModelScope.launch { donationRepository.updateSettings(settings) }
    }

    fun addMethod(method: DonationMethodEntity) {
        viewModelScope.launch { donationRepository.addMethod(method) }
    }

    fun updateMethod(method: DonationMethodEntity) {
        viewModelScope.launch { donationRepository.updateMethod(method) }
    }

    fun deleteMethod(method: DonationMethodEntity) {
        viewModelScope.launch { donationRepository.deleteMethod(method) }
    }

    fun moveMethod(method: DonationMethodEntity, delta: Int) {
        viewModelScope.launch {
            val list = uiState.value.methods.sortedBy { it.sortOrder }
            val index = list.indexOfFirst { it.id == method.id }
            val newIndex = (index + delta).coerceIn(0, list.size - 1)
            if (newIndex == index) return@launch
            val reordered = list.toMutableList().apply { add(newIndex, removeAt(index)) }
            reordered.forEachIndexed { i, m -> donationRepository.updateMethod(m.copy(sortOrder = i)) }
        }
    }
}
