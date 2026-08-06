package com.example.sadaqayejariyah.core.util

data class Country(val iso: String, val name: String, val dialCode: String, val flag: String)

val CountryList = listOf(
    Country("BD", "Bangladesh", "+880", "🇧🇩"),
    Country("IN", "India", "+91", "🇮🇳"),
    Country("PK", "Pakistan", "+92", "🇵🇰"),
    Country("SA", "Saudi Arabia", "+966", "🇸🇦"),
    Country("AE", "UAE", "+971", "🇦🇪"),
    Country("QA", "Qatar", "+974", "🇶🇦"),
    Country("KW", "Kuwait", "+965", "🇰🇼"),
    Country("MY", "Malaysia", "+60", "🇲🇾"),
    Country("GB", "United Kingdom", "+44", "🇬🇧"),
    Country("US", "United States", "+1", "🇺🇸"),
)

fun defaultCountry() = CountryList.first { it.iso == "BD" }
