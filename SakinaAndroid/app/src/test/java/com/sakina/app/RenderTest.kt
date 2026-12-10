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
    fun eveningLight() {
        paparazzi.snapshot(name = "evening-light") { SnapshotEveningList(dark = false) }
    }

    @Test
    fun eveningDark() {
        paparazzi.snapshot(name = "evening-dark") { SnapshotEveningList(dark = true) }
    }

    @Test
    fun adhkarHomeLight() {
        paparazzi.snapshot(name = "adhkar-home-light") { SnapshotAdhkarHome(dark = false) }
    }

    @Test
    fun adhkarHomeDark() {
        paparazzi.snapshot(name = "adhkar-home-dark") { SnapshotAdhkarHome(dark = true) }
    }

    @Test
    fun secretKeyFields() {
        paparazzi.snapshot(name = "secret-key") { SnapshotSecretKey() }
    }

    @Test
    fun readinessDoneLight() {
        paparazzi.snapshot(name = "readiness-done-light") { SnapshotReadinessCard(dark = false, done = true) }
    }

    @Test
    fun readinessDoneDark() {
        paparazzi.snapshot(name = "readiness-done-dark") { SnapshotReadinessCard(dark = true, done = true) }
    }

    @Test
    fun readinessWordLight() {
        paparazzi.snapshot(name = "readiness-word-light") { SnapshotReadinessCard(dark = false, done = false) }
    }

    @Test
    fun readinessWordDark() {
        paparazzi.snapshot(name = "readiness-word-dark") { SnapshotReadinessCard(dark = true, done = false) }
    }

    @Test
    fun compassOnTarget() {
        paparazzi.snapshot(name = "compass-on") { SnapshotCompass(dark = true, onTarget = true) }
    }

    @Test
    fun headerLight() {
        paparazzi.snapshot(name = "header-light") { SnapshotHeader(dark = false) }
    }

    @Test
    fun headerDark() {
        paparazzi.snapshot(name = "header-dark") { SnapshotHeader(dark = true) }
    }

    @Test
    fun languagePicker() {
        paparazzi.snapshot(name = "language-picker") { SnapshotLanguage() }
    }

    @Test
    fun dhikrLayers() {
        paparazzi.snapshot(name = "dhikr-layers") { SnapshotDhikrLayers() }
    }

    @Test
    fun mockPhones() {
        paparazzi.snapshot(name = "mock-phones") { SnapshotMockPhones() }
    }
}
