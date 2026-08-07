package com.example.sadaqayejariyah.ui.update

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.sadaqayejariyah.BuildConfigInfo
import com.example.sadaqayejariyah.core.localization.Lang
import com.example.sadaqayejariyah.core.localization.LocalAppStrings
import com.example.sadaqayejariyah.core.localization.LocalLang
import com.example.sadaqayejariyah.data.local.entity.AppConfigEntity
import com.example.sadaqayejariyah.data.repository.AppConfigRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class ForceUpdateViewModel @Inject constructor(
    appConfigRepository: AppConfigRepository,
) : ViewModel() {
    val mustUpdate = appConfigRepository.observe()
        .map { (it.minSupportedVersionCode > BuildConfigInfo.VERSION_CODE) to it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false to AppConfigEntity())
}

/** Wraps the app content; shows a non-dismissable blocker if this build is below the admin-set minimum. */
@Composable
fun ForceUpdateGate(viewModel: ForceUpdateViewModel = hiltViewModel(), content: @Composable () -> Unit) {
    val (mustUpdate, config) = viewModel.mustUpdate.collectAsState().value
    content()
    if (mustUpdate) {
        val strings = LocalAppStrings.current
        val lang = LocalLang.current
        AlertDialog(
            onDismissRequest = {},
            icon = { Icon(Icons.Filled.SystemUpdate, contentDescription = null) },
            title = { Text(strings.notifications.forceUpdateTitle, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    (if (lang == Lang.BN) config.updateMessageBn else config.updateMessageEn).ifBlank { strings.notifications.forceUpdateDesc },
                    textAlign = TextAlign.Center,
                )
            },
            confirmButton = {
                Button(onClick = {
                    // No Play Store listing yet — this is the seam where a real store URL would open.
                }) { Text(strings.notifications.updateNow) }
            },
        )
    }
}
