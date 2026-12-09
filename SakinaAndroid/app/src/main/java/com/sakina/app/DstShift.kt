package com.sakina.app

import android.content.Context
import java.time.Instant

/**
 * A one hour shift the owner can switch on himself, for phones whose own timezone
 * rules are too old to know about Egypt's daylight saving time. The app's zone
 * already follows DST, so this stays off by default and the screen says plainly
 * when switching it on would shift the times twice.
 */
object DstShift {
    private const val PREFS = "sakina"
    private const val KEY = "dst_shift"

    fun isOn(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, false)

    fun set(context: Context, on: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, on).apply()
    }

    fun minutes(context: Context): Int = if (isOn(context)) 60 else 0

    /** True when the phone's own timezone already applies daylight saving right now. */
    fun phoneAlreadyApplies(now: Long = System.currentTimeMillis()): Boolean {
        val zone = PrayerCalculator.zone
        val instant = Instant.ofEpochMilli(now)
        return zone.rules.getOffset(instant) != zone.rules.getStandardOffset(instant)
    }
}
