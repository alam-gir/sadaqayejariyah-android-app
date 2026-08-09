package com.sadaqayejariyah.app.ui.admin.competition

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.sadaqayejariyah.app.core.localization.LocalAppStrings
import com.sadaqayejariyah.app.data.local.entity.CompetitionAnnouncementEntity
import com.sadaqayejariyah.app.data.local.entity.CompetitionCorrectionEntity
import com.sadaqayejariyah.app.ui.components.EmptyState
import com.sadaqayejariyah.app.ui.components.SimpleLineChart
import com.sadaqayejariyah.app.ui.components.StatTile
import com.sadaqayejariyah.app.ui.components.StatusPill

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompetitionManageScreen(
    onBack: () -> Unit,
    onEditBasics: () -> Unit,
    viewModel: CompetitionManageViewModel = hiltViewModel(),
) {
    val strings = LocalAppStrings.current
    val state by viewModel.uiState.collectAsState()
    var tab by remember { mutableStateOf(0) }
    val comp = state.competition
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.errorMessage) {
        state.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(comp?.titleEn ?: "", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = null) } },
                actions = { IconButton(onClick = onEditBasics) { Icon(Icons.Filled.Edit, contentDescription = null) } }
            )
        }
    ) { padding ->
        if (state.isLoading && comp == null) {
            Box(modifier = Modifier.padding(padding).fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            ScrollableTabRow(selectedTabIndex = tab, edgePadding = 12.dp) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(strings.admin.tabOverview) })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(strings.admin.tabParticipants) })
                Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text(strings.admin.tabSubmissions) })
                Tab(selected = tab == 3, onClick = { tab = 3 }, text = { Text(strings.admin.tabCorrections) })
                Tab(selected = tab == 4, onClick = { tab = 4 }, text = { Text(strings.admin.tabAnnouncements) })
                Tab(selected = tab == 5, onClick = { tab = 5 }, text = { Text(strings.admin.tabSettings) })
            }
            when (tab) {
                0 -> OverviewTab(state, strings)
                1 -> ParticipantsTab(state, strings, onBan = { userId, banned -> viewModel.banParticipant(userId, banned) })
                2 -> SubmissionsTab(state, strings, onAdjust = viewModel::manualAdjustSubmission)
                3 -> CorrectionsTab(state, strings, onApprove = viewModel::approveCorrection, onReject = viewModel::rejectCorrection)
                4 -> AnnouncementsTab(state, strings, onCreate = viewModel::createAnnouncement, onDelete = viewModel::deleteAnnouncement)
                5 -> SettingsTab(state, strings, onArchive = viewModel::archive, onDelete = { viewModel.deletePermanently(onBack) })
            }
        }
        }
    }
}

@Composable
private fun OverviewTab(state: CompetitionManageUiState, strings: com.sadaqayejariyah.app.core.localization.AppStrings) {
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        val today = com.sadaqayejariyah.app.core.util.todayEpochDay()
        val todaySubmissions = state.submissions.count { it.epochDay == today }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(Icons.Filled.Groups, state.participants.size.toString(), strings.admin.tabParticipants, Modifier.weight(1f))
            StatTile(Icons.Filled.BarChart, state.submissions.size.toString(), strings.admin.tabSubmissions, Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(Icons.Filled.CalendarMonth, todaySubmissions.toString(), strings.common.today, Modifier.weight(1f))
            StatTile(Icons.Filled.EmojiEvents, state.collectiveTotal.toString(), strings.competition.collectiveTarget, Modifier.weight(1f))
        }
        if (state.corrections.any { it.status == "pending" }) {
            Spacer(Modifier.height(16.dp))
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer), shape = RoundedCornerShape(14.dp)) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                    Spacer(Modifier.width(10.dp))
                    Text("${state.corrections.count { it.status == "pending" }} ${strings.admin.pendingCorrections}", color = MaterialTheme.colorScheme.onTertiaryContainer, fontWeight = FontWeight.Medium)
                }
            }
        }
        if (state.dailyTotals.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            Text(strings.admin.growthChart, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            SimpleLineChart(values = state.dailyTotals.map { it.total })
        }
    }
}

