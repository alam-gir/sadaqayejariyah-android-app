package com.example.sadaqayejariyah.ui.competition

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.sadaqayejariyah.core.localization.LocalAppStrings
import com.example.sadaqayejariyah.data.repository.LeaderboardPeriod
import com.example.sadaqayejariyah.theme.BrandGold
import com.example.sadaqayejariyah.ui.components.AppFooter

@Composable
fun CompetitionLeaderboardPreview(competitionId: Long, viewModel: CompetitionLeaderboardViewModel = hiltViewModel()) {
    val strings = LocalAppStrings.current
    val state by viewModel.uiState.collectAsState()
    Column {
        Text(strings.competition.leaderboard, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        state.entries.take(5).forEach { entry -> LeaderboardRowView(entry) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompetitionLeaderboardScreen(onBack: () -> Unit, viewModel: CompetitionLeaderboardViewModel = hiltViewModel()) {
    val strings = LocalAppStrings.current
    val state by viewModel.uiState.collectAsState()
    val tabs = listOf(
        LeaderboardPeriod.DAILY to strings.competition.leaderboardDaily,
        LeaderboardPeriod.WEEKLY to strings.competition.leaderboardWeekly,
        LeaderboardPeriod.ALL_TIME to strings.competition.leaderboardAllTime,
    )
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.competition.leaderboard, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = null) } }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize().padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                tabs.forEach { (period, label) -> FilterChip(selected = state.period == period, onClick = { viewModel.load(period) }, label = { Text(label) }) }
            }
            Spacer(Modifier.height(16.dp))
            if (state.isLoading) {
                Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.entries) { entry -> LeaderboardRowView(entry) }
                    item {
                        Spacer(Modifier.height(12.dp))
                        AppFooter()
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun LeaderboardRowView(entry: LeaderboardEntryUi) {
    val bg = if (entry.isMe) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(bg).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(32.dp).clip(CircleShape).background(rankColor(entry.rank)),
            contentAlignment = Alignment.Center
        ) { Text(entry.rank.toString(), fontWeight = FontWeight.Bold, color = Color.White, style = MaterialTheme.typography.labelMedium) }
        Spacer(Modifier.width(10.dp))
        Box(modifier = Modifier.size(32.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
            Text((entry.user?.name?.take(2) ?: "?").uppercase(), color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(10.dp))
        Text(entry.user?.name ?: "Unknown", modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
        Text(entry.total.toString(), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
    }
}

private fun rankColor(rank: Int): Color = when (rank) {
    1 -> BrandGold
    2 -> Color(0xFFB0BEC5)
    3 -> Color(0xFFB08D57)
    else -> Color(0xFF9AA79E)
}
