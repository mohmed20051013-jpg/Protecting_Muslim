package com.sakina.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.time.LocalDate
import java.time.ZonedDateTime

object Scheduler {
    const val ACTION_LOCK = "com.sakina.app.PRAYER_LOCK"
    const val ACTION_NIGHT_PREP = "com.sakina.app.NIGHT_PREP"
    const val ACTION_NIGHT_LOCK = "com.sakina.app.NIGHT_LOCK"
    const val ACTION_UNLOCK = "com.sakina.app.UNLOCK"
    const val ACTION_REFRESH = "com.sakina.app.REFRESH"
    const val ACTION_RESTORE_LOCK = "com.sakina.app.RESTORE_LOCK"
    private const val FIRST_PRAYER_ID = 1000
    private const val FIRST_NIGHT_PREP_ID = 3000
    private const val FIRST_NIGHT_LOCK_ID = 4000
    private const val REFRESH_ID = 9000
    private const val UNLOCK_ID = 9100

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
                prayerMinutes.forEachIndexed { prayerIndex, minute ->
                    val adhan = date.atStartOfDay(PrayerCalculator.zone).plusMinutes(minute.toLong()).toInstant().toEpochMilli()
                    val before = prefs.getInt("before_adhan", ScheduleRules.DEFAULT_BEFORE_ADHAN_MIN)
                    val iqama = prefs.getInt("iqama_delay", ScheduleRules.DEFAULT_IQAMA_DELAY_MIN)
                    val duration = prefs.getInt("prayer_duration", ScheduleRules.DEFAULT_PRAYER_DURATION_MIN)
                    val after = prefs.getInt("after_prayer", ScheduleRules.DEFAULT_AFTER_PRAYER_MIN)
                    val start = ScheduleRules.prayerStart(adhan, before)
                    val end = ScheduleRules.prayerEnd(adhan, iqama, duration, after)
                    val id = FIRST_PRAYER_ID + dayOffset * 10 + prayerIndex
                    setAlarm(context, alarmManager, ACTION_LOCK, id, start, end, "الصلاة")
                }
            }
            if (nightEnabled) {
                val prep = date.atTime(22, 30).atZone(PrayerCalculator.zone).toInstant().toEpochMilli()
                val lock = date.atTime(23, 10).atZone(PrayerCalculator.zone).toInstant().toEpochMilli()
                val end = date.plusDays(1).atTime(11, 59).atZone(PrayerCalculator.zone).toInstant().toEpochMilli()
                setAlarm(context, alarmManager, ACTION_NIGHT_PREP, FIRST_NIGHT_PREP_ID + dayOffset, prep, 0L, "جلسة المجاهدة")
                setAlarm(context, alarmManager, ACTION_NIGHT_LOCK, FIRST_NIGHT_LOCK_ID + dayOffset, lock, end, "التقوي على الطاعات")
            }
        }
        val refreshAt = today.plusDays(1).atTime(0, 5).atZone(PrayerCalculator.zone).toInstant().toEpochMilli()
        setAlarm(context, alarmManager, ACTION_REFRESH, REFRESH_ID, refreshAt, 0L, "تحديث المواعيد")

        val activeUntil = prefs.getLong("lock_until", 0L)
        if (activeUntil > System.currentTimeMillis()) scheduleUnlock(context, activeUntil)
    }

    fun scheduleUnlock(context: Context, atMillis: Long) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AlarmReceiver::class.java).setAction(ACTION_UNLOCK)
        val pending = PendingIntent.getBroadcast(context, UNLOCK_ID, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        setAlarmManager(manager, pending, atMillis)
    }

    private fun setAlarm(context: Context, manager: AlarmManager, action: String, requestCode: Int, at: Long, until: Long, title: String) {
        if (at <= System.currentTimeMillis()) return
        val intent = Intent(context, AlarmReceiver::class.java).setAction(action)
            .putExtra("lock_until", until).putExtra("title", title)
        val pending = PendingIntent.getBroadcast(context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        setAlarmManager(manager, pending, at)
    }

    private fun setAlarmManager(manager: AlarmManager, pending: PendingIntent, at: Long) {
        try {
            val exactAllowed = Build.VERSION.SDK_INT < 31 || manager.canScheduleExactAlarms()
            if (exactAllowed) {
                if (Build.VERSION.SDK_INT >= 23) manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
                else manager.setExact(AlarmManager.RTC_WAKEUP, at, pending)
            } else {
                if (Build.VERSION.SDK_INT >= 23) manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
                else manager.set(AlarmManager.RTC_WAKEUP, at, pending)
            }
        } catch (_: SecurityException) {
            manager.set(AlarmManager.RTC_WAKEUP, at, pending)
        }
    }

    private fun cancelGeneratedAlarms(context: Context, manager: AlarmManager) {
        fun cancel(action: String, id: Int) {
            val pi = PendingIntent.getBroadcast(context, id, Intent(context, AlarmReceiver::class.java).setAction(action),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE) ?: return
            manager.cancel(pi); pi.cancel()
        }
        for (i in 0 until 160) cancel(ACTION_LOCK, FIRST_PRAYER_ID + i)
        for (i in 0 until 16) {
            cancel(ACTION_NIGHT_PREP, FIRST_NIGHT_PREP_ID + i)
            cancel(ACTION_NIGHT_LOCK, FIRST_NIGHT_LOCK_ID + i)
        }
        cancel(ACTION_REFRESH, REFRESH_ID)
    }
}
