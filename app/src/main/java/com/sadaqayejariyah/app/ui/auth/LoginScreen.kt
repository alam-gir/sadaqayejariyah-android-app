package com.sadaqayejariyah.app.ui.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.sadaqayejariyah.app.R
import com.sadaqayejariyah.app.core.localization.AppStrings
import com.sadaqayejariyah.app.core.localization.LocalAppStrings
import androidx.compose.material.icons.filled.ArrowDropDown
import com.sadaqayejariyah.app.core.util.CountryList
import com.sadaqayejariyah.app.core.util.normalizedFullPhone

private fun errorText(key: String?, strings: AppStrings): String? = when (key) {
    "userNotFound" -> strings.auth.userNotFound
    "invalidCredentials" -> strings.auth.invalidCredentials
    "phoneAlreadyRegistered" -> strings.auth.phoneAlreadyRegistered
    "invalidResetCode" -> strings.auth.invalidResetCode
    "userBlocked" -> strings.auth.userBlocked
    "passwordTooShort" -> strings.auth.passwordTooShort
    "network" -> strings.common.noInternet
    "rateLimited" -> strings.common.somethingWentWrong
    null -> null
    else -> strings.common.somethingWentWrong
}

private fun infoText(key: String?, strings: AppStrings): String? = when (key) {
    "passwordChangedPleaseLogin" -> strings.profile.passwordChanged
    null -> null
    else -> key
}

@Composable
fun LoginScreen(
    onLoginSuccess: () -> Unit,
    onGuestLogin: () -> Unit,
    viewModel: LoginViewModel = hiltViewModel()
) {
    val strings = LocalAppStrings.current
    val uiState by viewModel.uiState.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.app_icon_badge),
            contentDescription = null,
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(18.dp))
                .padding(bottom = 12.dp),
        )
        Text(
            text = strings.auth.welcomeTitle,
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = strings.auth.welcomeSubtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 32.dp, top = 4.dp)
        )

        when (uiState.step) {
            AuthStep.ENTER_PHONE -> PhoneEntryStep(uiState, viewModel)
            AuthStep.ENTER_PASSWORD -> PasswordEntryStep(uiState, viewModel, onLoginSuccess)
            AuthStep.REGISTER -> RegisterStep(uiState, viewModel, onLoginSuccess)
            AuthStep.FORGOT_PASSWORD -> ForgotPasswordStep(uiState, viewModel)
            AuthStep.RESET_SENT -> ResetSentStep(uiState, viewModel)
        }

        val error = errorText(uiState.error, strings)
        if (error != null) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(text = error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
        val info = infoText(uiState.info, strings)
        if (info != null) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(text = info, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
        }

        if (uiState.step == AuthStep.ENTER_PHONE) {
            Spacer(modifier = Modifier.height(24.dp))
            TextButton(onClick = onGuestLogin, modifier = Modifier.fillMaxWidth()) {
                Text(strings.auth.continueAsGuest)
            }
        }
    }
}

