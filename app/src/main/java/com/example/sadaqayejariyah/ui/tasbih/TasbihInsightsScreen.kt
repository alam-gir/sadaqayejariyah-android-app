package com.example.sadaqayejariyah.ui.tasbih

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.sadaqayejariyah.core.localization.LocalAppStrings
import com.example.sadaqayejariyah.ui.components.ActivityHeatmap
import com.example.sadaqayejariyah.ui.components.AppFooter
import com.example.sadaqayejariyah.ui.components.SimpleBarChart

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasbihInsightsScreen(onBack: () -> Unit, viewModel: TasbihInsightsViewModel = hiltViewModel()) {
    val strings = LocalAppStrings.current
    val state by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.tasbih.insights, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = null) } }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = state.range == InsightRange.WEEK, onClick = { viewModel.load(InsightRange.WEEK) }, label = { Text(strings.tasbih.last7Days) })
                FilterChip(selected = state.range == InsightRange.MONTH, onClick = { viewModel.load(InsightRange.MONTH) }, label = { Text(strings.tasbih.last30Days) })
                FilterChip(selected = state.range == InsightRange.QUARTER, onClick = { viewModel.load(InsightRange.QUARTER) }, label = { Text(strings.tasbih.last90Days) })
            }
            Spacer(Modifier.height(20.dp))
            Card(shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    if (state.dailyValues.isNotEmpty()) {
                        SimpleBarChart(values = state.dailyValues, labels = if (state.range == InsightRange.WEEK) state.dailyLabels else state.dailyLabels.filterIndexed { i, _ -> i % (state.dailyValues.size / 6).coerceAtLeast(1) == 0 })
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            Text(strings.tasbih.heatmap, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Card(shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp)) {
                Box(modifier = Modifier.padding(16.dp).horizontalScroll(rememberScrollState())) {
                    ActivityHeatmap(
                        days = state.heatmapDays,
                        intensityFor = { day -> intensityFromCount(state.heatmapCounts[day] ?: 0) },
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
            AppFooter()
        }
    }
}
