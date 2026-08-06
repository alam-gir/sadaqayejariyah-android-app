package com.example.sadaqayejariyah.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.sadaqayejariyah.core.localization.Lang
import com.example.sadaqayejariyah.data.local.entity.BlogPostEntity
import com.example.sadaqayejariyah.data.local.entity.CompetitionEntity
import com.example.sadaqayejariyah.data.local.entity.DonationSettingsEntity
import com.example.sadaqayejariyah.data.local.entity.UserEntity
import com.example.sadaqayejariyah.data.repository.AuthRepository
import com.example.sadaqayejariyah.data.repository.BlogRepository
import com.example.sadaqayejariyah.data.repository.CompetitionRepository
import com.example.sadaqayejariyah.data.repository.DonationRepository
import com.example.sadaqayejariyah.data.repository.PreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class HomeUiState(
    val user: UserEntity? = null,
    val lang: Lang = Lang.EN,
    val ongoingCompetitions: List<CompetitionEntity> = emptyList(),
    val recentBlogs: List<BlogPostEntity> = emptyList(),
    val donationSettings: DonationSettingsEntity = DonationSettingsEntity(),
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    authRepository: AuthRepository,
    preferencesRepository: PreferencesRepository,
    competitionRepository: CompetitionRepository,
    blogRepository: BlogRepository,
    donationRepository: DonationRepository,
) : ViewModel() {

    val uiState = combine(
        authRepository.currentUser,
        preferencesRepository.language,
        competitionRepository.observeActive(),
        blogRepository.observePublished(),
        donationRepository.observeSettings(),
    ) { user, lang, competitions, blogs, donationSettings ->
        val today = com.example.sadaqayejariyah.core.util.todayEpochDay()
        HomeUiState(
            user = user,
            lang = lang,
            ongoingCompetitions = competitions.filter { it.status == "active" && it.endDateEpochDay >= today },
            recentBlogs = blogs.take(4),
            donationSettings = donationSettings,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())
}
