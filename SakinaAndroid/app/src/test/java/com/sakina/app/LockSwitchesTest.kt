package com.sakina.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The guard both ways. A normal install must behave exactly as it did before the
 * guard existed; as device owner the call button cannot be hidden, whatever the
 * stored preference says, and the exit switch is not affected.
 */
class LockSwitchesTest {

    @Test
    fun aNormalInstallCanHideTheCallButton() {
        assertTrue(LockSwitches.callHideAllowed(isDeviceOwner = false))
        assertTrue(LockSwitches.callButtonHidden(storedPreference = true, isDeviceOwner = false))
    }

    @Test
    fun deviceOwnerRefusesToHideTheCallButton() {
        assertFalse(LockSwitches.callHideAllowed(isDeviceOwner = true))
        assertFalse(LockSwitches.callButtonHidden(storedPreference = true, isDeviceOwner = true))
    }

    @Test
    fun aStoredChoiceThatWasNeverMadeStaysOff() {
        assertFalse(LockSwitches.callButtonHidden(storedPreference = false, isDeviceOwner = false))
        assertFalse(LockSwitches.callButtonHidden(storedPreference = false, isDeviceOwner = true))
    }
}
