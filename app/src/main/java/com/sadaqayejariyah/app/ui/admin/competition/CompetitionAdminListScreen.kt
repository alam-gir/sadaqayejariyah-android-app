package com.sadaqayejariyah.app.ui.admin.competition

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.sadaqayejariyah.app.core.localization.LocalAppStrings
import com.sadaqayejariyah.app.core.util.todayEpochDay
import com.sadaqayejariyah.app.data.repository.competitionStatusLabel
import com.sadaqayejariyah.app.theme.StatusEndedBg
import com.sadaqayejariyah.app.theme.StatusEndedText
import com.sadaqayejariyah.app.theme.StatusRunningBg
import com.sadaqayejariyah.app.theme.StatusRunningText
import com.sadaqayejariyah.app.ui.components.StatusPill

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompetitionAdminListScreen(
    onBack: () -> Unit,
    onCreateNew: () -> Unit,
    onManage: (Long) -> Unit,
    viewModel: CompetitionAdminListViewModel = hiltViewModel(),
) {
    val strings = LocalAppStrings.current
    val competitions by viewModel.competitions.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val today = todayEpochDay()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.admin.competitions, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = null) } }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = onCreateNew, icon = { Icon(Icons.Filled.Add, contentDescription = null) }, text = { Text(strings.admin.newCompetition) })
        }
    ) { padding ->
        if (isLoading && competitions.isEmpty()) {
            Box(modifier = Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
        LazyColumn(modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(competitions, key = { it.id }) { comp ->
                Card(modifier = Modifier.fillMaxWidth().clickable { onManage(comp.id) }, shape = RoundedCornerShape(16.dp)) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(comp.titleEn, fontWeight = FontWeight.Bold)
                            Text("${java.time.LocalDate.ofEpochDay(comp.startDateEpochDay)} – ${java.time.LocalDate.ofEpochDay(comp.endDateEpochDay)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        val status = competitionStatusLabel(comp, today)
                        when (status) {
                            "live" -> StatusPill(strings.common.active, StatusRunningBg, StatusRunningText)
                            "draft" -> StatusPill(strings.common.draft, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                            "archived" -> StatusPill("Archived", StatusEndedBg, StatusEndedText)
                            "ended" -> StatusPill(strings.home.ended, StatusEndedBg, StatusEndedText)
                            else -> StatusPill(strings.home.upcoming, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(80.dp)) }
        }
        }
    }
}
