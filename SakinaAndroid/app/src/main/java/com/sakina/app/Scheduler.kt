package com.sakina.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.time.LocalDate

object Scheduler {
    const val ACTION_LOCK = "com.sakina.app.PRAYER_LOCK"
    const val ACTION_NIGHT_PREP = "com.sakina.app.NIGHT_PREP"
    const val ACTION_NIGHT_LOCK = "com.sakina.app.NIGHT_LOCK"
    const val ACTION_UNLOCK = "com.sakina.app.UNLOCK"
    const val ACTION_REFRESH = "com.sakina.app.REFRESH"
    const val ACTION_RESTORE_LOCK = "com.sakina.app.RESTORE_LOCK"
    const val ACTION_WARN = "com.sakina.app.LOCK_WARNING"
    const val ACTION_SNOOZE = "com.sakina.app.SNOOZE"
    const val ACTION_REMIND = "com.sakina.app.PRAYER_REMIND"
    const val ACTION_RECHECK = "com.sakina.app.RECHECK"
    const val ACTION_EMERGENCY_RETURN = "com.sakina.app.EMERGENCY_RETURN"
    const val ACTION_WATCHDOG = "com.sakina.app.WATCHDOG"

    const val WARN_MINUTES_BEFORE = 2
    const val SNOOZE_MINUTES = 5

    private const val FIRST_PRAYER_ID = 1000
    private const val FIRST_NIGHT_PREP_ID = 3000
    private const val FIRST_NIGHT_LOCK_ID = 4000
    private const val FIRST_WARN_ID = 5000
    private const val FIRST_REMIND_ID = 6000
    private const val REFRESH_ID = 9000
    private const val UNLOCK_ID = 9100
    private const val RECHECK_ID = 9200
    private const val WATCHDOG_ID = 9300
    const val WATCHDOG_MINUTES = 5
    private const val EMERGENCY_ID = 9300

    /** How often the app re-checks whether a lock window is still running. */
    const val RECHECK_MINUTES = 5

    fun scheduleAll(context: Context) {
        PrayerCalendar.ensure(context)
        val prefs = context.getSharedPreferences("sakina", Context.MODE_PRIVATE)
        val prayerEnabled = prefs.getBoolean("prayer_enabled", true)
        val nightEnabled = prefs.getBoolean("night_enabled", true)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        cancelGeneratedAlarms(context, alarmManager)
        if (!prayerEnabled && !nightEnabled) return

        val today = LocalDate.now(PrayerCalculator.zone)
        for (dayOffset in 0..15) {
            val date = today.plusDays(dayOffset.toLong())
            if (prayerEnabled) {
                val times = PrayerCalendar.get(context, date)
                val prayerMinutes = listOf(times.fajr, times.dhuhr, times.asr, times.maghrib, times.isha)
                val names = Prayer.five
                prayerMinutes.forEachIndexed { prayerIndex, minute ->
                    val adhan = EgyptTime.epoch(context, date, minute)
                    val before = prefs.getInt("before_adhan", ScheduleRules.DEFAULT_BEFORE_ADHAN_MIN)
                    val iqama = prefs.getInt("iqama_delay", ScheduleRules.DEFAULT_IQAMA_DELAY_MIN)
                    val duration = prefs.getInt("prayer_duration", ScheduleRules.DEFAULT_PRAYER_DURATION_MIN)
                    val after = prefs.getInt("after_prayer", ScheduleRules.DEFAULT_AFTER_PRAYER_MIN)
                    val start = ScheduleRules.prayerStart(adhan, before)
                    val end = ScheduleRules.prayerEnd(adhan, iqama, duration, after)
                    val id = FIRST_PRAYER_ID + dayOffset * 10 + prayerIndex
                    val warnId = FIRST_WARN_ID + dayOffset * 10 + prayerIndex
                    val title = names[prayerIndex].named(context)
                    setAlarm(context, alarmManager, ACTION_LOCK, id, start, end, title)
                    setAlarm(
                        context, alarmManager, ACTION_WARN, warnId,
                        start - WARN_MINUTES_BEFORE * 60_000L, end, title,
                        targetCode = id, targetAction = ACTION_LOCK
                    )
                    val remindBefore = prefs.getInt("remind_before", ScheduleRules.DEFAULT_REMIND_BEFORE_MIN)
                    if (remindBefore > 0) {
                        setAlarm(
                            context, alarmManager, ACTION_REMIND, FIRST_REMIND_ID + dayOffset * 10 + prayerIndex,
                            ScheduleRules.remindAt(adhan, remindBefore), 0L, title
                        )
                    }
                }
            }
            if (nightEnabled) {
                val nightStart = Night.start(context)
                val nightEnd = Night.end(context)
                // Crossing midnight is the normal case, so the end day comes from
                // the pair of times, not from an assumption.
                val endDate = if (Night.crossesMidnight(nightStart, nightEnd)) date.plusDays(1) else date
                val lock = EgyptTime.epoch(context, date, nightStart)
                val end = EgyptTime.epoch(context, endDate, nightEnd)
                // The reminder is measured back from the start itself, so it lands
                // on the right side of midnight whatever he sets.
                val prep = lock - Night.GRACE_MIN * 60_000L
                setAlarm(context, alarmManager, ACTION_NIGHT_PREP, FIRST_NIGHT_PREP_ID + dayOffset, prep, 0L, context.getString(R.string.notif_night_session_title))
                setAlarm(context, alarmManager, ACTION_NIGHT_LOCK, FIRST_NIGHT_LOCK_ID + dayOffset, lock, end, context.getString(R.string.settings_night_vigil))
            }
        }
        val refreshAt = EgyptTime.epoch(context, today.plusDays(1), 5)
        setAlarm(context, alarmManager, ACTION_REFRESH, REFRESH_ID, refreshAt, 0L, context.getString(R.string.notif_refresh_title))

        val activeUntil = prefs.getLong("lock_until", 0L)
        if (activeUntil > System.currentTimeMillis()) scheduleUnlock(context, activeUntil)

        // With exact alarms refused the inexact ones can be held back for a
        // quarter of an hour, so the app counts the minutes itself instead.
        if (exactAlarmsAllowed(context)) WatchService.stop(context) else WatchService.start(context)
    }

