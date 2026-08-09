package com.sadaqayejariyah.app.notification

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.sadaqayejariyah.app.MainActivity
import com.sadaqayejariyah.app.R
import com.sadaqayejariyah.app.core.localization.Lang
import com.sadaqayejariyah.app.data.local.entity.NotificationEntity
import com.sadaqayejariyah.app.data.repository.AuthRepository
import com.sadaqayejariyah.app.data.repository.DeviceTokenRepository
import com.sadaqayejariyah.app.data.repository.NotificationCenterRepository
import com.sadaqayejariyah.app.data.repository.PreferencesRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The backend sends push as a data-only FCM message (deliberately no `notification` block — see
 * BACKEND_API_SPEC.md's "Firebase / push delivery" section), so this service is what builds and
 * posts the system notification in EVERY app state (foreground/background/killed) — FCM does
 * NOT do this automatically the way it would for a payload with a `notification` block.
 */
@AndroidEntryPoint
class AppFirebaseMessagingService : FirebaseMessagingService() {

    @Inject lateinit var preferencesRepository: PreferencesRepository
    @Inject lateinit var notificationCenterRepository: NotificationCenterRepository
    @Inject lateinit var deepLinks: NotificationDeepLinks
    @Inject lateinit var deviceTokenRepository: DeviceTokenRepository
    @Inject lateinit var authRepository: AuthRepository

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        serviceScope.launch { deviceTokenRepository.registerToken(token) }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        val type = data["type"] ?: "general"
        val titleEn = data["titleEn"].orEmpty()
        val titleBn = data["titleBn"].orEmpty()
        val bodyEn = data["bodyEn"].orEmpty()
        val bodyBn = data["bodyBn"].orEmpty()
        val entityId = data["entityId"]
        val notificationId = data["notificationId"]

        if (titleEn.isBlank() && titleBn.isBlank() && bodyEn.isBlank() && bodyBn.isBlank()) return // malformed/unexpected payload — nothing to show

        serviceScope.launch {
            val lang = preferencesRepository.language.first()
            val title = (if (lang == Lang.BN) titleBn else titleEn).ifBlank { if (lang == Lang.BN) titleEn else titleBn }
            val body = (if (lang == Lang.BN) bodyBn else bodyEn).ifBlank { if (lang == Lang.BN) bodyEn else bodyBn }
            val route = deepLinks.resolve(type, entityId)

            // Reflect it in the Notification Center immediately, before the next full refresh().
            // See NotificationCenterRepository's class doc for why userId is always the current
            // local user's id (never null) rather than trying to infer broadcast-vs-targeted.
            val userId = authRepository.currentUser.first()?.id
            notificationCenterRepository.upsertFromPush(
                NotificationEntity(
                    serverId = notificationId,
                    userId = userId,
                    titleEn = titleEn.ifBlank { titleBn },
                    titleBn = titleBn.ifBlank { titleEn },
                    bodyEn = bodyEn.ifBlank { bodyBn },
                    bodyBn = bodyBn.ifBlank { bodyEn },
                    type = type,
                    deepLink = route,
                    isRead = false,
                )
            )

            postSystemNotification(type, title, body, entityId, notificationId)
        }
    }

    @SuppressLint("MissingPermission")
    private fun postSystemNotification(type: String, title: String, body: String, entityId: String?, notificationId: String?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return // Not granted — nothing we can post; the app's own local notifications (prayer, etc.) are in the same boat until the user grants it.
        }

        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_NOTIF_TYPE, type)
            putExtra(MainActivity.EXTRA_NOTIF_ENTITY_ID, entityId)
            putExtra(MainActivity.EXTRA_NOTIF_ID, notificationId)
        }
        // Distinct requestCode per push (not the shared 0 PrayerAlarmReceiver uses) so
        // FLAG_UPDATE_CURRENT doesn't clobber one notification's tap extras with another's.
        val requestCode = (notificationId ?: "$type|$entityId|$title").hashCode()
        val pendingIntent = PendingIntent.getActivity(
            this, requestCode, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, channelFor(type))
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        NotificationManagerCompat.from(this).notify(requestCode, notification)
    }

    /** See NotificationHelper.CHANNEL_ALERTS's kdoc for the mapping rationale. */
    private fun channelFor(type: String): String = when (type) {
        "competition", "correction", "adjustment", "announcement" -> NotificationHelper.CHANNEL_COMPETITION
        "blog" -> NotificationHelper.CHANNEL_BLOG
        "alert" -> NotificationHelper.CHANNEL_ALERTS
        else -> NotificationHelper.CHANNEL_GENERAL
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}
