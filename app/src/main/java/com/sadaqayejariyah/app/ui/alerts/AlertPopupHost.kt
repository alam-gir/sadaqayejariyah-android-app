package com.sadaqayejariyah.app.ui.alerts

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.sadaqayejariyah.app.R
import com.sadaqayejariyah.app.core.localization.LocalAppStrings
import com.sadaqayejariyah.app.data.remote.dto.AlertDto

/**
 * Wraps the app content and, once per app session (after the user is authenticated), checks for
 * eligible popup alerts and shows them one at a time as a dismissible overlay — NOT a blocking
 * gate like [com.sadaqayejariyah.app.ui.update.ForceUpdateGate]: the user can dismiss and keep
 * using the app underneath at any time (outside tap / back press / X / primary button all work).
 * Mount this inside (or alongside) `ForceUpdateGate` in MainActivity.
 */
@Composable
fun AlertPopupHost(viewModel: AlertPopupViewModel = hiltViewModel(), content: @Composable () -> Unit) {
    content()

    LaunchedEffect(Unit) { viewModel.checkOnceIfNeeded() }

    val alert by viewModel.currentAlert.collectAsState()
    alert?.let { current ->
        AlertPopupDialog(
            alert = current,
            onDismiss = { dontShowAgain -> viewModel.dismissCurrent(dontShowAgain) },
        )
    }
}

@Composable
private fun AlertPopupDialog(alert: AlertDto, onDismiss: (dontShowAgain: Boolean) -> Unit) {
    val strings = LocalAppStrings.current
    // Keyed on the alert id so the checkbox resets when the queue advances to the next alert.
    var dontShowAgain by remember(alert.id) { mutableStateOf(false) }

    Dialog(
        onDismissRequest = { onDismiss(dontShowAgain) },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(0.9f).wrapContentHeight(),
        ) {
            val hasImage = !alert.imageUrl.isNullOrBlank()
            Box {
                Column {
                    if (hasImage) {
                        AsyncImage(
                            model = alert.imageUrl,
                            contentDescription = null,
                            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
                            contentScale = ContentScale.Crop,
                            placeholder = painterResource(R.drawable.mosque_skyline),
                            error = painterResource(R.drawable.mosque_skyline),
                        )
                    }
                    Column(modifier = Modifier.padding(20.dp)) {
                        if (!alert.title.isNullOrBlank()) {
                            Text(
                                alert.title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                // The close button floats top-end over the image when there is
                                // one; with no image it floats over this same header instead, so
                                // reserve space for it here or a long title renders underneath it.
                                modifier = if (hasImage) Modifier else Modifier.padding(end = 36.dp),
                            )
                            Spacer(Modifier.height(10.dp))
                        }
                        if (!alert.message.isNullOrBlank()) {
                            Text(
                                alert.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(20.dp))
                        }
                        // Only "daily" alerts get the checkbox — dismissing a "once" alert already
                        // means never-again server-side (see BACKEND_API_SPEC.md § Alert
                        // eligibility and dismissal semantics), so showing it there would be
                        // redundant and confusing.
                        if (alert.frequency == "daily") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().clickable { dontShowAgain = !dontShowAgain },
                            ) {
                                Checkbox(checked = dontShowAgain, onCheckedChange = { dontShowAgain = it })
                                Spacer(Modifier.width(4.dp))
                                Text(strings.alert.dontShowAgain, style = MaterialTheme.typography.bodyMedium)
                            }
                            Spacer(Modifier.height(12.dp))
                        }
                        Button(
                            onClick = { onDismiss(dontShowAgain) },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = RoundedCornerShape(14.dp),
                        ) { Text(strings.alert.gotIt) }
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .clip(CircleShape)
                        // A dark photo-scrim only reads correctly floating over the image; with
                        // no image it needs to sit against the plain surface color instead.
                        .background(if (hasImage) Color.Black.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { onDismiss(dontShowAgain) }
                        .padding(6.dp),
                ) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = strings.common.close,
                        tint = if (hasImage) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}
