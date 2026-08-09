package com.sadaqayejariyah.app.ui.tasbih

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sadaqayejariyah.app.data.local.entity.ZikrItem
import com.sadaqayejariyah.app.data.repository.AuthRepository
import com.sadaqayejariyah.app.data.repository.GUEST_USER_ID
import com.sadaqayejariyah.app.data.repository.StreakEvent
import com.sadaqayejariyah.app.data.repository.ZikrRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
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
    private val authRepository: AuthRepository,
) : ViewModel() {

    val zikrId: Long = checkNotNull(savedStateHandle["zikrId"])

    private val userIdFlow = authRepository.currentUser.map { it?.id ?: GUEST_USER_ID }

    private val streakEvents = Channel<StreakEvent>(Channel.BUFFERED)
    val streakEventFlow: Flow<StreakEvent> = streakEvents.receiveAsFlow()

    val uiState = userIdFlow.flatMapLatest { userId ->
        combine(
            zikrRepository.observeById(zikrId),
            zikrRepository.observeTodayForZikr(userId, zikrId),
            zikrRepository.observeTotalForZikr(userId, zikrId),
        ) { item, today, total ->
            TasbihCounterUiState(item, today, total)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TasbihCounterUiState())

    private suspend fun currentUserId(): Long = authRepository.currentUser.first()?.id ?: GUEST_USER_ID

    fun increment() {
        viewModelScope.launch {
            val event = zikrRepository.addCount(currentUserId(), zikrId, 1)
            if (event != StreakEvent.None) streakEvents.trySend(event)
        }
    }

    fun resetToday() {
        viewModelScope.launch { zikrRepository.resetToday(currentUserId(), zikrId) }
    }

    fun manualSet(newTotal: Int) {
        viewModelScope.launch { zikrRepository.manualSetToday(currentUserId(), zikrId, newTotal.coerceAtLeast(0)) }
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
