package com.sakina.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** Stores 731 dates locally and rebuilds when the day, the place or the method changes. */
object PrayerCalendar {
    private const val PREFS = "sakina_calendar"
    private const val DATA = "times_json"
    private const val START = "start_date"
    private const val SIGNATURE = "signature"
    const val DAYS = 731

    private fun signature(place: PrayerSettings.Current): String =
        "${place.latitude},${place.longitude},${place.method.name}"

    /**
     * Rebuilds the table only when it is actually missing or does not cover today.
     *
     * It used to compare the stored start date with today, which meant every
     * midnight rebuilt all 731 days: 731 solar calculations and a large write on
     * the thread that happened to ask first, which is the alarm receiver or the
     * lock screen itself. The stored range is what matters, so today merely
     * falling inside it is enough.
     */
    @Synchronized
    fun ensure(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val today = LocalDate.now(PrayerCalculator.zone)
        val place = PrayerSettings.read(context)
        val saved = prefs.getString(DATA, null)
        val start = prefs.getString(START, null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val covers = start != null &&
            !today.isBefore(start) &&
            today.isBefore(start.plusDays(DAYS.toLong()))
        val upToDate = covers &&
            prefs.getString(SIGNATURE, null) == signature(place) &&
            !saved.isNullOrBlank()
        if (upToDate) return

        val array = JSONArray()
        repeat(DAYS) { index ->
            val date = today.plusDays(index.toLong())
            val t = PrayerCalculator.forDate(date, place.latitude, place.longitude, place.method)
            array.put(JSONObject().apply {
                put("date", date.toString())
                put("fajr", t.fajr); put("sunrise", t.sunrise); put("dhuhr", t.dhuhr)
                put("asr", t.asr); put("maghrib", t.maghrib); put("isha", t.isha)
            })
        }
        prefs.edit()
            .putString(START, today.toString())
            .putString(SIGNATURE, signature(place))
            .putString(DATA, array.toString())
            .apply()
    }

    // The parsed table, kept in memory: the lock asks for a day every half minute
    // and re-parsing 731 rows each time was work for nothing.
    private var cacheKey: String? = null
    private var cache: Map<String, PrayerCalculator.Times> = emptyMap()

    @Synchronized
    private fun table(context: Context): Map<String, PrayerCalculator.Times> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val key = prefs.getString(START, "") + "|" + prefs.getString(SIGNATURE, "")
        cacheKey?.let { if (it == key && cache.isNotEmpty()) return cache }
        val raw = prefs.getString(DATA, null) ?: return emptyMap()
        val parsed = runCatching {
            val array = JSONArray(raw)
            val map = HashMap<String, PrayerCalculator.Times>(array.length())
            for (i in 0 until array.length()) {
                val row = array.getJSONObject(i)
                map[row.optString("date")] = PrayerCalculator.Times(
                    row.getInt("fajr"), row.getInt("sunrise"), row.getInt("dhuhr"),
                    row.getInt("asr"), row.getInt("maghrib"), row.getInt("isha")
                )
            }
            map
        }.getOrDefault(emptyMap())
        cache = parsed
        cacheKey = key
        return parsed
    }

    fun get(context: Context, date: LocalDate): PrayerCalculator.Times {
        // Downloaded times win when this place has them; otherwise the on-device
        // calculation below is used, so protection never depends on the network.
        PrayerTimesApi.cached(context, date)?.let { return it }
        ensure(context)
        table(context)[date.toString()]?.let { return it }
        val place = PrayerSettings.read(context)
        return PrayerCalculator.forDate(date, place.latitude, place.longitude, place.method)
    }
}