@Composable
private fun CountryPhoneField(uiState: AuthUiState, viewModel: LoginViewModel) {
    val strings = LocalAppStrings.current
    var expanded by remember { mutableStateOf(false) }
    val fieldHeight = 56.dp
    val fieldShape = RoundedCornerShape(12.dp)
    Row(verticalAlignment = Alignment.Top) {
        Box(modifier = Modifier.height(fieldHeight)) {
            OutlinedButton(
                onClick = { expanded = true },
                shape = fieldShape,
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier.fillMaxHeight(),
            ) {
                Text("${uiState.country.flag} ${uiState.country.dialCode}")
                Icon(Icons.Filled.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                CountryList.forEach { country ->
                    DropdownMenuItem(
                        text = { Text("${country.flag}  ${country.name} (${country.dialCode})") },
                        onClick = { viewModel.updateCountry(country); expanded = false }
                    )
                }
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        OutlinedTextField(
            value = uiState.phone,
            onValueChange = viewModel::updatePhone,
            label = { Text(strings.auth.phoneNumber) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.weight(1f).height(fieldHeight),
            shape = fieldShape,
            singleLine = true,
        )
    }
}

@Composable
private fun PhoneEntryStep(uiState: AuthUiState, viewModel: LoginViewModel) {
    val strings = LocalAppStrings.current
    CountryPhoneField(uiState, viewModel)
    Spacer(modifier = Modifier.height(20.dp))
    Button(
        onClick = viewModel::goToLoginStep,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(14.dp),
        enabled = uiState.phone.isNotBlank()
    ) {
        Text(strings.auth.login, style = MaterialTheme.typography.titleMedium)
    }
    Spacer(modifier = Modifier.height(12.dp))
    OutlinedButton(
        onClick = viewModel::goToRegisterStep,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(14.dp),
        enabled = uiState.phone.isNotBlank()
    ) {
        Text(strings.auth.register, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun ColumnScope.PasswordEntryStep(uiState: AuthUiState, viewModel: LoginViewModel, onLoginSuccess: () -> Unit) {
    val strings = LocalAppStrings.current
    Text(strings.auth.enterPasswordTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    Spacer(modifier = Modifier.height(4.dp))
    Text(normalizedFullPhone(uiState.country.dialCode, uiState.phone), color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(modifier = Modifier.height(16.dp))
    OutlinedTextField(
        value = uiState.password,
        onValueChange = viewModel::updatePassword,
        label = { Text(strings.auth.passwordLabel) },
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
    )
    TextButton(onClick = viewModel::goToForgotPassword, modifier = Modifier.align(Alignment.End)) {
        Text(strings.auth.forgotPassword)
    }
    Button(
        onClick = { viewModel.login(onLoginSuccess) },
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(14.dp),
        enabled = !uiState.isLoading && uiState.password.isNotBlank()
    ) {
        if (uiState.isLoading) CircularProgressIndicator(modifier = Modifier.size(22.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
        else Text(strings.auth.login, style = MaterialTheme.typography.titleMedium)
    }
    TextButton(onClick = viewModel::backToPhoneEntry) { Text(strings.common.back) }
}

@Composable
private fun RegisterStep(uiState: AuthUiState, viewModel: LoginViewModel, onLoginSuccess: () -> Unit) {
    val strings = LocalAppStrings.current
    Text(strings.auth.createAccountTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    Spacer(modifier = Modifier.height(4.dp))
    Text(normalizedFullPhone(uiState.country.dialCode, uiState.phone), color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(modifier = Modifier.height(16.dp))
    OutlinedTextField(
        value = uiState.name,
        onValueChange = viewModel::updateName,
        label = { Text(strings.auth.fullName) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
    )
    Spacer(modifier = Modifier.height(12.dp))
    OutlinedTextField(
        value = uiState.password,
        onValueChange = viewModel::updatePassword,
        label = { Text(strings.common.password) },
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
    )
    Spacer(modifier = Modifier.height(12.dp))
    Button(
        onClick = { viewModel.register(onLoginSuccess) },
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(14.dp),
        enabled = !uiState.isLoading && uiState.name.isNotBlank() && uiState.password.isNotBlank()
    ) {
        if (uiState.isLoading) CircularProgressIndicator(modifier = Modifier.size(22.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
        else Text(strings.auth.register, style = MaterialTheme.typography.titleMedium)
    }
    TextButton(onClick = viewModel::backToPhoneEntry) { Text(strings.common.back) }
}

@Composable
private fun ForgotPasswordStep(uiState: AuthUiState, viewModel: LoginViewModel) {
    val strings = LocalAppStrings.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = viewModel::backToPhoneEntry) { Icon(Icons.Filled.ArrowBack, contentDescription = null) }
        Text(strings.auth.forgotPasswordTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }
    Spacer(modifier = Modifier.height(8.dp))
    Text(strings.auth.forgotPasswordDesc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(modifier = Modifier.height(16.dp))
    Text(normalizedFullPhone(uiState.country.dialCode, uiState.phone), fontWeight = FontWeight.Medium)
    Spacer(modifier = Modifier.height(16.dp))
    Button(
        onClick = viewModel::requestResetCode,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(14.dp),
        enabled = !uiState.isLoading,
    ) {
        if (uiState.isLoading) CircularProgressIndicator(modifier = Modifier.size(22.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
        else Text(strings.common.submit)
    }
    Spacer(modifier = Modifier.height(8.dp))
    Text(strings.auth.adminCodeHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ResetSentStep(uiState: AuthUiState, viewModel: LoginViewModel) {
    val strings = LocalAppStrings.current
    Text(strings.auth.forgotPasswordTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    Spacer(modifier = Modifier.height(12.dp))
    // Audited fix: the reset code is never shown to whoever requested it — only a generic
    // confirmation. An admin looks the code up (admin-only endpoint) and relays it manually.
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), shape = RoundedCornerShape(14.dp)) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                strings.auth.resetRequestSentMessage,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
    Spacer(modifier = Modifier.height(20.dp))
    Text(strings.auth.resetCodeLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(modifier = Modifier.height(4.dp))
    OutlinedTextField(
        value = uiState.resetCode,
        onValueChange = viewModel::updateResetCode,
        label = { Text(strings.auth.resetCodeLabel) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
    )
    Spacer(modifier = Modifier.height(12.dp))
    OutlinedTextField(
        value = uiState.newPassword,
        onValueChange = viewModel::updateNewPassword,
        label = { Text(strings.auth.newPasswordLabel) },
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
    )
    Spacer(modifier = Modifier.height(16.dp))
    Button(
        onClick = viewModel::submitResetCode,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(14.dp),
        enabled = !uiState.isLoading && uiState.resetCode.length == 6 && uiState.newPassword.isNotBlank(),
    ) {
        if (uiState.isLoading) CircularProgressIndicator(modifier = Modifier.size(22.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
        else Text(strings.auth.resetPassword)
    }
}
