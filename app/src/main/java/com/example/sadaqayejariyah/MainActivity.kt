package com.example.sadaqayejariyah

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.example.sadaqayejariyah.data.repository.PreferencesRepository
import com.example.sadaqayejariyah.data.repository.SeedDataRepository
import com.example.sadaqayejariyah.notification.NotificationHelper
import com.example.sadaqayejariyah.notification.PrayerAlarmScheduler
import com.example.sadaqayejariyah.theme.SadaqayeJariyahTheme
import com.example.sadaqayejariyah.ui.update.ForceUpdateGate
import dagger.hilt.android.AndroidEntryPoint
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
            val isOnboardingCompleted by preferencesRepository.isOnboardingCompleted.collectAsState(initial = null)
            val lang by preferencesRepository.language.collectAsState(initial = com.example.sadaqayejariyah.core.localization.Lang.EN)
            val themeMode by preferencesRepository.themeMode.collectAsState(initial = com.example.sadaqayejariyah.data.repository.ThemeMode.AUTO)

            if (isOnboardingCompleted == null) {
                return@setContent
            }

            val startDest = if (isOnboardingCompleted == true) "main" else "onboarding"

            SadaqayeJariyahTheme(lang = lang, themeMode = themeMode) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    ForceUpdateGate {
                        MainNavigation(startDestination = startDest)
                    }
                }
            }
        }
    }
}
