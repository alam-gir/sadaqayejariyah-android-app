package com.example.sadaqayejariyah.ui.tasbih

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.sadaqayejariyah.data.local.entity.StreakStateEntity
import com.example.sadaqayejariyah.data.local.entity.ZikrItem
import com.example.sadaqayejariyah.data.repository.ZikrRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class ZikrRowData(val item: ZikrItem, val today: Int, val total: Int)

data class TasbihListUiState(
    val rows: List<ZikrRowData> = emptyList(),
    val totalToday: Int = 0,
    val streak: StreakStateEntity = StreakStateEntity(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TasbihListViewModel @Inject constructor(
    private val zikrRepository: ZikrRepository,
) : ViewModel() {

    private val rowsFlow = zikrRepository.observeAll().flatMapLatest { items ->
        if (items.isEmpty()) {
            flowOf(emptyList())
        } else {
            val perItem = items.map { item ->
                combine(
                    zikrRepository.observeTodayForZikr(item.id),
                    zikrRepository.observeTotalForZikr(item.id),
                ) { today, total -> ZikrRowData(item, today, total) }
            }
            combine(perItem) { it.toList() }
        }
    }

    val uiState = combine(rowsFlow, zikrRepository.observeStreak()) { rows, streak ->
        TasbihListUiState(
            rows = rows,
            totalToday = rows.sumOf { it.today },
            streak = streak ?: StreakStateEntity(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TasbihListUiState())
}
