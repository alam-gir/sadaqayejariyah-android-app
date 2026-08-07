package com.example.sadaqayejariyah.ui.prayer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.batoulapps.adhan.Prayer
import com.batoulapps.adhan.PrayerTimes
import com.example.sadaqayejariyah.data.repository.PreferencesRepository
import com.example.sadaqayejariyah.data.repository.PrayerTimesRepository
import com.example.sadaqayejariyah.data.repository.calculationMethodFrom
import com.example.sadaqayejariyah.data.repository.madhabFrom
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.delay
import java.util.Date
import javax.inject.Inject

data class PrayerUiState(
    val cityName: String = "",
    val times: PrayerTimes? = null,
    val currentPrayer: Prayer = Prayer.NONE,
    val currentPrayerTime: Date? = null,
    val nextPrayer: Prayer = Prayer.NONE,
    val nextPrayerTime: Date? = null,
    val remainingMillis: Long = 0,
    val now: Date = Date(),
)

@HiltViewModel
class PrayerViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val prayerTimesRepository: PrayerTimesRepository,
) : ViewModel() {

    private val ticker = flow {
        while (true) {
            emit(Date())
            delay(1000)
        }
    }

    val uiState = combine(
        preferencesRepository.location,
        preferencesRepository.madhab,
        preferencesRepository.calculationMethod,
        ticker,
    ) { location, madhabStr, calcStr, now ->
        val times = prayerTimesRepository.getPrayerTimes(
            latitude = location.latitude,
            longitude = location.longitude,
            date = now,
            madhab = madhabFrom(madhabStr),
            calculationMethod = calculationMethodFrom(calcStr),
        )
        val rawCurrent = prayerTimesRepository.currentPrayer(times, now)
        // Before today's Fajr, adhan reports Prayer.NONE — conventionally that window still
        // "belongs" to yesterday's Isha, so resolve it against yesterday's times instead of
        // showing a blank current prayer.
        val (current, currentTime) = if (rawCurrent == Prayer.NONE) {
            val yesterday = Date(now.time - 24L * 60 * 60 * 1000)
            val yesterdayTimes = prayerTimesRepository.getPrayerTimes(location.latitude, location.longitude, yesterday, madhabFrom(madhabStr), calculationMethodFrom(calcStr))
            Prayer.ISHA to yesterdayTimes.isha
        } else {
            rawCurrent to timeForPrayer(times, rawCurrent)
        }
        val next = prayerTimesRepository.nextPrayer(times, now)
        val nextTime = prayerTimesRepository.timeFor(times, next) ?: run {
            // next day's Fajr if we're past Isha
            val tomorrow = Date(now.time + 24L * 60 * 60 * 1000)
            prayerTimesRepository.getPrayerTimes(location.latitude, location.longitude, tomorrow, madhabFrom(madhabStr), calculationMethodFrom(calcStr)).fajr
        }
        PrayerUiState(
            cityName = location.cityName,
            times = times,
            currentPrayer = current,
            currentPrayerTime = currentTime,
            nextPrayer = next,
            nextPrayerTime = nextTime,
            remainingMillis = (nextTime.time - now.time).coerceAtLeast(0),
            now = now,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PrayerUiState())
}

fun prayerLabel(prayer: Prayer, strings: com.example.sadaqayejariyah.core.localization.PrayerStrings): String = when (prayer) {
    Prayer.FAJR -> strings.fajr
    Prayer.SUNRISE -> strings.sunrise
    Prayer.DHUHR -> strings.dhuhr
    Prayer.ASR -> strings.asr
    Prayer.MAGHRIB -> strings.maghrib
    Prayer.ISHA -> strings.isha
    else -> strings.fajr
}

fun formatDuration(millis: Long): String {
    val totalSeconds = millis / 1000
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return "%02d:%02d:%02d".format(h, m, s)
}

/** Compact "3h 15m" style countdown — easier to scan at a glance than HH:MM:SS. */
fun formatDurationShort(millis: Long): String {
    val totalMinutes = (millis / 60000).coerceAtLeast(0)
    val h = totalMinutes / 60
    val m = totalMinutes % 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}

fun timeForPrayer(times: PrayerTimes, prayer: Prayer): Date? = when (prayer) {
    Prayer.FAJR -> times.fajr
    Prayer.SUNRISE -> times.sunrise
    Prayer.DHUHR -> times.dhuhr
    Prayer.ASR -> times.asr
    Prayer.MAGHRIB -> times.maghrib
    Prayer.ISHA -> times.isha
    else -> null
}
