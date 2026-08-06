package com.example.sadaqayejariyah.ui.main

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.sadaqayejariyah.ui.home.HomeScreen
import com.example.sadaqayejariyah.ui.qibla.QiblaCompassScreen
import com.example.sadaqayejariyah.ui.settings.SettingsScreen
import com.example.sadaqayejariyah.ui.tasbih.TasbihScreen

data class NavItem(val title: String, val icon: ImageVector)

@Composable
fun MainScreen(
    onItemClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableStateOf(0) }
    val tabs = listOf(
        NavItem("Home", Icons.Rounded.Home),
        NavItem("Tasbih", Icons.Rounded.TouchApp),
        NavItem("Qibla", Icons.Rounded.Explore),
        NavItem("Settings", Icons.Rounded.Settings)
    )

    Scaffold(
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                tabs.forEachIndexed { index, item ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(imageVector = item.icon, contentDescription = item.title) },
                        label = { Text(item.title) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    )
                }
            }
        },
        modifier = modifier
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (selectedTab) {
                0 -> HomeScreen()
                1 -> TasbihScreen()
                2 -> QiblaCompassScreen()
                3 -> SettingsScreen(onLogoutClick = { /* Handle logout */ })
            }
        }
    }
}
