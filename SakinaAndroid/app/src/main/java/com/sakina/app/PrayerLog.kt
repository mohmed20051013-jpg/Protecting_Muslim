package com.sakina.app

import android.content.Context
import java.time.LocalDate

/**
 * Which of the five prayers he caught, kept only on this phone.
 *
 * Nothing leaves the device: no account, no network, no backup. It never grades
 * him either. A day with nothing written down is just that, an empty day, and
 * the screen says nothing about it rather than marking it as a failure.
 */
object PrayerLog {
    private const val PREFS = "sakina_log"
    private const val KEY = "days"

    /** The five prayers, in the order the stored indexes count them. */
    val PRAYERS = Prayer.five

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** date -> the prayers marked, as indexes into PRAYERS. */
    fun days(context: Context): Map<String, Set<Int>> {
        val raw = prefs(context).getString(KEY, "") ?: ""
        if (raw.isBlank()) return emptyMap()
        return raw.split('\n').mapNotNull { line ->
            val parts = line.split(':')
            if (parts.size != 2) return@mapNotNull null
            val marked = parts[1].split(',').mapNotNull { it.toIntOrNull() }.filter { it in PRAYERS.indices }.toSet()
            if (marked.isEmpty()) null else parts[0] to marked
        }.toMap()
    }

    private fun write(context: Context, table: Map<String, Set<Int>>) {
        val text = table.entries
            .filter { it.value.isNotEmpty() }
            .sortedBy { it.key }
            .joinToString("\n") { it.key + ":" + it.value.sorted().joinToString(",") }
        prefs(context).edit().putString(KEY, text).apply()
    }

    fun of(context: Context, date: LocalDate): Set<Int> = days(context)[date.toString()] ?: emptySet()

    fun toggle(context: Context, date: LocalDate, index: Int) {
        val table = days(context).toMutableMap()
        val today: MutableSet<Int> = (table[date.toString()] ?: emptySet<Int>()).toMutableSet()
        if (!today.add(index)) today.remove(index)
        table[date.toString()] = today
        write(context, table)
    }

    /** How many prayers are marked across the last [span] days, today included. */
    fun recentCount(context: Context, span: Int = 7, today: LocalDate = LocalDate.now(PrayerCalculator.zone)): Int {
        val table = days(context)
        return (0 until span).sumOf { back -> table[today.minusDays(back.toLong()).toString()]?.size ?: 0 }
    }

    fun isEmpty(context: Context): Boolean = days(context).isEmpty()

    /** One tap, and the whole record is gone. */
    fun clear(context: Context) {
        prefs(context).edit().remove(KEY).apply()
    }

    /** What was there before a clear, so the same screen can put it back. */
    fun snapshot(context: Context): String = prefs(context).getString(KEY, "") ?: ""

    fun restore(context: Context, raw: String) {
        prefs(context).edit().putString(KEY, raw).apply()
    }
}
