package com.sadaqayejariyah.app.ui.prayer

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.sadaqayejariyah.app.core.localization.LocalAppStrings
import com.sadaqayejariyah.app.data.repository.CalculationMethodOptions
import com.sadaqayejariyah.app.ui.components.AppFooter
import com.batoulapps.adhan.Prayer
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrayerTimesScreen(
    onBack: () -> Unit,
    viewModel: PrayerViewModel = hiltViewModel(),
    settingsViewModel: PrayerSettingsViewModel = hiltViewModel(),
) {
    val strings = LocalAppStrings.current
    val state by viewModel.uiState.collectAsState()
    val settings by settingsViewModel.uiState.collectAsState()
    var showSettings by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.prayer.title, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = strings.common.back) } },
                actions = { IconButton(onClick = { showSettings = true }) { Icon(Icons.Filled.Tune, contentDescription = strings.settings.title) } }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(6.dp))
                Text(state.cityName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { showSettings = true }) { Text(strings.prayer.changeLocation) }
            }
            Spacer(Modifier.height(16.dp))
            Text(strings.prayer.todaysSchedule, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            val times = state.times
            if (times != null) {
                val rows = listOf(
                    Triple(Prayer.FAJR, strings.prayer.fajr, times.fajr),
                    Triple(Prayer.SUNRISE, strings.prayer.sunrise, times.sunrise),
                    Triple(Prayer.DHUHR, strings.prayer.dhuhr, times.dhuhr),
                    Triple(Prayer.ASR, strings.prayer.asr, times.asr),
                    Triple(Prayer.MAGHRIB, strings.prayer.maghrib, times.maghrib),
                    Triple(Prayer.ISHA, strings.prayer.isha, times.isha),
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { (prayer, label, time) ->
                        PrayerRow(label, formatTime12(time), isCurrent = state.currentPrayer == prayer, isNext = state.nextPrayer == prayer)
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            AppFooter()
        }
    }

    if (showSettings) {
        PrayerSettingsSheet(
            settings = settings,
            viewModel = settingsViewModel,
            onDismiss = { showSettings = false },
        )
    }
}

@Composable
private fun PrayerRow(label: String, time: String, isCurrent: Boolean, isNext: Boolean) {
    val bg = when {
        isCurrent -> MaterialTheme.colorScheme.primary
        isNext -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surface
    }
    val fg = when {
        isCurrent -> MaterialTheme.colorScheme.onPrimary
        isNext -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = fg)
        Text(time, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = fg)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PrayerSettingsSheet(settings: PrayerSettingsUiState, viewModel: PrayerSettingsViewModel, onDismiss: () -> Unit) {
    val strings = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        )
    }
    val locationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasLocationPermission = granted
        if (granted) viewModel.detectLocation()
    }
    val query by viewModel.citySearchQuery.collectAsState()
    val results by viewModel.citySearchResults.collectAsState()
    val isDetecting by viewModel.isDetecting.collectAsState()

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.padding(20.dp).padding(bottom = 32.dp)) {
            Text(strings.settings.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))

            Text(strings.prayer.location, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = query,
                onValueChange = viewModel::onCitySearchQueryChange,
                placeholder = { Text(settings.cityName) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            results.forEach { r ->
                Text(
                    r.cityName,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { viewModel.selectCity(r) }
                        .padding(12.dp)
                )
            }
            OutlinedButton(
                onClick = {
                    if (hasLocationPermission) viewModel.detectLocation()
                    else locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) {
                if (isDetecting) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                else Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.onboarding.stepLocationAutoDetect)
            }

            Spacer(Modifier.height(20.dp))
            Text(strings.prayer.madhab, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = settings.madhab == "hanafi", onClick = { viewModel.setMadhab("hanafi") }, label = { Text(strings.onboarding.madhabHanafi) })
                FilterChip(selected = settings.madhab == "shafi", onClick = { viewModel.setMadhab("shafi") }, label = { Text(strings.onboarding.madhabShafi) })
            }

            Spacer(Modifier.height(20.dp))
            Text(strings.prayer.calculationMethod, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            var expanded by remember { mutableStateOf(false) }
            Box {
                OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(CalculationMethodOptions.firstOrNull { it.first == settings.calculationMethod }?.second ?: settings.calculationMethod, modifier = Modifier.weight(1f))
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    CalculationMethodOptions.forEach { (key, label) ->
                        DropdownMenuItem(text = { Text(label) }, onClick = { viewModel.setCalculationMethod(key); expanded = false })
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(strings.prayer.notifyMe, style = MaterialTheme.typography.titleMedium)
                Switch(checked = settings.notificationsEnabled, onCheckedChange = viewModel::setNotificationsEnabled)
            }
        }
    }
}

private fun formatTime12(date: java.util.Date?): String {
    if (date == null) return "--:--"
    return SimpleDateFormat("hh:mm a", Locale.ENGLISH).format(date)
}
