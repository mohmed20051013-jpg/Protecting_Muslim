package com.sakina.app

import android.content.Context
import java.time.LocalDate

/** Counts the days on which a protection window ran to its end. */
object Commitment {
    private const val PREFS = "sakina"
    private const val KEY = "commit_days"

    private fun days(context: Context): Set<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, "")!!
            .split(',')
            .filter { it.isNotBlank() }
            .toSet()

    fun record(context: Context, date: LocalDate = LocalDate.now(PrayerCalculator.zone)) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val updated = (days(context) + date.toString()).sorted().joinToString(",")
        prefs.edit().putString(KEY, updated).apply()
    }

    fun total(context: Context): Int = days(context).size

    /** Every recorded day, oldest first. */
    fun recorded(context: Context): List<LocalDate> =
        days(context).mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.sorted()

    /** The longest run of consecutive recorded days. */
    fun best(context: Context): Int {
        var best = 0
        var run = 0
        var previous: LocalDate? = null
        for (day in recorded(context)) {
            run = if (previous != null && day == previous.plusDays(1)) run + 1 else 1
            if (run > best) best = run
            previous = day
        }
        return best
    }

    /** Consecutive days up to today; yesterday still counts until today is recorded. */
    fun streak(context: Context): Int {
        val recorded = days(context)
        var day = LocalDate.now(PrayerCalculator.zone)
        if (day.toString() !in recorded) day = day.minusDays(1)
        var count = 0
        while (day.toString() in recorded) {
            count++
            day = day.minusDays(1)
        }
        return count
    }
}
