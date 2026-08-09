package com.sadaqayejariyah.app.ui.alerts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sadaqayejariyah.app.data.remote.ApiResult
import com.sadaqayejariyah.app.data.remote.dto.AlertDto
import com.sadaqayejariyah.app.data.repository.AlertRepository
import com.sadaqayejariyah.app.data.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Drives [AlertPopupHost] — see BACKEND_API_SPEC.md § "Alert eligibility and dismissal semantics".
 * Scoped to the Activity (hiltViewModel() called outside the NavHost, so it survives navigation
 * and configuration changes for the lifetime of the process) — [checkOnceIfNeeded] is guarded by
 * [hasChecked] so the eligibility fetch runs exactly once per app session, not on every screen.
 */
@HiltViewModel
class AlertPopupViewModel @Inject constructor(
    private val alertRepository: AlertRepository,
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val queue = MutableStateFlow<List<AlertDto>>(emptyList())
    val currentAlert: StateFlow<AlertDto?> =
        queue.map { it.firstOrNull() }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private var hasChecked = false

    /** Waits for an authenticated user (the endpoint requires bearer auth — guests never see alerts), then fetches eligible alerts once. Safe to call repeatedly; only the first call after process start does anything. */
    fun checkOnceIfNeeded() {
        if (hasChecked) return
        hasChecked = true
        viewModelScope.launch {
            authRepository.currentUser.filterNotNull().first()
            val result = alertRepository.fetchActiveAlerts()
            if (result is ApiResult.Success) {
                queue.value = result.data
            }
        }
    }

    /** Dismisses the currently-shown alert and advances to the next queued one, if any — the spec's "the client shows them one at a time" behavior. */
    fun dismissCurrent(dontShowAgain: Boolean) {
        val alert = queue.value.firstOrNull() ?: return
        viewModelScope.launch {
            alertRepository.dismiss(alert.id, dontShowAgain)
            queue.value = queue.value.drop(1)
        }
    }
}
