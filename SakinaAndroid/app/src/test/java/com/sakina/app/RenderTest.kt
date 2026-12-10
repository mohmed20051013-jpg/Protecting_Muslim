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
    fun piecesDark() {
        paparazzi.snapshot(name = "pieces-dark") { SnapshotGallery(dark = true) }
    }

    @Test
    fun piecesLight() {
        paparazzi.snapshot(name = "pieces-light") { SnapshotGallery(dark = false) }
    }

    @Test
    fun compassDark() {
        paparazzi.snapshot(name = "compass-dark") { SnapshotCompass(dark = true) }
    }

    @Test
    fun compassLight() {
        paparazzi.snapshot(name = "compass-light") { SnapshotCompass(dark = false) }
    }

    @Test
    fun nightLight() {
        paparazzi.snapshot(name = "night-light") { SnapshotNightCard(dark = false) }
    }

    @Test
    fun nightDark() {
        paparazzi.snapshot(name = "night-dark") { SnapshotNightCard(dark = true) }
    }

    @Test
    fun guideLight() {
        paparazzi.snapshot(name = "guide-light") { SnapshotGuide(dark = false) }
    }

    @Test
    fun guideDark() {
        paparazzi.snapshot(name = "guide-dark") { SnapshotGuide(dark = true) }
    }

    @Test
    fun compassOnTarget() {
        paparazzi.snapshot(name = "compass-on") { SnapshotCompass(dark = true, onTarget = true) }
    }
}
