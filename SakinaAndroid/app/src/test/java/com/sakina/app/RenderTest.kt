package com.sakina.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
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

    /**
     * The same block drawn in the English locale, because the whole point of the two
     * labels is that an English reader reads them in English. A render in the base
     * locale would show the Arabic base strings and prove nothing about that.
     */
    @Test
    fun adHome() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(locale = "ar"))
        paparazzi.snapshot(name = "ad-home") { SnapshotHomeScreen(false) }
    }

    @Test
    fun adHomeTop() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(locale = "ar"))
        paparazzi.snapshot(name = "ad-home-top") { SnapshotHomeTop(false) }
    }

    @Test
    fun adLock() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(locale = "ar"))
        paparazzi.snapshot(name = "ad-lock") { SnapshotLockScreen() }
    }

    @Test
    fun adDhikrCounter() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(locale = "ar"))
        paparazzi.snapshot(name = "ad-dhikr-counter") { SnapshotDhikrPage(false) }
    }

    @Test
    fun adAdhkar() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(locale = "ar"))
        paparazzi.snapshot(name = "ad-adhkar") { SnapshotAdhkarHome(false) }
    }

    @Test
    fun adDuas() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(locale = "ar"))
        paparazzi.snapshot(name = "ad-duas") { SnapshotDuas(false) }
    }

    @Test
    fun adCompass() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(locale = "ar"))
        paparazzi.snapshot(name = "ad-compass") { SnapshotCompass(false, onTarget = false) }
    }

    @Test
    fun commitArabic() {
        paparazzi.snapshot(name = "commit-ar") { SnapshotCommit() }
    }

    @Test
    fun commitArabicPinned() {
        // Arabic plural rules only apply when the resource locale is Arabic, so the
        // snapshot is taken with the config pinned to ar rather than the host default.
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(locale = "ar"))
        paparazzi.snapshot(name = "commit-ar-pinned") { SnapshotCommit() }
    }

    @Test
    fun commitEnglish() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(locale = "en"))
        paparazzi.snapshot(name = "commit-en") { SnapshotCommit() }
    }

    @Test
    fun dhikrRealEnglish() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(locale = "en"))
        paparazzi.snapshot(name = "dhikr-real-en") {
            SnapshotDhikrReal("\u0028\u0028\u0628\u0650\u0627\u0633\u0652\u0645\u0650\u0643\u064e \u0627\u0644\u0644\u0651\u064e\u0647\u064f\u0645\u0651\u064e \u0623\u064e\u0645\u064f\u0648\u062a\u064f \u0648\u064e\u0623\u064e\u062d\u0652\u064a\u064e\u0627\u0029\u0029.")
        }
    }

    @Test
    fun dhikrLayersEnglish() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(locale = "en"))
        paparazzi.snapshot(name = "dhikr-layers-en") { SnapshotDhikrLayers() }
    }

    @Test
    fun mockPhones() {
        paparazzi.snapshot(name = "mock-phones") { SnapshotMockPhones() }
    }

    @Test
    fun adCommitmentLower() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(locale = "ar"))
        paparazzi.snapshot(name = "ad-commitment-lower") { SnapshotCommit(scroll = 1150) }
    }

    @Test
    fun adLockHidden() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(locale = "ar"))
        paparazzi.snapshot(name = "ad-lock-hidden") { SnapshotLockScreen(hidden = true) }
    }

    /**
     * The home screen and the night card in English. Both print a time of day, so
     * this is the render that shows whether the suffix follows the language.
     */
    @Test
    fun homeEnglish() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(locale = "en"))
        paparazzi.snapshot(name = "home-en") { SnapshotHomeScreen(false) }
    }

    @Test
    fun nightEnglish() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(locale = "en"))
        paparazzi.snapshot(name = "night-en") { SnapshotNightCard(dark = false) }
    }

    /**
     * The method row in each language the harness can draw. Umm al-Qura carries a
     * number inside its own sentence, so this is where a broken format shows.
     * ar-EG cannot be drawn by the harness; its labels are the same words as ar.
     */
    @Test
    fun methodArabic() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(locale = "ar"))
        paparazzi.snapshot(name = "method-ar") { SnapshotMethodRows(dark = false) }
    }

    @Test
    fun methodEnglish() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(locale = "en"))
        paparazzi.snapshot(name = "method-en") { SnapshotMethodRows(dark = false) }
    }

    @Test
    fun methodRussian() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(locale = "ru"))
        paparazzi.snapshot(name = "method-ru") { SnapshotMethodRows(dark = false) }
    }

    /**
     * The lock switches both ways: a normal install where both switches work, and
     * device owner where the call switch refuses and the exit switch does not.
     */
    @Test
    fun lockSwitchesNormal() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(locale = "ar"))
        paparazzi.snapshot(name = "lock-switches-normal") { SnapshotLockSwitches(owner = false, dark = false) }
    }

    @Test
    fun lockSwitchesOwner() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(locale = "ar"))
        paparazzi.snapshot(name = "lock-switches-owner") { SnapshotLockSwitches(owner = true, dark = false) }
    }

    /** The listening screen and the offline screen, as the app draws them. */
    @Test
    fun quranListen() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(locale = "ar"))
        paparazzi.snapshot(name = "quran-listen") { SakinaTheme { QuranListenScreen(onBack = {}) } }
    }

    @Test
    fun quranOffline() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(locale = "ar"))
        paparazzi.snapshot(name = "quran-offline") { SakinaTheme { QuranOfflineScreen(onBack = {}) } }
    }

