package com.sadaqayejariyah.app.ui.admin.alerts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sadaqayejariyah.app.data.local.entity.AlertEntity
import com.sadaqayejariyah.app.data.remote.actionErrorMessage
import com.sadaqayejariyah.app.data.repository.AlertRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AlertAdminListViewModel @Inject constructor(
    private val alertRepository: AlertRepository,
) : ViewModel() {
    val alerts = alertRepository.observeAllForAdmin().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            _isLoading.value = true
            val result = alertRepository.refreshAdminList()
            _errorMessage.value = result.actionErrorMessage()
            _isLoading.value = false
        }
    }

    fun delete(alert: AlertEntity) {
        viewModelScope.launch {
            val result = alertRepository.delete(alert)
            _errorMessage.value = result.actionErrorMessage()
        }
    }

    fun clearError() { _errorMessage.value = null }
}
