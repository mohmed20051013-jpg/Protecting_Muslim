package com.sakina.app

import android.content.Context
import java.time.Instant

/**
 * The picture behind the lock, chosen by the clock and the prayer times, not by
 * the name of the window that is running.
 *
 * The night window runs from 23:10 to 11:59, so it crosses Fajr, Sunrise and
 * Dhuhr. Looking the picture up from the window's title found none of the five
 * prayer names in "المجاهدة الليلية" and fell back to the Isha night, which is
 * why the night screen never changed with Fajr, Sunrise or Dhuhr.
 */
object Scene {
    /** The prayer the clock is inside right now, as the scene for the lock. */
    fun of(context: Context, now: Long = System.currentTimeMillis()): Int {
        PrayerCalendar.ensure(context)
        val local = Instant.ofEpochMilli(now).atZone(PrayerCalculator.zone)
        val times = PrayerCalendar.get(context, local.toLocalDate())
        val minute = local.hour * 60 + local.minute
        val events = listOf(
            times.fajr to R.drawable.scene_fajr,
            times.sunrise to R.drawable.scene_sunrise,
            times.dhuhr to R.drawable.scene_dhuhr,
            times.asr to R.drawable.scene_asr,
            times.maghrib to R.drawable.scene_maghrib,
            times.isha to R.drawable.scene_isha
        )
        // Before Fajr the sky is still last night's Isha.
        return events.lastOrNull { it.first <= minute }?.second ?: R.drawable.scene_isha
    }
}