@Composable
private fun ParticipantsTab(state: CompetitionManageUiState, strings: com.sadaqayejariyah.app.core.localization.AppStrings, onBan: (Long, Boolean) -> Unit) {
    if (state.participants.isEmpty()) { EmptyState(Icons.Filled.Groups, strings.common.comingSoon); return }
    LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(state.participants, key = { it.userId }) { p ->
            val user = state.participantUsers[p.userId]
            val total = state.submissions.filter { it.userId == p.userId }.sumOf { it.count }
            Card(shape = RoundedCornerShape(14.dp)) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                        Text((user?.name?.take(2) ?: "?").uppercase(), color = androidx.compose.ui.graphics.Color.White, style = MaterialTheme.typography.labelSmall)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(user?.name ?: "Unknown", fontWeight = FontWeight.Medium)
                        Text("$total zikr", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (p.isBanned) {
                        TextButton(onClick = { onBan(p.userId, false) }) { Text(strings.admin.unbanUser) }
                    } else {
                        TextButton(onClick = { onBan(p.userId, true) }) { Text(strings.admin.banUser, color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SubmissionsTab(state: CompetitionManageUiState, strings: com.sadaqayejariyah.app.core.localization.AppStrings, onAdjust: (Long, Int) -> Unit) {
    if (state.submissions.isEmpty()) { EmptyState(Icons.Filled.BarChart, strings.common.comingSoon); return }
    var editingUserId by remember { mutableStateOf<Long?>(null) }
    var editValue by remember { mutableStateOf("") }
    LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(state.submissions.sortedByDescending { it.submittedAt }, key = { it.id }) { sub ->
            val user = state.participantUsers[sub.userId]
            Card(shape = RoundedCornerShape(14.dp)) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(user?.name ?: "Unknown", fontWeight = FontWeight.Medium)
                        Text(java.time.LocalDate.ofEpochDay(sub.epochDay).toString(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (editingUserId == sub.userId) {
                        OutlinedTextField(
                            value = editValue, onValueChange = { editValue = it.filter { c -> c.isDigit() } },
                            modifier = Modifier.width(90.dp), singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                        IconButton(onClick = { onAdjust(sub.userId, editValue.toIntOrNull() ?: sub.count); editingUserId = null }) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    } else {
                        Text(sub.count.toString(), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        IconButton(onClick = { editingUserId = sub.userId; editValue = sub.count.toString() }) { Icon(Icons.Filled.Edit, contentDescription = null) }
                    }
                }
            }
        }
    }
}

@Composable
private fun CorrectionsTab(
    state: CompetitionManageUiState,
    strings: com.sadaqayejariyah.app.core.localization.AppStrings,
    onApprove: (CompetitionCorrectionEntity, Int?) -> Unit,
    onReject: (CompetitionCorrectionEntity, String) -> Unit,
) {
    val pending = state.corrections.filter { it.status == "pending" }
    if (pending.isEmpty()) { EmptyState(Icons.Filled.CheckCircle, strings.admin.noPendingCorrections); return }
    LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(pending, key = { it.id }) { correction ->
            val user = state.participantUsers[correction.userId]
            Card(shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(user?.name ?: "Unknown", fontWeight = FontWeight.Bold)
                    Text("${if (correction.type == "add") "+" else "-"}${correction.amount} — ${correction.reason}", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onApprove(correction, null) }, modifier = Modifier.weight(1f)) { Text(strings.admin.approve) }
                        OutlinedButton(onClick = { onReject(correction, "") }, modifier = Modifier.weight(1f)) { Text(strings.admin.reject) }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnnouncementsTab(
    state: CompetitionManageUiState,
    strings: com.sadaqayejariyah.app.core.localization.AppStrings,
    onCreate: (String, String, String, String, Boolean, Boolean) -> Unit,
    onDelete: (CompetitionAnnouncementEntity) -> Unit,
) {
    var showCreate by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxSize()) {
        if (state.announcements.isEmpty()) {
            EmptyState(Icons.Filled.Campaign, strings.common.comingSoon)
        } else {
            LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(state.announcements, key = { it.id }) { ann ->
                    Card(shape = RoundedCornerShape(14.dp)) {
                        Row(modifier = Modifier.padding(14.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row {
                                    if (ann.isPinned) StatusPill("Pinned", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                                }
                                Text(ann.titleEn, fontWeight = FontWeight.Bold)
                                Text(ann.bodyEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { onDelete(ann) }) { Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
                item { Spacer(Modifier.height(80.dp)) }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { showCreate = true },
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text(strings.admin.createAnnouncement) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
        )
    }
    if (showCreate) {
        CreateAnnouncementSheet(strings, onDismiss = { showCreate = false }, onCreate = onCreate)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateAnnouncementSheet(
    strings: com.sadaqayejariyah.app.core.localization.AppStrings,
    onDismiss: () -> Unit,
    onCreate: (String, String, String, String, Boolean, Boolean) -> Unit,
) {
    var titleEn by remember { mutableStateOf("") }
    var titleBn by remember { mutableStateOf("") }
    var bodyEn by remember { mutableStateOf("") }
    var bodyBn by remember { mutableStateOf("") }
    var pinned by remember { mutableStateOf(false) }
    var sendPush by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.padding(20.dp).padding(bottom = 32.dp)) {
            Text(strings.admin.createAnnouncement, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(value = titleEn, onValueChange = { titleEn = it }, label = { Text(strings.admin.blogTitleEn) }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(value = titleBn, onValueChange = { titleBn = it }, label = { Text(strings.admin.blogTitleBn) }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(value = bodyEn, onValueChange = { bodyEn = it }, label = { Text(strings.admin.blogContentEn) }, modifier = Modifier.fillMaxWidth(), minLines = 3)
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(value = bodyBn, onValueChange = { bodyBn = it }, label = { Text(strings.admin.blogContentBn) }, modifier = Modifier.fillMaxWidth(), minLines = 3)
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(strings.admin.pinAnnouncement)
                Switch(checked = pinned, onCheckedChange = { pinned = it })
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(strings.admin.sendPush)
                Switch(checked = sendPush, onCheckedChange = { sendPush = it })
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { onCreate(titleEn, titleBn, bodyEn, bodyBn, pinned, sendPush); onDismiss() },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                enabled = titleEn.isNotBlank() && bodyEn.isNotBlank(),
            ) { Text(strings.common.create) }
        }
    }
}

@Composable
private fun SettingsTab(
    state: CompetitionManageUiState,
    strings: com.sadaqayejariyah.app.core.localization.AppStrings,
    onArchive: () -> Unit,
    onDelete: () -> Unit,
) {
    var showDeleteConfirm by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Text(strings.admin.leaderboardVisibility, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(state.competition?.leaderboardVisibility ?: "public", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
        HorizontalDivider()
        Spacer(Modifier.height(24.dp))
        Text(strings.admin.dangerZone, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onArchive, modifier = Modifier.fillMaxWidth()) { Text(strings.admin.archiveCompetition) }
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = { showDeleteConfirm = true },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        ) { Text(strings.admin.deletePermanently) }
    }
    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(strings.admin.deleteConfirmTitle) },
            text = { Text(strings.admin.deleteConfirmDesc) },
            confirmButton = { TextButton(onClick = { onDelete(); showDeleteConfirm = false }) { Text(strings.common.delete, color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text(strings.common.cancel) } }
        )
    }
}
