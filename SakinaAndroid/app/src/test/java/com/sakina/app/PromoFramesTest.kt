package com.sakina.app

import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import org.junit.Rule
import org.junit.Test

/**
 * Frames for the promo, drawn from the app's own composables.
 *
 * These are renders of the real UI with the interaction driven by a script, not a
 * recording of a device: a render has no sensors and no taps of its own, so the state
 * that a finger or a magnetometer would change is passed in frame by frame.
 *
 * The range is given by PROMO_START and PROMO_END so one clip can be rendered in
 * chunks inside a single run of the build machine.
 */
class PromoFramesTest {

    @get:Rule
    val paparazzi = Paparazzi(
        // The default PIXEL_5 shape: 1080x2340 is 9:19.5, which Paparazzi renders at
        // 461x1000. That is the phone's real aspect, and one size for every clip.
        deviceConfig = DeviceConfig.PIXEL_5.copy(locale = "ar"),
        theme = "android:Theme.Material.NoActionBar"
    )

    private fun range(frames: Int): IntRange {
        val start = System.getProperty("promo.start")?.toIntOrNull() ?: 0
        val end = System.getProperty("promo.end")?.toIntOrNull() ?: (frames - 1)
        return start.coerceIn(0, frames - 1)..end.coerceIn(0, frames - 1)
    }

    /** Clip 2: the prayer times, scrolled, with today and the next prayer live. */
    @Test
    fun clip2PrayerTimes() {
        val fps = 30
        val frames = fps * 11
        for (frame in range(frames)) {
            val seconds = frame / fps
            // A slow scroll down and a small drift back up at the end, the way a hand
            // reads a card: 0 to 150 px over nine seconds.
            val scroll = when {
                seconds <= 9 -> seconds * 150 / 9
                else -> 150 - (seconds - 9) * 40
            }
            paparazzi.snapshot(name = String.format("clip2-%04d", frame)) {
                SnapshotPrayerTimes(scrollPx = scroll, secondsAhead = seconds)
            }
        }
    }

    /**
     * Clip 3: the adhkar section, one dhikr, the counter tapped up, then the next dhikr.
     * Each tap is held for a second and a half before the next one, so the number is
     * readable when the voiceover says it.
     */
    @Test
    fun clip3Azkar() {
        val fps = 30
        val frames = fps * 12
        val taps = listOf(75, 120, 165, 210) // 2.5s, 4.0s, 5.5s, 7.0s
        for (frame in range(frames)) {
            val inSection = frame < 45
            val nextDhikr = frame >= 285
            paparazzi.snapshot(name = String.format("clip3-%04d", frame)) {
                if (inSection) {
                    SnapshotAdhkarHome(dark = false)
                } else {
                    val tapped = taps.count { frame >= it }
                    val base = 9
                    val left = if (nextDhikr) 7 else (base - tapped).coerceAtLeast(1)
                    SnapshotDhikrPage(dark = false, indexOverride = if (nextDhikr) 1 else 0, left = left)
                }
            }
        }
    }

    /** Clip 5: the language screen, the marked language moving. */
    @Test
    fun clip4Language() {
        val fps = 30
        val frames = fps * 5
        for (frame in range(frames)) {
            val selected = if (frame < 60) Lang.AR else Lang.EG
            paparazzi.snapshot(name = String.format("clip4-%04d", frame)) {
                PromoTheme { LanguageScreen(selected = selected, onPick = {}) }
            }
        }
    }

    /** Clip 6: the appearance chips, the mode moving from automatic to dark. */
    @Test
    fun clip5Theme() {
        val fps = 30
        val frames = fps * 6
        for (frame in range(frames)) {
            val mode = when {
                frame < 75 -> 0
                frame < 110 -> 2
                else -> 1
            }
            paparazzi.snapshot(name = String.format("clip5-%04d", frame)) {
                PromoTheme { SnapshotThemeChips(modeIndex = mode, dark = false) }
            }
        }
    }

    // One still per second of state, not 30 identical frames per second: each file is a
    // different number, so a diff between consecutive frames always shows the change.

    /** The compass, a hand turning the phone: a slow, small turn, no spinning. */
    @Test
    fun seqQibla() {
        val angles = listOf(0f, 4f, 9f, 14f, 20f, 25f, 29f, 32f, 34f, 35f, 35f, 35f)
        for (second in angles.indices) {
            paparazzi.snapshot(name = String.format("seqqibla-%02d", second)) {
                SnapshotQibla(turnDegrees = angles[second])
            }
        }
    }

