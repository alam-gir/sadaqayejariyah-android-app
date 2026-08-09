package com.sadaqayejariyah.app.core.util

data class Country(val iso: String, val name: String, val dialCode: String, val flag: String)

val CountryList = listOf(
    Country("BD", "Bangladesh", "+880", "🇧🇩"),
    Country("IN", "India", "+91", "🇮🇳"),
    Country("PK", "Pakistan", "+92", "🇵🇰"),
    Country("LK", "Sri Lanka", "+94", "🇱🇰"),
    Country("NP", "Nepal", "+977", "🇳🇵"),
    Country("BT", "Bhutan", "+975", "🇧🇹"),
    Country("MM", "Myanmar", "+95", "🇲🇲"),
    Country("AF", "Afghanistan", "+93", "🇦🇫"),
    Country("SA", "Saudi Arabia", "+966", "🇸🇦"),
    Country("AE", "United Arab Emirates", "+971", "🇦🇪"),
    Country("QA", "Qatar", "+974", "🇶🇦"),
    Country("KW", "Kuwait", "+965", "🇰🇼"),
    Country("BH", "Bahrain", "+973", "🇧🇭"),
    Country("OM", "Oman", "+968", "🇴🇲"),
    Country("JO", "Jordan", "+962", "🇯🇴"),
    Country("LB", "Lebanon", "+961", "🇱🇧"),
    Country("IQ", "Iraq", "+964", "🇮🇶"),
    Country("IR", "Iran", "+98", "🇮🇷"),
    Country("YE", "Yemen", "+967", "🇾🇪"),
    Country("SY", "Syria", "+963", "🇸🇾"),
    Country("IL", "Israel", "+972", "🇮🇱"),
    Country("PS", "Palestine", "+970", "🇵🇸"),
    Country("TR", "Turkey", "+90", "🇹🇷"),
    Country("EG", "Egypt", "+20", "🇪🇬"),
    Country("LY", "Libya", "+218", "🇱🇾"),
    Country("TN", "Tunisia", "+216", "🇹🇳"),
    Country("DZ", "Algeria", "+213", "🇩🇿"),
    Country("MA", "Morocco", "+212", "🇲🇦"),
    Country("SD", "Sudan", "+249", "🇸🇩"),
    Country("SO", "Somalia", "+252", "🇸🇴"),
    Country("MY", "Malaysia", "+60", "🇲🇾"),
    Country("SG", "Singapore", "+65", "🇸🇬"),
    Country("ID", "Indonesia", "+62", "🇮🇩"),
    Country("TH", "Thailand", "+66", "🇹🇭"),
    Country("PH", "Philippines", "+63", "🇵🇭"),
    Country("VN", "Vietnam", "+84", "🇻🇳"),
    Country("KH", "Cambodia", "+855", "🇰🇭"),
    Country("LA", "Laos", "+856", "🇱🇦"),
    Country("BN", "Brunei", "+673", "🇧🇳"),
    Country("CN", "China", "+86", "🇨🇳"),
    Country("HK", "Hong Kong", "+852", "🇭🇰"),
    Country("JP", "Japan", "+81", "🇯🇵"),
    Country("KR", "South Korea", "+82", "🇰🇷"),
    Country("TW", "Taiwan", "+886", "🇹🇼"),
    Country("GB", "United Kingdom", "+44", "🇬🇧"),
    Country("IE", "Ireland", "+353", "🇮🇪"),
    Country("US", "United States", "+1", "🇺🇸"),
    Country("CA", "Canada", "+1", "🇨🇦"),
    Country("AU", "Australia", "+61", "🇦🇺"),
    Country("NZ", "New Zealand", "+64", "🇳🇿"),
    Country("DE", "Germany", "+49", "🇩🇪"),
    Country("FR", "France", "+33", "🇫🇷"),
    Country("IT", "Italy", "+39", "🇮🇹"),
    Country("ES", "Spain", "+34", "🇪🇸"),
    Country("PT", "Portugal", "+351", "🇵🇹"),
    Country("NL", "Netherlands", "+31", "🇳🇱"),
    Country("BE", "Belgium", "+32", "🇧🇪"),
    Country("CH", "Switzerland", "+41", "🇨🇭"),
    Country("AT", "Austria", "+43", "🇦🇹"),
    Country("SE", "Sweden", "+46", "🇸🇪"),
    Country("NO", "Norway", "+47", "🇳🇴"),
    Country("DK", "Denmark", "+45", "🇩🇰"),
    Country("FI", "Finland", "+358", "🇫🇮"),
    Country("PL", "Poland", "+48", "🇵🇱"),
    Country("GR", "Greece", "+30", "🇬🇷"),
    Country("RU", "Russia", "+7", "🇷🇺"),
    Country("UA", "Ukraine", "+380", "🇺🇦"),
    Country("ZA", "South Africa", "+27", "🇿🇦"),
    Country("NG", "Nigeria", "+234", "🇳🇬"),
    Country("KE", "Kenya", "+254", "🇰🇪"),
    Country("GH", "Ghana", "+233", "🇬🇭"),
    Country("BR", "Brazil", "+55", "🇧🇷"),
    Country("MX", "Mexico", "+52", "🇲🇽"),
    Country("AR", "Argentina", "+54", "🇦🇷"),
)

fun defaultCountry() = CountryList.first { it.iso == "BD" }

/**
 * Builds an E.164-style phone number from a dial code and a user-typed local number, dropping a
 * single leading trunk "0" if present (e.g. Bangladesh numbers are commonly typed "01712345678"
 * but the backend stores/expects "+8801712345678", not "+88001712345678").
 */
fun normalizedFullPhone(dialCode: String, localNumber: String): String {
    val digits = localNumber.trim()
    return dialCode + (if (digits.startsWith("0")) digits.substring(1) else digits)
}
