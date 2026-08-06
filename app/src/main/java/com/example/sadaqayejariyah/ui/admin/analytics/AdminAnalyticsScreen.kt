package com.example.sadaqayejariyah.ui.admin.analytics

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.sadaqayejariyah.core.localization.LocalAppStrings
import com.example.sadaqayejariyah.ui.components.SimpleLineChart
import com.example.sadaqayejariyah.ui.components.StatTile

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminAnalyticsScreen(onBack: () -> Unit, viewModel: AdminAnalyticsViewModel = hiltViewModel()) {
    val strings = LocalAppStrings.current
    val state by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.admin.analytics, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = null) } }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(Icons.Filled.Groups, state.totalUsers.toString(), strings.admin.totalUsers, Modifier.weight(1f))
                StatTile(Icons.Filled.PersonAdd, state.newThisWeek.toString(), strings.admin.newThisWeek, Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(Icons.Filled.AllInclusive, state.totalZikrCount.toString(), strings.admin.totalZikrCount, Modifier.weight(1f))
                StatTile(Icons.Filled.EmojiEvents, state.totalCompetitions.toString(), strings.admin.competitions, Modifier.weight(1f))
            }
            Spacer(Modifier.height(24.dp))
            Text(strings.admin.growthChart, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Card(shape = RoundedCornerShape(18.dp)) {
                Box(modifier = Modifier.padding(16.dp)) { SimpleLineChart(values = state.growthByDay) }
            }
            if (state.topCompetitions.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                Text(strings.admin.topCompetitions, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                state.topCompetitions.forEach { (name, value) ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(name)
                        Text(value.toString(), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            Spacer(Modifier.height(40.dp))
        }
    }
}
