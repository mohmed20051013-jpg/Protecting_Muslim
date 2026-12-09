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
            Scheduler.ACTION_REFRESH -> Scheduler.scheduleAll(context)
            Scheduler.ACTION_NIGHT_PREP -> postNotification(
                context,
                "جلسة المجاهدة",
                "أمامك 40 دقيقة من الساعة 10:30 مساءً. تبدأ الحماية الساعة 11:10 مساءً حتى 11:59 صباحاً.",
                Intent(context, MainActivity::class.java),
                7102,
                countdownMinutes = ScheduleRules.NIGHT_GRACE_MIN
            )
            Scheduler.ACTION_LOCK, Scheduler.ACTION_NIGHT_LOCK -> startLock(context, intent)
            Scheduler.ACTION_UNLOCK -> handleUnlock(context)
            Scheduler.ACTION_RESTORE_LOCK -> restoreLock(context)
        }
    }

    private fun startLock(context: Context, intent: Intent) {
        val now = System.currentTimeMillis()
        val requestedUntil = intent.getLongExtra("lock_until", 0L)
        if (requestedUntil <= now) return // Ignore stale alarms; never create a new lock after its scheduled end.
        val prefs = context.getSharedPreferences("sakina", Context.MODE_PRIVATE)
        val until = maxOf(prefs.getLong("lock_until", 0L), requestedUntil)
        prefs.edit().putLong("lock_until", until).putBoolean("lock_is_night", intent.action == Scheduler.ACTION_NIGHT_LOCK).apply()
        Scheduler.scheduleUnlock(context, until)
        val night = intent.action == Scheduler.ACTION_NIGHT_LOCK
        postNotification(
            context,
            if (night) "الهاتف مغلق للتقوي على الطاعات" else "الهاتف مغلق للصلاة",
            if (night) "اترك هاتفك، واجعل وقتك فيما ينفعك." else "أقبل على صلاتك، نسأل الله القبول.",
            Intent(context, LockActivity::class.java).putExtra("night", night),
            if (night) 7202 else 7201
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
        Commitment.record(context)
        postNotification(context, "عاد هاتفك متاحاً", "انتهى وقت التركيز. تقبّل الله طاعتك.", Intent(context, MainActivity::class.java), 7101)
    }

    private fun restoreLock(context: Context) {
        val prefs = context.getSharedPreferences("sakina", Context.MODE_PRIVATE)
        val until = prefs.getLong("lock_until", 0L)
        if (until <= System.currentTimeMillis()) return
        Scheduler.scheduleUnlock(context, until)
        val night = prefs.getBoolean("lock_is_night", false)
        postNotification(context, if (night) "الهاتف مغلق للتقوي على الطاعات" else "الهاتف مغلق للصلاة",
            "فترة الحماية ما زالت نشطة.", Intent(context, LockActivity::class.java).putExtra("night", night), if (night) 7202 else 7201)
    }

    private fun postNotification(context: Context, title: String, body: String, target: Intent, id: Int, countdownMinutes: Int = 0) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(
            NotificationChannel("sakina_lock", "تنبيهات سكينة", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "تنبيهات مواقيت الصلاة وفترات التركيز"
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }
        )
        target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pending = PendingIntent.getActivity(context, id, target, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val builder = NotificationCompat.Builder(context, "sakina_lock")
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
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
        try { NotificationManagerCompat.from(context).notify(id, builder.build()) } catch (_: SecurityException) { }
    }
}
