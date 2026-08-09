package com.sadaqayejariyah.app.ui.admin.alerts

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sadaqayejariyah.app.data.local.entity.AlertEntity
import com.sadaqayejariyah.app.data.remote.ApiResult
import com.sadaqayejariyah.app.data.remote.actionErrorMessage
import com.sadaqayejariyah.app.data.remote.map
import com.sadaqayejariyah.app.data.repository.AlertRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

@HiltViewModel
class AlertEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val alertRepository: AlertRepository,
) : ViewModel() {
    val alertId: Long? = savedStateHandle.get<Long>("alertId")?.takeIf { it > 0 }

    /** Set only when navigated here via "use as template" — see AlertAdminListScreen. Ignored once [alertId] is non-null (editing an existing alert always wins). */
    private val templateId: Long? = savedStateHandle.get<Long>("templateId")?.takeIf { it > 0 }

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    /**
     * Loads either the existing alert being edited, or — for a "use as template" flow — a fresh,
     * unsaved copy of a past alert's content with dates/id/serverId reset, per the spec's
     * "make alert again is client-side" note (BACKEND_API_SPEC.md § Alert endpoints): the old
     * alert row is left completely untouched, history stays intact.
     */
    fun loadExisting(onLoaded: (AlertEntity) -> Unit) {
        val id = alertId
        if (id != null) {
            viewModelScope.launch { alertRepository.getById(id)?.let(onLoaded) }
            return
        }
        val fromId = templateId ?: return
        viewModelScope.launch {
            alertRepository.getById(fromId)?.let { template ->
                onLoaded(
                    template.copy(
                        id = 0,
                        serverId = null,
                        startAtMillis = System.currentTimeMillis(),
                        endAtMillis = null,
                        isActive = true,
                        state = "scheduled",
                        syncedAt = 0,
                    )
                )
            }
        }
    }

    /** Admin-only create/update — requires connectivity (see AlertRepository); [onDone] only fires on success. */
    fun save(alert: AlertEntity, onDone: () -> Unit) {
        viewModelScope.launch {
            val result = if (alertId != null) {
                alertRepository.update(alert.copy(id = alertId))
            } else {
                alertRepository.create(alert).map { }
            }
            val error = result.actionErrorMessage()
            if (error == null) onDone() else _errorMessage.value = error
        }
    }

    fun deactivate(alert: AlertEntity, onDone: () -> Unit) {
        viewModelScope.launch {
            val result = alertRepository.deactivate(alert)
            val error = result.actionErrorMessage()
            if (error == null) onDone() else _errorMessage.value = error
        }
    }

    fun delete(alert: AlertEntity, onDone: () -> Unit) {
        viewModelScope.launch {
            val result = alertRepository.delete(alert)
            val error = result.actionErrorMessage()
            if (error == null) onDone() else _errorMessage.value = error
        }
    }

    /** Plain suspend passthrough — called directly from UploadingImagePickerField's own coroutine scope, not wrapped in viewModelScope, so the picker's local uploading state stays in sync with this call's lifetime. */
    suspend fun uploadImage(file: File): ApiResult<String> = alertRepository.uploadImage(file)

    fun clearError() { _errorMessage.value = null }
}
