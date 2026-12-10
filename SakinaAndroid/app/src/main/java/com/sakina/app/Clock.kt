package com.sakina.app

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import java.time.Instant

/**
 * One clock format for the whole app: twelve hours, the hour without a leading
 * zero, and Western digits. 7:05, not 07:05 and not ٧:٠٥.
 *
 * The suffix is not the clock's business: «ص» and «م» are Arabic words, and the
 * app ships four languages. So the caller passes the two words its screen reads
 * in, and [clockText] is the one place that looks them up. Countdowns are not
 * clock times and do not belong here.
 */
object Clock {

    private val ARABIC = Regex("[\\u0600-\\u06FF]")

    /** A minute of the day, 0 to 1439, as the clock reads it. */
    fun of(minuteOfDay: Int, am: String, pm: String): String {
        val of = ((minuteOfDay % 1440) + 1440) % 1440
        val hour24 = of / 60
        val minute = of % 60
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        val suffix = if (hour24 < 12) am else pm
        val body = hour12.toString() + ":" + minute.toString().padStart(2, '0') + " " + suffix
        // The app draws right to left even in English, so a Latin suffix in that
        // line jumps to the wrong side of the digits. An isolate keeps "5:08 AM"
        // reading as one left-to-right run. An Arabic suffix is left alone: there
        // the word belongs on the left of the digits, and an isolate would move it.
        return if (ARABIC.containsMatchIn(suffix)) body else "\u2066" + body + "\u2069"
    }

    fun of(hour: Int, minute: Int, am: String, pm: String): String = of(hour * 60 + minute, am, pm)
}

/** The clock as a screen reads it, in the language that screen is drawn in. */
@Composable
fun clockText(minuteOfDay: Int): String =
    Clock.of(minuteOfDay, stringResource(R.string.clock_am), stringResource(R.string.clock_pm))

/** The same for a moment in time, in the app's own zone. */
@Composable
fun clockText(epochMillis: Long): String {
    val local = Instant.ofEpochMilli(epochMillis).atZone(PrayerCalculator.zone).toLocalTime()
    return clockText(local.hour * 60 + local.minute)
}
