package com.sakina.app

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

/**
 * Prayer times downloaded once a month from the Aladhan API and cached on the
 * phone, so every alarm can be computed with no internet. When the download has
 * never succeeded, the app keeps using its own on-device calculation.
 *
 * Only the chosen place's coordinates and the calculation method are sent.
 */
object PrayerTimesApi {
    private const val PREFS = "sakina_api"
    private const val CACHE = "cache"
    private const val ENDPOINT = "https://api.aladhan.com/v1/calendar/%d/%d"
    private const val STALE_DAYS = 40L

    private fun methodId(method: PrayerCalculator.Method): Int = when (method) {
        PrayerCalculator.Method.EGYPT -> 5
        PrayerCalculator.Method.MWL -> 3
        PrayerCalculator.Method.KARACHI -> 1
        PrayerCalculator.Method.UMM_AL_QURA -> 4
    }

    private fun signature(place: PrayerSettings.Current): String =
        String.format(Locale.US, "%.4f,%.4f,%s", place.latitude, place.longitude, place.method.name)

    private fun readCache(context: Context): JSONObject? {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(CACHE, null) ?: return null
        return runCatching { JSONObject(raw) }.getOrNull()
    }

    private fun days(cache: JSONObject): JSONObject = cache.optJSONObject("days") ?: JSONObject()

    /** The downloaded times for this date, or null when they were never fetched. */
    fun cached(context: Context, date: LocalDate): PrayerCalculator.Times? {
        val cache = readCache(context) ?: return null
        if (cache.optString("sig") != signature(PrayerSettings.read(context))) return null
        val row = days(cache).optJSONArray(date.toString()) ?: return null
        if (row.length() < 6) return null
        return PrayerCalculator.Times(
            row.getInt(0), row.getInt(1), row.getInt(2),
            row.getInt(3), row.getInt(4), row.getInt(5)
        )
    }

    fun fetchedAt(context: Context): Long = readCache(context)?.optLong("fetched", 0L) ?: 0L

    /** True when this month's times are missing, stale, or belong to another place. */
    fun needsRefresh(context: Context): Boolean {
        val cache = readCache(context) ?: return true
        if (cache.optString("sig") != signature(PrayerSettings.read(context))) return true
        val month = YearMonth.now(PrayerCalculator.zone).toString()
        if (cache.optString("month") != month) return true
        val fetched = cache.optLong("fetched", 0L)
        val ageDays = (System.currentTimeMillis() - fetched) / 86_400_000L
        return fetched == 0L || ageDays >= STALE_DAYS
    }

    /**
     * Downloads the current month for the saved place. Blocking, so call it off
     * the main thread. Returns false when the phone is offline or the answer is
     * unusable, and leaves any earlier cache untouched.
     */
    fun refresh(context: Context): Boolean {
        val place = PrayerSettings.read(context)
        val month = YearMonth.now(PrayerCalculator.zone)
        val url = URL(
            String.format(
                Locale.US, ENDPOINT, month.year, month.monthValue
            ) + "?latitude=" + place.latitude + "&longitude=" + place.longitude +
                "&method=" + methodId(place.method) + "&school=0"
        )
        val body = runCatching {
            val connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 20_000
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
            }
            try {
                if (connection.responseCode != 200) return false
                connection.inputStream.bufferedReader().use { it.readText() }
            } finally {
                connection.disconnect()
            }
        }.getOrNull() ?: return false

        val days = runCatching {
            val root = JSONObject(body)
            if (root.optInt("code") != 200) return false
            val rows = root.getJSONObject("data")
            val out = JSONObject()
            for (key in rows.keys()) {
                val day = rows.getJSONObject(key)
                val timings = day.getJSONObject("timings")
                val date = day.getJSONObject("date").getJSONObject("gregorian").getString("date")
                // "09-12-2026" in the API, "2026-12-09" in the cache
                val parts = date.split("-")
                if (parts.size != 3) continue
                val iso = parts[2] + "-" + parts[1] + "-" + parts[0]
                val minutes = intArrayOf(
                    minutesOf(timings.optString("Fajr")),
                    minutesOf(timings.optString("Sunrise")),
                    minutesOf(timings.optString("Dhuhr")),
                    minutesOf(timings.optString("Asr")),
                    minutesOf(timings.optString("Maghrib")),
                    minutesOf(timings.optString("Isha"))
                )
                if (minutes.any { it < 0 }) continue
                out.put(iso, org.json.JSONArray(minutes.toList()))
            }
            out
        }.getOrNull() ?: return false

        if (days.length() == 0) return false
        val cache = JSONObject().apply {
            put("sig", signature(place))
            put("month", month.toString())
            put("fetched", System.currentTimeMillis())
            put("days", days)
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(CACHE, cache.toString())
            .apply()
        return true
    }

    /** "05:08" or "05:08 (EET)" to minutes after midnight, or -1. */
    private fun minutesOf(text: String): Int {
        val clock = text.trim().take(5)
        val parts = clock.split(":")
        if (parts.size != 2) return -1
        val hour = parts[0].toIntOrNull() ?: return -1
        val minute = parts[1].toIntOrNull() ?: return -1
        if (hour !in 0..23 || minute !in 0..59) return -1
        return hour * 60 + minute
    }
}
