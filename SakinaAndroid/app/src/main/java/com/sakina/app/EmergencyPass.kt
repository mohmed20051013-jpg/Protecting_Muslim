package com.sakina.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

/**
 * The five minutes a person gets after leaving the lock for an emergency call.
 *
 * The countdown is a notification with the system's own chronometer, so it keeps
 * counting while they are inside the dialer, where this app cannot draw. When it
 * reaches zero the lock comes back; a call that is still up is never cut, so the
 * return waits for the line to clear and says so.
 */
object EmergencyPass {
    const val MINUTES = 5
    const val MILLIS = MINUTES * 60_000L
    const val MIN_CALL_MINUTES = 1
    const val MAX_CALL_MINUTES = 60

    /** How long the call may run. Five minutes until he sets his own length. */
    fun minutes(context: Context): Int =
        prefs(context).getInt("call_minutes", MINUTES).coerceIn(MIN_CALL_MINUTES, MAX_CALL_MINUTES)

    private const val CHANNEL = "sakina_pass"
    private const val NOTIFICATION_ID = 7300

    private fun prefs(context: Context) =
        context.getSharedPreferences("sakina", Context.MODE_PRIVATE)

    fun until(context: Context): Long = prefs(context).getLong("leave_until", 0L)

    fun remaining(context: Context): Long =
        (until(context) - System.currentTimeMillis()).coerceAtLeast(0L)

    /** Starts the pass, shows the countdown, and books the return to the lock. */
    fun start(context: Context): Long {
        val until = System.currentTimeMillis() + minutes(context) * 60_000L
        prefs(context).edit()
            .putLong("leave_until", until)
            .putBoolean("leave_used", true)
            .apply()
        show(context, until)
        Scheduler.scheduleEmergencyReturn(context, until)
        return until
    }

    /** The pass is over: nothing of it is left to count. */
    fun finish(context: Context) {
        prefs(context).edit().remove("leave_until").apply()
        cancel(context)
    }

    /** A call that is still up is never cut, so the return waits for it. */
    fun inCall(context: Context): Boolean = runCatching {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audio.mode == AudioManager.MODE_IN_CALL || audio.mode == AudioManager.MODE_IN_COMMUNICATION
    }.getOrDefault(false)

    /** The visible countdown: minutes and seconds, kept up to date by the system. */
    fun show(context: Context, until: Long, waiting: Boolean = false) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL,
                    context.getString(R.string.pass_channel),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = context.getString(R.string.pass_channel_note)
                }
            )
        }
        val open = PendingIntent.getActivity(
            context, NOTIFICATION_ID, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(
                if (waiting) context.getString(R.string.pass_in_call_title)
                else context.resources.getQuantityString(
                    R.plurals.pass_title, minutes(context), plainDigits(minutes(context))
                )
            )
            .setContentText(
                context.getString(if (waiting) R.string.pass_in_call_text else R.string.pass_text)
            )
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(open)
        if (!waiting) {
            // The system draws the countdown itself, so it keeps ticking in the shade.
            builder.setWhen(until).setUsesChronometer(true).setChronometerCountDown(true)
        }
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build()) }
    }

    fun cancel(context: Context) {
        runCatching { NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID) }
    }
}
