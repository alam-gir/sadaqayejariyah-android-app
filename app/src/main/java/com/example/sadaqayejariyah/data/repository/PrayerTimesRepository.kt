package com.example.sadaqayejariyah.data.repository

import com.batoulapps.adhan.CalculationMethod
import com.batoulapps.adhan.Coordinates
import com.batoulapps.adhan.Madhab
import com.batoulapps.adhan.Prayer
import com.batoulapps.adhan.PrayerTimes
import com.batoulapps.adhan.data.DateComponents
import java.util.Date
import javax.inject.Inject
import javax.inject.Singleton

fun madhabFrom(value: String): Madhab = if (value == "shafi") Madhab.SHAFI else Madhab.HANAFI

fun calculationMethodFrom(value: String): CalculationMethod = when (value) {
    "muslim_world_league" -> CalculationMethod.MUSLIM_WORLD_LEAGUE
    "egyptian" -> CalculationMethod.EGYPTIAN
    "isna" -> CalculationMethod.NORTH_AMERICA
    "umm_al_qura" -> CalculationMethod.UMM_AL_QURA
    "dubai" -> CalculationMethod.DUBAI
    "moonsighting_committee" -> CalculationMethod.MOON_SIGHTING_COMMITTEE
    "singapore" -> CalculationMethod.SINGAPORE
    "karachi" -> CalculationMethod.KARACHI
    else -> CalculationMethod.KARACHI
}

val CalculationMethodOptions = listOf(
    "karachi" to "Karachi (Univ. of Islamic Sciences)",
    "muslim_world_league" to "Muslim World League",
    "isna" to "ISNA (North America)",
    "egyptian" to "Egyptian General Authority",
    "umm_al_qura" to "Umm al-Qura, Makkah",
    "dubai" to "Dubai",
    "moonsighting_committee" to "Moonsighting Committee",
    "singapore" to "Singapore",
)

@Singleton
class PrayerTimesRepository @Inject constructor() {

    fun getPrayerTimes(
        latitude: Double,
        longitude: Double,
        date: Date = Date(),
        madhab: Madhab = Madhab.HANAFI,
        calculationMethod: CalculationMethod = CalculationMethod.KARACHI,
    ): PrayerTimes {
        val coordinates = Coordinates(latitude, longitude)
        val dateComponents = DateComponents.from(date)
        val parameters = calculationMethod.parameters.apply { this.madhab = madhab }
        return PrayerTimes(coordinates, dateComponents, parameters)
    }

    fun currentPrayer(times: PrayerTimes, at: Date = Date()): Prayer = times.currentPrayer(at)
    fun nextPrayer(times: PrayerTimes, at: Date = Date()): Prayer = times.nextPrayer(at)

    fun timeFor(times: PrayerTimes, prayer: Prayer): Date? = when (prayer) {
        Prayer.FAJR -> times.fajr
        Prayer.SUNRISE -> times.sunrise
        Prayer.DHUHR -> times.dhuhr
        Prayer.ASR -> times.asr
        Prayer.MAGHRIB -> times.maghrib
        Prayer.ISHA -> times.isha
        else -> null
    }
}
