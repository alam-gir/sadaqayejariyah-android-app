package com.example.sadaqayejariyah

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.example.sadaqayejariyah.theme.SadaqayeJariyahTheme

import dagger.hilt.android.AndroidEntryPoint

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import com.example.sadaqayejariyah.data.remote.PostgresManager
import com.example.sadaqayejariyah.data.repository.PreferencesRepository
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    
    @Inject
    lateinit var preferencesRepository: PreferencesRepository

    @Inject
    lateinit var postgresManager: PostgresManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LaunchedEffect(Unit) {
                try {
                    postgresManager.initializeDatabase()
                } catch (e: Exception) {
                    // Ignore or handle
                }
            }
            val isOnboardingCompleted by preferencesRepository.isOnboardingCompleted.collectAsState(initial = null)
            
            if (isOnboardingCompleted == null) {
                // Keep splash screen visible or show empty
                return@setContent
            }
            
            val startDest = if (isOnboardingCompleted == true) "login" else "onboarding"

            SadaqayeJariyahTheme { 
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { 
                    MainNavigation(startDestination = startDest) 
                } 
            }
        }
    }
}
