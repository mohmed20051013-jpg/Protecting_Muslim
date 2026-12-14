package com.sakina.app

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import org.junit.Rule
import org.junit.Test

class SizeProbeTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(locale = "ar"),
        theme = "android:Theme.Material.NoActionBar"
    )

    @Test
    fun probe() {
        paparazzi.snapshot(name = "probe-1x") { SnapshotLockScreen() }
        paparazzi.unsafeUpdateConfig(
            deviceConfig = DeviceConfig.PIXEL_5.copy(screenWidth = 2160, screenHeight = 4680, locale = "ar")
        )
        paparazzi.snapshot(name = "probe-2x") { SnapshotLockScreen() }
    }
}
