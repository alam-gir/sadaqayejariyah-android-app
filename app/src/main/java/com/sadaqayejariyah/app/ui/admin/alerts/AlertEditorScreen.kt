package com.sadaqayejariyah.app.ui.admin.alerts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.sadaqayejariyah.app.core.localization.AppStrings
import com.sadaqayejariyah.app.core.localization.LocalAppStrings
import com.sadaqayejariyah.app.data.local.entity.AlertEntity
import com.sadaqayejariyah.app.ui.components.TimePickerDialog
import com.sadaqayejariyah.app.ui.components.UploadingImagePickerField
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlertEditorScreen(
    onBack: () -> Unit,
    viewModel: AlertEditorViewModel = hiltViewModel(),
) {
    val strings = LocalAppStrings.current
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var imageUrl by remember { mutableStateOf<String?>(null) }
    var frequency by remember { mutableStateOf("once") }
    var startAtMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    var endAtMillis by remember { mutableStateOf<Long?>(null) }
    var isActive by remember { mutableStateOf(true) }
    var loadedEntity by remember { mutableStateOf<AlertEntity?>(null) }

    var showStartDatePicker by remember { mutableStateOf(false) }
    var showStartTimePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }
    var showDeactivateConfirm by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val errorMessage by viewModel.errorMessage.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val isExisting = viewModel.alertId != null

    LaunchedEffect(Unit) {
        viewModel.loadExisting { alert ->
            loadedEntity = alert
            title = alert.title; message = alert.message; imageUrl = alert.imageUrl
            frequency = alert.frequency; startAtMillis = alert.startAtMillis; endAtMillis = alert.endAtMillis
            isActive = alert.isActive
        }
    }

    LaunchedEffect(errorMessage) {
        errorMessage?.let { snackbarHostState.showSnackbar(it); viewModel.clearError() }
    }

    val canSave = message.isNotBlank() || imageUrl != null

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(if (isExisting) strings.admin.editAlert else strings.admin.newAlert, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = strings.common.back) } }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(strings.admin.alertTitleLabel) }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = message, onValueChange = { message = it }, label = { Text(strings.admin.alertMessageLabel) },
                modifier = Modifier.fillMaxWidth(), minLines = 4,
            )
            Spacer(Modifier.height(16.dp))
            UploadingImagePickerField(
                imageUrl = imageUrl,
                onImageUploaded = { imageUrl = it },
                onUpload = { file -> viewModel.uploadImage(file) },
                label = strings.admin.alertImageLabel,
                uploadLabel = strings.admin.uploadImage,
            )
            if (!canSave) {
                Spacer(Modifier.height(6.dp))
                Text(strings.admin.alertValidationError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            Spacer(Modifier.height(18.dp))
            Text(strings.admin.alertFrequency, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = frequency == "once", onClick = { frequency = "once" }, label = { Text(strings.admin.alertFrequencyOnce) })
                FilterChip(selected = frequency == "daily", onClick = { frequency = "daily" }, label = { Text(strings.admin.alertFrequencyDaily) })
            }

            Spacer(Modifier.height(18.dp))
            Text(strings.admin.alertStartAt, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            DateTimeRow(
                millis = startAtMillis,
                onDateClick = { showStartDatePicker = true },
                onTimeClick = { showStartTimePicker = true },
                strings = strings,
            )

            Spacer(Modifier.height(18.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(strings.admin.alertEndAt, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (endAtMillis != null) {
                    TextButton(onClick = { endAtMillis = null }) {
                        Icon(Icons.Filled.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.admin.alertClearEndDate)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            if (endAtMillis != null) {
                DateTimeRow(
                    millis = endAtMillis!!,
                    onDateClick = { showEndDatePicker = true },
                    onTimeClick = { showEndTimePicker = true },
                    strings = strings,
                )
            } else {
                OutlinedButton(
                    onClick = { endAtMillis = startAtMillis + 24L * 60 * 60 * 1000 },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(strings.admin.alertEndAtHint) }
            }

            Spacer(Modifier.height(18.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(strings.common.active)
                Switch(checked = isActive, onCheckedChange = { isActive = it })
            }

            Spacer(Modifier.height(24.dp))
            Button(
                onClick = {
                    viewModel.save(
                        (loadedEntity ?: AlertEntity()).copy(
                            title = title, message = message, imageUrl = imageUrl,
                            frequency = frequency, startAtMillis = startAtMillis, endAtMillis = endAtMillis,
                            isActive = isActive,
                        ),
                        onDone = onBack,
                    )
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                enabled = canSave,
            ) { Text(if (isExisting) strings.admin.updateAlertBtn else strings.admin.createAlertBtn) }

            if (isExisting) {
                Spacer(Modifier.height(28.dp))
                Text(strings.admin.dangerZone, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = { showDeactivateConfirm = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(strings.admin.alertDeactivate)
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text(strings.admin.deletePermanently) }
            }
            Spacer(Modifier.height(40.dp))
        }
    }

    if (showStartDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = epochDayOf(startAtMillis) * 86400000L)
        DatePickerDialog(
            onDismissRequest = { showStartDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { startAtMillis = combine(it / 86400000L, hourOf(startAtMillis), minuteOf(startAtMillis)) }
                    showStartDatePicker = false
                }) { Text(strings.common.ok) }
            },
            dismissButton = { TextButton(onClick = { showStartDatePicker = false }) { Text(strings.common.cancel) } }
        ) { DatePicker(state = state) }
    }
    if (showStartTimePicker) {
        val state = rememberTimePickerState(initialHour = hourOf(startAtMillis), initialMinute = minuteOf(startAtMillis))
        TimePickerDialog(
            onDismissRequest = { showStartTimePicker = false },
            onConfirm = { startAtMillis = combine(epochDayOf(startAtMillis), state.hour, state.minute); showStartTimePicker = false },
            confirmLabel = strings.common.ok, dismissLabel = strings.common.cancel,
        ) { TimePicker(state = state) }
    }
    if (showEndDatePicker) {
        val current = endAtMillis ?: startAtMillis
        val state = rememberDatePickerState(initialSelectedDateMillis = epochDayOf(current) * 86400000L)
        DatePickerDialog(
            onDismissRequest = { showEndDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { endAtMillis = combine(it / 86400000L, hourOf(current), minuteOf(current)) }
                    showEndDatePicker = false
                }) { Text(strings.common.ok) }
            },
            dismissButton = { TextButton(onClick = { showEndDatePicker = false }) { Text(strings.common.cancel) } }
        ) { DatePicker(state = state) }
    }
    if (showEndTimePicker) {
        val current = endAtMillis ?: startAtMillis
        val state = rememberTimePickerState(initialHour = hourOf(current), initialMinute = minuteOf(current))
        TimePickerDialog(
            onDismissRequest = { showEndTimePicker = false },
            onConfirm = { endAtMillis = combine(epochDayOf(current), state.hour, state.minute); showEndTimePicker = false },
            confirmLabel = strings.common.ok, dismissLabel = strings.common.cancel,
        ) { TimePicker(state = state) }
    }

    if (showDeactivateConfirm) {
        AlertDialog(
            onDismissRequest = { showDeactivateConfirm = false },
            title = { Text(strings.admin.alertDeactivateConfirmTitle) },
            text = { Text(strings.admin.alertDeactivateConfirmDesc) },
            confirmButton = {
                TextButton(onClick = {
                    showDeactivateConfirm = false
                    loadedEntity?.let { viewModel.deactivate(it, onDone = onBack) }
                }) { Text(strings.admin.alertDeactivate) }
            },
            dismissButton = { TextButton(onClick = { showDeactivateConfirm = false }) { Text(strings.common.cancel) } },
        )
    }
    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(strings.admin.alertDeleteConfirmTitle) },
            text = { Text(strings.admin.alertDeleteConfirmDesc) },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    loadedEntity?.let { viewModel.delete(it, onDone = onBack) }
                }) { Text(strings.common.delete, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text(strings.common.cancel) } },
        )
    }
}

