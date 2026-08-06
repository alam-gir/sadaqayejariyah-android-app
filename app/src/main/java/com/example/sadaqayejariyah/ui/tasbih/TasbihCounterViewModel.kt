package com.example.sadaqayejariyah.ui.tasbih

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.sadaqayejariyah.data.local.entity.ZikrItem
import com.example.sadaqayejariyah.data.repository.StreakEvent
import com.example.sadaqayejariyah.data.repository.ZikrRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TasbihCounterUiState(
    val item: ZikrItem? = null,
    val today: Int = 0,
    val total: Int = 0,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TasbihCounterViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val zikrRepository: ZikrRepository,
) : ViewModel() {

    val zikrId: Long = checkNotNull(savedStateHandle["zikrId"])

    private val streakEvents = Channel<StreakEvent>(Channel.BUFFERED)
    val streakEventFlow: Flow<StreakEvent> = streakEvents.receiveAsFlow()

    val uiState = combine(
        zikrRepository.observeById(zikrId),
        zikrRepository.observeTodayForZikr(zikrId),
        zikrRepository.observeTotalForZikr(zikrId),
    ) { item, today, total ->
        TasbihCounterUiState(item, today, total)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TasbihCounterUiState())

    fun increment() {
        viewModelScope.launch {
            val event = zikrRepository.addCount(zikrId, 1)
            if (event != StreakEvent.None) streakEvents.trySend(event)
        }
    }

    fun resetToday() {
        viewModelScope.launch { zikrRepository.resetToday(zikrId) }
    }

    fun manualSet(newTotal: Int) {
        viewModelScope.launch { zikrRepository.manualSetToday(zikrId, newTotal.coerceAtLeast(0)) }
    }

    fun updateItem(item: ZikrItem) {
        viewModelScope.launch { zikrRepository.update(item) }
    }

    fun deleteItem(onDone: () -> Unit) {
        viewModelScope.launch {
            uiState.value.item?.let { zikrRepository.delete(it) }
            onDone()
        }
    }
}
