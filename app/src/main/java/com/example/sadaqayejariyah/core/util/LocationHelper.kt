package com.example.sadaqayejariyah.core.util

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.LocationManager
import android.os.Build
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

data class GeoResult(val cityName: String, val latitude: Double, val longitude: Double)

object LocationHelper {

    private const val TIMEOUT_MS = 12_000L

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(context: Context): GeoResult? = withContext(Dispatchers.IO) {
        val location = getFusedLocation(context) ?: getSystemLastKnownLocation(context)
        if (location == null) return@withContext null
        val city = reverseGeocode(context, location.latitude, location.longitude) ?: "Current Location"
        GeoResult(city, location.latitude, location.longitude)
    }

    @SuppressLint("MissingPermission")
    private suspend fun getFusedLocation(context: Context): android.location.Location? = runCatching {
        withTimeoutOrNull(TIMEOUT_MS) {
            val client = LocationServices.getFusedLocationProviderClient(context)
            suspendCancellableCoroutine<android.location.Location?> { cont ->
                client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
                    .addOnSuccessListener { loc -> if (cont.isActive) cont.resume(loc) }
                    .addOnFailureListener { if (cont.isActive) cont.resume(null) }
            }
        }
    }.getOrNull()

    /** Play Services can be missing (e.g. bare AOSP emulators) — fall back to the last known
     * fix from the platform LocationManager so "auto detect" still has a chance to work. */
    @SuppressLint("MissingPermission")
    private fun getSystemLastKnownLocation(context: Context): android.location.Location? = runCatching {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
        providers.mapNotNull { provider ->
            runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
        }.maxByOrNull { it.time }
    }.getOrNull()

    suspend fun reverseGeocode(context: Context, lat: Double, lng: Double): String? = withContext(Dispatchers.IO) {
        runCatching {
            val geocoder = Geocoder(context, Locale.getDefault())
            @Suppress("DEPRECATION")
            val addresses = geocoder.getFromLocation(lat, lng, 1)
            val addr = addresses?.firstOrNull() ?: return@withContext null
            listOfNotNull(addr.locality ?: addr.subAdminArea, addr.countryName).joinToString(", ")
        }.getOrNull()
    }

    suspend fun searchCity(context: Context, query: String): List<GeoResult> = withContext(Dispatchers.IO) {
        runCatching {
            val geocoder = Geocoder(context, Locale.getDefault())
            @Suppress("DEPRECATION")
            val addresses = geocoder.getFromLocationName(query, 5) ?: emptyList()
            addresses.map { addr ->
                val label = listOfNotNull(addr.locality ?: addr.featureName, addr.countryName).joinToString(", ")
                GeoResult(label.ifBlank { query }, addr.latitude, addr.longitude)
            }
        }.getOrDefault(emptyList())
    }
}
