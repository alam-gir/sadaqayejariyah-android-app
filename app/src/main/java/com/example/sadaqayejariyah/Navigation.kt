package com.example.sadaqayejariyah

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.sadaqayejariyah.ui.main.MainScreen

import com.example.sadaqayejariyah.ui.onboarding.OnboardingScreen
import com.example.sadaqayejariyah.ui.auth.LoginScreen

@Composable
fun MainNavigation(startDestination: String = "onboarding") {
    val navController = rememberNavController()

    Scaffold(
        modifier = Modifier.safeDrawingPadding()
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable("onboarding") {
                val viewModel: com.example.sadaqayejariyah.ui.onboarding.OnboardingViewModel = androidx.hilt.navigation.compose.hiltViewModel()
                OnboardingScreen(
                    onFinish = {
                        viewModel.completeOnboarding()
                        navController.navigate("login") {
                            popUpTo("onboarding") { inclusive = true }
                        }
                    }
                )
            }
            composable("login") {
                LoginScreen(
                    onLoginSuccess = {
                        navController.navigate("main") {
                            popUpTo("login") { inclusive = true }
                        }
                    },
                    onGuestLogin = {
                        navController.navigate("main") {
                            popUpTo("login") { inclusive = true }
                        }
                    }
                )
            }
            composable("main") {
                MainScreen(
                    onItemClick = { /* Handle item click */ }
                )
            }
        }
    }
}
