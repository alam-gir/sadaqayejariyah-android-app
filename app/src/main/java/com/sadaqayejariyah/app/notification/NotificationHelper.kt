package com.sadaqayejariyah.app.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

object NotificationHelper {
    const val CHANNEL_PRAYER = "prayer_times"
    const val CHANNEL_COMPETITION = "competitions"
    const val CHANNEL_BLOG = "blog_updates"
    const val CHANNEL_GENERAL = "general"

    /**
     * Server push `type: "alert"` (admin popup broadcasts going out as system notifications, per
     * BACKEND_API_SPEC.md's notification trigger table) gets its own channel so a user can mute
     * broadcast alerts without muting competition/blog updates. `correction`/`adjustment`/
     * `announcement` server push types are all competition-scoped (their `entityId` is a
     * competition id) so they reuse [CHANNEL_COMPETITION] rather than getting their own channels
     * — a judgment call, see final report.
     */
    const val CHANNEL_ALERTS = "alerts_broadcast"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_PRAYER, "Prayer Times", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Adhan reminders for each prayer time"
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_COMPETITION, "Competitions", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Updates about competitions you've joined"
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_BLOG, "Blog Updates", NotificationManager.IMPORTANCE_LOW).apply {
                description = "New articles published"
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_GENERAL, "General", NotificationManager.IMPORTANCE_DEFAULT)
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ALERTS, "Announcements & Alerts", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Important broadcasts from the admin team"
            }
        )
    }
}
