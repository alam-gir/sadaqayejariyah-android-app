package com.example.sadaqayejariyah.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "donation_methods")
data class DonationMethodEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String, // e.g. bKash, Nagad, Bank Transfer
    val accountOrNumber: String,
    val instructionsEn: String = "",
    val instructionsBn: String = "",
    val iconKey: String = "wallet", // wallet | bank | card
    val sortOrder: Int = 0,
    val isActive: Boolean = true,
)

@Entity(tableName = "donation_settings")
data class DonationSettingsEntity(
    @PrimaryKey
    val id: Int = 1,
    val bannerEnabled: Boolean = true,
    val bannerImageUri: String? = null,
    val bannerTitleEn: String = "Support Our Mission",
    val bannerTitleBn: String = "আমাদের সাথে থাকুন",
    val bannerDescEn: String = "Help us keep Dorud O Istegfar free and reach more hearts.",
    val bannerDescBn: String = "আপনার সহযোগিতায় দোরুদ ও ইস্তেগফার এগিয়ে যাবে আরও অনেক দূর।",
)
