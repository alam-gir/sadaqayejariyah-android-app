package com.example.sadaqayejariyah.ui.competition

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.sadaqayejariyah.core.util.todayEpochDay
import com.example.sadaqayejariyah.data.local.entity.CompetitionEntity
import com.example.sadaqayejariyah.data.repository.CompetitionRepository
import com.example.sadaqayejariyah.data.repository.competitionStatusLabel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

enum class CompetitionFilter { ALL, LIVE, UPCOMING, ENDED }

data class CompetitionListUiState(
    val filter: CompetitionFilter = CompetitionFilter.ALL,
    val items: List<CompetitionEntity> = emptyList(),
)

@HiltViewModel
class CompetitionListViewModel @Inject constructor(
    competitionRepository: CompetitionRepository,
) : ViewModel() {

    private val _filter = MutableStateFlow(CompetitionFilter.ALL)
    val filter: StateFlow<CompetitionFilter> = _filter.asStateFlow()

    val uiState = combine(competitionRepository.observeActive(), _filter) { all, filter ->
        val today = todayEpochDay()
        val filtered = when (filter) {
            CompetitionFilter.ALL -> all.filter { it.status != "draft" }
            CompetitionFilter.LIVE -> all.filter { competitionStatusLabel(it, today) == "live" }
            CompetitionFilter.UPCOMING -> all.filter { competitionStatusLabel(it, today) == "upcoming" }
            CompetitionFilter.ENDED -> all.filter { competitionStatusLabel(it, today) == "ended" }
        }
        CompetitionListUiState(filter, filtered.sortedByDescending { it.startDateEpochDay })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CompetitionListUiState())

    fun setFilter(filter: CompetitionFilter) { _filter.value = filter }
}
