package com.sakina.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Debug builds only. It lets a test harness ask the app to re-arm itself the way
 * the system does when a phone finishes starting and the owner unlocks it, so
 * the "after a reboot the lock comes back" path can be checked on an emulator.
 * The real boot receiver stays unexported, and release builds never include this.
 */
class RearmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        android.util.Log.i("SakinaLock", "rearm: asked to re-arm by ${intent.action}")
        BootReceiver.rearm(context)
    }
}
