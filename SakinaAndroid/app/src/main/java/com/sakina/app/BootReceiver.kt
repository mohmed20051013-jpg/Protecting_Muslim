package com.sakina.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        PrayerCalendar.ensure(context)
        Scheduler.scheduleAll(context)
        Scheduler.scheduleRecheck(context)
        val restore = Intent(context, AlarmReceiver::class.java).setAction(Scheduler.ACTION_RESTORE_LOCK)
        context.sendBroadcast(restore)
    }
}
