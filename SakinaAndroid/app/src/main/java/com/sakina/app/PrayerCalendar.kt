package com.sakina.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** Stores 731 dates locally and rebuilds when the local Cairo date changes. */
object PrayerCalendar {
    private const val PREFS = "sakina_calendar"
    private const val DATA = "times_json"
    private const val START = "start_date"
    const val DAYS = 731

    @Synchronized fun ensure(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val today = LocalDate.now(PrayerCalculator.zone)
        val savedStart = prefs.getString(START, null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val saved = prefs.getString(DATA, null)
        if (savedStart == today && !saved.isNullOrBlank()) return
        val array = JSONArray()
        repeat(DAYS) { index ->
            val date = today.plusDays(index.toLong())
            val t = PrayerCalculator.forDate(date)
            array.put(JSONObject().apply {
                put("date", date.toString())
                put("fajr", t.fajr); put("sunrise", t.sunrise); put("dhuhr", t.dhuhr)
                put("asr", t.asr); put("maghrib", t.maghrib); put("isha", t.isha)
            })
        }
        prefs.edit().putString(START, today.toString()).putString(DATA, array.toString()).apply()
    }

    fun get(context: Context, date: LocalDate): PrayerCalculator.Times {
        ensure(context)
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(DATA, null)
        if (raw != null) {
            val array = JSONArray(raw)
            for (i in 0 until array.length()) {
                val row = array.getJSONObject(i)
                if (row.optString("date") == date.toString()) return PrayerCalculator.Times(
                    row.getInt("fajr"), row.getInt("sunrise"), row.getInt("dhuhr"),
                    row.getInt("asr"), row.getInt("maghrib"), row.getInt("isha")
                )
            }
        }
        return PrayerCalculator.forDate(date)
    }
}
