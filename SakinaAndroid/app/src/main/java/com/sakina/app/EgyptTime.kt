package com.sakina.app

import android.content.Context
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.TemporalAdjusters

/**
 * Turns a displayed prayer time into a real moment without asking the phone's
 * timezone database anything. The app owns Egypt's rule: +02:00 in winter, +03:00
 * in summer, summer running from the last Friday of April to the last Thursday of
 * October. The owner's switch can force either side of that rule.
 */
object EgyptTime {
    private const val PREFS = "sakina"
    private const val MODE = "dst_mode"
    const val AUTO = 0
    const val ON = 1
    const val OFF = -1

    private const val WINTER = 120
    private const val SUMMER = 180

    fun mode(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(MODE, AUTO)

    fun setMode(context: Context, mode: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(MODE, mode).apply()
    }

    /** The app's own rule, independent of the phone. */
    fun ruleSaysSummer(date: LocalDate): Boolean {
        if (date.year < 2023) return false
        val start = LocalDate.of(date.year, 4, 1)
            .with(TemporalAdjusters.lastInMonth(DayOfWeek.FRIDAY))
        val end = LocalDate.of(date.year, 10, 1)
            .with(TemporalAdjusters.lastInMonth(DayOfWeek.THURSDAY))
        return !date.isBefore(start) && !date.isAfter(end)
    }

    fun isSummer(context: Context, date: LocalDate): Boolean = when (mode(context)) {
        ON -> true
        OFF -> false
        else -> ruleSaysSummer(date)
    }

    fun offsetMinutes(context: Context, date: LocalDate): Int =
        if (isSummer(context, date)) SUMMER else WINTER

    private fun zone(context: Context, date: LocalDate): ZoneOffset =
        ZoneOffset.ofTotalSeconds(offsetMinutes(context, date) * 60)

    /** The real moment of a wall-clock minute on this date. */
    fun epoch(context: Context, date: LocalDate, minute: Int): Long =
        date.atStartOfDay(zone(context, date)).plusMinutes(minute.toLong()).toInstant().toEpochMilli()
}
