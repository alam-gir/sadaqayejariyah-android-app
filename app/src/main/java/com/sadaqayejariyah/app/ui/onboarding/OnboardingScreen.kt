package com.sadaqayejariyah.app.ui.onboarding

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.sadaqayejariyah.app.core.localization.Lang
import com.sadaqayejariyah.app.core.localization.LocalAppStrings
import com.sadaqayejariyah.app.ui.components.MosqueSkylineBackground
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OnboardingScreen(
    onFinish: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    val strings = LocalAppStrings.current
    val uiState by viewModel.uiState.collectAsState()
    val pagerState = rememberPagerState(pageCount = { 5 })
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        )
    }
    val locationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasLocationPermission = granted
        if (granted) viewModel.detectLocation()
    }

    // The manifest declares POST_NOTIFICATIONS but nothing requested it at runtime, so prayer /
    // competition / blog notifications silently never fired on a fresh Android 13+ install.
    // Ask for it once the user reaches the adhan step, since that's where notifications become
    // directly relevant — mirrors the location permission flow above.
    var hasNotificationPermission by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        )
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasNotificationPermission = granted
    }
    LaunchedEffect(pagerState.currentPage) {
        if (pagerState.currentPage == 3 &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !hasNotificationPermission
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    repeat(5) { i ->
                        Box(
                            modifier = Modifier
                                .padding(4.dp)
                                .clip(CircleShape)
                                .background(
                                    if (pagerState.currentPage == i) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                )
                                .width(if (pagerState.currentPage == i) 22.dp else 8.dp)
                                .height(8.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (pagerState.currentPage > 0) {
                        TextButton(onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } }) {
                            Text(strings.common.back)
                        }
                    } else {
                        TextButton(onClick = { viewModel.skipOnboarding(); onFinish() }) {
                            Text(strings.onboarding.skipSetup, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    if (pagerState.currentPage < 4) {
                        Button(
                            onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } },
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 32.dp, vertical = 14.dp)
                        ) { Text(strings.common.next) }
                    } else {
                        Button(
                            onClick = { viewModel.completeOnboarding(); onFinish() },
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 32.dp, vertical = 14.dp)
                        ) { Text(strings.onboarding.getStarted) }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                userScrollEnabled = false,
            ) { page ->
                when (page) {
                    0 -> LanguageStep(uiState.language, viewModel::setLanguage)
                    1 -> LocationStep(
                        uiState = uiState,
                        onQueryChange = viewModel::onCitySearchQueryChange,
                        onSelectCity = viewModel::selectCity,
                        onDetect = {
                            if (hasLocationPermission) viewModel.detectLocation()
                            else locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                        }
                    )
                    2 -> MadhabStep(uiState.madhab, viewModel::setMadhab)
                    3 -> AdhanToneStep(uiState.adhanTone, viewModel::setAdhanTone)
                    4 -> DoneStep()
                }
            }
            if (pagerState.currentPage in 1..3) {
                TextButton(
                    onClick = { viewModel.skipOnboarding(); onFinish() },
                    modifier = Modifier.align(Alignment.TopEnd).padding(20.dp),
                ) { Text(strings.onboarding.skipSetup, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}

@Composable
private fun StepScaffold(
    title: String,
    description: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        MosqueSkylineBackground(modifier = Modifier.fillMaxWidth().height(180.dp).align(Alignment.TopCenter))
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp)
                .padding(top = 100.dp),
        ) {
            Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(8.dp))
            Text(description, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(32.dp))
            content()
        }
    }
}

@Composable
private fun LanguageStep(selected: Lang, onSelect: (Lang) -> Unit) {
    val strings = LocalAppStrings.current
    StepScaffold(strings.onboarding.stepLanguageTitle, strings.onboarding.stepLanguageDesc) {
        SelectionCard("English", selected == Lang.EN, Icons.Filled.Language) { onSelect(Lang.EN) }
        Spacer(Modifier.height(12.dp))
        SelectionCard("বাংলা", selected == Lang.BN, Icons.Filled.Language) { onSelect(Lang.BN) }
    }
}

@Composable
private fun LocationStep(
    uiState: OnboardingUiState,
    onQueryChange: (String) -> Unit,
    onSelectCity: (com.sadaqayejariyah.app.core.util.GeoResult) -> Unit,
    onDetect: () -> Unit,
) {
    val strings = LocalAppStrings.current
    StepScaffold(strings.onboarding.stepLocationTitle, strings.onboarding.stepLocationDesc) {
        OutlinedTextField(
            value = uiState.citySearchQuery,
            onValueChange = onQueryChange,
            placeholder = { Text(strings.onboarding.stepLocationSearchHint) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            singleLine = true,
        )
        if (uiState.citySearchResults.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Card(shape = RoundedCornerShape(16.dp)) {
                LazyColumn(modifier = Modifier.heightIn(max = 200.dp)) {
                    items(uiState.citySearchResults) { result ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectCity(result) }
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Text(result.cityName)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        OutlinedButton(
            onClick = onDetect,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(50),
        ) {
            if (uiState.isDetectingLocation) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(strings.onboarding.stepLocationDetecting)
            } else {
                Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.onboarding.stepLocationAutoDetect)
            }
        }
        if (uiState.cityName.isNotBlank()) {
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(uiState.cityName, fontWeight = FontWeight.Medium)
            }
        }
        if (uiState.locationDetectFailed) {
            Spacer(Modifier.height(12.dp))
            Text(
                strings.onboarding.stepLocationDetectFailed,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun MadhabStep(selected: String, onSelect: (String) -> Unit) {
    val strings = LocalAppStrings.current
    StepScaffold(strings.onboarding.stepMadhabTitle, strings.onboarding.stepMadhabDesc) {
        SelectionCard(strings.onboarding.madhabHanafi, selected == "hanafi", Icons.Filled.AccountBalance) { onSelect("hanafi") }
        Spacer(Modifier.height(12.dp))
        SelectionCard(strings.onboarding.madhabShafi, selected == "shafi", Icons.Filled.AccountBalance) { onSelect("shafi") }
    }
}

@Composable
private fun AdhanToneStep(selected: String, onSelect: (String) -> Unit) {
    val strings = LocalAppStrings.current
    val options = listOf("default" to "Default Adhan", "makkah" to "Makkah Adhan", "madina" to "Madina Adhan", "silent" to "Silent (vibrate only)")
    StepScaffold(strings.onboarding.stepAdhanTitle, strings.onboarding.stepAdhanDesc) {
        options.forEach { (key, label) ->
            SelectionCard(label, selected == key, Icons.Filled.NotificationsActive) { onSelect(key) }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun DoneStep() {
    val strings = LocalAppStrings.current
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
            Box(
                modifier = Modifier.size(120.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(24.dp))
            Text(strings.onboarding.stepDoneTitle, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(strings.onboarding.stepDoneDesc, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun SelectionCard(text: String, isSelected: Boolean, icon: ImageVector, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
        ),
        border = if (isSelected) null else androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(16.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium,
                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (isSelected) Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}
