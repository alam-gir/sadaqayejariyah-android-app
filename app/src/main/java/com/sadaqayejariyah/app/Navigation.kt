package com.sadaqayejariyah.app

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.sadaqayejariyah.app.ui.admin.alerts.AlertAdminListScreen
import com.sadaqayejariyah.app.ui.admin.alerts.AlertEditorScreen
import com.sadaqayejariyah.app.ui.admin.analytics.AdminAnalyticsScreen
import com.sadaqayejariyah.app.ui.admin.appconfig.AppConfigAdminScreen
import com.sadaqayejariyah.app.ui.admin.blog.BlogAdminListScreen
import com.sadaqayejariyah.app.ui.admin.blog.BlogEditorScreen
import com.sadaqayejariyah.app.ui.admin.competition.CompetitionAdminListScreen
import com.sadaqayejariyah.app.ui.admin.competition.CompetitionEditorScreen
import com.sadaqayejariyah.app.ui.admin.competition.CompetitionManageScreen
import com.sadaqayejariyah.app.ui.admin.dashboard.AdminDashboardScreen
import com.sadaqayejariyah.app.ui.admin.donation.DonationAdminScreen
import com.sadaqayejariyah.app.ui.admin.users.UserAdminListScreen
import com.sadaqayejariyah.app.ui.admin.users.UserDetailScreen
import com.sadaqayejariyah.app.ui.auth.LoginScreen
import com.sadaqayejariyah.app.ui.blog.BlogDetailScreen
import com.sadaqayejariyah.app.ui.blog.BlogListScreen
import com.sadaqayejariyah.app.ui.components.AppBottomNavBar
import com.sadaqayejariyah.app.ui.components.MainTab
import com.sadaqayejariyah.app.ui.competition.CompetitionDetailScreen
import com.sadaqayejariyah.app.ui.competition.CompetitionLeaderboardScreen
import com.sadaqayejariyah.app.ui.competition.CompetitionListScreen
import com.sadaqayejariyah.app.ui.donation.DonationScreen
import com.sadaqayejariyah.app.ui.home.HomeScreen
import com.sadaqayejariyah.app.ui.notifications.NotificationCenterScreen
import com.sadaqayejariyah.app.ui.onboarding.OnboardingScreen
import com.sadaqayejariyah.app.ui.onboarding.OnboardingViewModel
import com.sadaqayejariyah.app.ui.prayer.PrayerTimesScreen
import com.sadaqayejariyah.app.ui.profile.ProfileScreen
import com.sadaqayejariyah.app.ui.qibla.QiblaCompassScreen
import com.sadaqayejariyah.app.ui.settings.SettingsScreen
import com.sadaqayejariyah.app.ui.tasbih.TasbihCounterScreen
import com.sadaqayejariyah.app.ui.tasbih.TasbihInsightsScreen
import com.sadaqayejariyah.app.ui.tasbih.TasbihListScreen

private object Routes {
    const val ONBOARDING = "onboarding"
    const val LOGIN = "login"
    const val HOME = "home"
    const val TASBIH_LIST = "tasbih_list"
    const val TASBIH_COUNTER = "tasbih_counter/{zikrId}"
    const val TASBIH_INSIGHTS = "tasbih_insights"
    const val COMPETITION_LIST = "competition_list"
    const val COMPETITION_DETAIL = "competition_detail/{competitionId}"
    const val COMPETITION_LEADERBOARD = "competition_leaderboard/{competitionId}"
    const val BLOG_LIST = "blog_list"
    const val BLOG_DETAIL = "blog_detail/{blogId}"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
    const val PRAYER_TIMES = "prayer_times"
    const val QIBLA = "qibla"
    const val DONATION = "donation"
    const val NOTIFICATIONS = "notifications"
    const val ADMIN_DASHBOARD = "admin_dashboard"
    const val ADMIN_COMPETITIONS = "admin_competitions"
    const val ADMIN_COMPETITION_EDITOR = "admin_competition_editor/{competitionId}"
    const val ADMIN_COMPETITION_MANAGE = "admin_competition_manage/{competitionId}"
    const val ADMIN_BLOGS = "admin_blogs"
    const val ADMIN_BLOG_EDITOR = "admin_blog_editor/{blogId}"
    const val ADMIN_DONATIONS = "admin_donations"
    const val ADMIN_USERS = "admin_users"
    const val ADMIN_USER_DETAIL = "admin_user_detail/{userId}"
    const val ADMIN_ANALYTICS = "admin_analytics"
    const val ADMIN_APPCONFIG = "admin_appconfig"
    const val ADMIN_ALERTS = "admin_alerts"
    const val ADMIN_ALERT_EDITOR = "admin_alert_editor/{alertId}?templateId={templateId}"
}

/** Only these are true full-screen flows with no bottom bar — every other screen keeps it,
 * so Home (and every other tab) is always one tap away no matter how deep you've navigated. */
private val routesWithoutBottomBar = setOf(Routes.ONBOARDING, Routes.LOGIN)

