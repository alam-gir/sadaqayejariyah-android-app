package com.example.sadaqayejariyah.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.sadaqayejariyah.core.localization.Lang
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

enum class ThemeMode { AUTO, LIGHT, DARK }

data class LocationPref(
    val cityName: String,
    val latitude: Double,
    val longitude: Double,
)

@Singleton
class PreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    private val APP_LANGUAGE = stringPreferencesKey("app_language")
    private val CURRENT_USER_ID = longPreferencesKey("current_user_id")
    private val THEME_MODE = stringPreferencesKey("theme_mode")
    private val MADHAB = stringPreferencesKey("madhab") // hanafi | shafi
    private val ADHAN_TONE = stringPreferencesKey("adhan_tone") // default | silent | makkah | madina
    private val CITY_NAME = stringPreferencesKey("city_name")
    private val LATITUDE = doublePreferencesKey("latitude")
    private val LONGITUDE = doublePreferencesKey("longitude")
    private val PRAYER_NOTIFS = booleanPreferencesKey("prayer_notifs")
    private val COMPETITION_NOTIFS = booleanPreferencesKey("competition_notifs")
    private val BLOG_NOTIFS = booleanPreferencesKey("blog_notifs")
    private val CALC_METHOD = stringPreferencesKey("calc_method")
    private val LAST_VERSION_CODE_SEEN = intPreferencesKey("last_version_code_seen")

    val isOnboardingCompleted: Flow<Boolean> = context.dataStore.data.map { it[ONBOARDING_COMPLETED] ?: false }
    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[ONBOARDING_COMPLETED] = completed }
    }

    val language: Flow<Lang> = context.dataStore.data.map { Lang.fromCode(it[APP_LANGUAGE] ?: "en") }
    suspend fun setLanguage(lang: Lang) {
        context.dataStore.edit { it[APP_LANGUAGE] = lang.code }
    }

    /** null = guest (not logged in) */
    val currentUserId: Flow<Long?> = context.dataStore.data.map { it[CURRENT_USER_ID]?.takeIf { id -> id > 0 } }
    suspend fun setCurrentUserId(id: Long?) {
        context.dataStore.edit {
            if (id == null) it.remove(CURRENT_USER_ID) else it[CURRENT_USER_ID] = id
        }
    }

    val themeMode: Flow<ThemeMode> = context.dataStore.data.map {
        runCatching { ThemeMode.valueOf(it[THEME_MODE] ?: ThemeMode.AUTO.name) }.getOrDefault(ThemeMode.AUTO)
    }
    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[THEME_MODE] = mode.name }
    }

    val madhab: Flow<String> = context.dataStore.data.map { it[MADHAB] ?: "hanafi" }
    suspend fun setMadhab(value: String) {
        context.dataStore.edit { it[MADHAB] = value }
    }

    val adhanTone: Flow<String> = context.dataStore.data.map { it[ADHAN_TONE] ?: "default" }
    suspend fun setAdhanTone(value: String) {
        context.dataStore.edit { it[ADHAN_TONE] = value }
    }

    val calculationMethod: Flow<String> = context.dataStore.data.map { it[CALC_METHOD] ?: "karachi" }
    suspend fun setCalculationMethod(value: String) {
        context.dataStore.edit { it[CALC_METHOD] = value }
    }

    val location: Flow<LocationPref> = context.dataStore.data.map {
        LocationPref(
            cityName = it[CITY_NAME] ?: "Dhaka, Bangladesh",
            latitude = it[LATITUDE] ?: 23.8103,
            longitude = it[LONGITUDE] ?: 90.4125,
        )
    }
    suspend fun setLocation(pref: LocationPref) {
        context.dataStore.edit {
            it[CITY_NAME] = pref.cityName
            it[LATITUDE] = pref.latitude
            it[LONGITUDE] = pref.longitude
        }
    }

    val prayerNotificationsEnabled: Flow<Boolean> = context.dataStore.data.map { it[PRAYER_NOTIFS] ?: true }
    suspend fun setPrayerNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[PRAYER_NOTIFS] = enabled }
    }

    val competitionNotificationsEnabled: Flow<Boolean> = context.dataStore.data.map { it[COMPETITION_NOTIFS] ?: true }
    suspend fun setCompetitionNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[COMPETITION_NOTIFS] = enabled }
    }

    val blogNotificationsEnabled: Flow<Boolean> = context.dataStore.data.map { it[BLOG_NOTIFS] ?: true }
    suspend fun setBlogNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[BLOG_NOTIFS] = enabled }
    }

    val lastVersionCodeSeen: Flow<Int> = context.dataStore.data.map { it[LAST_VERSION_CODE_SEEN] ?: 0 }
    suspend fun setLastVersionCodeSeen(code: Int) {
        context.dataStore.edit { it[LAST_VERSION_CODE_SEEN] = code }
    }
}
