package com.example.sadaqayejariyah.ui.onboarding

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OnboardingScreen(
    onFinish: () -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { 5 })
    val scope = rememberCoroutineScope()

    Scaffold(
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (pagerState.currentPage > 0) {
                    TextButton(onClick = { 
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } 
                    }) {
                        Text("Back")
                    }
                } else {
                    Spacer(modifier = Modifier.width(64.dp))
                }

                // Page Indicators
                Row(horizontalArrangement = Arrangement.Center) {
                    repeat(5) { iteration ->
                        val color = if (pagerState.currentPage == iteration) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)
                        Box(
                            modifier = Modifier
                                .padding(4.dp)
                                .clip(CircleShape)
                                .background(color)
                                .size(8.dp)
                        )
                    }
                }

                if (pagerState.currentPage < 4) {
                    Button(onClick = { 
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } 
                    }) {
                        Text("Next")
                    }
                } else {
                    Button(onClick = onFinish) {
                        Text("Done")
                    }
                }
            }
        }
    ) { innerPadding ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) { page ->
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                when (page) {
                    0 -> OnboardingPage("Language", "Select your preferred language (EN/BN)", page)
                    1 -> OnboardingPage("Location", "Set your city for accurate prayer times", page)
                    2 -> OnboardingPage("Madhab", "Choose your Madhab (Hanafi / Shafi)", page)
                    3 -> OnboardingPage("Adhan Tone", "Select your preferred Adhan notification", page)
                    4 -> OnboardingPage("Ready", "You're all set! Click Done to start.", page)
                }
            }
        }
    }
}

@Composable
fun OnboardingPage(title: String, description: String, pageIndex: Int) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 16.dp)
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = 32.dp)
        )

        when (pageIndex) {
            0 -> {
                var selected by remember { mutableStateOf("English") }
                SelectionCard("English", selected == "English") { selected = "English" }
                Spacer(modifier = Modifier.height(12.dp))
                SelectionCard("বাংলা", selected == "বাংলা") { selected = "বাংলা" }
            }
            1 -> {
                OutlinedTextField(
                    value = "",
                    onValueChange = {},
                    placeholder = { Text("Search city (e.g. Dhaka)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = { }, modifier = Modifier.fillMaxWidth()) {
                    Text("Auto Detect Location")
                }
            }
            2 -> {
                var selected by remember { mutableStateOf("Hanafi") }
                SelectionCard("Hanafi", selected == "Hanafi") { selected = "Hanafi" }
                Spacer(modifier = Modifier.height(12.dp))
                SelectionCard("Shafi / Maliki / Hanbali", selected == "Shafi / Maliki / Hanbali") { selected = "Shafi / Maliki / Hanbali" }
            }
            3 -> {
                var selected by remember { mutableStateOf("Default Tone") }
                SelectionCard("Default Tone", selected == "Default Tone") { selected = "Default Tone" }
                Spacer(modifier = Modifier.height(12.dp))
                SelectionCard("Silent Notification", selected == "Silent Notification") { selected = "Silent Notification" }
            }
            4 -> {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Success",
                    modifier = Modifier.size(100.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun SelectionCard(text: String, isSelected: Boolean, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
        ),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(selected = isSelected, onClick = null)
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium,
                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
