package com.example.sadaqayejariyah.ui.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.sadaqayejariyah.data.local.entity.NotificationEntity
import com.example.sadaqayejariyah.data.repository.AuthRepository
import com.example.sadaqayejariyah.data.repository.NotificationCenterRepository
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
