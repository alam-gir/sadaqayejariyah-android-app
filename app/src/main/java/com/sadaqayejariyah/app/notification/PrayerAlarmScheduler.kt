package com.sadaqayejariyah.app.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.batoulapps.adhan.Prayer
import com.sadaqayejariyah.app.data.repository.PreferencesRepository
import com.sadaqayejariyah.app.data.repository.PrayerTimesRepository
import com.sadaqayejariyah.app.data.repository.calculationMethodFrom
import com.sadaqayejariyah.app.data.repository.madhabFrom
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

        // On Android 12+ the app may not hold SCHEDULE_EXACT_ALARM. Rather than silently
        // skipping prayer reminders altogether, fall back to an inexact alarm so reminders
        // still fire (just without split-second precision). SettingsScreen surfaces this
        // state via canScheduleExactAlarms() so the user can grant exact-alarm permission.
        val canScheduleExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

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
            if (canScheduleExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextTime.time, pendingIntent)
            } else {
                // Inexact fallback: still wakes the device around the target time, just without
                // the exact-alarm guarantee.
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextTime.time, pendingIntent)
            }
        }
    }

    private fun cancel(context: Context, alarmManager: AlarmManager) {
        val intent = Intent(context, PrayerAlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(context, REQUEST_CODE, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        alarmManager.cancel(pendingIntent)
    }

    companion object {
        private const val REQUEST_CODE = 9001

        /** True if exact prayer-time alarms can currently be scheduled on this device/OS version. */
        fun canScheduleExactAlarms(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return true
            return alarmManager.canScheduleExactAlarms()
        }
    }
}
