package com.sadaqayejariyah.app.ui.admin.competition

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.sadaqayejariyah.app.core.localization.LocalAppStrings
import com.sadaqayejariyah.app.core.util.todayEpochDay
import com.sadaqayejariyah.app.data.local.entity.CompetitionEntity
import com.sadaqayejariyah.app.ui.components.ImagePickerField
import com.sadaqayejariyah.app.ui.components.MarkdownEditorField
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompetitionEditorScreen(
    onBack: () -> Unit,
    viewModel: CompetitionEditorViewModel = hiltViewModel(),
) {
    val strings = LocalAppStrings.current
    var tab by remember { mutableStateOf(0) }
    var titleEn by remember { mutableStateOf("") }
    var titleBn by remember { mutableStateOf("") }
    var shortDescEn by remember { mutableStateOf("") }
    var startDate by remember { mutableStateOf(todayEpochDay()) }
    var endDate by remember { mutableStateOf(todayEpochDay() + 10) }
    var dailyLimit by remember { mutableStateOf("once") }
    var status by remember { mutableStateOf("active") }
    var descriptionEn by remember { mutableStateOf(TextFieldValue("")) }
    var prizeEn by remember { mutableStateOf("") }
    var notesEn by remember { mutableStateOf("") }
    var allowLate by remember { mutableStateOf(false) }
    var collectiveTarget by remember { mutableStateOf("") }
    var imageUri by remember { mutableStateOf<String?>(null) }
    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }
    var loadedEntity by remember { mutableStateOf<com.sadaqayejariyah.app.data.local.entity.CompetitionEntity?>(null) }
    val errorMessage by viewModel.errorMessage.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.loadExisting { comp ->
            loadedEntity = comp
            titleEn = comp.titleEn; titleBn = comp.titleBn; shortDescEn = comp.shortDescEn
            startDate = comp.startDateEpochDay; endDate = comp.endDateEpochDay
            dailyLimit = comp.dailySubmissionLimit; status = comp.status
            descriptionEn = TextFieldValue(comp.descriptionEn); prizeEn = comp.prizeEn; notesEn = comp.notesEn
            allowLate = comp.allowLateSubmissions
            collectiveTarget = if (comp.collectiveTarget > 0) comp.collectiveTarget.toString() else ""
            imageUri = comp.imageUri
        }
    }

    LaunchedEffect(errorMessage) {
        errorMessage?.let { snackbarHostState.showSnackbar(it); viewModel.clearError() }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(if (viewModel.competitionId != null) strings.admin.editCompetition else strings.admin.newCompetition, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = null) } }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(strings.admin.tabBasicInfo) })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(strings.admin.tabDescription) })
                Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text(strings.admin.tabSettings) })
            }
            Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
                when (tab) {
                    0 -> {
                        OutlinedTextField(value = titleEn, onValueChange = { titleEn = it }, label = { Text(strings.admin.competitionName + " (EN)") }, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(value = titleBn, onValueChange = { titleBn = it }, label = { Text(strings.admin.competitionName + " (BN)") }, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(value = shortDescEn, onValueChange = { shortDescEn = it }, label = { Text(strings.admin.shortDescription) }, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(14.dp))
                        Row {
                            OutlinedTextField(
                                value = LocalDate.ofEpochDay(startDate).toString(), onValueChange = {}, readOnly = true,
                                label = { Text(strings.admin.startDate) }, modifier = Modifier.weight(1f).clickableReadOnly { showStartPicker = true },
                                trailingIcon = { Icon(Icons.Filled.CalendarMonth, contentDescription = null) }
                            )
                            Spacer(Modifier.width(10.dp))
                            OutlinedTextField(
                                value = LocalDate.ofEpochDay(endDate).toString(), onValueChange = {}, readOnly = true,
                                label = { Text(strings.admin.endDate) }, modifier = Modifier.weight(1f).clickableReadOnly { showEndPicker = true },
                                trailingIcon = { Icon(Icons.Filled.CalendarMonth, contentDescription = null) }
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(strings.admin.dailySubmissionLimit, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = dailyLimit == "once", onClick = { dailyLimit = "once" }, label = { Text(strings.admin.onceDaily) })
                            FilterChip(selected = dailyLimit == "unlimited", onClick = { dailyLimit = "unlimited" }, label = { Text(strings.admin.unlimited) })
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(strings.admin.status, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = status == "active", onClick = { status = "active" }, label = { Text(strings.common.active) })
                            FilterChip(selected = status == "draft", onClick = { status = "draft" }, label = { Text(strings.common.draft) })
                        }
                    }
                    1 -> {
                        Text(strings.admin.aboutDescription, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(10.dp))
                        MarkdownEditorField(value = descriptionEn, onValueChange = { descriptionEn = it }, minLines = 10)
                    }
                    2 -> {
                        ImagePickerField(
                            imageUri = imageUri,
                            onImagePicked = { imageUri = it },
                            label = strings.admin.competitionImage,
                            uploadLabel = strings.admin.uploadImage,
                        )
                        Spacer(Modifier.height(14.dp))
                        OutlinedTextField(value = prizeEn, onValueChange = { prizeEn = it }, label = { Text(strings.admin.prizeReward) }, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(value = notesEn, onValueChange = { notesEn = it }, label = { Text(strings.admin.importantNotes) }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = collectiveTarget, onValueChange = { collectiveTarget = it.filter { c -> c.isDigit() } },
                            label = { Text(strings.competition.collectiveTarget) }, modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(strings.admin.allowLateSubmissions)
                            Switch(checked = allowLate, onCheckedChange = { allowLate = it })
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = {
                        viewModel.save(
                            (loadedEntity ?: CompetitionEntity(
                                titleEn = titleEn, titleBn = titleBn.ifBlank { titleEn }, startDateEpochDay = startDate, endDateEpochDay = endDate,
                            )).copy(
                                titleEn = titleEn, titleBn = titleBn.ifBlank { titleEn }, shortDescEn = shortDescEn, shortDescBn = shortDescEn,
                                descriptionEn = descriptionEn.text, descriptionBn = descriptionEn.text,
                                imageUri = imageUri,
                                prizeEn = prizeEn, prizeBn = prizeEn, notesEn = notesEn, notesBn = notesEn,
                                startDateEpochDay = startDate, endDateEpochDay = endDate,
                                dailySubmissionLimit = dailyLimit, status = status, allowLateSubmissions = allowLate,
                                collectiveTarget = collectiveTarget.toLongOrNull() ?: 0,
                            ),
                            onDone = onBack,
                        )
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    enabled = titleEn.isNotBlank(),
                ) { Text(if (viewModel.competitionId != null) strings.admin.updateCompetitionBtn else strings.admin.createCompetitionBtn) }
                Spacer(Modifier.height(40.dp))
            }
        }
    }

    if (showStartPicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = startDate * 86400000L)
        DatePickerDialog(
            onDismissRequest = { showStartPicker = false },
            confirmButton = { TextButton(onClick = { state.selectedDateMillis?.let { startDate = it / 86400000L }; showStartPicker = false }) { Text(strings.common.ok) } },
            dismissButton = { TextButton(onClick = { showStartPicker = false }) { Text(strings.common.cancel) } }
        ) { DatePicker(state = state) }
    }
    if (showEndPicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = endDate * 86400000L)
        DatePickerDialog(
            onDismissRequest = { showEndPicker = false },
            confirmButton = { TextButton(onClick = { state.selectedDateMillis?.let { endDate = it / 86400000L }; showEndPicker = false }) { Text(strings.common.ok) } },
            dismissButton = { TextButton(onClick = { showEndPicker = false }) { Text(strings.common.cancel) } }
        ) { DatePicker(state = state) }
    }
}

private fun Modifier.clickableReadOnly(onClick: () -> Unit): Modifier = this.clickable(onClick = onClick)
