package com.sakina.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        android.util.Log.i("SakinaLock", "boot: ${intent.action}")
        rearm(context)
    }

    companion object {
        /**
         * The phone has started, or its owner has just unlocked it, or the clock
         * has changed: either way the app has to be armed again, and a window
         * that is already running has to come back. Nothing here needs the
         * screen, so it is safe to run from any of those broadcasts.
         */
        fun rearm(context: Context) {
            PrayerCalendar.ensure(context)
            // The shade card is rebuilt after a reboot too, so a restart does not leave
            // him without the countdown he had before it.
            runCatching { OngoingNotification.update(context) }
            Scheduler.scheduleAll(context)
            Scheduler.scheduleRecheck(context)
            // A reboot, a clock change or an app update can land inside a window
            // whose start alarm has already passed: the window is still running.
            if (Scheduler.restoreActiveWindow(context)) {
                android.util.Log.i("SakinaLock", "boot: a window is open, the lock is coming back")
                return
            }
            android.util.Log.i("SakinaLock", "boot: re-armed, no window open right now")
            context.sendBroadcast(
                Intent(context, AlarmReceiver::class.java).setAction(Scheduler.ACTION_RESTORE_LOCK)
            )
        }
    }
}
