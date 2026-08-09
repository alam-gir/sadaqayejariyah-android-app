package com.sadaqayejariyah.app.ui.competition

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sadaqayejariyah.app.core.util.todayEpochDay
import com.sadaqayejariyah.app.data.local.entity.*
import com.sadaqayejariyah.app.data.remote.ApiResult
import com.sadaqayejariyah.app.data.remote.actionErrorMessage
import com.sadaqayejariyah.app.data.repository.AuthRepository
import com.sadaqayejariyah.app.data.repository.CompetitionRepository
import com.sadaqayejariyah.app.data.repository.SubmitResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CompetitionDetailUiState(
    val competition: CompetitionEntity? = null,
    val currentUser: UserEntity? = null,
    val participantCount: Int = 0,
    val collectiveTotal: Int = 0,
    val mySubmissions: List<CompetitionSubmissionEntity> = emptyList(),
    val todaySubmission: CompetitionSubmissionEntity? = null,
    val announcements: List<CompetitionAnnouncementEntity> = emptyList(),
    val myCorrections: List<CompetitionCorrectionEntity> = emptyList(),
    val isLoading: Boolean = true,
)

private data class BaseData(
    val competition: CompetitionEntity?,
    val user: UserEntity?,
    val participantCount: Int,
    val collectiveTotal: Int,
    val announcements: List<CompetitionAnnouncementEntity>,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CompetitionDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val competitionRepository: CompetitionRepository,
    private val authRepository: AuthRepository,
) : ViewModel() {

    val competitionId: Long = checkNotNull(savedStateHandle["competitionId"])

    private val _isLoading = MutableStateFlow(true)

    private val baseFlow = combine(
        competitionRepository.observeById(competitionId),
        authRepository.currentUser,
        competitionRepository.observeParticipantCount(competitionId),
        competitionRepository.observeCollectiveTotal(competitionId),
        competitionRepository.observeAnnouncements(competitionId),
    ) { competition, user, participantCount, collectiveTotal, announcements ->
        BaseData(competition, user, participantCount, collectiveTotal, announcements)
    }

    val uiState: StateFlow<CompetitionDetailUiState> = baseFlow.flatMapLatest { base ->
        val userId = base.user?.id
        if (userId == null) {
            flowOf(
                CompetitionDetailUiState(
                    competition = base.competition,
                    currentUser = null,
                    participantCount = base.participantCount,
                    collectiveTotal = base.collectiveTotal,
                    announcements = base.announcements,
                    isLoading = _isLoading.value,
                )
            )
        } else {
            combine(
                competitionRepository.observeUserSubmissions(competitionId, userId),
                competitionRepository.observeUserCorrections(competitionId, userId),
            ) { submissions, corrections ->
                val today = todayEpochDay()
                CompetitionDetailUiState(
                    competition = base.competition,
                    currentUser = base.user,
                    participantCount = base.participantCount,
                    collectiveTotal = base.collectiveTotal,
                    mySubmissions = submissions,
                    todaySubmission = submissions.firstOrNull { it.epochDay == today },
                    announcements = base.announcements,
                    myCorrections = corrections,
                    isLoading = _isLoading.value,
                )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CompetitionDetailUiState())

    private val _isParticipant = MutableStateFlow(false)
    val isParticipant: StateFlow<Boolean> = _isParticipant.asStateFlow()

    private val _submitResult = MutableStateFlow<SubmitResult?>(null)
    val submitResult: StateFlow<SubmitResult?> = _submitResult.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    init {
        viewModelScope.launch {
            authRepository.currentUser.collect { user ->
                _isParticipant.value = if (user != null) competitionRepository.isParticipant(competitionId, user.id) else false
            }
        }
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _isLoading.value = true
            competitionRepository.refreshCompetitionDetail(competitionId)
            competitionRepository.refreshAnnouncements(competitionId)
            val userId = authRepository.currentUser.first()?.id
            if (userId != null) {
                competitionRepository.refreshMySubmissions(competitionId)
                competitionRepository.refreshCorrections(competitionId)
            }
            _isLoading.value = false
        }
    }

    fun register() {
        viewModelScope.launch {
            val userId = uiState.value.currentUser?.id ?: return@launch
            val result = competitionRepository.join(competitionId, userId)
            if (result is ApiResult.Success) {
                _isParticipant.value = true
            } else {
                _actionError.value = result.actionErrorMessage()
            }
        }
    }

    fun submitZikr(count: Int) {
        viewModelScope.launch {
            val comp = uiState.value.competition ?: return@launch
            val userId = uiState.value.currentUser?.id ?: return@launch
            _submitResult.value = competitionRepository.submitZikr(comp, userId, count)
        }
    }

    fun clearSubmitResult() { _submitResult.value = null }
    fun clearActionError() { _actionError.value = null }

    fun requestCorrection(type: String, amount: Int, reason: String) {
        viewModelScope.launch {
            val userId = uiState.value.currentUser?.id ?: return@launch
            val result = competitionRepository.requestCorrection(competitionId, userId, type, amount, reason)
            if (result !is ApiResult.Success) _actionError.value = result.actionErrorMessage()
        }
    }
}
