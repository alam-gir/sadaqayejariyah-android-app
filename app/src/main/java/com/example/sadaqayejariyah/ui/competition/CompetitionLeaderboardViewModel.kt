package com.example.sadaqayejariyah.ui.competition

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.sadaqayejariyah.data.local.dao.LeaderboardRow
import com.example.sadaqayejariyah.data.local.entity.UserEntity
import com.example.sadaqayejariyah.data.repository.AuthRepository
import com.example.sadaqayejariyah.data.repository.CompetitionRepository
import com.example.sadaqayejariyah.data.repository.LeaderboardPeriod
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LeaderboardEntryUi(val rank: Int, val user: UserEntity?, val total: Int, val isMe: Boolean)

data class LeaderboardUiState(
    val period: LeaderboardPeriod = LeaderboardPeriod.ALL_TIME,
    val entries: List<LeaderboardEntryUi> = emptyList(),
    val isLoading: Boolean = true,
)

@HiltViewModel
class CompetitionLeaderboardViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val competitionRepository: CompetitionRepository,
    private val authRepository: AuthRepository,
    private val userDao: com.example.sadaqayejariyah.data.local.dao.UserDao,
) : ViewModel() {

    val competitionId: Long = checkNotNull(savedStateHandle["competitionId"])

    private val _uiState = MutableStateFlow(LeaderboardUiState())
    val uiState: StateFlow<LeaderboardUiState> = _uiState.asStateFlow()

    init { load(LeaderboardPeriod.ALL_TIME) }

    fun load(period: LeaderboardPeriod) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(period = period, isLoading = true)
            val myId = authRepository.currentUser.first()?.id
            val rows: List<LeaderboardRow> = competitionRepository.leaderboard(competitionId, period)
            val entries = rows.mapIndexed { index, row ->
                LeaderboardEntryUi(
                    rank = index + 1,
                    user = userDao.findById(row.userId),
                    total = row.total,
                    isMe = row.userId == myId,
                )
            }
            _uiState.value = _uiState.value.copy(entries = entries, isLoading = false)
        }
    }
}
