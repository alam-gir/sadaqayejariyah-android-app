package com.example.sadaqayejariyah.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.sadaqayejariyah.BuildConfigInfo
import com.example.sadaqayejariyah.core.localization.Lang
import com.example.sadaqayejariyah.core.localization.LocalAppStrings
import com.example.sadaqayejariyah.data.repository.ThemeMode
import com.example.sadaqayejariyah.ui.components.AppFooter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val strings = LocalAppStrings.current
    val state by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.settings.title, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = null) } }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
            Text(strings.settings.language, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Lang.entries.forEach { lang ->
                    FilterChip(selected = state.language == lang, onClick = { viewModel.setLanguage(lang) }, label = { Text(lang.nativeLabel) })
                }
            }

            Spacer(Modifier.height(28.dp))
            Text(strings.settings.theme, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(selected = state.themeMode == ThemeMode.AUTO, onClick = { viewModel.setThemeMode(ThemeMode.AUTO) }, label = { Text(strings.settings.themeAuto) })
                FilterChip(selected = state.themeMode == ThemeMode.LIGHT, onClick = { viewModel.setThemeMode(ThemeMode.LIGHT) }, label = { Text(strings.settings.themeLight) })
                FilterChip(selected = state.themeMode == ThemeMode.DARK, onClick = { viewModel.setThemeMode(ThemeMode.DARK) }, label = { Text(strings.settings.themeDark) })
            }

            Spacer(Modifier.height(28.dp))
            Text(strings.settings.notifications, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Card(shape = RoundedCornerShape(16.dp)) {
                Column {
                    ToggleRow(strings.settings.prayerNotifications, state.prayerNotifs, viewModel::setPrayerNotifs)
                    HorizontalDivider()
                    ToggleRow(strings.settings.competitionNotifications, state.competitionNotifs, viewModel::setCompetitionNotifs)
                    HorizontalDivider()
                    ToggleRow(strings.settings.blogNotifications, state.blogNotifs, viewModel::setBlogNotifs)
                }
            }

            Spacer(Modifier.height(28.dp))
            Text(strings.settings.about, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Card(shape = RoundedCornerShape(16.dp)) {
                Column {
                    InfoRowText(strings.settings.version, BuildConfigInfo.VERSION_NAME)
                    HorizontalDivider()
                    InfoRowText(strings.settings.privacyPolicy, "")
                    HorizontalDivider()
                    InfoRowText(strings.settings.termsOfService, "")
                    HorizontalDivider()
                    InfoRowText(strings.settings.contactUs, "")
                }
            }
            Spacer(Modifier.height(24.dp))
            AppFooter()
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ToggleRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun InfoRowText(title: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        if (value.isNotBlank()) Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
