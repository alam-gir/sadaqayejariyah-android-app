package com.sadaqayejariyah.app.ui.admin.alerts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.sadaqayejariyah.app.core.localization.LocalAppStrings
import com.sadaqayejariyah.app.data.local.entity.AlertEntity
import com.sadaqayejariyah.app.theme.StatusEndedBg
import com.sadaqayejariyah.app.theme.StatusEndedText
import com.sadaqayejariyah.app.theme.StatusRunningBg
import com.sadaqayejariyah.app.theme.StatusRunningText
import com.sadaqayejariyah.app.ui.components.EmptyState
import com.sadaqayejariyah.app.ui.components.StatusPill

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlertAdminListScreen(
    onBack: () -> Unit,
    onCreateNew: () -> Unit,
    onEdit: (Long) -> Unit,
    onUseAsTemplate: (Long) -> Unit,
    viewModel: AlertAdminListViewModel = hiltViewModel(),
) {
    val strings = LocalAppStrings.current
    val alerts by viewModel.alerts.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(errorMessage) {
        errorMessage?.let { snackbarHostState.showSnackbar(it); viewModel.clearError() }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(strings.admin.alertManagement, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = strings.common.back) } }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = onCreateNew, icon = { Icon(Icons.Filled.Add, contentDescription = null) }, text = { Text(strings.admin.newAlert) })
        }
    ) { padding ->
        if (isLoading && alerts.isEmpty()) {
            Box(modifier = Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else if (alerts.isEmpty()) {
            Box(modifier = Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyState(icon = Icons.Filled.Campaign, message = strings.admin.alertNoAlertsYet)
            }
        } else {
            LazyColumn(modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(alerts, key = { it.id }) { alert ->
                    AlertRow(alert = alert, onClick = { onEdit(alert.id) }, onUseAsTemplate = { onUseAsTemplate(alert.id) })
                }
                item { Spacer(Modifier.height(80.dp)) }
            }
        }
    }
}

@Composable
private fun AlertRow(alert: AlertEntity, onClick: () -> Unit, onUseAsTemplate: () -> Unit) {
    val strings = LocalAppStrings.current
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick), shape = RoundedCornerShape(16.dp)) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    alert.title.ifBlank { alert.message.ifBlank { "—" } },
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (alert.title.isNotBlank() && alert.message.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        alert.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    when (alert.state) {
                        "active" -> StatusPill(strings.admin.alertStatusActive, StatusRunningBg, StatusRunningText)
                        "expired" -> StatusPill(strings.admin.alertStatusExpired, StatusEndedBg, StatusEndedText)
                        "inactive" -> StatusPill(strings.admin.alertStatusInactive, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                        else -> StatusPill(strings.admin.alertStatusScheduled, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                    }
                    StatusPill(
                        if (alert.frequency == "daily") strings.admin.alertFrequencyDaily else strings.admin.alertFrequencyOnce,
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            IconButton(onClick = onUseAsTemplate) {
                Icon(Icons.Filled.ContentCopy, contentDescription = strings.admin.alertUseAsTemplate, tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
