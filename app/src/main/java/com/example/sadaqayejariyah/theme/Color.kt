package com.example.sadaqayejariyah.theme

import androidx.compose.ui.graphics.Color

// ---- Brand palette (matches the Dorud O Istegfar design mocks) ----

// Deep Islamic green — primary brand color
val BrandGreen = Color(0xFF0E4B3A)
val BrandGreenDark = Color(0xFF0A3B2E)
val BrandGreenLight = Color(0xFF166B52)

// Warm gold — used for Hijri date, accents, ratings
val BrandGold = Color(0xFFC9962F)
val BrandGoldLight = Color(0xFFE8B84B)

// Amber/orange — streaks, flames, warmth
val BrandAmber = Color(0xFFF0A23A)

// Neutral cream background family
val CreamBackground = Color(0xFFF5F2EA)
val CreamSurface = Color(0xFFFFFFFF)
val CreamSurfaceAlt = Color(0xFFF0EDE3)

// ---- Light Theme Colors ----
val PrimaryLight = BrandGreen
val OnPrimaryLight = Color(0xFFFFFFFF)
val PrimaryContainerLight = Color(0xFFDCEEE4)
val OnPrimaryContainerLight = Color(0xFF07271D)

val SecondaryLight = BrandGold
val OnSecondaryLight = Color(0xFFFFFFFF)
val SecondaryContainerLight = Color(0xFFFCEACB)
val OnSecondaryContainerLight = Color(0xFF3D2C05)

val TertiaryLight = BrandAmber
val OnTertiaryLight = Color(0xFFFFFFFF)
val TertiaryContainerLight = Color(0xFFFDE7CC)
val OnTertiaryContainerLight = Color(0xFF442B04)

val BackgroundLight = CreamBackground
val OnBackgroundLight = Color(0xFF1B1E1A)
val SurfaceLight = CreamSurface
val OnSurfaceLight = Color(0xFF1B1E1A)
val SurfaceVariantLight = CreamSurfaceAlt
val OnSurfaceVariantLight = Color(0xFF5B6259)
val OutlineLight = Color(0xFFDAD5C7)
val ErrorLight = Color(0xFFBA1A1A)
val OnErrorLight = Color(0xFFFFFFFF)
val ErrorContainerLight = Color(0xFFFFDAD6)

// ---- Dark Theme Colors ----
val PrimaryDark = Color(0xFF7FD9B0)
val OnPrimaryDark = Color(0xFF00382A)
val PrimaryContainerDark = Color(0xFF0F4C3A)
val OnPrimaryContainerDark = Color(0xFFB6F2D6)

val SecondaryDark = Color(0xFFE8B84B)
val OnSecondaryDark = Color(0xFF3F2E00)
val SecondaryContainerDark = Color(0xFF5A4300)
val OnSecondaryContainerDark = Color(0xFFFCEACB)

val TertiaryDark = Color(0xFFF6BE73)
val OnTertiaryDark = Color(0xFF442B04)
val TertiaryContainerDark = Color(0xFF5E3E08)
val OnTertiaryContainerDark = Color(0xFFFDE7CC)

val BackgroundDark = Color(0xFF12211B)
val OnBackgroundDark = Color(0xFFE3E5DF)
val SurfaceDark = Color(0xFF192923)
val OnSurfaceDark = Color(0xFFE3E5DF)
val SurfaceVariantDark = Color(0xFF232F29)
val OnSurfaceVariantDark = Color(0xFFA9B2A9)
val OutlineDark = Color(0xFF3C463F)
val ErrorDark = Color(0xFFFFB4AB)
val OnErrorDark = Color(0xFF690005)
val ErrorContainerDark = Color(0xFF93000A)

// Semantic accents used across screens (streaks, status pills, etc.)
val StatusRunningBg = Color(0xFFDCEEE4)
val StatusRunningText = BrandGreen
val StatusEndedBg = Color(0xFFECE9E1)
val StatusEndedText = Color(0xFF6B6B63)
val StreakFlame = Color(0xFFF0A23A)
