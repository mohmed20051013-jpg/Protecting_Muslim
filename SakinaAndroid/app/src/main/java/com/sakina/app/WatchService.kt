package com.sakina.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Android 14 and later can refuse exact alarms, and an inexact alarm is only a
 * promise to try: the system may hold it back for a quarter of an hour, which
 * for a prayer window is the whole prayer. While the permission is refused this
 * service stays in the foreground and counts the minutes itself, so the lock
 * still starts on time. It shuts itself down the moment exact alarms are allowed
 * again, and it never runs when there is nothing to wait for.
 */
class WatchService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "حارس المواعيد", NotificationManager.IMPORTANCE_MIN).apply {
                description = "يبقي سكينة مستيقظة حتى تبدأ نافذة الصلاة"
                setShowBadge(false)
            }
        )
        startForeground(
            NOTIFICATION_ID,
            NotificationCompat.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
                .setContentTitle("سكينة تحرس المواعيد")
                .setContentText("الحماية تبدأ في وقتها حتى لو رفض الهاتف المنبهات الدقيقة")
                .setOngoing(true)
                .setSilent(true)
                .setPriority(NotificationCompat.PRIORITY_MIN)
                .setContentIntent(
                    PendingIntent.getActivity(
                        this, 0, Intent(this, MainActivity::class.java),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                )
                .build()
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // The owner's key can still be saving when the app first opens, so a
        // missing key is not a reason to stop watching; it is checked again at
        // the moment the lock would start.
        if (Scheduler.exactAlarmsAllowed(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        scope.launch {
            while (isActive) {
                // A phone that was off, or that just came back, can wake up inside
                // a prayer window. If the owner has not already opened that window
                // with their key, the lock starts now instead of waiting a day.
                val current = Scheduler.currentWindow(this@WatchService)
                val prefs = getSharedPreferences("sakina", MODE_PRIVATE)
                val dismissed = prefs.getLong("dismissed_end", 0L)
                if (current != null && current.end > dismissed &&
                    !Scheduler.exactAlarmsAllowed(this@WatchService) &&
                    SecretKey.hasKey(this@WatchService) &&
                    prefs.getLong("lock_until", 0L) <= System.currentTimeMillis()
                ) {
                    android.util.Log.i("SakinaLock", "watch: the window is already open, starting ${current.title}")
                    sendBroadcast(
                        Intent(this@WatchService, AlarmReceiver::class.java)
                            .setAction(current.action)
                            .putExtra("lock_until", current.end)
                            .putExtra("title", current.title)
                    )
                    delay(60_000L)
                    continue
                }
                val next = Scheduler.nextWindow(this@WatchService)
                // A skipped window is a failure nobody would ever see, so the
                // reason it was skipped is written down.
                if (current != null) {
                    android.util.Log.i(
                        "SakinaLock",
                        "watch: window ${current.title} open until ${current.end}, key=" +
                            SecretKey.hasKey(this@WatchService) +
                            " exact=" + Scheduler.exactAlarmsAllowed(this@WatchService) +
                            " dismissed=" + dismissed +
                            " lock_until=" + prefs.getLong("lock_until", 0L)
                    )
                }
                if (next == null) {
                    delay(10 * 60_000L)
                    continue
                }
                android.util.Log.i("SakinaLock", "watch: next ${next.title} in ${(next.start - System.currentTimeMillis()) / 1000}s")
                // Short slices rather than one long sleep: the wall clock can be
                // changed under us, and a monotonic sleep would ignore that.
                var wait = next.start - System.currentTimeMillis()
                while (wait > 0L && isActive) {
                    delay(minOf(wait, 15_000L))
                    wait = next.start - System.currentTimeMillis()
                }
                if (!Scheduler.exactAlarmsAllowed(this@WatchService) && SecretKey.hasKey(this@WatchService)) {
                    android.util.Log.i("SakinaLock", "watch: starting ${next.title}")
                    sendBroadcast(
                        Intent(this@WatchService, AlarmReceiver::class.java)
                            .setAction(next.action)
                            .putExtra("lock_until", next.end)
                            .putExtra("title", next.title)
                    )
                }
                // The window it just opened is the next thing to watch for, so
                // the loop moves on rather than firing twice.
                delay(90_000L)
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "sakina_watch"
        private const val NOTIFICATION_ID = 7401

        fun start(context: Context) {
            runCatching {
                ContextCompat.startForegroundService(context, Intent(context, WatchService::class.java))
            }
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, WatchService::class.java)) }
        }
    }
}
