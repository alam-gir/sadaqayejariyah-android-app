package com.sadaqayejariyah.app.ui.competition

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sadaqayejariyah.app.core.util.todayEpochDay
import com.sadaqayejariyah.app.data.local.entity.CompetitionEntity
import com.sadaqayejariyah.app.data.remote.ApiResult
import com.sadaqayejariyah.app.data.repository.CompetitionRepository
import com.sadaqayejariyah.app.data.repository.competitionStatusLabel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class CompetitionFilter { ALL, LIVE, UPCOMING, ENDED }

data class CompetitionListUiState(
    val filter: CompetitionFilter = CompetitionFilter.ALL,
    val items: List<CompetitionEntity> = emptyList(),
    val isLoading: Boolean = false,
    val isStale: Boolean = false,
)

@HiltViewModel
class CompetitionListViewModel @Inject constructor(
    private val competitionRepository: CompetitionRepository,
) : ViewModel() {

    private val _filter = MutableStateFlow(CompetitionFilter.ALL)
    val filter: StateFlow<CompetitionFilter> = _filter.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    private val _isStale = MutableStateFlow(false)

    val uiState = combine(competitionRepository.observeActive(), _filter, _isLoading, _isStale) { all, filter, loading, stale ->
        val today = todayEpochDay()
        val filtered = when (filter) {
            CompetitionFilter.ALL -> all.filter { it.status != "draft" }
            CompetitionFilter.LIVE -> all.filter { competitionStatusLabel(it, today) == "live" }
            CompetitionFilter.UPCOMING -> all.filter { competitionStatusLabel(it, today) == "upcoming" }
            CompetitionFilter.ENDED -> all.filter { competitionStatusLabel(it, today) == "ended" }
        }
        CompetitionListUiState(filter, filtered.sortedByDescending { it.startDateEpochDay }, loading, stale)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CompetitionListUiState())

    init { refresh() }

    fun setFilter(filter: CompetitionFilter) { _filter.value = filter }

    fun refresh() {
        viewModelScope.launch {
            _isLoading.value = true
            val result = competitionRepository.refreshCompetitions()
            _isStale.value = result !is ApiResult.Success
            _isLoading.value = false
        }
    }
}
