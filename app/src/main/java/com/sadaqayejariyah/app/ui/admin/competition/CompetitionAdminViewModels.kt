package com.sadaqayejariyah.app.ui.admin.competition

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sadaqayejariyah.app.data.local.dao.DayCount
import com.sadaqayejariyah.app.data.local.entity.*
import com.sadaqayejariyah.app.data.remote.ApiResult
import com.sadaqayejariyah.app.data.remote.actionErrorMessage
import com.sadaqayejariyah.app.data.repository.CompetitionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CompetitionAdminListViewModel @Inject constructor(
    private val competitionRepository: CompetitionRepository,
) : ViewModel() {
    val competitions = competitionRepository.observeAllForAdmin()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            _isLoading.value = true
            competitionRepository.refreshCompetitions()
            _isLoading.value = false
        }
    }
}

data class CompetitionManageUiState(
    val competition: CompetitionEntity? = null,
    val participants: List<CompetitionParticipantEntity> = emptyList(),
    val participantUsers: Map<Long, UserEntity> = emptyMap(),
    val submissions: List<CompetitionSubmissionEntity> = emptyList(),
    val corrections: List<CompetitionCorrectionEntity> = emptyList(),
    val announcements: List<CompetitionAnnouncementEntity> = emptyList(),
    val collectiveTotal: Int = 0,
    val dailyTotals: List<DayCount> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
)

@HiltViewModel
class CompetitionManageViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val competitionRepository: CompetitionRepository,
    private val userDao: com.sadaqayejariyah.app.data.local.dao.UserDao,
) : ViewModel() {

    val competitionId: Long = checkNotNull(savedStateHandle["competitionId"])

    private val _dailyTotals = MutableStateFlow<List<DayCount>>(emptyList())
    private val _participantUsers = MutableStateFlow<Map<Long, UserEntity>>(emptyMap())
    private val _isLoading = MutableStateFlow(true)
    private val _errorMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<CompetitionManageUiState> = combine(
        competitionRepository.observeById(competitionId),
        competitionRepository.observeParticipants(competitionId),
        competitionRepository.observeAllSubmissions(competitionId),
        competitionRepository.observeCorrections(competitionId),
        competitionRepository.observeAnnouncements(competitionId),
        competitionRepository.observeCollectiveTotal(competitionId),
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val competition = values[0] as CompetitionEntity?
        @Suppress("UNCHECKED_CAST")
        val participants = values[1] as List<CompetitionParticipantEntity>
        @Suppress("UNCHECKED_CAST")
        val submissions = values[2] as List<CompetitionSubmissionEntity>
        @Suppress("UNCHECKED_CAST")
        val corrections = values[3] as List<CompetitionCorrectionEntity>
        @Suppress("UNCHECKED_CAST")
        val announcements = values[4] as List<CompetitionAnnouncementEntity>
        val collectiveTotal = values[5] as Int
        CompetitionManageUiState(
            competition = competition,
            participants = participants,
            participantUsers = _participantUsers.value,
            submissions = submissions,
            corrections = corrections,
            announcements = announcements,
            collectiveTotal = collectiveTotal,
            dailyTotals = _dailyTotals.value,
            isLoading = _isLoading.value,
            errorMessage = _errorMessage.value,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CompetitionManageUiState())

    init {
        refresh()
        viewModelScope.launch {
            _dailyTotals.value = competitionRepository.dailyTotals(competitionId)
        }
        viewModelScope.launch {
            competitionRepository.observeParticipants(competitionId).collect { participants ->
                val map = participants.mapNotNull { p -> userDao.findById(p.userId)?.let { p.userId to it } }.toMap()
                _participantUsers.value = map
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            _isLoading.value = true
            competitionRepository.refreshCompetitionDetail(competitionId)
            competitionRepository.refreshParticipants(competitionId)
            competitionRepository.refreshCorrections(competitionId)
            competitionRepository.refreshAnnouncements(competitionId)
            _isLoading.value = false
        }
    }

    private fun runAdminAction(block: suspend () -> ApiResult<*>) {
        viewModelScope.launch {
            val result = block()
            _errorMessage.value = result.actionErrorMessage()
        }
    }

    fun clearError() { _errorMessage.value = null }

    fun approveCorrection(correction: CompetitionCorrectionEntity, modifiedAmount: Int?) =
        runAdminAction { competitionRepository.approveCorrection(correction, modifiedAmount) }

    fun rejectCorrection(correction: CompetitionCorrectionEntity, reason: String) =
        runAdminAction { competitionRepository.rejectCorrection(correction, reason) }

    fun banParticipant(userId: Long, banned: Boolean) =
        runAdminAction { competitionRepository.setBanned(competitionId, userId, banned) }

    fun createAnnouncement(titleEn: String, titleBn: String, bodyEn: String, bodyBn: String, pinned: Boolean, sendPush: Boolean) {
        runAdminAction {
            competitionRepository.createAnnouncement(
                CompetitionAnnouncementEntity(
                    competitionId = competitionId, titleEn = titleEn, titleBn = titleBn.ifBlank { titleEn },
                    bodyEn = bodyEn, bodyBn = bodyBn.ifBlank { bodyEn }, isPinned = pinned, sendPush = sendPush,
                )
            )
        }
    }

    fun deleteAnnouncement(entity: CompetitionAnnouncementEntity) =
        runAdminAction { competitionRepository.deleteAnnouncement(entity) }

    fun archive() {
        runAdminAction { uiState.value.competition?.let { competitionRepository.archive(it) } ?: ApiResult.UnknownError(null) }
    }

    fun deletePermanently(onDone: () -> Unit) {
        viewModelScope.launch {
            uiState.value.competition?.let { competitionRepository.delete(it) }
            onDone()
        }
    }

    fun manualAdjustSubmission(userId: Long, newCount: Int) =
        runAdminAction { competitionRepository.adjustSubmissionForToday(competitionId, userId, newCount) }
}

@HiltViewModel
class CompetitionEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val competitionRepository: CompetitionRepository,
) : ViewModel() {
    val competitionId: Long? = savedStateHandle.get<Long>("competitionId")?.takeIf { it > 0 }

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun loadExisting(onLoaded: (CompetitionEntity) -> Unit) {
        val id = competitionId ?: return
        viewModelScope.launch { competitionRepository.getById(id)?.let(onLoaded) }
    }

    fun save(entity: CompetitionEntity, onDone: () -> Unit) {
        viewModelScope.launch {
            val result = if (competitionId != null) {
                competitionRepository.update(entity.copy(id = competitionId))
            } else {
                competitionRepository.create(entity)
            }
            val error = result.actionErrorMessage()
            if (error == null) onDone() else _errorMessage.value = error
        }
    }

    fun clearError() { _errorMessage.value = null }
}
