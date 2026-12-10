package com.sakina.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import org.json.JSONObject
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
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
    private const val ENDPOINT = "https://api.aladhan.com/v1/calendar/%d"
    private const val STALE_DAYS = 300L
    private const val AHEAD_DAYS = 30L

    /** Why a download did or did not happen, so the screen can say something usable. */
    enum class Failure { NONE, NO_INTERNET_PERMISSION, OFFLINE, SERVER, UNREACHABLE, BAD_DATA }

    data class Outcome(val ok: Boolean, val failure: Failure = Failure.NONE, val detail: String = "")

    private class Year(val data: JSONObject?, val failure: Failure, val detail: String = "")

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

    /** One short line for the settings screen: when the download last worked. */
    fun lastFetchedLabel(context: Context): String {
        val at = fetchedAt(context)
        if (at == 0L) return context.getString(R.string.prayer_fetch_none)
        val stamp = java.util.Date(at).toInstant().atZone(ZoneId.of(PrayerCalculator.zone.id))
        val pattern = context.getString(R.string.date_time_pattern)
        val text = stamp.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
        return context.getString(R.string.prayer_fetched_at, text)
    }

    /**
     * True when the cache is missing, belongs to another place, does not reach a
     * month ahead, or was downloaded long enough ago to be worth renewing.
     */
    fun needsRefresh(context: Context): Boolean {
        val cache = readCache(context) ?: return true
        if (cache.optString("sig") != signature(PrayerSettings.read(context))) return true
        val ahead = LocalDate.now(PrayerCalculator.zone).plusDays(AHEAD_DAYS).toString()
        if (days(cache).optJSONArray(ahead) == null) return true
        val fetched = cache.optLong("fetched", 0L)
        if (fetched == 0L) return true
        return (System.currentTimeMillis() - fetched) / 86_400_000L >= STALE_DAYS
    }

    /**
     * Downloads whole years for the saved place: this year, and next year as well
     * once December comes. Blocking, so call it off the main thread. Leaves any
     * earlier cache untouched when the download fails, and says why it failed.
     */
    fun refresh(context: Context): Outcome {
        val place = PrayerSettings.read(context)
        val today = LocalDate.now(PrayerCalculator.zone)
        val years = mutableListOf(today.year)
        if (today.monthValue >= 11) years.add(today.year + 1)

        val days = JSONObject()
        var any = false
        var firstFailure = Failure.NONE
        var firstDetail = ""
        for (year in years) {
            val fetched = fetchYear(context, place, year)
            if (fetched.data == null) {
                if (firstFailure == Failure.NONE) {
                    firstFailure = fetched.failure
                    firstDetail = fetched.detail
                }
                continue
            }
            any = true
            for (key in fetched.data.keys()) days.put(key, fetched.data.get(key))
        }
        if (!any || days.length() == 0) {
            return Outcome(false, if (firstFailure == Failure.NONE) Failure.BAD_DATA else firstFailure, firstDetail)
        }

        val cache = JSONObject().apply {
            put("sig", signature(place))
            put("month", YearMonth.now(PrayerCalculator.zone).toString())
            put("fetched", System.currentTimeMillis())
            put("days", days)
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(CACHE, cache.toString())
            .apply()
        return Outcome(true)
    }

    private fun online(context: Context): Boolean {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val network = manager.activeNetwork ?: return false
        val caps = manager.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    /** A refused socket because the app has no INTERNET permission reads like a network fault. */
    private fun classify(context: Context, error: Throwable): Failure = when (error) {
        is SecurityException -> Failure.NO_INTERNET_PERMISSION
        is UnknownHostException, is ConnectException, is SocketTimeoutException -> Failure.UNREACHABLE
        is SocketException -> if (error.message?.contains("denied", true) == true) {
            Failure.NO_INTERNET_PERMISSION
        } else {
            Failure.UNREACHABLE
        }
        else -> if (!online(context)) Failure.OFFLINE else Failure.UNREACHABLE
    }

    /** One year of times, keyed by ISO date, or the reason it could not be had. */
    private fun fetchYear(context: Context, place: PrayerSettings.Current, year: Int): Year {
        if (!online(context)) return Year(null, Failure.OFFLINE)
        val url = URL(
            String.format(Locale.US, ENDPOINT, year) +
                "?latitude=" + place.latitude + "&longitude=" + place.longitude +
                "&method=" + methodId(place.method) + "&school=0"
        )
        val body: String
        val connection = try {
            (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 25_000
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
            }
        } catch (error: Exception) {
            return Year(null, classify(context, error), error.javaClass.simpleName)
        }
        try {
            val code = connection.responseCode
            if (code != 200) return Year(null, Failure.SERVER, "HTTP $code")
            body = connection.inputStream.bufferedReader().use { it.readText() }
        } catch (error: Exception) {
            return Year(null, classify(context, error), error.javaClass.simpleName)
        } finally {
            runCatching { connection.disconnect() }
        }

        return try {
            val root = JSONObject(body)
            if (root.optInt("code") != 200) return Year(null, Failure.SERVER, "code " + root.optInt("code"))
            val months = root.getJSONObject("data")
            val out = JSONObject()
            for (monthKey in months.keys()) {
                val monthDays = months.optJSONArray(monthKey) ?: continue
                for (index in 0 until monthDays.length()) {
                    val day = monthDays.optJSONObject(index) ?: continue
                    val timings = day.optJSONObject("timings") ?: continue
                    val date = day.optJSONObject("date")?.optJSONObject("gregorian")
                        ?.optString("date") ?: continue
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
            }
            if (out.length() == 0) Year(null, Failure.BAD_DATA, "no days in answer") else Year(out, Failure.NONE)
        } catch (error: Exception) {
            Year(null, Failure.BAD_DATA, error.javaClass.simpleName)
        }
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
