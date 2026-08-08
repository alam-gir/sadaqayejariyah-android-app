package com.example.sadaqayejariyah.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.sadaqayejariyah.core.localization.LocalAppStrings
import com.example.sadaqayejariyah.ui.components.AppFooter
import com.example.sadaqayejariyah.ui.components.MosqueSkylineBackground
import com.example.sadaqayejariyah.ui.components.UserAvatar

@Composable
fun ProfileScreen(
    onOpenSettings: () -> Unit,
    onOpenAdmin: () -> Unit,
    onLogin: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val strings = LocalAppStrings.current
    val state by viewModel.uiState.collectAsState()
    var showLogoutConfirm by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        MosqueSkylineBackground(modifier = Modifier.fillMaxWidth().height(200.dp))
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.End) {
                Box(modifier = Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface).clickable(onClick = onOpenSettings), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Settings, contentDescription = null)
                }
            }
            val user = state.user
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                UserAvatar(avatarUri = user?.avatarUri, size = 90.dp)
                Spacer(Modifier.height(12.dp))
                Text(user?.name ?: strings.profile.guestTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                if (user != null) {
                    Text("${user.countryCode}${user.phone}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(20.dp))

            if (user == null) {
                Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp), shape = RoundedCornerShape(18.dp)) {
                    Column(modifier = Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(strings.profile.guestDesc, textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = onLogin, modifier = Modifier.fillMaxWidth()) { Text(strings.profile.loginSignup) }
                    }
                }
                Spacer(Modifier.height(20.dp))
            } else {
                Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp), shape = RoundedCornerShape(20.dp)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(strings.profile.insights, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            InsightStat(Icons.Filled.LocalFireDepartment, state.dayStreak.toString(), strings.profile.dayStreak)
                            InsightStat(Icons.Filled.AllInclusive, state.totalZikrs.toString(), strings.profile.totalZikrs)
                            InsightStat(Icons.Filled.TrackChanges, state.zikrsTracked.toString(), strings.profile.zikrsTracked)
                            InsightStat(Icons.Filled.EmojiEvents, state.competitionsWon.toString(), strings.profile.competitionsWon)
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }

            if (user != null) {
                SectionTitle(strings.profile.account)
                SettingsGroup {
                    SettingsRow(Icons.Filled.Person, strings.profile.editProfile)
                    SettingsRow(Icons.Filled.Phone, strings.profile.changePhone)
                    SettingsRow(Icons.Filled.Lock, strings.profile.changePassword)
                    SettingsRow(Icons.Filled.Shield, strings.profile.privacy, showDivider = false)
                }
                Spacer(Modifier.height(20.dp))
            }

            SectionTitle(strings.profile.appSection)
            SettingsGroup {
                SettingsRow(Icons.Filled.Language, strings.profile.language, value = state.language.label, onClick = onOpenSettings)
                SettingsRow(Icons.Filled.DarkMode, strings.profile.theme, value = state.themeMode.name.lowercase().replaceFirstChar { it.uppercase() }, onClick = onOpenSettings)
                SettingsRow(Icons.Filled.Notifications, strings.profile.reminders, value = "On", showDivider = false, onClick = onOpenSettings)
            }

            if (user?.role == "admin") {
                Spacer(Modifier.height(20.dp))
                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).clickable(onClick = onOpenAdmin),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.profile.adminPanel, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text(strings.profile.adminPanelDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
                        }
                        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }

            if (user != null) {
                Spacer(Modifier.height(20.dp))
                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).clickable { showLogoutConfirm = true },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                ) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier)
                        Spacer(Modifier.width(12.dp))
                        Text(strings.common.logout, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            AppFooter(modifier = Modifier.padding(horizontal = 20.dp))
            Spacer(Modifier.height(90.dp))
        }
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = { Text(strings.common.logout) },
            text = { Text(strings.common.logoutConfirm) },
            confirmButton = { TextButton(onClick = { viewModel.logout(); showLogoutConfirm = false }) { Text(strings.common.logout, color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { showLogoutConfirm = false }) { Text(strings.common.cancel) } }
        )
    }
}

@Composable
private fun InsightStat(icon: ImageVector, value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
}

@Composable
private fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp), shape = RoundedCornerShape(18.dp)) {
        Column(content = content)
    }
}

@Composable
private fun SettingsRow(icon: ImageVector, title: String, value: String? = null, showDivider: Boolean = true, onClick: () -> Unit = {}) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(14.dp))
            Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            if (value != null) Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(6.dp))
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
        }
        if (showDivider) HorizontalDivider(modifier = Modifier.padding(start = 66.dp))
    }
}
