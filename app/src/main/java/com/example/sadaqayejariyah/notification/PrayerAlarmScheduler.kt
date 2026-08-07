package com.example.sadaqayejariyah.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.batoulapps.adhan.Prayer
import com.example.sadaqayejariyah.data.repository.PreferencesRepository
import com.example.sadaqayejariyah.data.repository.PrayerTimesRepository
import com.example.sadaqayejariyah.data.repository.calculationMethodFrom
import com.example.sadaqayejariyah.data.repository.madhabFrom
import kotlinx.coroutines.flow.first
import java.util.Date
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PrayerAlarmScheduler @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val prayerTimesRepository: PrayerTimesRepository,
) {
    /** Schedules a one-shot alarm for the very next prayer. The receiver re-calls this to chain forward. */
    suspend fun scheduleNext(context: Context) {
        val enabled = preferencesRepository.prayerNotificationsEnabled.first()
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        cancel(context, alarmManager)
        if (!enabled) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) return

        val location = preferencesRepository.location.first()
        val madhab = madhabFrom(preferencesRepository.madhab.first())
        val calcMethod = calculationMethodFrom(preferencesRepository.calculationMethod.first())
        val now = Date()

        var times = prayerTimesRepository.getPrayerTimes(location.latitude, location.longitude, now, madhab, calcMethod)
        var next = prayerTimesRepository.nextPrayer(times, now)
        var nextTime = prayerTimesRepository.timeFor(times, next)

        if (next == Prayer.NONE || nextTime == null) {
            val tomorrow = Date(now.time + 24L * 60 * 60 * 1000)
            times = prayerTimesRepository.getPrayerTimes(location.latitude, location.longitude, tomorrow, madhab, calcMethod)
            next = Prayer.FAJR
            nextTime = times.fajr
        }

        val intent = Intent(context, PrayerAlarmReceiver::class.java).apply {
            putExtra(PrayerAlarmReceiver.EXTRA_PRAYER, next.name)
        }
        val pendingIntent = PendingIntent.getBroadcast(context, REQUEST_CODE, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        runCatching {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextTime.time, pendingIntent)
        }
    }

    private fun cancel(context: Context, alarmManager: AlarmManager) {
        val intent = Intent(context, PrayerAlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(context, REQUEST_CODE, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        alarmManager.cancel(pendingIntent)
    }

    companion object {
        private const val REQUEST_CODE = 9001
    }
}
