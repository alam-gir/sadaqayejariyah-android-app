package com.sadaqayejariyah.app.ui.competition

import androidx.compose.foundation.background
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.sadaqayejariyah.app.core.localization.AppStrings
import com.sadaqayejariyah.app.core.localization.Lang
import com.sadaqayejariyah.app.core.localization.LocalAppStrings
import com.sadaqayejariyah.app.core.localization.LocalLang
import com.sadaqayejariyah.app.core.util.todayEpochDay
import com.sadaqayejariyah.app.data.repository.LeaderboardPeriod
import com.sadaqayejariyah.app.data.repository.SubmitResult
import com.sadaqayejariyah.app.data.repository.competitionStatusLabel
import com.sadaqayejariyah.app.ui.components.AppFooter
import dev.jeziellago.compose.markdowntext.MarkdownText
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompetitionDetailScreen(
    onBack: () -> Unit,
    onLogin: () -> Unit,
    viewModel: CompetitionDetailViewModel = hiltViewModel(),
) {
    val strings = LocalAppStrings.current
    val lang = LocalLang.current
    val state by viewModel.uiState.collectAsState()
    val isParticipant by viewModel.isParticipant.collectAsState()
    val submitResult by viewModel.submitResult.collectAsState()
    val actionError by viewModel.actionError.collectAsState()
    var tab by remember { mutableStateOf(0) }
    var showCorrectionSheet by remember { mutableStateOf(false) }
    var showLeaveDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    val comp = state.competition

    LaunchedEffect(submitResult) {
        when (submitResult) {
            SubmitResult.Success -> { snackbarHostState.showSnackbar(strings.competition.submitSuccess); viewModel.clearSubmitResult() }
            SubmitResult.AlreadySubmittedToday -> { snackbarHostState.showSnackbar(strings.competition.onceDailyNote); viewModel.clearSubmitResult() }
            else -> {}
        }
    }

    LaunchedEffect(actionError) {
        actionError?.let { snackbarHostState.showSnackbar(it); viewModel.clearActionError() }
    }

    if (comp == null) {
        if (state.isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }
        return
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(strings.competition.title, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = null) } },
                actions = { IconButton(onClick = {}) { Icon(Icons.Filled.Share, contentDescription = null) } }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
            HeroCard(comp, lang, strings)
            Spacer(Modifier.height(20.dp))
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(strings.competition.tabSubmit) })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(strings.competition.tabDescription) })
            }
            Spacer(Modifier.height(16.dp))
            if (tab == 0) {
                SubmitTab(
                    state = state, isParticipant = isParticipant, strings = strings,
                    onLogin = onLogin, onRegister = viewModel::register,
                    onSubmit = viewModel::submitZikr,
                    onRequestCorrection = { showCorrectionSheet = true },
                    onLeaveCompetition = { showLeaveDialog = true },
                )
            } else {
                val desc = if (lang == Lang.BN) comp.descriptionBn.ifBlank { comp.descriptionEn } else comp.descriptionEn
                Column {
                    MarkdownText(markdown = desc, style = MaterialTheme.typography.bodyLarge)
                    if (comp.prizeEn.isNotBlank() || comp.prizeBn.isNotBlank()) {
                        Spacer(Modifier.height(16.dp))
                        InfoRow(Icons.Filled.CardGiftcard, strings.admin.prizeReward, if (lang == Lang.BN) comp.prizeBn else comp.prizeEn)
                    }
                    Spacer(Modifier.height(8.dp))
                    InfoRow(Icons.Filled.CalendarMonth, strings.competition.competitionPeriod, "${LocalDate.ofEpochDay(comp.startDateEpochDay)} – ${LocalDate.ofEpochDay(comp.endDateEpochDay)}")
                }
            }

            if (comp.collectiveTarget > 0) {
                Spacer(Modifier.height(24.dp))
                Card(shape = RoundedCornerShape(18.dp)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(strings.competition.collectiveTarget, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { (state.collectiveTotal.toFloat() / comp.collectiveTarget).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                        )
                        Spacer(Modifier.height(6.dp))
                        Text("${state.collectiveTotal} / ${comp.collectiveTarget}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            if (state.announcements.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                Text(strings.competition.announcements, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                state.announcements.take(3).forEach { ann ->
                    val title = if (lang == Lang.BN) ann.titleBn else ann.titleEn
                    val body = if (lang == Lang.BN) ann.bodyBn else ann.bodyEn
                    Card(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (ann.isPinned) Icon(Icons.Filled.PushPin, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(4.dp))
                                Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            }
                            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            if (isParticipant) {
                Spacer(Modifier.height(24.dp))
                CompetitionLeaderboardPreview(competitionId = viewModel.competitionId)
            }

            Spacer(Modifier.height(24.dp))
            AppFooter()
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showCorrectionSheet) {
        CorrectionRequestSheet(
            onDismiss = { showCorrectionSheet = false },
            onSubmit = { type, amount, reason -> viewModel.requestCorrection(type, amount, reason); showCorrectionSheet = false }
        )
    }

    if (showLeaveDialog) {
        AlertDialog(
            onDismissRequest = { showLeaveDialog = false },
            title = { Text(strings.competition.leaveCompetition) },
            text = { Text(strings.competition.leaveCompetitionStub) },
            confirmButton = { TextButton(onClick = { showLeaveDialog = false }) { Text(strings.common.ok) } },
        )
    }
}

@Composable
private fun HeroCard(comp: com.sadaqayejariyah.app.data.local.entity.CompetitionEntity, lang: Lang, strings: AppStrings) {
    val today = todayEpochDay()
    val title = if (lang == Lang.BN) comp.titleBn else comp.titleEn
    val desc = if (lang == Lang.BN) comp.shortDescBn else comp.shortDescEn
    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    if (desc.isNotBlank()) Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            val status = competitionStatusLabel(comp, today)
            if (status == "upcoming") {
                Spacer(Modifier.height(14.dp))
                val days = ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.ofEpochDay(comp.startDateEpochDay))
                Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface).padding(12.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Text(strings.competition.startsIn, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${days}d", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                }
            } else if (status == "live") {
                Spacer(Modifier.height(10.dp))
                val daysLeft = ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.ofEpochDay(comp.endDateEpochDay))
                Text("${daysLeft} ${strings.competition.daysLeft}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SubmitTab(
    state: CompetitionDetailUiState,
    isParticipant: Boolean,
    strings: AppStrings,
    onLogin: () -> Unit,
    onRegister: () -> Unit,
    onSubmit: (Int) -> Unit,
    onRequestCorrection: () -> Unit,
    onLeaveCompetition: () -> Unit,
) {
    val comp = state.competition ?: return
    val today = todayEpochDay()
    val status = competitionStatusLabel(comp, today)

    if (state.currentUser == null) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp)) {
            Text(strings.competition.loginToRegister, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            Button(onClick = onLogin, modifier = Modifier.fillMaxWidth().height(50.dp)) { Text(strings.competition.loginToRegister) }
        }
        return
    }

    if (status == "upcoming") {
        InfoBanner(strings.competition.notStartedYet, strings.competition.notStartedDesc)
        return
    }

    if (!isParticipant) {
        Column {
            if (comp.allowLateSubmissions) InfoBanner(strings.competition.lateRegistration, "")
            Spacer(Modifier.height(8.dp))
            Button(onClick = onRegister, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(strings.competition.registerNow) }
        }
        return
    }

    Column {
        Text(strings.competition.myProgress, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Card(modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(strings.competition.totalSubmitted, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(state.mySubmissions.sumOf { it.count }.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
            }
            Card(modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(strings.competition.todaysStatus, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        if (state.todaySubmission != null) strings.competition.submittedToday else strings.competition.notSubmittedYet,
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                        color = if (state.todaySubmission != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        val isUnlimited = comp.dailySubmissionLimit == "unlimited"
        if (state.todaySubmission != null) {
            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("${strings.competition.submittedToday}: ${state.todaySubmission.count}", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = onRequestCorrection) { Text(strings.competition.requestCorrection) }
                }
            }
            // "once" competitions stop here — one submission is all today gets. "unlimited"
            // competitions keep the form available so further submissions can keep adding to
            // today's total (see CompetitionRepository.submitZikr's accumulate semantics).
            if (isUnlimited) {
                Spacer(Modifier.height(16.dp))
                Text(strings.competition.submitZikrUnlimited, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(strings.competition.unlimitedDailyNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                DoubleConfirmSubmitForm(strings, onSubmit)
            }
        } else {
            Text(
                if (isUnlimited) strings.competition.submitZikrUnlimited else strings.competition.submitZikrOnceDaily,
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                if (isUnlimited) strings.competition.unlimitedDailyNote else strings.competition.onceDailyNote,
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            DoubleConfirmSubmitForm(strings, onSubmit)
        }
        Spacer(Modifier.height(16.dp))
        TextButton(onClick = onLeaveCompetition, modifier = Modifier.fillMaxWidth()) {
            Text(strings.competition.leaveCompetition, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun DoubleConfirmSubmitForm(strings: AppStrings, onSubmit: (Int) -> Unit) {
    var first by remember { mutableStateOf("") }
    var second by remember { mutableStateOf("") }
    var showMismatch by remember { mutableStateOf(false) }

    OutlinedTextField(
        value = first, onValueChange = { first = it.filter { c -> c.isDigit() }; showMismatch = false },
        label = { Text(strings.competition.enterZikrCount) }, modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
    Spacer(Modifier.height(10.dp))
    OutlinedTextField(
        value = second, onValueChange = { second = it.filter { c -> c.isDigit() }; showMismatch = false },
        label = { Text(strings.competition.confirmZikrCount) }, modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
    if (showMismatch) {
        Spacer(Modifier.height(6.dp))
        Text(strings.competition.countMismatch, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    }
    Spacer(Modifier.height(14.dp))
    Button(
        onClick = {
            if (first.isNotBlank() && first == second) onSubmit(first.toInt())
            else showMismatch = true
        },
        modifier = Modifier.fillMaxWidth().height(52.dp),
        enabled = first.isNotBlank() && second.isNotBlank(),
    ) { Text(strings.competition.submitZikr) }
}

@Composable
private fun InfoBanner(title: String, desc: String) {
    Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
            Icon(Icons.Filled.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onTertiaryContainer)
                if (desc.isNotBlank()) Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
            }
        }
    }
}

@Composable
private fun InfoRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(8.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CorrectionRequestSheet(onDismiss: () -> Unit, onSubmit: (String, Int, String) -> Unit) {
    val strings = LocalAppStrings.current
    var type by remember { mutableStateOf("add") }
    var amount by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.padding(20.dp).padding(bottom = 32.dp)) {
            Text(strings.competition.requestCorrection, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = type == "add", onClick = { type = "add" }, label = { Text(strings.competition.correctionAdd) })
                FilterChip(selected = type == "remove", onClick = { type = "remove" }, label = { Text(strings.competition.correctionRemove) })
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(value = amount, onValueChange = { amount = it.filter { c -> c.isDigit() } }, label = { Text(strings.tasbih.dailyTargetLabel) }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text(strings.competition.correctionReason) }, modifier = Modifier.fillMaxWidth(), minLines = 3)
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { onSubmit(type, amount.toIntOrNull() ?: 0, reason) },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                enabled = amount.isNotBlank() && reason.isNotBlank(),
            ) { Text(strings.common.submit) }
        }
    }
}
