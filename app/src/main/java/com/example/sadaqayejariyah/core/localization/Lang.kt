package com.example.sadaqayejariyah.core.localization

enum class Lang(val code: String, val label: String, val nativeLabel: String) {
    EN("en", "English", "English"),
    BN("bn", "Bangla", "বাংলা");

    companion object {
        fun fromCode(code: String): Lang = entries.firstOrNull { it.code == code } ?: EN
    }
}