private fun mainTabFor(route: String?): MainTab = when (route) {
    Routes.TASBIH_LIST, Routes.TASBIH_COUNTER, Routes.TASBIH_INSIGHTS -> MainTab.TASBIH
    Routes.COMPETITION_LIST, Routes.COMPETITION_DETAIL, Routes.COMPETITION_LEADERBOARD -> MainTab.COMPETITION
    Routes.BLOG_LIST, Routes.BLOG_DETAIL -> MainTab.BLOGS
    Routes.PROFILE, Routes.SETTINGS,
    Routes.ADMIN_DASHBOARD, Routes.ADMIN_COMPETITIONS, Routes.ADMIN_COMPETITION_EDITOR, Routes.ADMIN_COMPETITION_MANAGE,
    Routes.ADMIN_BLOGS, Routes.ADMIN_BLOG_EDITOR, Routes.ADMIN_DONATIONS, Routes.ADMIN_USERS, Routes.ADMIN_USER_DETAIL,
    Routes.ADMIN_ANALYTICS, Routes.ADMIN_APPCONFIG, Routes.ADMIN_ALERTS, Routes.ADMIN_ALERT_EDITOR -> MainTab.PROFILE
    else -> MainTab.HOME
}

@Composable
fun MainNavigation(
    startDestination: String = "onboarding",
    /** A resolved route string from a tapped push notification (see MainActivity/NotificationDeepLinks), or null. Consumed once via [onDeepLinkConsumed] so it doesn't re-fire on recomposition/config change. */
    pendingDeepLinkRoute: String? = null,
    onDeepLinkConsumed: () -> Unit = {},
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val realStart = if (startDestination == "main") Routes.HOME else startDestination

    LaunchedEffect(pendingDeepLinkRoute) {
        if (pendingDeepLinkRoute != null) {
            navController.navigate(pendingDeepLinkRoute) { launchSingleTop = true }
            onDeepLinkConsumed()
        }
    }

    Scaffold(
        modifier = Modifier.safeDrawingPadding(),
        bottomBar = {
            if (currentRoute != null && currentRoute !in routesWithoutBottomBar) {
                AppBottomNavBar(current = mainTabFor(currentRoute)) { tab ->
                    if (tab == MainTab.HOME) {
                        // Home is also the popUpTo anchor other tabs pop back to, so re-tapping it
                        // with that same pattern is a same-destination no-op and leaves whatever
                        // screen (Qibla, a competition, a blog, ...) on top untouched. Clearing the
                        // whole graph guarantees this always lands on a clean Home screen.
                        navController.navigate(Routes.HOME) {
                            popUpTo(navController.graph.id) { inclusive = true }
                            launchSingleTop = true
                        }
                    } else {
                        val route = when (tab) {
                            MainTab.TASBIH -> Routes.TASBIH_LIST
                            MainTab.COMPETITION -> Routes.COMPETITION_LIST
                            MainTab.BLOGS -> Routes.BLOG_LIST
                            MainTab.PROFILE -> Routes.PROFILE
                            MainTab.HOME -> Routes.HOME
                        }
                        navController.navigate(route) {
                            popUpTo(Routes.HOME) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = realStart,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Routes.ONBOARDING) {
                val viewModel: OnboardingViewModel = hiltViewModel()
                OnboardingScreen(
                    onFinish = {
                        navController.navigate(Routes.HOME) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
                    },
                    viewModel = viewModel,
                )
            }
            composable(Routes.LOGIN) {
                LoginScreen(
                    onLoginSuccess = { navController.popBackStack() },
                    onGuestLogin = { navController.popBackStack() },
                )
            }
            composable(Routes.HOME) {
                HomeScreen(
                    onNotificationsClick = { navController.navigate(Routes.NOTIFICATIONS) },
                    onTasbihClick = { navController.navigate(Routes.TASBIH_LIST) },
                    onQiblaClick = { navController.navigate(Routes.QIBLA) },
                    onPrayerTimesClick = { navController.navigate(Routes.PRAYER_TIMES) },
                    onBlogsClick = { navController.navigate(Routes.BLOG_LIST) },
                    onBlogClick = { id -> navController.navigate("blog_detail/$id") },
                    onCompetitionsClick = { navController.navigate(Routes.COMPETITION_LIST) },
                    onCompetitionClick = { id -> navController.navigate("competition_detail/$id") },
                    onDonateClick = { navController.navigate(Routes.DONATION) },
                )
            }
            composable(Routes.TASBIH_LIST) {
                TasbihListScreen(
                    onOpenZikr = { id -> navController.navigate("tasbih_counter/$id") },
                    onOpenInsights = { navController.navigate(Routes.TASBIH_INSIGHTS) },
                )
            }
            composable(
                Routes.TASBIH_COUNTER,
                arguments = listOf(navArgument("zikrId") { type = NavType.LongType })
            ) {
                TasbihCounterScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.TASBIH_INSIGHTS) {
                TasbihInsightsScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.COMPETITION_LIST) {
                CompetitionListScreen(onOpenCompetition = { id -> navController.navigate("competition_detail/$id") })
            }
            composable(
                Routes.COMPETITION_DETAIL,
                arguments = listOf(navArgument("competitionId") { type = NavType.LongType })
            ) {
                CompetitionDetailScreen(
                    onBack = { navController.popBackStack() },
                    onLogin = { navController.navigate(Routes.LOGIN) },
                )
            }
            composable(
                Routes.COMPETITION_LEADERBOARD,
                arguments = listOf(navArgument("competitionId") { type = NavType.LongType })
            ) {
                CompetitionLeaderboardScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.BLOG_LIST) {
                BlogListScreen(onOpenBlog = { id -> navController.navigate("blog_detail/$id") })
            }
            composable(
                Routes.BLOG_DETAIL,
                arguments = listOf(navArgument("blogId") { type = NavType.LongType })
            ) {
                BlogDetailScreen(
                    onBack = { navController.popBackStack() },
                    onOpenBlog = { id -> navController.navigate("blog_detail/$id") },
                )
            }
            composable(Routes.PROFILE) {
                ProfileScreen(
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                    onOpenAdmin = { navController.navigate(Routes.ADMIN_DASHBOARD) },
                    onLogin = { navController.navigate(Routes.LOGIN) },
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.PRAYER_TIMES) {
                PrayerTimesScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.QIBLA) {
                QiblaCompassScreen()
            }
            composable(Routes.DONATION) {
                DonationScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.NOTIFICATIONS) {
                NotificationCenterScreen(
                    onBack = { navController.popBackStack() },
                    onOpenDeepLink = { route -> navController.navigate(route) },
                )
            }

            // --- Admin ---
            composable(Routes.ADMIN_DASHBOARD) {
                AdminDashboardScreen(
                    onBack = { navController.popBackStack() },
                    onOpenCompetitions = { navController.navigate(Routes.ADMIN_COMPETITIONS) },
                    onOpenBlogs = { navController.navigate(Routes.ADMIN_BLOGS) },
                    onOpenDonations = { navController.navigate(Routes.ADMIN_DONATIONS) },
                    onOpenUsers = { navController.navigate(Routes.ADMIN_USERS) },
                    onOpenAnalytics = { navController.navigate(Routes.ADMIN_ANALYTICS) },
                    onOpenAppConfig = { navController.navigate(Routes.ADMIN_APPCONFIG) },
                    onOpenAlerts = { navController.navigate(Routes.ADMIN_ALERTS) },
                )
            }
            composable(Routes.ADMIN_COMPETITIONS) {
                CompetitionAdminListScreen(
                    onBack = { navController.popBackStack() },
                    onCreateNew = { navController.navigate("admin_competition_editor/0") },
                    onManage = { id -> navController.navigate("admin_competition_manage/$id") },
                )
            }
            composable(
                Routes.ADMIN_COMPETITION_EDITOR,
                arguments = listOf(navArgument("competitionId") { type = NavType.LongType })
            ) {
                CompetitionEditorScreen(onBack = { navController.popBackStack() })
            }
            composable(
                Routes.ADMIN_COMPETITION_MANAGE,
                arguments = listOf(navArgument("competitionId") { type = NavType.LongType })
            ) { backStackEntry ->
                val competitionId = backStackEntry.arguments?.getLong("competitionId") ?: 0L
                CompetitionManageScreen(
                    onBack = { navController.popBackStack() },
                    onEditBasics = { navController.navigate("admin_competition_editor/$competitionId") },
                )
            }
            composable(Routes.ADMIN_BLOGS) {
                BlogAdminListScreen(
                    onBack = { navController.popBackStack() },
                    onCreateNew = { navController.navigate("admin_blog_editor/0") },
                    onEdit = { id -> navController.navigate("admin_blog_editor/$id") },
                )
            }
            composable(
                Routes.ADMIN_BLOG_EDITOR,
                arguments = listOf(navArgument("blogId") { type = NavType.LongType })
            ) {
                BlogEditorScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.ADMIN_DONATIONS) {
                DonationAdminScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.ADMIN_USERS) {
                UserAdminListScreen(
                    onBack = { navController.popBackStack() },
                    onOpenUser = { id -> navController.navigate("admin_user_detail/$id") },
                )
            }
            composable(
                Routes.ADMIN_USER_DETAIL,
                arguments = listOf(navArgument("userId") { type = NavType.LongType })
            ) {
                UserDetailScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.ADMIN_ANALYTICS) {
                AdminAnalyticsScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.ADMIN_APPCONFIG) {
                AppConfigAdminScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.ADMIN_ALERTS) {
                AlertAdminListScreen(
                    onBack = { navController.popBackStack() },
                    onCreateNew = { navController.navigate("admin_alert_editor/0") },
                    onEdit = { id -> navController.navigate("admin_alert_editor/$id") },
                    onUseAsTemplate = { id -> navController.navigate("admin_alert_editor/0?templateId=$id") },
                )
            }
            composable(
                Routes.ADMIN_ALERT_EDITOR,
                arguments = listOf(
                    navArgument("alertId") { type = NavType.LongType },
                    navArgument("templateId") { type = NavType.LongType; defaultValue = 0L },
                )
            ) {
                AlertEditorScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}
