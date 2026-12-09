package com.sakina.app

import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PrayerCalculatorTest {
    @Test fun mansouraPrayerTimesStayInDailyOrderAcrossOneYear() {
        val start = LocalDate.of(2027, 1, 1)
        repeat(365) { offset ->
            val t = PrayerCalculator.forDate(start.plusDays(offset.toLong()))
            val values = listOf(t.fajr, t.sunrise, t.dhuhr, t.asr, t.maghrib, t.isha)
            assertTrue("Prayer times out of order on ${start.plusDays(offset.toLong())}: $values", values.zipWithNext().all { it.first < it.second })
            assertTrue(values.all { it in 0..1439 })
        }
    }
}
