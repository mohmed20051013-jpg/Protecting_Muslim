package com.sakina.app

import android.content.Context
import java.time.LocalDate
import java.time.ZoneOffset

/** Works out the protection window that is running now or comes next. */
object SchedulePlan {
    data class Window(val label: String, val startAt: Long, val endAt: Long, val night: Boolean) {
        fun isRunning(now: Long): Boolean = now in startAt until endAt
    }

    private val PRAYER_NAMES = listOf("صلاة الفجر", "صلاة الظهر", "صلاة العصر", "صلاة المغرب", "صلاة العشاء")

    fun windowsForDay(
        date: LocalDate,
        times: PrayerCalculator.Times,
        before: Int,
        iqama: Int,
        duration: Int,
        after: Int,
        prayerEnabled: Boolean,
        nightEnabled: Boolean,
        offsetMinutes: Int = 120,
        nightStart: Int = Night.DEFAULT_START,
        nightEnd: Int = Night.DEFAULT_END
    ): List<Window> {
        // A fixed offset owned by the app, never the phone's timezone database.
        val zone = ZoneOffset.ofTotalSeconds(offsetMinutes * 60)
        val out = mutableListOf<Window>()
        if (prayerEnabled) {
            val minutes = listOf(times.fajr, times.dhuhr, times.asr, times.maghrib, times.isha)
            minutes.forEachIndexed { index, minute ->
                val adhan = date.atStartOfDay(zone).plusMinutes(minute.toLong()).toInstant().toEpochMilli()
                out += Window(
                    label = PRAYER_NAMES[index],
                    startAt = ScheduleRules.prayerStart(adhan, before),
                    endAt = ScheduleRules.prayerEnd(adhan, iqama, duration, after),
                    night = false
                )
            }
        }
        if (nightEnabled) {
            // Both ends are his, and a night window normally ends on the next
            // day: the end only moves to tomorrow when it is not after the start.
            val endDate = if (Night.crossesMidnight(nightStart, nightEnd)) date.plusDays(1) else date
            out += Window(
                label = "المجاهدة الليلية",
                startAt = date.atStartOfDay(zone).plusMinutes(nightStart.toLong()).toInstant().toEpochMilli(),
                endAt = endDate.atStartOfDay(zone).plusMinutes(nightEnd.toLong()).toInstant().toEpochMilli(),
                night = true
            )
        }
        return out
    }

    /** The first window that has not ended yet: the running one, or the next one. */
    fun upcoming(windows: List<Window>, now: Long): Window? =
        windows.filter { it.endAt > now }.minByOrNull { it.startAt }

    fun upcoming(context: Context, now: Long = System.currentTimeMillis()): Window? {
        val prefs = context.getSharedPreferences("sakina", Context.MODE_PRIVATE)
        val prayer = prefs.getBoolean("prayer_enabled", true)
        val night = prefs.getBoolean("night_enabled", true)
        if (!prayer && !night) return null
        val before = prefs.getInt("before_adhan", ScheduleRules.DEFAULT_BEFORE_ADHAN_MIN)
        val iqama = prefs.getInt("iqama_delay", ScheduleRules.DEFAULT_IQAMA_DELAY_MIN)
        val duration = prefs.getInt("prayer_duration", ScheduleRules.DEFAULT_PRAYER_DURATION_MIN)
        val after = prefs.getInt("after_prayer", ScheduleRules.DEFAULT_AFTER_PRAYER_MIN)
        val today = LocalDate.now(PrayerCalculator.zone)
        // Yesterday is included so a night session that started before midnight is still found.
        val windows = (-1L..2L).flatMap { offset ->
            val date = today.plusDays(offset)
            windowsForDay(
                date,
                PrayerCalendar.get(context, date),
                before, iqama, duration, after, prayer, night,
                EgyptTime.offsetMinutes(context, date),
                Night.start(context), Night.end(context)
            )
        }
        return upcoming(windows, now)
    }
}
