package com.sadaqayejariyah.app.ui.admin.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sadaqayejariyah.app.core.localization.LocalAppStrings
import com.sadaqayejariyah.app.ui.components.MosqueSkylineBackground

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    onBack: () -> Unit,
    onOpenCompetitions: () -> Unit,
    onOpenBlogs: () -> Unit,
    onOpenDonations: () -> Unit,
    onOpenUsers: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenAppConfig: () -> Unit,
    onOpenAlerts: () -> Unit,
) {
    val strings = LocalAppStrings.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.admin.dashboardTitle, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = strings.common.back) } }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            MosqueSkylineBackground(modifier = Modifier.fillMaxWidth().height(140.dp))
            Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
                Text(strings.admin.dashboardSubtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(90.dp))
                DashboardCard(Icons.Filled.EmojiEvents, strings.admin.competitions, strings.admin.competitionsDesc, onOpenCompetitions)
                Spacer(Modifier.height(14.dp))
                DashboardCard(Icons.Filled.MenuBook, strings.admin.blogs, strings.admin.blogsDesc, onOpenBlogs)
                Spacer(Modifier.height(14.dp))
                DashboardCard(Icons.Filled.VolunteerActivism, strings.admin.donations, strings.admin.donationsDesc, onOpenDonations)
                Spacer(Modifier.height(14.dp))
                DashboardCard(Icons.Filled.Groups, strings.admin.users, strings.admin.usersDesc, onOpenUsers)
                Spacer(Modifier.height(14.dp))
                DashboardCard(Icons.Filled.BarChart, strings.admin.analytics, strings.admin.analyticsDesc, onOpenAnalytics)
                Spacer(Modifier.height(14.dp))
                DashboardCard(Icons.Filled.SystemUpdate, "App Version Control", "Force-update settings for old app versions", onOpenAppConfig)
                Spacer(Modifier.height(14.dp))
                DashboardCard(Icons.Filled.Campaign, strings.admin.alertManagement, strings.admin.alertManagementDesc, onOpenAlerts)
            }
        }
    }
}

@Composable
private fun DashboardCard(icon: ImageVector, title: String, desc: String, onClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick), shape = RoundedCornerShape(18.dp)) {
        Row(modifier = Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
