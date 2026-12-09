package com.sakina.app

import android.content.Context
import android.location.Geocoder
import java.util.Locale

/**
 * Turns a typed city or village into coordinates with the phone's own geocoder.
 * Blocking, so call it off the main thread.
 */
object PlaceSearch {
    data class Hit(val label: String, val latitude: Double, val longitude: Double)

    fun find(context: Context, query: String, limit: Int = 5): List<Hit> {
        val trimmed = query.trim()
        if (trimmed.length < 2) return emptyList()
        return runCatching {
            @Suppress("DEPRECATION")
            Geocoder(context, Locale("ar")).getFromLocationName(trimmed, limit).orEmpty().map { address ->
                val parts = listOfNotNull(
                    address.locality ?: address.subAdminArea ?: address.adminArea,
                    address.countryName
                ).distinct()
                Hit(
                    label = if (parts.isEmpty()) trimmed else parts.joinToString(" · "),
                    latitude = address.latitude,
                    longitude = address.longitude
                )
            }
        }.getOrDefault(emptyList())
    }
}
