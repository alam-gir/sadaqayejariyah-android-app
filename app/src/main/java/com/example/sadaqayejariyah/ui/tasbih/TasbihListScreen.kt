package com.example.sadaqayejariyah.ui.tasbih

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.sadaqayejariyah.core.localization.Lang
import com.example.sadaqayejariyah.core.localization.LocalAppStrings
import com.example.sadaqayejariyah.core.localization.LocalLang
import com.example.sadaqayejariyah.data.local.entity.ZikrItem
import com.example.sadaqayejariyah.theme.BrandAmber
import com.example.sadaqayejariyah.theme.StreakFlame
import com.example.sadaqayejariyah.ui.components.AppFooter
import com.example.sadaqayejariyah.ui.components.MosqueSkylineBackground
import java.time.LocalDate
import java.time.format.DateTimeFormatter

fun colorFor(key: String): Color = when (key) {
    "gold" -> com.example.sadaqayejariyah.theme.SecondaryContainerLight
    "amber" -> com.example.sadaqayejariyah.theme.TertiaryContainerLight
    "teal" -> Color(0xFFD3EDE7)
    else -> com.example.sadaqayejariyah.theme.PrimaryContainerLight
}

@Composable
fun TasbihListScreen(
    onOpenZikr: (Long) -> Unit,
    onOpenInsights: () -> Unit,
    viewModel: TasbihListViewModel = hiltViewModel(),
) {
    val strings = LocalAppStrings.current
    val lang = LocalLang.current
    val state by viewModel.uiState.collectAsState()
    var showCreate by remember { mutableStateOf(false) }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { showCreate = true }, icon = { Icon(Icons.Filled.Add, contentDescription = null) }, text = { Text(strings.tasbih.newDhikr) })
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            MosqueSkylineBackground(modifier = Modifier.fillMaxWidth().height(140.dp))
            LazyColumn(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
                item {
                    Spacer(Modifier.height(20.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text(strings.tasbih.myDhikr, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                            Text(strings.tasbih.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.widthIn(max = 220.dp))
                        }
                        Box(
                            modifier = Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface).clickable(onClick = onOpenInsights),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Filled.Schedule, contentDescription = null) }
                    }
                    Spacer(Modifier.height(20.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatCardMini(Icons.Filled.TrackChanges, strings.tasbih.totalToday, state.totalToday.toString(), Modifier.weight(1f))
                        StatCardMini(Icons.Filled.LocalFireDepartment, strings.tasbih.currentStreak, "${state.streak.currentStreak} ${strings.tasbih.days}", Modifier.weight(1f), tint = StreakFlame)
                    }
                    if (state.streak.recoveryDeadlineEpochDay != null) {
                        Spacer(Modifier.height(12.dp))
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer), shape = RoundedCornerShape(16.dp)) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(strings.tasbih.streakBonusTitle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onTertiaryContainer)
                                Text(strings.tasbih.streakBonusDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
                                Spacer(Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { (state.streak.recoveryProgressCount.toFloat() / state.streak.recoveryTargetCount).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(strings.tasbih.yourList, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(12.dp))
                }
                items(state.rows, key = { it.item.id }) { row ->
                    ZikrRow(row, lang, onClick = { onOpenZikr(row.item.id) })
                    Spacer(Modifier.height(12.dp))
                }
                item {
                    Spacer(Modifier.height(12.dp))
                    AppFooter()
                }
                item { Spacer(Modifier.height(80.dp)) }
            }
        }
    }

    if (showCreate) {
        CreateZikrSheet(onDismiss = { showCreate = false })
    }
}

@Composable
private fun StatCardMini(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String, modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.primary) {
    Card(modifier = modifier, shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(36.dp).clip(CircleShape).background(tint.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ZikrRow(row: ZikrRowData, lang: Lang, onClick: () -> Unit) {
    val strings = LocalAppStrings.current
    val title = if (lang == Lang.BN) row.item.titleBn else row.item.titleEn
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(48.dp).clip(CircleShape).background(colorFor(row.item.colorKey)),
                contentAlignment = Alignment.Center
            ) {
                Text(title.take(1), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "${strings.tasbih.startedOn} ${LocalDate.ofEpochDay(row.item.createdAt / 86400000L).format(DateTimeFormatter.ofPattern("d MMM yyyy"))}",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { (row.today.toFloat() / row.item.dailyTarget.coerceAtLeast(1)).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                )
                Spacer(Modifier.height(4.dp))
                Text("${strings.common.today}: ${row.today} / ${row.item.dailyTarget}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(strings.tasbih.total, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${row.total} / ${row.item.lifetimeTarget}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