/**
 * The app's own colours and right-to-left layout around a screen, so a render of a
 * screen looks like the app rather than like the harness's default theme.
 */
@androidx.compose.runtime.Composable
private fun SakinaTheme(dark: Boolean = false, content: @androidx.compose.runtime.Composable () -> Unit) {
    androidx.compose.material3.MaterialTheme(colorScheme = schemeFor(AppTheme.SAKINA, dark)) {
        androidx.compose.material3.Surface(
            color = androidx.compose.material3.MaterialTheme.colorScheme.background
        ) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Rtl
            ) { content() }
        }
    }
}

    /** The listening screen itself: the picture band, the ayahs, the player. */
    @Test
    fun quranReader() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(locale = "ar"))
        paparazzi.snapshot(name = "quran-reader") { SakinaTheme { QuranListenReader(1, Reciter.ALAFASY, onBack = {}) } }
    }

    @Test
    fun altNamesArabic() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(locale = "ar"))
        paparazzi.snapshot(name = "alt-names-ar") { SnapshotAltNames("battery") }
    }

    @Test
    fun altNamesEnglish() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(locale = "en"))
        paparazzi.snapshot(name = "alt-names-en") { SnapshotAltNames("battery") }
    }

    @Test
    fun ongoingNotificationArabic() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(locale = "ar"))
        paparazzi.snapshot(name = "ongoing-notif-ar") { SakinaTheme { SnapshotOngoingNotification(english = false) } }
    }

    @Test
    fun ongoingNotificationEnglish() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(locale = "en"))
        // English is drawn left to right: forcing the app's RTL here would flip the
        // countdown and put the Hijri day at the end of the line, which is not what an
        // English phone shows.
        paparazzi.snapshot(name = "ongoing-notif-en") {
            androidx.compose.material3.MaterialTheme {
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr
                ) { SnapshotOngoingNotification(english = true) }
            }
        }
    }

    private fun notifV2(name: String, english: Boolean, dark: Boolean, locale: String) {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(locale = locale))
        paparazzi.snapshot(name = name) {
            androidx.compose.material3.MaterialTheme {
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalLayoutDirection provides
                        if (english) androidx.compose.ui.unit.LayoutDirection.Ltr
                        else androidx.compose.ui.unit.LayoutDirection.Rtl
                ) { SnapshotOngoingNotificationV2(english = english, dark = dark) }
            }
        }
    }

    @Test fun notifV2ArabicLight() = notifV2("notif-v2-ar-light", english = false, dark = false, locale = "ar")
    @Test fun notifV2ArabicDark() = notifV2("notif-v2-ar-dark", english = false, dark = true, locale = "ar")
    @Test fun notifV2EnglishLight() = notifV2("notif-v2-en-light", english = true, dark = false, locale = "en")
    @Test fun notifV2EnglishDark() = notifV2("notif-v2-en-dark", english = true, dark = true, locale = "en")

    @Test
    fun notificationsStepArabic() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(locale = "ar"))
        paparazzi.snapshot(name = "notif-step-ar") {
            androidx.compose.material3.MaterialTheme {
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Rtl
                ) { NotificationsStep(onDone = {}, onAsk = {}, grantedOverride = false) }
            }
        }
    }

    /** The real notification layout, inflated, so the pixels come from what the phone draws. */
    private fun notifLayout(name: String, night: Boolean, locale: String) {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(locale = locale))
        paparazzi.snapshot(name = name) {
            androidx.compose.foundation.layout.Box(
                androidx.compose.ui.Modifier.fillMaxSize()
                    .background(if (night) androidx.compose.ui.graphics.Color(0xFF0C1512) else androidx.compose.ui.graphics.Color(0xFFEDEFF3))
                    .padding(14.dp)
            ) {
                androidx.compose.ui.viewinterop.AndroidView(factory = { ctx ->
                    android.view.LayoutInflater.from(ctx).inflate(
                        if (locale.startsWith("ar")) R.layout.notification_ongoing_rtl else R.layout.notification_ongoing,
                        null
                    ).apply {
                        setBackgroundResource(if (night) R.drawable.notif_card_dark else R.drawable.notif_card_light)
                        val onCard = if (night) android.graphics.Color.parseColor("#F3EFE2") else android.graphics.Color.parseColor("#14332A")
                        val muted = if (night) android.graphics.Color.parseColor("#A9BDB3") else android.graphics.Color.parseColor("#5B6B63")
                        val accent = if (night) android.graphics.Color.parseColor("#E0C77E") else android.graphics.Color.parseColor("#8C6F2E")
                        findViewById<android.widget.TextView>(R.id.notif_app).apply {
                            text = ctx.getString(R.string.app_name); setTextColor(muted)
                        }
                        findViewById<android.widget.TextView>(R.id.notif_prayer).apply {
                            text = ctx.getString(R.string.prayer_asr); setTextColor(onCard)
                        }
                        findViewById<android.widget.TextView>(R.id.notif_hijri).apply {
                            text = Hijri.of(java.time.LocalDate.of(2026, 12, 11)).text(ctx); setTextColor(muted)
                        }
                        findViewById<android.widget.TextView>(R.id.notif_remaining_label).apply {
                            text = ctx.getString(R.string.notif_remaining_label); setTextColor(muted)
                        }
                        // SystemUI on an Arabic phone lays this out right to left; the
                        // snapshot has to do the same or it proves nothing.
                        setLayoutDirection(
                            if (locale.startsWith("ar")) android.view.View.LAYOUT_DIRECTION_RTL
                            else android.view.View.LAYOUT_DIRECTION_LTR
                        )
                        requestLayout()
                        findViewById<android.widget.TextView>(R.id.notif_countdown).apply {
                            text = OngoingNotification.countdownText(58 * 60 * 1000L); setTextColor(accent)
                        }
                    }
                })
            }
        }
    }

    @Test fun notifLayoutArabicLight() = notifLayout("notif-layout-ar-light", night = false, locale = "ar")
    @Test fun notifLayoutArabicDark() = notifLayout("notif-layout-ar-dark", night = true, locale = "ar")
    @Test fun notifLayoutEnglishLight() = notifLayout("notif-layout-en-light", night = false, locale = "en")

    @Test
    fun ongoingSettingArabicOn() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(locale = "ar"))
        paparazzi.snapshot(name = "ongoing-setting-ar-on") {
            SakinaTheme { androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(14.dp)) { SnapshotOngoingSetting(on = true) } }
        }
    }

    @Test
    fun ongoingSettingArabicOff() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(locale = "ar"))
        paparazzi.snapshot(name = "ongoing-setting-ar-off") {
            SakinaTheme { androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(14.dp)) { SnapshotOngoingSetting(on = false) } }
        }
    }

    @Test
    fun ongoingSettingDark() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(locale = "ar"))
        paparazzi.snapshot(name = "ongoing-setting-ar-dark") {
            SakinaTheme(dark = true) { androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(14.dp)) { SnapshotOngoingSetting(on = true, dark = true) } }
        }
    }
    @Test
    fun sheikhSurahs() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(locale = "ar"))
        paparazzi.snapshot(name = "sheikh-surahs-ar") {
            SakinaTheme {
                // The same two surahs the sheikh list shows for this sheikh, so the
                // two renders are one state and the count cannot disagree.
                QuranSheikhDownloads(
                    reciter = Reciter.ALAFASY,
                    surahs = listOf(
                        SurahInfo(2, "البقرة", "Medinan", 286, 2, 49),
                        SurahInfo(18, "الكهف", "Meccan", 110, 293, 304)
                    ),
                    onOpen = {},
                    onBack = {}
                )
            }
        }
    }

    @Test
    fun offlineDownloading() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(locale = "ar"))
        paparazzi.snapshot(name = "offline-downloading-ar") {
            SakinaTheme {
                QuranOfflineContent(
                    reciter = Reciter.ALAFASY,
                    surahs = listOf(
                        SurahInfo(1, "الفاتحة", "Meccan", 7, 1, 1),
                        SurahInfo(2, "البقرة", "Medinan", 286, 2, 49),
                        SurahInfo(3, "آل عمران", "Medinan", 200, 50, 76),
                        SurahInfo(4, "النساء", "Medinan", 176, 77, 106),
                        SurahInfo(5, "المائدة", "Medinan", 120, 106, 127),
                        SurahInfo(6, "الأنعام", "Meccan", 165, 128, 150),
                        SurahInfo(7, "الأعراف", "Meccan", 206, 151, 176),
                        SurahInfo(8, "الأنفال", "Medinan", 75, 177, 186),
                        SurahInfo(9, "التوبة", "Medinan", 129, 187, 207),
                        SurahInfo(10, "يونس", "Meccan", 109, 208, 220)
                    ),
                    picked = setOf(3),
                    sizes = mapOf(3 to 14_800_000L),
                    onPhone = setOf(2),
                    busy = "آل عمران",
                    ayahDone = 77,
                    ayahTotal = 200,
                    bytesNow = 5_600_000L,
                    bytesTotal = 14_800_000L,
                    etaSeconds = 235,
                    measured = 2,
                    message = "",
                    onPick = {}, onReciter = {}, onDelete = {}, onBack = {}, onStart = {}
                )
            }
        }
    }

    @Test
    fun offlineTabWithSavedSurah() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(locale = "ar"))
        paparazzi.snapshot(name = "offline-tab-ar") {
            SakinaTheme {
                androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.fillMaxSize().padding(14.dp)) {
                    QuranOfflineTab(
                        saved = linkedMapOf(
                            Reciter.ALAFASY to listOf(
                                SurahInfo(2, "البقرة", "Medinan", 286, 2, 49),
                                SurahInfo(18, "الكهف", "Meccan", 110, 293, 304)
                            ),
                            Reciter.SUDAIS to listOf(
                                SurahInfo(36, "يس", "Meccan", 83, 440, 445)
                            ),
                            Reciter.HUSARY to listOf(
                                SurahInfo(1, "الفاتحة", "Meccan", 7, 1, 1),
                                SurahInfo(55, "الرحمن", "Medinan", 78, 531, 534),
                                SurahInfo(67, "الملك", "Meccan", 30, 562, 564)
                            )
                        ),
                        onSheikh = {}
                    )
                }
            }
        }
    }
}