    /** Dua search, typed a letter at a time, with the result appearing. */
    @Test
    fun seqDuaSearch() {
        val typed = listOf("", "ر", "رب", "ربن", "ربنا", "ربنا", "ربنا", "ربنا")
        for (second in typed.indices) {
            paparazzi.snapshot(name = String.format("seqdua-%02d", second)) {
                SnapshotDuasSearch(query = typed[second])
            }
        }
    }

    /** The offline download running: the bar and the megabytes move every second. */
    @Test
    fun seqOfflineDownload() {
        val surahs = listOf(
            SurahInfo(1, "الفاتحة", "Meccan", 7, 1, 1),
            SurahInfo(2, "البقرة", "Medinan", 286, 2, 49),
            SurahInfo(3, "آل عمران", "Medinan", 200, 50, 76),
            SurahInfo(4, "النساء", "Medinan", 176, 77, 106)
        )
        val total = 14_800_000L
        val perSecond = 620_000L
        for (second in 0..9) {
            val done = (second * 200 / 9).coerceAtMost(200)
            val bytes = (perSecond * second).coerceAtMost(total)
            paparazzi.snapshot(name = String.format("seqoffline-%02d", second)) {
                PromoTheme {
                    QuranOfflineContent(
                        reciter = Reciter.ALAFASY, surahs = surahs, picked = setOf(3),
                        sizes = mapOf(3 to total), onPhone = setOf(2), busy = "آل عمران",
                        ayahDone = done, ayahTotal = 200, bytesNow = bytes, bytesTotal = total,
                        etaSeconds = ((total - bytes) / perSecond).toInt().coerceAtLeast(1),
                        measured = 1, message = "",
                        onPick = {}, onReciter = {}, onDelete = {}, onBack = {}, onStart = {}
                    )
                }
            }
        }
    }

