package com.example.sadaqayejariyah.data.repository

import com.batoulapps.adhan.CalculationMethod
import com.batoulapps.adhan.CalculationParameters
import com.batoulapps.adhan.Coordinates
import com.batoulapps.adhan.Madhab
import com.batoulapps.adhan.PrayerTimes
import com.batoulapps.adhan.data.DateComponents
import java.util.Calendar
import java.util.Date
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PrayerTimesRepository @Inject constructor() {

    fun getPrayerTimes(
        latitude: Double,
        longitude: Double,
        date: Date = Date(),
        madhab: Madhab = Madhab.HANAFI
    ): PrayerTimes {
        val coordinates = Coordinates(latitude, longitude)
        val dateComponents = DateComponents.from(date)
        val parameters = CalculationMethod.KARACHI.parameters.apply {
            this.madhab = madhab
        }

        return PrayerTimes(coordinates, dateComponents, parameters)
    }
}
