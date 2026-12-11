package com.sakina.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            // He woke the phone and the window is still open: present the lock.
            Intent.ACTION_USER_PRESENT -> watchdog(context)
            Scheduler.ACTION_REFRESH -> Scheduler.scheduleAll(context)
            Scheduler.ACTION_WARN -> postWarning(context, intent)
            Scheduler.ACTION_REMIND -> postReminder(context, intent)
            Scheduler.ACTION_RECHECK -> recheckLock(context)
            Scheduler.ACTION_EMERGENCY_RETURN -> emergencyReturn(context)
            Scheduler.ACTION_WATCHDOG -> watchdog(context)
            Scheduler.ACTION_SNOOZE -> handleSnooze(context, intent)
            Scheduler.ACTION_NIGHT_PREP -> postNotification(
                context,
                context.getString(R.string.notif_night_session_title),
                // His own two times, not a fixed sentence that goes stale the
                // moment he changes them.
                context.getString(
                    R.string.notif_night_session_body,
                    Night.GRACE_MIN,
                    Night.line(context, Night.start(context), Night.end(context))
                ),
                Intent(context, MainActivity::class.java),
                7102,
                countdownMinutes = Night.GRACE_MIN
            )
            // The shade card's own minute: redraw it, then ask for the next one.
            OngoingNotification.ACTION_TICK -> {
                runCatching { OngoingNotification.update(context) }
                runCatching { OngoingNotification.scheduleTick(context) }
            }
            Scheduler.ACTION_LOCK, Scheduler.ACTION_NIGHT_LOCK -> startLock(context, intent)
            Scheduler.ACTION_UNLOCK -> handleUnlock(context)
            Scheduler.ACTION_RESTORE_LOCK -> restoreLock(context)
        }
    }

    /** A quiet heads-up before the prayer. It never takes over the screen. */
    private fun postReminder(context: Context, intent: Intent) {
        val title = intent.getStringExtra("title") ?: context.getString(R.string.notif_prayer_default)
        val minutes = context.getSharedPreferences("sakina", Context.MODE_PRIVATE)
            .getInt("remind_before", 10)
        val pending = PendingIntent.getActivity(
            context, 7650, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel(context, manager)
        val builder = NotificationCompat.Builder(context, "sakina_lock")
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notif_reminder_title, title, minutes))
            .setContentText(context.getString(R.string.notif_reminder_body))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pending)
            .setAutoCancel(true)
        try {
            NotificationManagerCompat.from(context).notify(7600 + (intent.getIntExtra("request_code", 0) % 1000), builder.build())
        } catch (_: SecurityException) {
        }
    }

    private fun postWarning(context: Context, intent: Intent) {
        val until = intent.getLongExtra("lock_until", 0L)
        if (until <= System.currentTimeMillis()) return
        val title = intent.getStringExtra("title") ?: context.getString(R.string.notif_prayer_default)
        val requestCode = intent.getIntExtra("request_code", 0)
        val windowStart = intent.getLongExtra("window_start", 0L)
        val lockAction = intent.getStringExtra("lock_action") ?: Scheduler.ACTION_LOCK

        val snooze = Intent(context, AlarmReceiver::class.java).setAction(Scheduler.ACTION_SNOOZE)
            .putExtra("request_code", requestCode)
            .putExtra("window_start", windowStart)
            .putExtra("lock_until", until)
            .putExtra("title", title)
            .putExtra("lock_action", lockAction)
        val snoozePending = PendingIntent.getBroadcast(
            context, 7400 + requestCode, snooze,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        // The real end of the window, not its start: a tap on this notification
        // used to hand the lock a time that had already passed, so the lock opened
        // and closed itself at once and the phone looked like it went home.
        val open = Intent(context, LockActivity::class.java)
            .putExtra("lock_until", until)
            .putExtra("night", lockAction == Scheduler.ACTION_NIGHT_LOCK)
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val openPending = PendingIntent.getActivity(
            context, 7500 + requestCode, open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel(context, manager)
        val builder = NotificationCompat.Builder(context, "sakina_lock")
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notif_reminder_title2, title))
            .setContentText(context.getString(R.string.notif_reminder_body2))
            .setStyle(NotificationCompat.BigTextStyle().bigText(context.getString(R.string.notif_reminder_body2)))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openPending)
            .addAction(android.R.drawable.ic_menu_recent_history, context.getString(R.string.notif_snooze_action), snoozePending)
            .setAutoCancel(true)
        try {
            NotificationManagerCompat.from(context).notify(7300 + requestCode, builder.build())
        } catch (_: SecurityException) {
        }
    }

    private fun handleSnooze(context: Context, intent: Intent) {
        val requestCode = intent.getIntExtra("request_code", 0)
        val windowStart = intent.getLongExtra("window_start", 0L)
        val until = intent.getLongExtra("lock_until", 0L)
        val title = intent.getStringExtra("title") ?: context.getString(R.string.notif_prayer_default)
        val lockAction = intent.getStringExtra("lock_action") ?: Scheduler.ACTION_LOCK
        NotificationManagerCompat.from(context).cancel(7300 + requestCode)
        val applied = Scheduler.snooze(context, requestCode, lockAction, until, title, windowStart)
        postNotification(
            context,
            if (applied) context.getString(R.string.notif_snooze_done_title)
            else context.getString(R.string.notif_snooze_denied_title),
            if (applied) context.getString(R.string.notif_snooze_done_body)
            else context.getString(R.string.notif_snooze_used_body),
            Intent(context, MainActivity::class.java),
            7103
        )
    }

    private fun startLock(context: Context, intent: Intent) {
        // A lock with no key of the owner's own would be a lock with a known way
        // out. Until the owner sets one, no lock starts at all.
        if (!SecretKey.hasKey(context)) {
            android.util.Log.i("SakinaLock", "lock refused: no key")
            // Silence here looked like the protection working. It never started.
            postNotification(
                context,
                context.getString(R.string.notif_no_key_title),
                context.getString(R.string.notif_no_key_body),
                Intent(context, MainActivity::class.java),
                7104
            )
            return
        }
        val now = System.currentTimeMillis()
        val requestedUntil = intent.getLongExtra("lock_until", 0L)
        if (requestedUntil <= now) {
            android.util.Log.i("SakinaLock", "lock refused: window already over")
            return
        } // Ignore stale alarms; never create a new lock after its scheduled end.
        NotificationManagerCompat.from(context).cancel(7300 + intent.getIntExtra("request_code", 0))
        val prefs = context.getSharedPreferences("sakina", Context.MODE_PRIVATE)
        val until = maxOf(prefs.getLong("lock_until", 0L), requestedUntil)
        prefs.edit().putLong("lock_until", until).putBoolean("lock_is_night", intent.action == Scheduler.ACTION_NIGHT_LOCK).apply()
        Scheduler.scheduleUnlock(context, until)
        Scheduler.scheduleRecheck(context)
        Scheduler.scheduleWatchdog(context)
        val night = intent.action == Scheduler.ACTION_NIGHT_LOCK
        // Bring the lock up directly instead of waiting for a tap. With "display
        // over other apps" granted (or device owner) Android lets a background
        // start through, and the screen is turned on over the keyguard by the
        // activity itself. The notification below stays as the path that works
        // when that is refused, and its full-screen intent is the other way in.
        runCatching {
            context.startActivity(
                Intent(context, LockActivity::class.java)
                    .putExtra("night", night)
                    .putExtra("lock_until", until)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            )
        }.onFailure { android.util.Log.i("SakinaLock", "direct lock start refused", it) }
        postNotification(
            context,
            if (night) context.getString(R.string.notif_lock_night_title)
            else context.getString(R.string.notif_lock_prayer_title),
            if (night) context.getString(R.string.notif_lock_night_body)
            else context.getString(R.string.notif_lock_prayer_body),
            Intent(context, LockActivity::class.java).putExtra("night", night).putExtra("lock_until", until),
            if (night) 7202 else 7201
        )
    }

    /**
     * The watchdog. Inside the window, every five minutes, if the phone is awake
     * and unlocked and the protection screen is not showing, it brings it back.
     * It never lights a dark screen and never fights the keyguard: on a locked or
     * sleeping phone it does nothing at all. Raising a screen from the background
     * still needs the overlay switch, which the readiness screen names.
     */
    private fun watchdog(context: Context) {
        val prefs = context.getSharedPreferences("sakina", Context.MODE_PRIVATE)
        val until = prefs.getLong("lock_until", 0L)
        val now = System.currentTimeMillis()
        if (until <= now) {
            Scheduler.cancelWatchdog(context)
            return
        }
        if (!SecretKey.hasKey(context)) {
            Scheduler.cancelWatchdog(context)
            return
        }
        val power = context.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
        if (!power.isInteractive) {
            Scheduler.scheduleWatchdog(context)
            return
        }
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as android.app.KeyguardManager
        if (keyguard.isKeyguardLocked) {
            Scheduler.scheduleWatchdog(context)
            return
        }
        // Already on top: nothing to do, and no second copy.
        if (prefs.getBoolean("lock_showing", false)) {
            Scheduler.scheduleWatchdog(context)
            return
        }
        if (now >= prefs.getLong("leave_until", 0L)) {
            startLock(
                context,
                Intent(context, LockActivity::class.java)
                    .putExtra("lock_until", until)
                    .putExtra("night", prefs.getBoolean("lock_is_night", false))
            )
        }
        Scheduler.scheduleWatchdog(context)
    }

    /** Puts the lock back if its window is still open, then asks for the next check. */
    private fun recheckLock(context: Context) {
        val prefs = context.getSharedPreferences("sakina", Context.MODE_PRIVATE)
        val until = prefs.getLong("lock_until", 0L)
        if (until <= System.currentTimeMillis()) {
            // No window was recorded, but the clock may still be inside one.
            if (Scheduler.restoreActiveWindow(context)) return
            Scheduler.cancelRecheck(context)
            return
        }
        restoreLock(context)
        Scheduler.scheduleRecheck(context)
    }

    /**
     * The five minutes are over. The lock comes back, but a call that is still up
     * is never cut: the return waits for the line to clear and says so in the
     * countdown notification, which is the only place the app can speak while the
     * dialer is in front.
     */
    private fun emergencyReturn(context: Context) {
        if (EmergencyPass.inCall(context)) {
            EmergencyPass.show(context, System.currentTimeMillis() + 60_000L, waiting = true)
            Scheduler.scheduleEmergencyReturn(context, System.currentTimeMillis() + 15_000L)
            return
        }
        EmergencyPass.finish(context)
        val prefs = context.getSharedPreferences("sakina", Context.MODE_PRIVATE)
        val until = prefs.getLong("lock_until", 0L)
        if (until <= System.currentTimeMillis()) return
        prefs.edit().putBoolean("returned_from_pass", true).apply()
        startLock(
            context,
            Intent(context, LockActivity::class.java)
                .putExtra("lock_until", until)
                .putExtra("night", prefs.getBoolean("lock_is_night", false))
        )
    }

    private fun handleUnlock(context: Context) {
        val prefs = context.getSharedPreferences("sakina", Context.MODE_PRIVATE)
        val until = prefs.getLong("lock_until", 0L)
        if (until > System.currentTimeMillis()) {
            Scheduler.scheduleUnlock(context, until)
            return
        }
        prefs.edit().putLong("lock_until", 0L).putBoolean("lock_is_night", false).apply()
        Scheduler.cancelRecheck(context)
        Scheduler.cancelWatchdog(context)
        Commitment.record(context)
        postNotification(context, context.getString(R.string.notif_unlocked_title), context.getString(R.string.notif_unlocked_body), Intent(context, MainActivity::class.java), 7101)
    }

    private fun restoreLock(context: Context) {
        val prefs = context.getSharedPreferences("sakina", Context.MODE_PRIVATE)
        val until = prefs.getLong("lock_until", 0L)
        if (until <= System.currentTimeMillis()) return
        // During an emergency pass the lock stays out of the way, so the dialer
        // the owner opened is not covered by the screen coming back.
        if (System.currentTimeMillis() < prefs.getLong("leave_until", 0L)) return
        Scheduler.scheduleUnlock(context, until)
        val night = prefs.getBoolean("lock_is_night", false)
        postNotification(
            context,
            if (night) context.getString(R.string.notif_lock_night_title)
            else context.getString(R.string.notif_lock_prayer_title),
            context.getString(R.string.notif_still_locked_body),
            Intent(context, LockActivity::class.java).putExtra("night", night).putExtra("lock_until", until),
            if (night) 7202 else 7201
        )
    }

    private fun ensureChannel(context: Context, manager: NotificationManager) {
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel("sakina_lock", context.getString(R.string.notif_channel_name), NotificationManager.IMPORTANCE_HIGH).apply {
                    description = context.getString(R.string.notif_channel_desc)
                    lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
                }
            )
        }
    }

    private fun postNotification(
        context: Context,
        title: String,
        body: String,
        target: Intent,
        id: Int,
        countdownMinutes: Int = 0
    ) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel(context, manager)
        target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pending = PendingIntent.getActivity(context, id, target, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val builder = NotificationCompat.Builder(context, "sakina_lock")
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setFullScreenIntent(pending, id != 7101)
            .setContentIntent(pending)
            .setAutoCancel(id == 7101)
        if (countdownMinutes > 0) {
            builder.setWhen(System.currentTimeMillis() + countdownMinutes * 60_000L)
                .setUsesChronometer(true).setChronometerCountDown(true)
        }
        try {
            NotificationManagerCompat.from(context).notify(id, builder.build())
        } catch (_: SecurityException) {
        }
    }
}
