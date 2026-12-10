package com.sakina.app

import android.content.Context
import java.time.LocalDate

/**
 * Hijri date by the tabular (Kuwaiti) rule, computed on the device. It is a
 * calculation, not a sighting, so the app lets the owner shift it by a day to
 * match his local calendar.
 */
object Hijri {
    private const val PREFS = "sakina"
    private const val OFFSET = "hijri_offset"

    private val MONTH_IDS = intArrayOf(
        R.string.hijri_month_1, R.string.hijri_month_2, R.string.hijri_month_3, R.string.hijri_month_4,
        R.string.hijri_month_5, R.string.hijri_month_6, R.string.hijri_month_7, R.string.hijri_month_8,
        R.string.hijri_month_9, R.string.hijri_month_10, R.string.hijri_month_11, R.string.hijri_month_12
    )

    data class Date(val year: Int, val month: Int, val day: Int) {
        fun text(context: Context): String = context.getString(
            R.string.hijri_date,
            plainDigits(day),
            context.getString(MONTH_IDS[month - 1]),
            plainDigits(year)
        )
    }

    fun offset(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(OFFSET, 0)

    fun setOffset(context: Context, days: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt(OFFSET, days.coerceIn(-2, 2))
            .apply()
    }

    fun of(date: LocalDate, offsetDays: Int = 0): Date {
        val shifted = date.plusDays(offsetDays.toLong())
        val a = (14 - shifted.monthValue) / 12
        val y = shifted.year + 4800 - a
        val m = shifted.monthValue + 12 * a - 3
        val jd = shifted.dayOfMonth + (153 * m + 2) / 5 + 365L * y + y / 4 - y / 100 + y / 400 - 32045

        val l0 = jd - 1948440 + 10632
        val n = (l0 - 1) / 10631
        var l = l0 - 10631 * n + 354
        val j = ((10985 - l) / 5316) * ((50 * l) / 17719) + (l / 5670) * ((43 * l) / 15238)
        l = l - ((30 - j) / 15) * ((17719 * j) / 50) - (j / 16) * ((15238 * j) / 43) + 29
        val month = ((24 * l) / 709).toInt()
        val day = (l - (709 * month) / 24).toInt()
        val year = (30 * n + j - 30).toInt()
        return Date(year, month.coerceIn(1, 12), day)
    }

    fun today(context: Context): Date = of(LocalDate.now(PrayerCalculator.zone), offset(context))
}
