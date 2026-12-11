package com.sakina.app

import android.app.admin.DevicePolicyManager
import android.content.Context

/**
 * The two switches that hide the lock screen's buttons, and the one case where
 * hiding is refused.
 *
 * As device owner the app runs the lock as a true kiosk: the shade, the recents
 * and the power menu are suppressed by Android itself. Hiding the call button
 * there would leave a phone that cannot be unlocked without the secret key and
 * cannot call anyone either, so the switch refuses and the button stays. On a
 * normal install nothing changes: both switches do what they always did.
 */
object LockSwitches {

    fun isDeviceOwner(context: Context): Boolean = runCatching {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        dpm.isDeviceOwnerApp(context.packageName)
    }.getOrDefault(false)

    /** Whether the call button may be hidden at all on this phone. */
    fun callHideAllowed(isDeviceOwner: Boolean): Boolean = !isDeviceOwner

    /**
     * Whether the call button is actually hidden. The stored preference is kept
     * as it is, so a phone that stops being device owner gets his old choice back,
     * but it is not obeyed while the app owns the device.
     */
    fun callButtonHidden(storedPreference: Boolean, isDeviceOwner: Boolean): Boolean =
        storedPreference && callHideAllowed(isDeviceOwner)
}
