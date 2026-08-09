package com.sadaqayejariyah.app.ui.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sadaqayejariyah.app.data.local.entity.NotificationEntity
import com.sadaqayejariyah.app.data.repository.AuthRepository
import com.sadaqayejariyah.app.data.repository.NotificationCenterRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class NotificationCenterViewModel @Inject constructor(
    private val notificationCenterRepository: NotificationCenterRepository,
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val userIdFlow = authRepository.currentUser

    val notifications = userIdFlow.flatMapLatest { user ->
        notificationCenterRepository.observeForUser(user?.id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList<NotificationEntity>())

    init {
        // Network-first: refresh from the server every time the Notification Center is opened,
        // so it doesn't silently go stale — the Flow above keeps rendering the local cache in
        // the meantime (and permanently, if this fails offline).
        viewModelScope.launch {
            val user = authRepository.currentUser.first()
            notificationCenterRepository.refresh(user?.id)
        }
    }

    fun markRead(id: Long) {
        viewModelScope.launch { notificationCenterRepository.markRead(id) }
    }

    fun markAllRead() {
        viewModelScope.launch {
            val user = authRepository.currentUser.first()
            notificationCenterRepository.markAllRead(user?.id)
        }
    }
}
