package com.sakina.app

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import org.junit.Rule
import org.junit.Test

class RenderTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5,
        theme = "android:Theme.Material.NoActionBar"
    )

    @Test
    fun newPiecesDark() {
        paparazzi.snapshot(name = "pieces-dark") { SnapshotGallery(dark = true) }
    }

    @Test
    fun newPiecesLight() {
        paparazzi.snapshot(name = "pieces-light") { SnapshotGallery(dark = false) }
    }
}
