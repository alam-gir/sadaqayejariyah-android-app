package com.example.sadaqayejariyah.ui.admin.competition

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.sadaqayejariyah.data.local.dao.DayCount
import com.example.sadaqayejariyah.data.local.entity.*
import com.example.sadaqayejariyah.data.repository.CompetitionRepository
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
)

@HiltViewModel
class CompetitionManageViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val competitionRepository: CompetitionRepository,
    private val userDao: com.example.sadaqayejariyah.data.local.dao.UserDao,
) : ViewModel() {

    val competitionId: Long = checkNotNull(savedStateHandle["competitionId"])

    private val _dailyTotals = MutableStateFlow<List<DayCount>>(emptyList())
    private val _participantUsers = MutableStateFlow<Map<Long, UserEntity>>(emptyMap())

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
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CompetitionManageUiState())

    init {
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

    fun approveCorrection(correction: CompetitionCorrectionEntity, modifiedAmount: Int?) {
        viewModelScope.launch { competitionRepository.approveCorrection(correction, modifiedAmount) }
    }

    fun rejectCorrection(correction: CompetitionCorrectionEntity, reason: String) {
        viewModelScope.launch { competitionRepository.rejectCorrection(correction, reason) }
    }

    fun banParticipant(userId: Long, banned: Boolean) {
        viewModelScope.launch { competitionRepository.setBanned(competitionId, userId, banned) }
    }

    fun createAnnouncement(titleEn: String, titleBn: String, bodyEn: String, bodyBn: String, pinned: Boolean, sendPush: Boolean) {
        viewModelScope.launch {
            competitionRepository.createAnnouncement(
                CompetitionAnnouncementEntity(
                    competitionId = competitionId, titleEn = titleEn, titleBn = titleBn.ifBlank { titleEn },
                    bodyEn = bodyEn, bodyBn = bodyBn.ifBlank { bodyEn }, isPinned = pinned, sendPush = sendPush,
                )
            )
        }
    }

    fun deleteAnnouncement(entity: CompetitionAnnouncementEntity) {
        viewModelScope.launch { competitionRepository.deleteAnnouncement(entity) }
    }

    fun archive() {
        viewModelScope.launch { uiState.value.competition?.let { competitionRepository.archive(it) } }
    }

    fun deletePermanently(onDone: () -> Unit) {
        viewModelScope.launch {
            uiState.value.competition?.let { competitionRepository.delete(it) }
            onDone()
        }
    }

    fun manualAdjustSubmission(userId: Long, newCount: Int) {
        viewModelScope.launch { competitionRepository.adjustSubmissionForToday(competitionId, userId, newCount) }
    }
}

@HiltViewModel
class CompetitionEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val competitionRepository: CompetitionRepository,
) : ViewModel() {
    val competitionId: Long? = savedStateHandle.get<Long>("competitionId")?.takeIf { it > 0 }

    fun loadExisting(onLoaded: (CompetitionEntity) -> Unit) {
        val id = competitionId ?: return
        viewModelScope.launch { competitionRepository.getById(id)?.let(onLoaded) }
    }

    fun save(entity: CompetitionEntity, onDone: () -> Unit) {
        viewModelScope.launch {
            if (competitionId != null) competitionRepository.update(entity.copy(id = competitionId))
            else competitionRepository.create(entity)
            onDone()
        }
    }
}
