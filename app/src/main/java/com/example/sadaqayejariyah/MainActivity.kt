package com.example.sadaqayejariyah

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.sadaqayejariyah.data.repository.PreferencesRepository
import com.example.sadaqayejariyah.data.repository.SeedDataRepository
import com.example.sadaqayejariyah.notification.NotificationHelper
import com.example.sadaqayejariyah.notification.PrayerAlarmScheduler
import com.example.sadaqayejariyah.theme.SadaqayeJariyahTheme
import com.example.sadaqayejariyah.ui.update.ForceUpdateGate
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var preferencesRepository: PreferencesRepository

    @Inject
    lateinit var seedDataRepository: SeedDataRepository

    @Inject
    lateinit var prayerAlarmScheduler: PrayerAlarmScheduler

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NotificationHelper.ensureChannels(this)
        setContent {
            LaunchedEffect(Unit) {
                seedDataRepository.seedIfNeeded()
                prayerAlarmScheduler.scheduleNext(this@MainActivity)
            }
            var minSplashElapsed by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                delay(1200)
                minSplashElapsed = true
            }
            val isOnboardingCompleted by preferencesRepository.isOnboardingCompleted.collectAsState(initial = null)
            val lang by preferencesRepository.language.collectAsState(initial = com.example.sadaqayejariyah.core.localization.Lang.EN)
            val themeMode by preferencesRepository.themeMode.collectAsState(initial = com.example.sadaqayejariyah.data.repository.ThemeMode.AUTO)

            SadaqayeJariyahTheme(lang = lang, themeMode = themeMode) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    if (isOnboardingCompleted == null || !minSplashElapsed) {
                        SplashScreen()
                    } else {
                        val startDest = if (isOnboardingCompleted == true) "main" else "onboarding"
                        ForceUpdateGate {
                            MainNavigation(startDestination = startDest)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SplashScreen() {
    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(R.drawable.splash_screen),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
    }
}
