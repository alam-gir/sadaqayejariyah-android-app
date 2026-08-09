package com.sadaqayejariyah.app.ui.profile

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.sadaqayejariyah.app.core.localization.LocalAppStrings
import com.sadaqayejariyah.app.core.util.normalizedFullPhone
import com.sadaqayejariyah.app.data.local.entity.UserEntity
import com.sadaqayejariyah.app.data.repository.AuthResult
import com.sadaqayejariyah.app.ui.components.AppFooter
import com.sadaqayejariyah.app.ui.components.MosqueSkylineBackground
import com.sadaqayejariyah.app.ui.components.UserAvatar
import kotlinx.coroutines.launch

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
    var showEditProfile by remember { mutableStateOf(false) }
    var showChangePhone by remember { mutableStateOf(false) }
    var showChangePassword by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
    Box(modifier = Modifier.padding(padding).fillMaxSize()) {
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
                    Text(user.phone, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                    SettingsRow(Icons.Filled.Person, strings.profile.editProfile, onClick = { showEditProfile = true })
                    SettingsRow(Icons.Filled.Phone, strings.profile.changePhone, onClick = { showChangePhone = true })
                    SettingsRow(Icons.Filled.Lock, strings.profile.changePassword, showDivider = false, onClick = { showChangePassword = true })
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

    if (showEditProfile && state.user != null) {
        EditProfileSheet(
            user = state.user!!,
            onDismiss = { showEditProfile = false },
            onSave = { name, avatarUri ->
                viewModel.updateProfile(name, avatarUri) { result ->
                    showEditProfile = false
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            if (result is AuthResult.Success) strings.profile.profileUpdated else strings.common.somethingWentWrong
                        )
                    }
                }
            },
        )
    }

    if (showChangePhone && state.user != null) {
        ChangePhoneSheet(
            user = state.user!!,
            onDismiss = { showChangePhone = false },
            onSave = { newLocalNumber ->
                viewModel.changePhone(newLocalNumber) { result ->
                    showChangePhone = false
                    scope.launch {
                        snackbarHostState.showSnackbar(if (result is AuthResult.Success) strings.profile.phoneUpdated else strings.profile.phoneUpdateFailed)
                    }
                }
            },
        )
    }

    if (showChangePassword) {
        ChangePasswordSheet(
            onDismiss = { showChangePassword = false },
            onRequestCode = {
                viewModel.requestPasswordResetCode {
                    scope.launch { snackbarHostState.showSnackbar(strings.profile.codeRequestedMsg) }
                }
            },
            onSubmit = { code, newPassword, onError ->
                viewModel.submitPasswordReset(code, newPassword) { result ->
                    when (result) {
                        is AuthResult.Success -> {
                            showChangePassword = false
                            scope.launch { snackbarHostState.showSnackbar(strings.profile.passwordChanged) }
                        }
                        is AuthResult.Failure -> onError(result.messageKey)
                    }
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditProfileSheet(
    user: UserEntity,
    onDismiss: () -> Unit,
    onSave: (name: String, avatarUri: String?) -> Unit,
) {
    val strings = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf(user.name) }
    var avatarUri by remember { mutableStateOf(user.avatarUri) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) avatarUri = uri.toString()
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.padding(20.dp).padding(bottom = 32.dp)) {
            Text(strings.profile.editProfile, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(strings.profile.avatarLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .size(90.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (avatarUri != null) {
                        AsyncImage(model = avatarUri, contentDescription = null, modifier = Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop)
                    } else {
                        Icon(Icons.Filled.Person, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(40.dp))
                    }
                    Box(
                        modifier = Modifier.align(Alignment.BottomEnd).clip(CircleShape).background(MaterialTheme.colorScheme.secondary).padding(6.dp),
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondary, modifier = Modifier.size(14.dp))
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(strings.auth.fullName) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { onSave(name.trim(), avatarUri) },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                enabled = name.isNotBlank(),
            ) { Text(strings.common.save) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChangePhoneSheet(
    user: UserEntity,
    onDismiss: () -> Unit,
    onSave: (newLocalNumber: String) -> Unit,
) {
    val strings = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var phone by remember { mutableStateOf(user.phone.removePrefix(user.countryCode)) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.padding(20.dp).padding(bottom = 32.dp)) {
            Text(strings.profile.changePhone, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(strings.profile.changePhoneDesc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = {}, enabled = false) { Text(user.countryCode) }
                Spacer(Modifier.width(8.dp))
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.filter(Char::isDigit) },
                    label = { Text(strings.profile.newPhoneLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                )
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { onSave(phone.trim()) },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                enabled = phone.isNotBlank() && normalizedFullPhone(user.countryCode, phone) != user.phone,
            ) { Text(strings.common.save) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChangePasswordSheet(
    onDismiss: () -> Unit,
    onRequestCode: () -> Unit,
    onSubmit: (code: String, newPassword: String, onError: (String) -> Unit) -> Unit,
) {
    val strings = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var codeRequested by remember { mutableStateOf(false) }
    var code by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.padding(20.dp).padding(bottom = 32.dp)) {
            Text(strings.profile.changePassword, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(strings.profile.changePasswordDesc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
            OutlinedButton(
                onClick = { codeRequested = true; onRequestCode() },
                modifier = Modifier.fillMaxWidth(),
                enabled = !codeRequested,
            ) {
                Icon(Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.profile.requestCode)
            }
            Spacer(Modifier.height(20.dp))
            OutlinedTextField(
                value = code,
                onValueChange = { code = it.filter(Char::isDigit); error = null },
                label = { Text(strings.auth.resetCodeLabel) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = newPassword,
                onValueChange = { newPassword = it; error = null },
                label = { Text(strings.auth.newPasswordLabel) },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            if (error != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    if (error == "invalidResetCode") strings.auth.invalidResetCode else error!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { onSubmit(code, newPassword) { key -> error = key } },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                enabled = code.length == 6 && newPassword.isNotBlank(),
            ) { Text(strings.auth.resetPassword) }
        }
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
