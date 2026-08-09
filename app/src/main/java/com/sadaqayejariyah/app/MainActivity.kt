package com.sadaqayejariyah.app

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.sadaqayejariyah.app.data.repository.AuthEvent
import com.sadaqayejariyah.app.data.repository.AuthRepository
import com.sadaqayejariyah.app.data.repository.PreferencesRepository
import com.sadaqayejariyah.app.data.repository.SeedDataRepository
import com.sadaqayejariyah.app.notification.NotificationDeepLinks
import com.sadaqayejariyah.app.notification.NotificationHelper
import com.sadaqayejariyah.app.notification.PrayerAlarmScheduler
import com.sadaqayejariyah.app.theme.SadaqayeJariyahTheme
import com.sadaqayejariyah.app.ui.alerts.AlertPopupHost
import com.sadaqayejariyah.app.ui.update.ForceUpdateGate
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import javax.inject.Inject

/** A tapped system notification's extras (see AppFirebaseMessagingService's PendingIntent), pending resolution into a nav route. */
private data class NotificationTapExtras(val type: String, val entityId: String?, val notificationId: String?)

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var preferencesRepository: PreferencesRepository

    @Inject
    lateinit var seedDataRepository: SeedDataRepository

    @Inject
    lateinit var authRepository: AuthRepository

    @Inject
    lateinit var prayerAlarmScheduler: PrayerAlarmScheduler

    @Inject
    lateinit var notificationDeepLinks: NotificationDeepLinks

    // A Compose State mutated from plain-Kotlin callbacks (onCreate/onNewIntent) — reads inside
    // setContent{} still recompose correctly since Compose observes State reads regardless of
    // where the mutation happens, as long as it's on the main thread (both callbacks are).
    private val pendingNotificationTap = mutableStateOf<NotificationTapExtras?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NotificationHelper.ensureChannels(this)
        handleNotificationIntent(intent)
        setContent {
            val context = LocalContext.current
            LaunchedEffect(Unit) {
                seedDataRepository.seedIfNeeded()
                prayerAlarmScheduler.scheduleNext(this@MainActivity)
                // Best-effort — never blocks the UI; keeps the cached "who am I" fresh
                // (name/avatar/isBlocked) without a network round trip on every screen.
                authRepository.refreshCurrentUserFromServer()
                // Re-registers this device's FCM token (if already logged in) so `last_seen_at`
                // stays fresh without waiting for a fresh login — best-effort, see AuthRepository.
                authRepository.registerDeviceTokenIfLoggedIn()
            }
            LaunchedEffect(Unit) {
                authRepository.authEvents.collect { event ->
                    if (event is AuthEvent.ForcedLogout) {
                        Toast.makeText(context, "Your session ended — please log in again.", Toast.LENGTH_LONG).show()
                    }
                }
            }
            var minSplashElapsed by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                delay(1200)
                minSplashElapsed = true
            }
            val isOnboardingCompleted by preferencesRepository.isOnboardingCompleted.collectAsState(initial = null)
            val lang by preferencesRepository.language.collectAsState(initial = com.sadaqayejariyah.app.core.localization.Lang.EN)
            val themeMode by preferencesRepository.themeMode.collectAsState(initial = com.sadaqayejariyah.app.data.repository.ThemeMode.AUTO)

            // Cold or warm start from a notification tap: resolve (type, entityId) -> a nav
            // route once via the same shared resolver the FCM service uses, then hand it to
            // MainNavigation. Works alongside ForceUpdateGate/AlertPopupHost below unchanged —
            // neither intercepts navigation, they only overlay/gate the content.
            var resolvedDeepLinkRoute by remember { mutableStateOf<String?>(null) }
            val pendingTap = pendingNotificationTap.value
            LaunchedEffect(pendingTap) {
                if (pendingTap != null) {
                    resolvedDeepLinkRoute = notificationDeepLinks.resolve(pendingTap.type, pendingTap.entityId) ?: "home"
                    pendingNotificationTap.value = null
                }
            }

            SadaqayeJariyahTheme(lang = lang, themeMode = themeMode) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    if (isOnboardingCompleted == null || !minSplashElapsed) {
                        SplashScreen()
                    } else {
                        val startDest = if (isOnboardingCompleted == true) "main" else "onboarding"
                        ForceUpdateGate {
                            // Popup alerts are a dismissible overlay, not a blocking gate — nested
                            // inside ForceUpdateGate so a forced update (if any) still takes
                            // visual priority, but otherwise the user can dismiss and keep using
                            // the app underneath.
                            AlertPopupHost {
                                MainNavigation(
                                    startDestination = startDest,
                                    pendingDeepLinkRoute = resolvedDeepLinkRoute,
                                    onDeepLinkConsumed = { resolvedDeepLinkRoute = null },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        val type = intent?.getStringExtra(EXTRA_NOTIF_TYPE) ?: return
        val entityId = intent.getStringExtra(EXTRA_NOTIF_ENTITY_ID)
        val notificationId = intent.getStringExtra(EXTRA_NOTIF_ID)
        pendingNotificationTap.value = NotificationTapExtras(type, entityId, notificationId)
        // Best-effort guard against re-handling the same extras again on a later onNewIntent-less
        // recreation (e.g. a config change) — resolution itself is idempotent either way.
        intent.removeExtra(EXTRA_NOTIF_TYPE)
    }

    companion object {
        const val EXTRA_NOTIF_TYPE = "notif_type"
        const val EXTRA_NOTIF_ENTITY_ID = "notif_entity_id"
        const val EXTRA_NOTIF_ID = "notif_id"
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
