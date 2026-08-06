package com.example.sadaqayejariyah.core.util

import com.example.sadaqayejariyah.core.localization.Lang
import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.format.TextStyle
import java.util.Locale

fun LocalDate.epochDay(): Long = this.toEpochDay()
fun epochDayToLocalDate(epochDay: Long): LocalDate = LocalDate.ofEpochDay(epochDay)
fun todayEpochDay(): Long = LocalDate.now().toEpochDay()

private val enDigits = "0123456789"
private val bnDigits = "০১২৩৪৫৬৭৮৯"

fun toBanglaDigits(input: String): String =
    input.map { c -> if (c in enDigits) bnDigits[enDigits.indexOf(c)] else c }.joinToString("")

fun localizedNumber(number: Int, lang: Lang): String =
    if (lang == Lang.BN) toBanglaDigits(number.toString()) else number.toString()

fun localizedNumber(number: Long, lang: Lang): String =
    if (lang == Lang.BN) toBanglaDigits(number.toString()) else number.toString()

private val enMonthsBn = arrayOf(
    "জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন",
    "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর"
)

private val enWeekdaysBn = arrayOf(
    "সোমবার", "মঙ্গলবার", "বুধবার", "বৃহস্পতিবার", "শুক্রবার", "শনিবার", "রবিবার"
)

fun formatGregorian(date: LocalDate, lang: Lang): String {
    return if (lang == Lang.BN) {
        val day = toBanglaDigits(date.dayOfMonth.toString())
        val month = enMonthsBn[date.monthValue - 1]
        val year = toBanglaDigits(date.year.toString())
        "$day $month $year"
    } else {
        val month = date.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
        "${date.dayOfMonth} $month ${date.year}"
    }
}

fun formatWeekday(date: LocalDate, lang: Lang): String {
    return if (lang == Lang.BN) enWeekdaysBn[date.dayOfWeek.value - 1]
    else date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
}

private val hijriMonthsEn = arrayOf(
    "Muharram", "Safar", "Rabi' al-awwal", "Rabi' al-thani", "Jumada al-awwal", "Jumada al-thani",
    "Rajab", "Sha'ban", "Ramadan", "Shawwal", "Dhu al-Qi'dah", "Dhu al-Hijjah"
)
private val hijriMonthsBn = arrayOf(
    "মুহাররম", "সফর", "রবিউল আউয়াল", "রবিউস সানি", "জমাদিউল আউয়াল", "জমাদিউস সানি",
    "রজব", "শাবান", "রমজান", "শাওয়াল", "জিলক্বদ", "জিলহজ্জ"
)

/** Hijri date via java.time HijrahDate (Umm al-Qura based); +/- a day or two vs local moon sighting is expected. */
fun formatHijri(date: LocalDate, lang: Lang): String {
    val hijrah = HijrahDate.from(date)
    val day = hijrah.get(java.time.temporal.ChronoField.DAY_OF_MONTH)
    val month = hijrah.get(java.time.temporal.ChronoField.MONTH_OF_YEAR)
    val year = hijrah.get(java.time.temporal.ChronoField.YEAR)
    val monthName = if (lang == Lang.BN) hijriMonthsBn[month - 1] else hijriMonthsEn[month - 1]
    val dayStr = if (lang == Lang.BN) toBanglaDigits(day.toString()) else day.toString()
    val yearStr = if (lang == Lang.BN) toBanglaDigits(year.toString()) else year.toString()
    val suffix = if (lang == Lang.BN) "হিজরি" else "AH"
    return "$dayStr $monthName $yearStr $suffix"
}

private val banglaMonths = arrayOf(
    "বৈশাখ", "জ্যৈষ্ঠ", "আষাঢ়", "শ্রাবণ", "ভাদ্র", "আশ্বিন",
    "কার্তিক", "অগ্রহায়ণ", "পৌষ", "মাঘ", "ফাল্গুন", "চৈত্র"
)

/**
 * Bangla calendar (Bangladesh's 1987 revised civil calendar). Months 1-5 (Boishakh-Bhadro)
 * have 31 days, months 6-11 have 30 days, Choitro has 30 or 31 depending on the following
 * Gregorian leap year — a close approximation of the official calendar used in Bangladesh.
 */
fun toBanglaCalendar(date: LocalDate): Triple<Int, Int, Int> {
    val gYear = date.year
    val gregorianNewYear = LocalDate.of(gYear, 4, 14)
    val banglaYear: Int
    val daysSinceBanglaNewYear: Long
    val effectiveNewYear: LocalDate

    if (date.isBefore(gregorianNewYear)) {
        banglaYear = gYear - 594
        effectiveNewYear = LocalDate.of(gYear - 1, 4, 14)
    } else {
        banglaYear = gYear - 593
        effectiveNewYear = gregorianNewYear
    }
    daysSinceBanglaNewYear = java.time.temporal.ChronoUnit.DAYS.between(effectiveNewYear, date)

    val monthLengths = intArrayOf(31, 31, 31, 31, 31, 30, 30, 30, 30, 30, 30, 29)
    var remaining = daysSinceBanglaNewYear
    var monthIndex = 0
    while (monthIndex < 11 && remaining >= monthLengths[monthIndex]) {
        remaining -= monthLengths[monthIndex]
        monthIndex++
    }
    val banglaDay = remaining.toInt() + 1
    return Triple(banglaYear, monthIndex + 1, banglaDay)
}

fun formatBangla(date: LocalDate, lang: Lang): String {
    val (year, month, day) = toBanglaCalendar(date)
    val monthName = banglaMonths[month - 1]
    return if (lang == Lang.BN) {
        "${toBanglaDigits(day.toString())} $monthName ${toBanglaDigits(year.toString())}"
    } else {
        "$day $monthName $year"
    }
}
