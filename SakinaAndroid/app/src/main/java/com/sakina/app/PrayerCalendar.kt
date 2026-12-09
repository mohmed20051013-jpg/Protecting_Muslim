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

    @Synchronized
    fun ensure(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val today = LocalDate.now(PrayerCalculator.zone)
        val place = PrayerSettings.read(context)
        val saved = prefs.getString(DATA, null)
        val upToDate = prefs.getString(START, null) == today.toString() &&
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

    /** The owner's optional one hour daylight-saving shift, applied once, on read. */
    private fun shifted(context: Context, times: PrayerCalculator.Times): PrayerCalculator.Times {
        val add = DstShift.minutes(context)
        if (add == 0) return times
        fun at(value: Int) = (value + add).coerceAtMost(1439)
        return PrayerCalculator.Times(
            at(times.fajr), at(times.sunrise), at(times.dhuhr),
            at(times.asr), at(times.maghrib), at(times.isha)
        )
    }

    fun get(context: Context, date: LocalDate): PrayerCalculator.Times {
        // Downloaded times win when this place has them; otherwise the on-device
        // calculation below is used, so protection never depends on the network.
        PrayerTimesApi.cached(context, date)?.let { return shifted(context, it) }
        ensure(context)
        val place = PrayerSettings.read(context)
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(DATA, null)
        if (raw != null) {
            val array = JSONArray(raw)
            for (i in 0 until array.length()) {
                val row = array.getJSONObject(i)
                if (row.optString("date") == date.toString()) return shifted(
                    context,
                    PrayerCalculator.Times(
                        row.getInt("fajr"), row.getInt("sunrise"), row.getInt("dhuhr"),
                        row.getInt("asr"), row.getInt("maghrib"), row.getInt("isha")
                    )
                )
            }
        }
        return shifted(
            context,
            PrayerCalculator.forDate(date, place.latitude, place.longitude, place.method)
        )
    }
}
