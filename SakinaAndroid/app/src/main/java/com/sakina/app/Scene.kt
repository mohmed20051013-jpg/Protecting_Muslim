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
    fun of(context: Context, now: Long = System.currentTimeMillis()): Int =
        segment(context, now).second

    /**
     * The name of the prayer the clock is inside right now, so the lock can say
     * which prayer it is holding him for instead of only "prayer time".
     */
    fun name(context: Context, now: Long = System.currentTimeMillis()): String =
        segment(context, now).first.named(context)

    private fun segment(context: Context, now: Long): Pair<Prayer, Int> {
        PrayerCalendar.ensure(context)
        val local = Instant.ofEpochMilli(now).atZone(PrayerCalculator.zone)
        val times = PrayerCalendar.get(context, local.toLocalDate())
        val minute = local.hour * 60 + local.minute
        val events = listOf(
            Triple(times.fajr, Prayer.FAJR, R.drawable.scene_fajr),
            Triple(times.sunrise, Prayer.SUNRISE, R.drawable.scene_sunrise),
            Triple(times.dhuhr, Prayer.DHUHR, R.drawable.scene_dhuhr),
            Triple(times.asr, Prayer.ASR, R.drawable.scene_asr),
            Triple(times.maghrib, Prayer.MAGHRIB, R.drawable.scene_maghrib),
            Triple(times.isha, Prayer.ISHA, R.drawable.scene_isha)
        )
        // Before Fajr the sky is still last night's Isha.
        val current = events.lastOrNull { it.first <= minute } ?: events.last()
        return current.second to current.third
    }
}
