package com.sakina.app

import android.content.Context

/**
 * The night vigil: the two ends of the window he actually wants to keep.
 *
 * A night window almost always crosses midnight, so the two ends are stored as
 * plain minutes from midnight and the day each one lands on is worked out from
 * the pair, never assumed.
 */
object Night {
    const val DEFAULT_START = 23 * 60 + 10
    const val DEFAULT_END = 11 * 60 + 59

    /** The quiet reminder comes this long before the window opens. */
    const val GRACE_MIN = ScheduleRules.NIGHT_GRACE_MIN

    private fun prefs(context: Context) =
        context.getSharedPreferences("sakina", Context.MODE_PRIVATE)

    fun start(context: Context): Int =
        prefs(context).getInt("night_start", DEFAULT_START).coerceIn(0, 1439)

    fun end(context: Context): Int =
        prefs(context).getInt("night_end", DEFAULT_END).coerceIn(0, 1439)

    fun write(context: Context, start: Int, end: Int) {
        prefs(context).edit().putInt("night_start", start).putInt("night_end", end).apply()
    }

    /** A window that ends at or before its start runs into the next day. */
    fun crossesMidnight(start: Int, end: Int): Boolean = end <= start

    /** Equal ends would be an empty window or a whole day, so they are refused. */
    fun valid(start: Int, end: Int): Boolean = start != end

    /** "11:10 م" — ordinary digits, the way he writes a clock time. */
    fun clock(minute: Int): String {
        val of = ((minute % 1440) + 1440) % 1440
        val hour24 = of / 60
        val mins = of % 60
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        val suffix = if (hour24 < 12) "ص" else "م"
        val tail = if (mins < 10) "0" + plainDigits(mins) else plainDigits(mins)
        return plainDigits(hour12) + ":" + tail + " " + suffix
    }

    /** One line he can read back after saving. */
    fun line(start: Int, end: Int): String =
        "من " + clock(start) + " إلى " + clock(end) +
            (if (crossesMidnight(start, end)) " (بعد منتصف الليل)" else "")
}
