package com.sakina.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        PrayerCalendar.ensure(context)
        Scheduler.scheduleAll(context)
        Scheduler.scheduleRecheck(context)
        // A reboot, a clock change or an app update can land inside a window whose
        // start alarm has already passed: the window itself is still running.
        if (Scheduler.restoreActiveWindow(context)) {
            android.util.Log.i("SakinaLock", "boot: a window is open, the lock is coming back")
            return
        }
        android.util.Log.i("SakinaLock", "boot: re-armed, no window open right now")
        val restore = Intent(context, AlarmReceiver::class.java).setAction(Scheduler.ACTION_RESTORE_LOCK)
        context.sendBroadcast(restore)
    }
}
