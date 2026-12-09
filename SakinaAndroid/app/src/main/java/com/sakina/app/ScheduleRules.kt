package com.sakina.app

/** Pure timing rules, kept separate so they can be unit-tested. */
object ScheduleRules {
    const val DEFAULT_BEFORE_ADHAN_MIN = 5
    const val DEFAULT_IQAMA_DELAY_MIN = 10
    const val DEFAULT_PRAYER_DURATION_MIN = 15
    const val DEFAULT_AFTER_PRAYER_MIN = 5
    const val NIGHT_PREP_MINUTE = 22 * 60 + 30
    const val NIGHT_LOCK_MINUTE = 23 * 60 + 10
    const val NIGHT_END_MINUTE = 11 * 60 + 59
    const val NIGHT_GRACE_MIN = 40

    const val DEFAULT_REMIND_BEFORE_MIN = 0

    fun remindAt(adhanEpochMillis: Long, minutes: Int): Long =
        adhanEpochMillis - minutes.coerceAtLeast(1) * 60_000L

    fun prayerStart(adhanEpochMillis: Long, beforeMinutes: Int): Long = adhanEpochMillis - beforeMinutes.coerceAtLeast(0) * 60_000L
    fun prayerEnd(adhanEpochMillis: Long, iqamaDelay: Int, prayerDuration: Int, afterPrayer: Int): Long =
        adhanEpochMillis + (iqamaDelay.coerceAtLeast(0) + prayerDuration.coerceAtLeast(0) + afterPrayer.coerceAtLeast(0)) * 60_000L
}
