package com.sadaqayejariyah.app.ui.admin.appconfig

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sadaqayejariyah.app.BuildConfigInfo
import com.sadaqayejariyah.app.core.localization.LocalAppStrings
import com.sadaqayejariyah.app.data.local.entity.AppConfigEntity
import com.sadaqayejariyah.app.data.repository.AppConfigRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AppConfigAdminViewModel @Inject constructor(
    private val repository: AppConfigRepository,
) : ViewModel() {
    val config = repository.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppConfigEntity())
    fun save(entity: AppConfigEntity) { viewModelScope.launch { repository.update(entity) } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppConfigAdminScreen(onBack: () -> Unit, viewModel: AppConfigAdminViewModel = hiltViewModel()) {
    val strings = LocalAppStrings.current
    val config by viewModel.config.collectAsState()
    var minVersion by remember(config) { mutableStateOf(config.minSupportedVersionCode.toString()) }
    var latestVersion by remember(config) { mutableStateOf(config.latestVersionCode.toString()) }
    var messageEn by remember(config) { mutableStateOf(config.updateMessageEn) }
    var messageBn by remember(config) { mutableStateOf(config.updateMessageBn) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.admin.appVersionControlTitle, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = strings.common.back) } }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
            Text("${strings.admin.buildVersionInfo} ${BuildConfigInfo.VERSION_CODE} (${BuildConfigInfo.VERSION_NAME})", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = minVersion, onValueChange = { minVersion = it.filter { c -> c.isDigit() } },
                label = { Text(strings.admin.minSupportedVersionCode) }, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                supportingText = { Text(strings.admin.minSupportedVersionCodeHint) }
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = latestVersion, onValueChange = { latestVersion = it.filter { c -> c.isDigit() } },
                label = { Text(strings.admin.latestVersionCode) }, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(value = messageEn, onValueChange = { messageEn = it }, label = { Text(strings.admin.updateMessageEnLabel) }, modifier = Modifier.fillMaxWidth(), minLines = 2)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(value = messageBn, onValueChange = { messageBn = it }, label = { Text(strings.admin.updateMessageBnLabel) }, modifier = Modifier.fillMaxWidth(), minLines = 2)
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    viewModel.save(
                        config.copy(
                            minSupportedVersionCode = minVersion.toIntOrNull() ?: config.minSupportedVersionCode,
                            latestVersionCode = latestVersion.toIntOrNull() ?: config.latestVersionCode,
                            updateMessageEn = messageEn, updateMessageBn = messageBn,
                        )
                    )
                    onBack()
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text(strings.common.save) }
        }
    }
}