    /** Whether this phone lets the app set an alarm that fires to the minute. */
    fun exactAlarmsAllowed(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 31) return true
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return manager.canScheduleExactAlarms()
    }

    data class Window(val start: Long, val end: Long, val title: String, val action: String)

    /**
     * The next moment the lock is due to start, whether that is a prayer or the
     * night session. The watch service counts down to it when the phone refuses
     * exact alarms, so it needs the same answer the alarms would have used.
     */
    /** The window that is open right now, if any: the lock belongs on screen. */
    fun currentWindow(context: Context): Window? {
        PrayerCalendar.ensure(context)
        val prefs = context.getSharedPreferences("sakina", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("prayer_enabled", true)) return null
        val now = System.currentTimeMillis()
        val before = prefs.getInt("before_adhan", ScheduleRules.DEFAULT_BEFORE_ADHAN_MIN)
        val iqama = prefs.getInt("iqama_delay", ScheduleRules.DEFAULT_IQAMA_DELAY_MIN)
        val duration = prefs.getInt("prayer_duration", ScheduleRules.DEFAULT_PRAYER_DURATION_MIN)
        val after = prefs.getInt("after_prayer", ScheduleRules.DEFAULT_AFTER_PRAYER_MIN)
        val names = Prayer.five
        val today = LocalDate.now(PrayerCalculator.zone)
        for (dayOffset in 0..1) {
            val date = today.plusDays(dayOffset.toLong())
            val times = PrayerCalendar.get(context, date)
            val minutes = listOf(times.fajr, times.dhuhr, times.asr, times.maghrib, times.isha)
            minutes.forEachIndexed { index, minute ->
                val adhan = EgyptTime.epoch(context, date, minute)
                val start = ScheduleRules.prayerStart(adhan, before)
                val end = ScheduleRules.prayerEnd(adhan, iqama, duration, after)
                if (now in start until end) {
                    return Window(start, end, names[index].named(context), ACTION_LOCK)
                }
            }
        }
        return null
    }

    fun nextWindow(context: Context): Window? {
        PrayerCalendar.ensure(context)
        val prefs = context.getSharedPreferences("sakina", Context.MODE_PRIVATE)
        val prayerEnabled = prefs.getBoolean("prayer_enabled", true)
        val nightEnabled = prefs.getBoolean("night_enabled", true)
        val now = System.currentTimeMillis()
        val before = prefs.getInt("before_adhan", ScheduleRules.DEFAULT_BEFORE_ADHAN_MIN)
        val iqama = prefs.getInt("iqama_delay", ScheduleRules.DEFAULT_IQAMA_DELAY_MIN)
        val duration = prefs.getInt("prayer_duration", ScheduleRules.DEFAULT_PRAYER_DURATION_MIN)
        val after = prefs.getInt("after_prayer", ScheduleRules.DEFAULT_AFTER_PRAYER_MIN)
        val names = Prayer.five
        val today = LocalDate.now(PrayerCalculator.zone)
        var best: Window? = null
        fun consider(candidate: Window) {
            if (candidate.start <= now) return
            val current = best
            if (current == null || candidate.start < current.start) best = candidate
        }
        for (dayOffset in 0..2) {
            val date = today.plusDays(dayOffset.toLong())
            if (prayerEnabled) {
                val times = PrayerCalendar.get(context, date)
                val minutes = listOf(times.fajr, times.dhuhr, times.asr, times.maghrib, times.isha)
                minutes.forEachIndexed { index, minute ->
                    val adhan = EgyptTime.epoch(context, date, minute)
                    consider(
                        Window(
                            ScheduleRules.prayerStart(adhan, before),
                            ScheduleRules.prayerEnd(adhan, iqama, duration, after),
                            names[index].named(context),
                            ACTION_LOCK
                        )
                    )
                }
            }
            if (nightEnabled) {
                val nightStart = Night.start(context)
                val nightEnd = Night.end(context)
                val endDate = if (Night.crossesMidnight(nightStart, nightEnd)) date.plusDays(1) else date
                consider(
                    Window(
                        EgyptTime.epoch(context, date, nightStart),
                        EgyptTime.epoch(context, endDate, nightEnd),
                        context.getString(R.string.settings_night_vigil),
                        ACTION_NIGHT_LOCK
                    )
                )
            }
        }
        return best
    }

    /**
     * While a window is open, an alarm comes back every five minutes. A reboot, a
     * clock change, a vendor battery killer or a task the system removed therefore
     * only delays the lock, never cancels it: the next re-check puts it back.
     */
    /**
     * The second line of defence: five minutes at a time inside the window, ask
     * whether the protection screen is actually showing. It is set one fire at a
     * time and stops on its own when the window closes, so nothing keeps waking
     * the phone after the protection is over.
     */
    fun scheduleWatchdog(context: Context) {
        val prefs = context.getSharedPreferences("sakina", Context.MODE_PRIVATE)
        val until = prefs.getLong("lock_until", 0L)
        val now = System.currentTimeMillis()
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = PendingIntent.getBroadcast(
            context, WATCHDOG_ID,
            Intent(context, AlarmReceiver::class.java).setAction(ACTION_WATCHDOG),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (until <= now) {
            manager.cancel(pending)
            pending.cancel()
            return
        }
        setAlarmManager(context, manager, pending, minOf(now + WATCHDOG_MINUTES * 60_000L, until))
    }

    fun cancelWatchdog(context: Context) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = PendingIntent.getBroadcast(
            context, WATCHDOG_ID,
            Intent(context, AlarmReceiver::class.java).setAction(ACTION_WATCHDOG),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        manager.cancel(pending)
        pending.cancel()
    }

    fun scheduleRecheck(context: Context) {
        val prefs = context.getSharedPreferences("sakina", Context.MODE_PRIVATE)
        val until = prefs.getLong("lock_until", 0L)
        val now = System.currentTimeMillis()
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = PendingIntent.getBroadcast(
            context, RECHECK_ID,
            Intent(context, AlarmReceiver::class.java).setAction(ACTION_RECHECK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (until <= now) {
            manager.cancel(pending)
            pending.cancel()
            return
        }
        setAlarmManager(context, manager, pending, minOf(now + RECHECK_MINUTES * 60_000L, until))
    }

    fun cancelRecheck(context: Context) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = PendingIntent.getBroadcast(
            context, RECHECK_ID,
            Intent(context, AlarmReceiver::class.java).setAction(ACTION_RECHECK),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        manager.cancel(pending)
        pending.cancel()
    }

    data class Active(val until: Long, val night: Boolean, val title: String)

    /**
     * Which window the clock sits inside right now, if any. A clock change, a
     * reboot or a force-stop can land after a window's start alarm was due; the
     * window is still running, so the lock still belongs on screen.
     */
    fun activeWindow(context: Context): Active? {
        PrayerCalendar.ensure(context)
        val prefs = context.getSharedPreferences("sakina", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val today = LocalDate.now(PrayerCalculator.zone)
        if (prefs.getBoolean("prayer_enabled", true)) {
            val names = Prayer.five
            for (dayOffset in -1..1) {
                val date = today.plusDays(dayOffset.toLong())
                val times = PrayerCalendar.get(context, date)
                val minutes = listOf(times.fajr, times.dhuhr, times.asr, times.maghrib, times.isha)
                minutes.forEachIndexed { index, minute ->
                    val adhan = EgyptTime.epoch(context, date, minute)
                    val start = ScheduleRules.prayerStart(
                        adhan, prefs.getInt("before_adhan", ScheduleRules.DEFAULT_BEFORE_ADHAN_MIN)
                    )
                    val end = ScheduleRules.prayerEnd(
                        adhan,
                        prefs.getInt("iqama_delay", ScheduleRules.DEFAULT_IQAMA_DELAY_MIN),
                        prefs.getInt("prayer_duration", ScheduleRules.DEFAULT_PRAYER_DURATION_MIN),
                        prefs.getInt("after_prayer", ScheduleRules.DEFAULT_AFTER_PRAYER_MIN)
                    )
                    if (now in start until end) return Active(end, false, names[index].named(context))
                }
            }
        }
        if (prefs.getBoolean("night_enabled", true)) {
            val nightStart = Night.start(context)
            val nightEnd = Night.end(context)
            for (dayOffset in -1..0) {
                val date = today.plusDays(dayOffset.toLong())
                val endDate = if (Night.crossesMidnight(nightStart, nightEnd)) date.plusDays(1) else date
                val lock = EgyptTime.epoch(context, date, nightStart)
                val end = EgyptTime.epoch(context, endDate, nightEnd)
                if (now in lock until end) return Active(end, true, context.getString(R.string.settings_night_vigil))
            }
        }
        return null
    }

    /**
     * Puts the lock back when the clock is inside a window, even when its start
     * alarm was lost to a clock change, a reboot or a force-stop. Returns true
     * when a window was open.
     */
    fun restoreActiveWindow(context: Context): Boolean {
        if (!SecretKey.hasKey(context)) return false
        val active = activeWindow(context) ?: return false
        val prefs = context.getSharedPreferences("sakina", Context.MODE_PRIVATE)
        val until = maxOf(prefs.getLong("lock_until", 0L), active.until)
        prefs.edit().putLong("lock_until", until).putBoolean("lock_is_night", active.night).apply()
        scheduleUnlock(context, until)
        scheduleRecheck(context)
        context.sendBroadcast(Intent(context, AlarmReceiver::class.java).setAction(ACTION_RESTORE_LOCK))
        return true
    }

    /** One alarm at the end of the emergency pass: the lock comes back then. */
    fun scheduleEmergencyReturn(context: Context, atMillis: Long) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = PendingIntent.getBroadcast(
            context, EMERGENCY_ID,
            Intent(context, AlarmReceiver::class.java).setAction(ACTION_EMERGENCY_RETURN),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        setAlarmManager(context, manager, pending, atMillis)
    }

    fun scheduleUnlock(context: Context, atMillis: Long) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AlarmReceiver::class.java).setAction(ACTION_UNLOCK)
        val pending = PendingIntent.getBroadcast(
            context, UNLOCK_ID, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        setAlarmManager(context, manager, pending, atMillis)
    }

    /**
     * One five minute postponement per window. Returns false when it was already
     * used or when the window would end first.
     */
    fun snooze(context: Context, requestCode: Int, lockAction: String, until: Long, title: String, windowStart: Long): Boolean {
        val prefs = context.getSharedPreferences("sakina", Context.MODE_PRIVATE)
        val key = "snoozed_$windowStart"
        if (prefs.getBoolean(key, false)) return false
        val at = System.currentTimeMillis() + SNOOZE_MINUTES * 60_000L
        if (at >= until - 60_000L) return false
        prefs.edit().putBoolean(key, true).apply()
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val old = PendingIntent.getBroadcast(
            context, requestCode,
            Intent(context, AlarmReceiver::class.java).setAction(lockAction),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (old != null) {
            manager.cancel(old)
            old.cancel()
        }
        setAlarm(context, manager, lockAction, requestCode, at, until, title)
        return true
    }

    private fun setAlarm(
        context: Context,
        manager: AlarmManager,
        action: String,
        requestCode: Int,
        at: Long,
        until: Long,
        title: String,
        targetCode: Int = requestCode,
        targetAction: String = action
    ) {
        if (at <= System.currentTimeMillis()) return
        val intent = Intent(context, AlarmReceiver::class.java).setAction(action)
            .putExtra("lock_until", until)
            .putExtra("title", title)
            .putExtra("request_code", targetCode)
            .putExtra("window_start", at)
            .putExtra("lock_action", targetAction)
        val pending = PendingIntent.getBroadcast(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        setAlarmManager(context, manager, pending, at)
    }

    private fun setAlarmManager(context: Context, manager: AlarmManager, pending: PendingIntent, at: Long) {
        try {
            val exactAllowed = Build.VERSION.SDK_INT < 31 || manager.canScheduleExactAlarms()
            if (exactAllowed) {
                if (Build.VERSION.SDK_INT >= 23) manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
                else manager.setExact(AlarmManager.RTC_WAKEUP, at, pending)
                android.util.Log.i("SakinaLock", "alarm: exact at $at")
            } else {
                // Android 14 and later deny exact alarms by default. An alarm clock is
                // still delivered exactly, without that permission, and a prayer time
                // should not wait for the system to batch it.
                val clock = useAlarmClock(context, manager, pending, at)
                if (!clock) useInexact(manager, pending, at)
                android.util.Log.i("SakinaLock", "alarm: exact refused, alarmClock=$clock at $at")
            }
        } catch (_: SecurityException) {
            // The permission check can say yes while the system still refuses, so the
            // same exact fallback has to cover the refusal.
            if (!useAlarmClock(context, manager, pending, at)) useInexact(manager, pending, at)
        }
    }

    private fun useAlarmClock(context: Context, manager: AlarmManager, pending: PendingIntent, at: Long): Boolean =
        try {
            val show = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            manager.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), pending)
            true
        } catch (_: Exception) {
            false
        }

    /**
     * Without exact alarms the system may batch a plain alarm by an hour, which
     * would be a prayer window that never opens. A bounded window is still allowed
     * without the permission, so the lock starts at the prayer time and at worst a
     * minute late.
     */
    private fun useInexact(manager: AlarmManager, pending: PendingIntent, at: Long) {
        try {
            manager.setWindow(AlarmManager.RTC_WAKEUP, at, 60_000L, pending)
        } catch (_: Exception) {
            if (Build.VERSION.SDK_INT >= 23) manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
            else manager.set(AlarmManager.RTC_WAKEUP, at, pending)
        }
    }

    private fun cancelGeneratedAlarms(context: Context, manager: AlarmManager) {
        fun cancel(action: String, id: Int) {
            val pi = PendingIntent.getBroadcast(
                context, id,
                Intent(context, AlarmReceiver::class.java).setAction(action),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            ) ?: return
            manager.cancel(pi)
            pi.cancel()
        }
        for (i in 0 until 160) {
            cancel(ACTION_LOCK, FIRST_PRAYER_ID + i)
            cancel(ACTION_WARN, FIRST_WARN_ID + i)
            cancel(ACTION_REMIND, FIRST_REMIND_ID + i)
        }
        for (i in 0 until 16) {
            cancel(ACTION_NIGHT_PREP, FIRST_NIGHT_PREP_ID + i)
            cancel(ACTION_NIGHT_LOCK, FIRST_NIGHT_LOCK_ID + i)
        }
        cancel(ACTION_REFRESH, REFRESH_ID)
    }
}
