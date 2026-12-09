package com.sakina.app

import org.junit.Assert.assertEquals
import org.junit.Test

class ScheduleRulesTest {
    @Test fun prayerLockStartsFiveMinutesBeforeAdhan() {
        val adhan = 1_000_000L
        assertEquals(adhan - 300_000L, ScheduleRules.prayerStart(adhan, 5))
    }

    @Test fun prayerLockEndsThirtyMinutesAfterAdhanByDefault() {
        val adhan = 1_000_000L
        assertEquals(adhan + 1_800_000L, ScheduleRules.prayerEnd(adhan, 10, 15, 5))
    }

    @Test fun nightSessionGraceIsFortyMinutes() {
        assertEquals(40, ScheduleRules.NIGHT_GRACE_MIN)
        assertEquals(22 * 60 + 30, ScheduleRules.NIGHT_PREP_MINUTE)
        assertEquals(23 * 60 + 10, ScheduleRules.NIGHT_LOCK_MINUTE)
        assertEquals(11 * 60 + 59, ScheduleRules.NIGHT_END_MINUTE)
    }
}