@Composable
private fun DateTimeRow(
    millis: Long,
    onDateClick: () -> Unit,
    onTimeClick: () -> Unit,
    strings: AppStrings,
) {
    Row {
        OutlinedTextField(
            value = formatDate(millis), onValueChange = {}, readOnly = true,
            label = { Text(strings.admin.alertPickDate) },
            modifier = Modifier.weight(1f).clickable(onClick = onDateClick),
            trailingIcon = { Icon(Icons.Filled.CalendarMonth, contentDescription = null) },
        )
        Spacer(Modifier.width(10.dp))
        OutlinedTextField(
            value = formatTime(millis), onValueChange = {}, readOnly = true,
            label = { Text(strings.admin.alertPickTime) },
            modifier = Modifier.weight(1f).clickable(onClick = onTimeClick),
            trailingIcon = { Icon(Icons.Filled.Schedule, contentDescription = null) },
        )
    }
}

private fun epochDayOf(millis: Long): Long = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
private fun hourOf(millis: Long): Int = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).hour
private fun minuteOf(millis: Long): Int = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).minute

private fun combine(epochDay: Long, hour: Int, minute: Int): Long =
    ZonedDateTime.of(LocalDate.ofEpochDay(epochDay), LocalTime.of(hour, minute), ZoneId.systemDefault()).toInstant().toEpochMilli()

private val dateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy")
private val timeFormatter = DateTimeFormatter.ofPattern("h:mm a")

private fun formatDate(millis: Long): String = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(dateFormatter)
private fun formatTime(millis: Long): String = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(timeFormatter)
