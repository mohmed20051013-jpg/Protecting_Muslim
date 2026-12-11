package com.sakina.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.time.LocalDate
import java.time.LocalTime

/**
 * The card that sits in the shade all day: the next prayer, its countdown, and the
 * Hijri date.
 *
 * The countdown is a Chronometer set to the prayer's own time with
 * setChronometerCountDown, so Android ticks it without waking the app and without a
 * single alarm. The notification is ongoing (it cannot be swiped away), silent, and
 * opens the prayer screen when tapped.
 */
object OngoingNotification {

    const val ID = 7411
    private const val CHANNEL = "sakina_ongoing"

    /** On unless he turns it off; never posted when the phone refuses notifications. */
    fun enabled(context: Context): Boolean =
        context.getSharedPreferences("sakina", Context.MODE_PRIVATE)
            .getBoolean("ongoing_notif", true) && Notifications.allowed(context)

    /** The prayer it counts down to, and the moment it lands. */
    fun nextPrayer(context: Context, now: Long = System.currentTimeMillis()): Pair<Prayer, Long>? {
        val zone = PrayerCalculator.zone
        val today = LocalDate.now(zone)
        val candidates = buildList {
            for (offset in 0L..2L) {
                val date = today.plusDays(offset)
                val times = runCatching { PrayerCalendar.get(context, date) }.getOrNull() ?: continue
                val minutes = mapOf(
                    Prayer.FAJR to times.fajr,
                    Prayer.DHUHR to times.dhuhr,
                    Prayer.ASR to times.asr,
                    Prayer.MAGHRIB to times.maghrib,
                    Prayer.ISHA to times.isha
                )
                minutes.forEach { (prayer, minute) ->
                    val at = date.atTime(LocalTime.of(minute / 60, minute % 60)).atZone(zone).toInstant().toEpochMilli()
                    if (at > now) add(prayer to at)
                }
            }
        }
        return candidates.minByOrNull { it.second }
    }

    fun update(context: Context) {
        if (!enabled(context)) { cancel(context); return }
        val next = nextPrayer(context) ?: return
        val night = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val onCard = if (night) Color.parseColor("#F3EFE2") else Color.parseColor("#14332A")
        val muted = if (night) Color.parseColor("#A9BDB3") else Color.parseColor("#5B6B63")
        val accent = if (night) Color.parseColor("#E0C77E") else Color.parseColor("#8C6F2E")

        val views = RemoteViews(context.packageName, R.layout.notification_ongoing)
        views.setInt(
            R.id.notif_root, "setBackgroundResource",
            if (night) R.drawable.notif_card_dark else R.drawable.notif_card_light
        )
        views.setTextViewText(R.id.notif_app, context.getString(R.string.app_name))
        views.setTextColor(R.id.notif_app, muted)
        views.setTextViewText(R.id.notif_prayer, context.getString(next.first.label))
        views.setTextColor(R.id.notif_prayer, onCard)
        views.setTextViewText(R.id.notif_hijri, Hijri.today(context).text(context))
        views.setTextColor(R.id.notif_hijri, muted)
        views.setTextViewText(R.id.notif_remaining_label, context.getString(R.string.notif_remaining_label))
        views.setTextColor(R.id.notif_remaining_label, muted)
        views.setTextColor(R.id.notif_countdown, accent)
        if (Build.VERSION.SDK_INT >= 24) {
            views.setChronometerCountDown(R.id.notif_countdown, true)
        }
        // A Chronometer counts from the phone's uptime, not from the wall clock: the
        // base has to be "uptime now + the time left", or it prints absolute hours.
        val left = (next.second - System.currentTimeMillis()).coerceAtLeast(0L)
        views.setChronometer(
            R.id.notif_countdown,
            android.os.SystemClock.elapsedRealtime() + left,
            null,
            true
        )

        val open = PendingIntent.getActivity(
            context, 7411,
            Intent(context, MainActivity::class.java)
                .putExtra("screen", "prayer")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setCustomContentView(views)
            .setCustomBigContentView(views)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setOngoing(true)
            .setSilent(true)
            .setShowWhen(false)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(open)

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL, context.getString(R.string.notif_ongoing_title), NotificationManager.IMPORTANCE_LOW)
            channel.setShowBadge(false)
            channel.setSound(null, null)
            channel.enableVibration(false)
            manager.createNotificationChannel(channel)
        }
        runCatching { NotificationManagerCompat.from(context).notify(ID, builder.build()) }
    }

    fun cancel(context: Context) {
        runCatching { NotificationManagerCompat.from(context).cancel(ID) }
    }
}
