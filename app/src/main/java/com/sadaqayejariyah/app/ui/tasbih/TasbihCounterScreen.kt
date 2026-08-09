package com.sadaqayejariyah.app.ui.tasbih

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.sadaqayejariyah.app.core.localization.Lang
import com.sadaqayejariyah.app.core.localization.LocalAppStrings
import com.sadaqayejariyah.app.core.localization.LocalLang
import com.sadaqayejariyah.app.core.util.VibrationHelper
import com.sadaqayejariyah.app.data.repository.StreakEvent
import com.sadaqayejariyah.app.ui.components.AppFooter
import com.sadaqayejariyah.app.ui.components.MosqueSkylineBackground

@Composable
fun TasbihCounterScreen(
    onBack: () -> Unit,
    viewModel: TasbihCounterViewModel = hiltViewModel(),
) {
    val strings = LocalAppStrings.current
    val lang = LocalLang.current
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var showMenu by remember { mutableStateOf(false) }
    var showEdit by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showAdjustDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.streakEventFlow.collect { event ->
            when (event) {
                StreakEvent.Recovered -> snackbarHostState.showSnackbar(strings.tasbih.streakRecovered)
                StreakEvent.RecoveryStarted -> snackbarHostState.showSnackbar(strings.tasbih.streakBonusDesc)
                else -> {}
            }
        }
    }

    val item = state.item ?: return
    val title = if (lang == Lang.BN) item.titleBn else item.titleEn
    val translation = if (lang == Lang.BN) item.translationBn else item.translationEn

    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            MosqueSkylineBackground(modifier = Modifier.fillMaxWidth().height(160.dp))
            Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    RoundIconButton(Icons.Filled.ArrowBack, strings.common.back, onBack)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RoundIconButton(Icons.Filled.Edit, strings.tasbih.editZikr) { showEdit = true }
                        Box {
                            RoundIconButton(Icons.Filled.MoreVert, strings.common.moreOptions) { showMenu = true }
                            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                DropdownMenuItem(text = { Text(strings.common.delete) }, onClick = { showMenu = false; showDeleteConfirm = true })
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    if (!item.arabicText.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(item.arabicText, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
                    }
                    if (!translation.isNullOrBlank()) {
                        Text(translation, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(20.dp))
                Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
                        MiniStat(Icons.Filled.BarChart, strings.tasbih.totalCount, state.total.toString(), Modifier.weight(1f))
                        MiniStat(Icons.Filled.CalendarMonth, strings.tasbih.todaysCount, state.today.toString(), Modifier.weight(1f))
                        MiniStat(Icons.Filled.TrackChanges, strings.tasbih.dailyGoal, item.dailyTarget.toString(), Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(16.dp))
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(strings.tasbih.goalProgress, fontWeight = FontWeight.Medium)
                            val pct = ((state.total.toFloat() / item.lifetimeTarget.coerceAtLeast(1)) * 100).toInt()
                            Text("$pct%", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { (state.total.toFloat() / item.lifetimeTarget.coerceAtLeast(1)).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                        )
                        Spacer(Modifier.height(6.dp))
                        Text("${state.total} / ${item.lifetimeTarget}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(28.dp))
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(230.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(14.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable {
                                viewModel.increment()
                                VibrationHelper.tick(context)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Filled.TouchApp, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f))
                            Text(state.today.toString(), style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
                            Text(strings.tasbih.tapToCount, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f))
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(strings.tasbih.tapAnywhere, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(24.dp))
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(strings.tasbih.adjustCount, fontWeight = FontWeight.Medium)
                        Text(strings.tasbih.adjustCountDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(12.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(onClick = { showResetConfirm = true }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.tasbih.resetToday)
                            }
                            Button(onClick = { showAdjustDialog = true }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.tasbih.adjustAction)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
                AppFooter()
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showEdit) {
        CreateZikrSheet(onDismiss = { showEdit = false }, editing = item)
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text(strings.tasbih.resetConfirmTitle) },
            text = { Text(strings.tasbih.resetConfirmDesc) },
            confirmButton = { TextButton(onClick = { viewModel.resetToday(); showResetConfirm = false }) { Text(strings.common.confirm, color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { showResetConfirm = false }) { Text(strings.common.cancel) } }
        )
    }

    if (showAdjustDialog) {
        var isAdd by remember { mutableStateOf(true) }
        var amountText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdjustDialog = false },
            title = { Text(strings.tasbih.adjustDialogTitle) },
            text = {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        SegmentToggle(strings.tasbih.addAmount, selected = isAdd, modifier = Modifier.weight(1f)) { isAdd = true }
                        SegmentToggle(strings.tasbih.removeAmount, selected = !isAdd, modifier = Modifier.weight(1f)) { isAdd = false }
                    }
                    Spacer(Modifier.height(16.dp))
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it.filter(Char::isDigit) },
                        label = { Text(strings.tasbih.amountHint) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val amount = amountText.toIntOrNull() ?: 0
                    if (amount > 0) {
                        val delta = if (isAdd) amount else -amount
                        viewModel.manualSet(state.today + delta)
                    }
                    showAdjustDialog = false
                }) { Text(strings.common.confirm) }
            },
            dismissButton = { TextButton(onClick = { showAdjustDialog = false }) { Text(strings.common.cancel) } }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(strings.tasbih.editZikr) },
            text = { Text(strings.tasbih.deleteZikrConfirm) },
            confirmButton = { TextButton(onClick = { viewModel.deleteItem(onBack) }) { Text(strings.common.delete, color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text(strings.common.cancel) } }
        )
    }
}

@Composable
private fun RoundIconButton(icon: androidx.compose.ui.graphics.vector.ImageVector, contentDescription: String?, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, contentDescription = contentDescription) }
}

@Composable
private fun SegmentToggle(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun MiniStat(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}
