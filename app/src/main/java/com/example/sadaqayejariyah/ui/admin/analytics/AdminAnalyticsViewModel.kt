package com.example.sadaqayejariyah.ui.admin.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.sadaqayejariyah.data.repository.AuthRepository
import com.example.sadaqayejariyah.data.repository.BlogRepository
import com.example.sadaqayejariyah.data.repository.CompetitionRepository
import com.example.sadaqayejariyah.data.repository.ZikrRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

data class AdminAnalyticsUiState(
    val totalUsers: Int = 0,
    val newThisWeek: Int = 0,
    val totalZikrCount: Int = 0,
    val totalCompetitions: Int = 0,
    val totalBlogPosts: Int = 0,
    val growthByDay: List<Int> = emptyList(),
    val topCompetitions: List<Pair<String, Int>> = emptyList(),
)

@HiltViewModel
class AdminAnalyticsViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val zikrRepository: ZikrRepository,
    private val competitionRepository: CompetitionRepository,
    private val blogRepository: BlogRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AdminAnalyticsUiState())
    val uiState: StateFlow<AdminAnalyticsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val users = authRepository.observeAllUsers()
            val zikrTotal = zikrRepository.observeAllTimeTotal()
            val competitions = competitionRepository.observeActive()
            val blogs = blogRepository.observeAllForAdmin()

            kotlinx.coroutines.flow.combine(users, zikrTotal, competitions, blogs) { u, z, c, b ->
                val today = LocalDate.now()
                val weekAgo = today.minusDays(7)
                val newThisWeek = u.count { java.time.Instant.ofEpochMilli(it.createdAt).atZone(ZoneId.systemDefault()).toLocalDate().isAfter(weekAgo) }
                val growth = (13 downTo 0).map { offset ->
                    val day = today.minusDays(offset.toLong())
                    u.count { user -> java.time.Instant.ofEpochMilli(user.createdAt).atZone(ZoneId.systemDefault()).toLocalDate() == day }
                }
                val topComps = c.sortedByDescending { it.collectiveTarget }.take(5).map { it.titleEn to it.collectiveTarget.toInt() }
                AdminAnalyticsUiState(
                    totalUsers = u.size,
                    newThisWeek = newThisWeek,
                    totalZikrCount = z,
                    totalCompetitions = c.size,
                    totalBlogPosts = b.size,
                    growthByDay = growth,
                    topCompetitions = topComps,
                )
            }.collect { _uiState.value = it }
        }
    }
}
