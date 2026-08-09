package com.sadaqayejariyah.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sadaqayejariyah.app.core.localization.Lang
import com.sadaqayejariyah.app.data.local.entity.BlogPostEntity
import com.sadaqayejariyah.app.data.local.entity.CompetitionEntity
import com.sadaqayejariyah.app.data.local.entity.DonationSettingsEntity
import com.sadaqayejariyah.app.data.local.entity.UserEntity
import com.sadaqayejariyah.app.data.repository.AuthRepository
import com.sadaqayejariyah.app.data.repository.BlogRepository
import com.sadaqayejariyah.app.data.repository.CompetitionRepository
import com.sadaqayejariyah.app.data.repository.DonationRepository
import com.sadaqayejariyah.app.data.repository.NotificationCenterRepository
import com.sadaqayejariyah.app.data.repository.PreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class HomeUiState(
    val user: UserEntity? = null,
    val lang: Lang = Lang.EN,
    val ongoingCompetitions: List<CompetitionEntity> = emptyList(),
    val recentBlogs: List<BlogPostEntity> = emptyList(),
    val donationSettings: DonationSettingsEntity = DonationSettingsEntity(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    authRepository: AuthRepository,
    preferencesRepository: PreferencesRepository,
    competitionRepository: CompetitionRepository,
    blogRepository: BlogRepository,
    donationRepository: DonationRepository,
    notificationCenterRepository: NotificationCenterRepository,
) : ViewModel() {

    val uiState = combine(
        authRepository.currentUser,
        preferencesRepository.language,
        competitionRepository.observeActive(),
        blogRepository.observePublished(),
        donationRepository.observeSettings(),
    ) { user, lang, competitions, blogs, donationSettings ->
        val today = com.sadaqayejariyah.app.core.util.todayEpochDay()
        HomeUiState(
            user = user,
            lang = lang,
            ongoingCompetitions = competitions.filter { it.status == "active" && it.endDateEpochDay >= today },
            recentBlogs = blogs.take(4),
            donationSettings = donationSettings,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())

    /** Drives the unread badge on the Home screen's bell icon — see NotificationCenterScreen for the full list. */
    val unreadNotificationCount = authRepository.currentUser
        .flatMapLatest { user -> notificationCenterRepository.observeUnreadCount(user?.id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
}
