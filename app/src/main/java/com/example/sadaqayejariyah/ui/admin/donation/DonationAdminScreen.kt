package com.example.sadaqayejariyah.ui.admin.donation

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.example.sadaqayejariyah.core.localization.LocalAppStrings
import com.example.sadaqayejariyah.data.local.entity.DonationMethodEntity

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DonationAdminScreen(onBack: () -> Unit, viewModel: DonationAdminViewModel = hiltViewModel()) {
    val strings = LocalAppStrings.current
    val state by viewModel.uiState.collectAsState()
    var showAddMethod by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) viewModel.updateSettings(state.settings.copy(bannerImageUri = uri.toString()))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.admin.donations, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = null) } }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(strings.admin.showBanner, style = MaterialTheme.typography.titleMedium)
                Switch(checked = state.settings.bannerEnabled, onCheckedChange = { viewModel.updateSettings(state.settings.copy(bannerEnabled = it)) })
            }
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (state.settings.bannerImageUri != null) {
                    AsyncImage(model = state.settings.bannerImageUri, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    TextButton(onClick = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Icon(Icons.Filled.Upload, contentDescription = null); Spacer(Modifier.width(6.dp)); Text(strings.admin.uploadImage)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(value = state.settings.bannerTitleEn, onValueChange = { viewModel.updateSettings(state.settings.copy(bannerTitleEn = it)) }, label = { Text(strings.admin.bannerTitleEn) }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = state.settings.bannerTitleBn, onValueChange = { viewModel.updateSettings(state.settings.copy(bannerTitleBn = it)) }, label = { Text(strings.admin.bannerTitleBn) }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = state.settings.bannerDescEn, onValueChange = { viewModel.updateSettings(state.settings.copy(bannerDescEn = it)) }, label = { Text(strings.admin.bannerDescEn) }, modifier = Modifier.fillMaxWidth(), minLines = 2)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = state.settings.bannerDescBn, onValueChange = { viewModel.updateSettings(state.settings.copy(bannerDescBn = it)) }, label = { Text(strings.admin.bannerDescBn) }, modifier = Modifier.fillMaxWidth(), minLines = 2)

            Spacer(Modifier.height(28.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(strings.donation.paymentMethods, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                TextButton(onClick = { showAddMethod = true }) { Icon(Icons.Filled.Add, contentDescription = null); Text(strings.admin.newPaymentMethod) }
            }
            Spacer(Modifier.height(10.dp))
            state.methods.sortedBy { it.sortOrder }.forEach { method ->
                MethodRow(
                    method = method,
                    onToggleActive = { viewModel.updateMethod(method.copy(isActive = it)) },
                    onDelete = { viewModel.deleteMethod(method) },
                    onMoveUp = { viewModel.moveMethod(method, -1) },
                    onMoveDown = { viewModel.moveMethod(method, 1) },
                )
                Spacer(Modifier.height(8.dp))
            }
            Spacer(Modifier.height(60.dp))
        }
    }

    if (showAddMethod) {
        AddMethodSheet(strings, onDismiss = { showAddMethod = false }, onAdd = { viewModel.addMethod(it) })
    }
}

@Composable
private fun MethodRow(
    method: DonationMethodEntity,
    onToggleActive: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    Card(shape = RoundedCornerShape(14.dp)) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column {
                IconButton(onClick = onMoveUp, modifier = Modifier.size(28.dp)) { Icon(Icons.Filled.KeyboardArrowUp, contentDescription = null) }
                IconButton(onClick = onMoveDown, modifier = Modifier.size(28.dp)) { Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null) }
            }
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(method.name, fontWeight = FontWeight.Bold)
                Text(method.accountOrNumber, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = method.isActive, onCheckedChange = onToggleActive)
            IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddMethodSheet(strings: com.example.sadaqayejariyah.core.localization.AppStrings, onDismiss: () -> Unit, onAdd: (DonationMethodEntity) -> Unit) {
    var name by remember { mutableStateOf("") }
    var number by remember { mutableStateOf("") }
    var instructions by remember { mutableStateOf("") }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.padding(20.dp).padding(bottom = 32.dp)) {
            Text(strings.admin.newPaymentMethod, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(strings.admin.methodName) }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(value = number, onValueChange = { number = it }, label = { Text(strings.admin.methodNumber) }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(value = instructions, onValueChange = { instructions = it }, label = { Text(strings.admin.methodInstructions) }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { onAdd(DonationMethodEntity(name = name, accountOrNumber = number, instructionsEn = instructions, instructionsBn = instructions)); onDismiss() },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                enabled = name.isNotBlank() && number.isNotBlank(),
            ) { Text(strings.common.create) }
        }
    }
}
