package com.sakina.app

import android.content.Context
import android.location.LocationManager

/** Where the app thinks you are, and which calculation method you chose. */
object PrayerSettings {
    private const val PREFS = "sakina"
    private const val LAT = "place_lat"
    private const val LON = "place_lon"
    private const val LABEL = "place_label"
    private const val METHOD = "calc_method"

    data class Current(
        val latitude: Double,
        val longitude: Double,
        val label: String,
        val method: PrayerCalculator.Method
    ) {
        val isDefault: Boolean get() = label == DEFAULT_LABEL
    }

    const val DEFAULT_LABEL = "المنصورة · مصر"

    fun read(context: Context): Current {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return Current(
            latitude = prefs.getString(LAT, null)?.toDoubleOrNull() ?: PrayerCalculator.LATITUDE,
            longitude = prefs.getString(LON, null)?.toDoubleOrNull() ?: PrayerCalculator.LONGITUDE,
            label = prefs.getString(LABEL, null) ?: DEFAULT_LABEL,
            method = PrayerCalculator.Method.fromName(prefs.getString(METHOD, null))
        )
    }

    fun saveLocation(context: Context, latitude: Double, longitude: Double, label: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(LAT, latitude.toString())
            .putString(LON, longitude.toString())
            .putString(LABEL, label)
            .apply()
    }

    /** Last known fix from any enabled provider, or null when the device has none. */
    fun lastKnown(context: Context): Pair<Double, Double>? {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        for (provider in listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)) {
            val enabled = runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false)
            if (!enabled) continue
            val fix = runCatching { manager.getLastKnownLocation(provider) }.getOrNull() ?: continue
            return fix.latitude to fix.longitude
        }
        return null
    }

    fun saveMethod(context: Context, method: PrayerCalculator.Method) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(METHOD, method.name)
            .apply()
    }
}
