package com.example.sadaqayejariyah.notification

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.batoulapps.adhan.Prayer
import com.example.sadaqayejariyah.MainActivity
import com.example.sadaqayejariyah.R
import com.example.sadaqayejariyah.core.localization.stringsFor
import com.example.sadaqayejariyah.data.repository.PreferencesRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import javax.inject.Inject

@AndroidEntryPoint
class PrayerAlarmReceiver : BroadcastReceiver() {

    @Inject lateinit var scheduler: PrayerAlarmScheduler
    @Inject lateinit var preferencesRepository: PreferencesRepository

    override fun onReceive(context: Context, intent: Intent) {
        val prayerName = intent.getStringExtra(EXTRA_PRAYER) ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val lang = preferencesRepository.language.first()
                val strings = stringsFor(lang)
                val prayer = runCatching { Prayer.valueOf(prayerName) }.getOrDefault(Prayer.FAJR)
                val label = when (prayer) {
                    Prayer.FAJR -> strings.prayer.fajr
                    Prayer.DHUHR -> strings.prayer.dhuhr
                    Prayer.ASR -> strings.prayer.asr
                    Prayer.MAGHRIB -> strings.prayer.maghrib
                    Prayer.ISHA -> strings.prayer.isha
                    else -> strings.prayer.fajr
                }
                showNotification(context, label)
                scheduler.scheduleNext(context)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun showNotification(context: Context, prayerLabel: String) {
        val openIntent = Intent(context, MainActivity::class.java)
        val pendingIntent = android.app.PendingIntent.getActivity(
            context, 0, openIntent,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, NotificationHelper.CHANNEL_PRAYER)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(prayerLabel)
            .setContentText("It's time for $prayerLabel")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(prayerLabel.hashCode(), notification)
    }

    companion object {
        const val EXTRA_PRAYER = "extra_prayer"
    }
}
