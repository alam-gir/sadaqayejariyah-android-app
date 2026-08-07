package com.example.sadaqayejariyah.ui.competition

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.example.sadaqayejariyah.core.localization.Lang
import com.example.sadaqayejariyah.core.localization.LocalAppStrings
import com.example.sadaqayejariyah.core.localization.LocalLang
import com.example.sadaqayejariyah.R
import com.example.sadaqayejariyah.core.util.todayEpochDay
import com.example.sadaqayejariyah.data.local.entity.CompetitionEntity
import com.example.sadaqayejariyah.data.repository.competitionStatusLabel
import com.example.sadaqayejariyah.theme.BrandGreen
import com.example.sadaqayejariyah.theme.BrandGreenLight
import com.example.sadaqayejariyah.theme.StatusEndedBg
import com.example.sadaqayejariyah.theme.StatusEndedText
import com.example.sadaqayejariyah.theme.StatusRunningBg
import com.example.sadaqayejariyah.theme.StatusRunningText
import com.example.sadaqayejariyah.ui.components.EmptyState
import com.example.sadaqayejariyah.ui.components.StatusPill

@Composable
fun CompetitionListScreen(
    onOpenCompetition: (Long) -> Unit,
    viewModel: CompetitionListViewModel = hiltViewModel(),
) {
    val strings = LocalAppStrings.current
    val lang = LocalLang.current
    val state by viewModel.uiState.collectAsState()

    val tabs = listOf(
        CompetitionFilter.ALL to strings.competition.tabAll,
        CompetitionFilter.LIVE to strings.competition.tabLive,
        CompetitionFilter.UPCOMING to strings.competition.tabUpcoming,
        CompetitionFilter.ENDED to strings.competition.tabEnded,
    )

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 20.dp).padding(top = 20.dp)) {
            Text(strings.competition.title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))
        ScrollableTabRow(
            selectedTabIndex = tabs.indexOfFirst { it.first == state.filter },
            edgePadding = 20.dp,
            containerColor = MaterialTheme.colorScheme.background,
        ) {
            tabs.forEach { (filter, label) ->
                Tab(selected = state.filter == filter, onClick = { viewModel.setFilter(filter) }, text = { Text(label) })
            }
        }
        Spacer(Modifier.height(12.dp))
        if (state.items.isEmpty()) {
            EmptyState(icon = Icons.Filled.EmojiEvents, message = strings.common.comingSoon)
        } else {
            LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                items(state.items, key = { it.id }) { comp ->
                    CompetitionCard(comp, lang, strings, onClick = { onOpenCompetition(comp.id) })
                }
                item { Spacer(Modifier.height(80.dp)) }
            }
        }
    }
}

@Composable
private fun CompetitionCard(comp: CompetitionEntity, lang: Lang, strings: com.example.sadaqayejariyah.core.localization.AppStrings, onClick: () -> Unit) {
    val today = todayEpochDay()
    val status = competitionStatusLabel(comp, today)
    val title = if (lang == Lang.BN) comp.titleBn else comp.titleEn
    val desc = if (lang == Lang.BN) comp.shortDescBn else comp.shortDescEn

    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick), shape = RoundedCornerShape(20.dp)) {
        Column {
            Box(modifier = Modifier.fillMaxWidth().height(120.dp)) {
                if (comp.imageUri != null) {
                    AsyncImage(model = comp.imageUri, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(BrandGreen, BrandGreenLight))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(R.drawable.mosque_skyline),
                            contentDescription = null,
                            modifier = Modifier.fillMaxWidth(0.75f).padding(16.dp),
                            contentScale = ContentScale.Fit,
                            alpha = 0.85f,
                        )
                    }
                }
                Box(modifier = Modifier.padding(12.dp)) {
                    when (status) {
                        "live" -> StatusPill(strings.home.running, StatusRunningBg, StatusRunningText)
                        "upcoming" -> StatusPill(strings.home.upcoming, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                        "ended" -> StatusPill(strings.home.ended, StatusEndedBg, StatusEndedText)
                        else -> {}
                    }
                }
            }
            Column(modifier = Modifier.padding(16.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (desc.isNotBlank()) Text(desc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "${java.time.LocalDate.ofEpochDay(comp.startDateEpochDay)} – ${java.time.LocalDate.ofEpochDay(comp.endDateEpochDay)}",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
