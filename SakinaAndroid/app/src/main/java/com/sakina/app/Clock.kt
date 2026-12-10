package com.sakina.app

import java.time.Instant
import java.time.LocalTime

/**
 * One clock format for the whole app: twelve hours, «ص» and «م», the hour without a
 * leading zero, and Western digits. 7:05 ص, not 07:05 and not ٧:٠٥.
 *
 * Every place that prints a time of day goes through here, so a new screen cannot
 * quietly bring back the twenty-four hour form. Countdowns are not clock times and
 * do not belong here: they count down, and they are formatted where they are shown.
 */
object Clock {

    /** A minute of the day, 0 to 1439, as the clock reads it. */
    fun of(minuteOfDay: Int): String {
        val of = ((minuteOfDay % 1440) + 1440) % 1440
        val hour24 = of / 60
        val minute = of % 60
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        val suffix = if (hour24 < 12) "ص" else "م"
        return hour12.toString() + ":" + minute.toString().padStart(2, '0') + " " + suffix
    }

    fun of(hour: Int, minute: Int): String = of(hour * 60 + minute)

    fun of(time: LocalTime): String = of(time.hour, time.minute)

    fun of(epochMillis: Long): String =
        of(Instant.ofEpochMilli(epochMillis).atZone(PrayerCalculator.zone).toLocalTime())
}
