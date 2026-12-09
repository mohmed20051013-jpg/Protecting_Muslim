package com.sakina.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SchedulePlanTest {
    private val times = PrayerCalculator.Times(
        fajr = 300, sunrise = 380, dhuhr = 720, asr = 930, maghrib = 1050, isha = 1140
    )

    @Test
    fun findsTheWindowThatIsRunningNow() {
        val date = LocalDate.of(2027, 3, 1)
        val windows = SchedulePlan.windowsForDay(date, times, 5, 10, 15, 5, true, false)
        assertEquals(5, windows.size)
        val now = windows[1].startAt + 60_000L
        assertEquals(windows[1], SchedulePlan.upcoming(windows, now))
    }

    @Test
    fun returnsNothingWhenEveryWindowHasEnded() {
        val date = LocalDate.of(2027, 3, 1)
        val windows = SchedulePlan.windowsForDay(date, times, 5, 10, 15, 5, true, false)
        assertNull(SchedulePlan.upcoming(windows, windows.last().endAt + 1L))
    }

    @Test
    fun nightSessionRunsUntilTheNextMorning() {
        val date = LocalDate.of(2027, 3, 1)
        val windows = SchedulePlan.windowsForDay(date, times, 5, 10, 15, 5, false, true)
        assertEquals(1, windows.size)
        assertTrue(windows[0].endAt - windows[0].startAt > 12L * 60L * 60L * 1000L)
    }
}
