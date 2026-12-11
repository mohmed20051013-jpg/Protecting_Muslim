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
    /** The tick that keeps the number current while the card is on. */
    const val ACTION_TICK = "com.sakina.app.ONGOING_TICK"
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

        val arabic = LangStore.chosen(context)?.rtl ?: true
        // Two layouts, chosen by language, so the order is the same on every phone no
        // matter how the system lays out a RemoteViews.
        val views = RemoteViews(
            context.packageName,
            if (arabic) R.layout.notification_ongoing_rtl else R.layout.notification_ongoing
        )
        views.setInt(
            R.id.notif_root, "setBackgroundResource",
            if (night) R.drawable.notif_card_dark else R.drawable.notif_card_light
        )
        // Right to left on an Arabic phone, so the badge leads and the number trails,
        // exactly as in the design he approved. Set here rather than in the layout so
        // it cannot depend on which locale SystemUI happens to run in.
        views.setTextViewText(R.id.notif_app, context.getString(R.string.app_name))
        views.setTextColor(R.id.notif_app, muted)
        views.setTextViewText(R.id.notif_prayer, context.getString(next.first.label))
        views.setTextColor(R.id.notif_prayer, onCard)
        views.setTextViewText(R.id.notif_hijri, Hijri.today(context).text(context))
        views.setTextColor(R.id.notif_hijri, muted)
        views.setTextViewText(R.id.notif_remaining_label, context.getString(R.string.notif_remaining_label))
        views.setTextColor(R.id.notif_remaining_label, muted)
        // The number is ours, in Latin digits like the rest of the app: a Chronometer
        // would follow the phone's own digits (٥٨:٠٠ on an Arabic phone) and he asked
        // for the form he approved. It is refreshed whenever the card is rebuilt.
        views.setTextViewText(R.id.notif_countdown, countdownText(next.second - System.currentTimeMillis()))
        views.setTextColor(R.id.notif_countdown, accent)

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
        scheduleTick(context)
    }

    /** 00:58 in Latin digits, whatever the phone's own numerals are. */
    fun countdownText(millisLeft: Long): String {
        val minutes = (millisLeft / 60_000L).coerceAtLeast(0L)
        return String.format(java.util.Locale.US, "%02d:%02d", minutes / 60, minutes % 60)
    }

    /**
     * One tick a minute while the card is on, because the number is drawn by us in
     * Latin digits rather than by a Chronometer that would follow the phone's own
     * numerals. This is exactly the cost the settings screen warns about, and it
     * stops the moment he turns the card off.
     */
    fun scheduleTick(context: Context) {
        if (!enabled(context)) return
        val manager = context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
        val next = PendingIntent.getBroadcast(
            context, 7412,
            Intent(context, AlarmReceiver::class.java).setAction(ACTION_TICK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val at = System.currentTimeMillis() + 60_000L
        // Xiaomi and friends can refuse exact alarms. Then the tick is inexact rather
        // than missing: the card still gets redrawn, and it is redrawn again every time
        // he opens the app, so the number is never a value nobody measured.
        val exact = android.os.Build.VERSION.SDK_INT < 31 || manager.canScheduleExactAlarms()
        runCatching {
            when {
                exact && android.os.Build.VERSION.SDK_INT >= 23 ->
                    manager.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, at, next)
                exact -> manager.setExact(android.app.AlarmManager.RTC_WAKEUP, at, next)
                else -> manager.setAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, at, next)
            }
        }
    }

    fun cancel(context: Context) {
        runCatching {
            val manager = context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
            manager.cancel(
                PendingIntent.getBroadcast(
                    context, 7412,
                    Intent(context, AlarmReceiver::class.java).setAction(ACTION_TICK),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
        }
        runCatching { NotificationManagerCompat.from(context).cancel(ID) }
    }
}
