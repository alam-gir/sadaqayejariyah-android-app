package com.sadaqayejariyah.app.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.sadaqayejariyah.app.BuildConfigInfo
import com.sadaqayejariyah.app.core.localization.Lang
import com.sadaqayejariyah.app.core.localization.LocalAppStrings
import com.sadaqayejariyah.app.data.repository.ThemeMode
import com.sadaqayejariyah.app.ui.components.AppFooter

private const val LEGAL_PAGES_BASE_URL = "https://policy.androidapp.sadaqayejariyah.org"
private const val PRIVACY_POLICY_URL = "$LEGAL_PAGES_BASE_URL/privacy-policy.html"
private const val TERMS_OF_SERVICE_URL = "$LEGAL_PAGES_BASE_URL/terms-of-service.html"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val strings = LocalAppStrings.current
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    // Re-check exact-alarm availability whenever the user comes back to this screen (e.g. after
    // granting the permission from system settings).
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshExactAlarmAvailability()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.settings.title, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = strings.common.back) } }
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

            if (!state.exactAlarmsAvailable) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .clickable {
                            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
                            context.startActivity(intent)
                        }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        strings.settings.exactAlarmsWarning,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(Modifier.height(28.dp))
            Text(strings.settings.about, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Card(shape = RoundedCornerShape(16.dp)) {
                Column {
                    InfoRowText(strings.settings.version, BuildConfigInfo.VERSION_NAME)
                    HorizontalDivider()
                    LinkRowText(strings.settings.privacyPolicy) {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_POLICY_URL)))
                    }
                    HorizontalDivider()
                    LinkRowText(strings.settings.termsOfService) {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(TERMS_OF_SERVICE_URL)))
                    }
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

/** Same layout as [InfoRowText] but opens an outbound link (privacy policy / terms of service). */
@Composable
private fun LinkRowText(title: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
