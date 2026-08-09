package com.sadaqayejariyah.app.ui.tasbih

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sadaqayejariyah.app.core.util.todayEpochDay
import com.sadaqayejariyah.app.data.repository.AuthRepository
import com.sadaqayejariyah.app.data.repository.GUEST_USER_ID
import com.sadaqayejariyah.app.data.repository.ZikrRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class InsightRange(val days: Int) { WEEK(7), MONTH(30), QUARTER(90) }

data class TasbihInsightsUiState(
    val range: InsightRange = InsightRange.WEEK,
    val dailyValues: List<Int> = emptyList(),
    val dailyLabels: List<String> = emptyList(),
    val heatmapDays: List<Long> = emptyList(),
    val heatmapCounts: Map<Long, Int> = emptyMap(),
    val isLoading: Boolean = true,
)

@HiltViewModel
class TasbihInsightsViewModel @Inject constructor(
    private val zikrRepository: ZikrRepository,
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(TasbihInsightsUiState())
    val uiState: StateFlow<TasbihInsightsUiState> = _uiState.asStateFlow()

    init { load(InsightRange.WEEK) }

    private suspend fun currentUserId(): Long = authRepository.currentUser.first()?.id ?: GUEST_USER_ID

    fun load(range: InsightRange) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(range = range, isLoading = true)
            val userId = currentUserId()
            val today = todayEpochDay()
            val totals = zikrRepository.dailyTotalsAll(userId, range.days).associate { it.epochDay to it.total }
            val days = (range.days - 1 downTo 0).map { today - it }
            _uiState.value = _uiState.value.copy(
                dailyValues = days.map { totals[it] ?: 0 },
                dailyLabels = days.map { java.time.LocalDate.ofEpochDay(it).dayOfMonth.toString() },
                isLoading = false,
            )
            loadHeatmap(userId)
        }
    }

    private suspend fun loadHeatmap(userId: Long) {
        val today = todayEpochDay()
        val heatmapDays = (83 downTo 0).map { today - it }
        val totals = zikrRepository.dailyTotalsAll(userId, 84).associate { it.epochDay to it.total }
        _uiState.value = _uiState.value.copy(heatmapDays = heatmapDays, heatmapCounts = totals)
    }
}

fun intensityFromCount(count: Int): Int = when {
    count <= 0 -> 0
    count < 50 -> 1
    count < 150 -> 2
    count < 300 -> 3
    else -> 4
}