    /** The sheikhs he downloaded for, then the surahs of the one he taps. */
    @Test
    fun seqSheikhList() {
        val saved = linkedMapOf(
            Reciter.ALAFASY to listOf(
                SurahInfo(2, "البقرة", "Medinan", 286, 2, 49),
                SurahInfo(18, "الكهف", "Meccan", 110, 293, 304)
            ),
            Reciter.SUDAIS to listOf(SurahInfo(36, "يس", "Meccan", 83, 440, 445)),
            Reciter.HUSARY to listOf(
                SurahInfo(1, "الفاتحة", "Meccan", 7, 1, 1),
                SurahInfo(55, "الرحمن", "Medinan", 78, 531, 534),
                SurahInfo(67, "الملك", "Meccan", 30, 562, 564)
            )
        )
        for (second in 0..5) {
            paparazzi.snapshot(name = String.format("seqsheikh-%02d", second)) {
                PromoTheme {
                    if (second < 3) {
                        androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().padding(14.dp)) {
                            QuranOfflineTab(saved = saved, onSheikh = {})
                        }
                    } else {
                        QuranSheikhDownloads(
                            reciter = Reciter.ALAFASY,
                            surahs = saved[Reciter.ALAFASY].orEmpty(),
                            onOpen = {}, onBack = {}
                        )
                    }
                }
            }
        }
    }

    /** The listening beat: the reader with the ayah highlight and the player bar. */
    @Test
    fun seqPlayer() {
        for (second in 0..7) {
            paparazzi.snapshot(name = String.format("seqplayer-%02d", second)) {
                PromoTheme {
                    androidx.compose.foundation.layout.Column(Modifier.fillMaxSize()) {
                        androidx.compose.foundation.layout.Box(Modifier.weight(1f)) {
                            SnapshotQuranReader(surah = 112, ayah = 1 + (second / 4), tafsir = false)
                        }
                        PlayerBarContent(
                            playing = second >= 1,
                            onStop = {}, onPrevious = {}, onPlay = {}, onNext = {}
                        )
                    }
                }
            }
        }
    }

    /** The tafsir panel opened on an ayah. */
    @Test
    fun seqTafsir() {
        for (second in 0..5) {
            paparazzi.snapshot(name = String.format("seqtafsir-%02d", second)) {
                SnapshotQuranReader(surah = 112, ayah = 1, tafsir = second >= 2)
            }
        }
    }

    /** The commitment card, scrolled so the days and the record come into view. */
    @Test
    fun seqCommit() {
        for (second in 0..5) {
            paparazzi.snapshot(name = String.format("seqcommit-%02d", second)) {
                SnapshotCommit(scroll = second * 90)
            }
        }
    }

    /** The onboarding city step, and the closing card. */
    @Test
    fun seqOnboardCity() {
        for (second in 0..4) {
            paparazzi.snapshot(name = String.format("seqcity-%02d", second)) {
                SnapshotOnboardCity()
            }
        }
    }

    @Test
    fun seqLogoCard() {
        for (second in 0..4) {
            paparazzi.snapshot(name = String.format("seqlogo-%02d", second)) {
                PromoTheme { SnapshotLogoCard() }
            }
        }
    }

    @Test
    fun seqLock() {
        for (second in 0..11) {
            val remaining = 22L * 60L * 1000L + 40L * 1000L - second * 1000L
            paparazzi.snapshot(name = String.format("seqlock-%02d", second)) {
                SnapshotLockScreen(remaining = remaining)
            }
        }
    }

    @Test
    fun seqPrayer() {
        for (second in 0..10) {
            paparazzi.snapshot(name = String.format("seqprayer-%02d", second)) {
                SnapshotPrayerTimes(scrollPx = 0, secondsAhead = second)
            }
        }
    }

    @Test
    fun seqAzkar() {
        // The counter is what he watches: 9, 8, 7, 6, 5, then the next dhikr from 7.
        val counts = listOf(9, 9, 8, 7, 6, 5, 7, 7, 7, 7, 7, 7)
        for (second in counts.indices) {
            val nextDhikr = second >= 6
            paparazzi.snapshot(name = String.format("seqazkar-%02d", second)) {
                SnapshotDhikrPage(dark = false, indexOverride = if (nextDhikr) 1 else 0, left = counts[second])
            }
        }
    }

    @Test
    fun seqNotification() {
        // The card, then the settings screen with its switch, so the beat has both.
        for (second in 0..9) {
            paparazzi.snapshot(name = String.format("seqnotif-%02d", second)) {
                PromoTheme {
                    if (second < 5) {
                        androidx.compose.foundation.layout.Column(
                            androidx.compose.ui.Modifier.padding(14.dp)
                        ) {
                            SnapshotOngoingNotificationV2(english = false, dark = false, shadeLabel = false)
                        }
                    } else {
                        androidx.compose.foundation.layout.Column(
                            androidx.compose.ui.Modifier.padding(14.dp)
                        ) {
                            SnapshotOngoingSetting(on = second >= 7, dark = false)
                        }
                    }
                }
            }
        }
    }

    @Test
    fun seqLanguage() {
        val chosen = listOf(Lang.AR, Lang.AR, Lang.EG, Lang.EG, Lang.EG, Lang.EN, Lang.EN, Lang.EN)
        for (second in chosen.indices) {
            paparazzi.snapshot(name = String.format("seqlang-%02d", second)) {
                PromoTheme { LanguageScreen(selected = chosen[second], onPick = {}) }
            }
        }
    }

    @Test
    fun seqTheme() {
        val modes = listOf(0, 0, 0, 2, 2, 2, 1, 1)
        for (second in modes.indices) {
            paparazzi.snapshot(name = String.format("seqtheme-%02d", second)) {
                PromoTheme { SnapshotThemeChips(modeIndex = modes[second], dark = false) }
            }
        }
    }

    /** Clip 1: the protection starting, the lock screen up with its countdown running. */
    @Test
    fun clip1LockScreen() {
        val fps = 30
        val frames = fps * 12
        for (frame in range(frames)) {
            val elapsedMs = frame * 1000L / fps
            val remaining = 22L * 60L * 1000L + 40L * 1000L - elapsedMs
            paparazzi.snapshot(name = String.format("clip1-%04d", frame)) {
                SnapshotLockScreen(remaining = remaining)
            }
        }
    }
}

/** The app's own brand and direction, without borrowing the other test class's helper. */
@androidx.compose.runtime.Composable
private fun PromoTheme(content: @androidx.compose.runtime.Composable () -> Unit) {
    androidx.compose.material3.MaterialTheme(colorScheme = schemeFor(AppTheme.SAKINA, false)) {
        androidx.compose.material3.Surface(color = androidx.compose.material3.MaterialTheme.colorScheme.background) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Rtl
            ) { content() }
        }
    }
}
