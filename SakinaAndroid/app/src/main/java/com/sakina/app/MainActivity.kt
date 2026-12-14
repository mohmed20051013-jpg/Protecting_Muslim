package com.sakina.app

import android.Manifest
import android.app.Activity
import android.app.TimePickerDialog
import android.app.AlarmManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.view.WindowCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.util.Locale

private enum class Screen(
    @StringRes val title: Int,
    val icon: ImageVector,
    val inBar: Boolean = true
) {
    HOME(R.string.nav_home, Icons.Rounded.Home),
    PRAYER(R.string.nav_prayer, Icons.Rounded.AccessTime),
    QIBLA(R.string.nav_qibla, Icons.Rounded.Explore),
    ADHKAR(R.string.nav_adhkar, Icons.Rounded.MenuBook),
    COMMIT(R.string.nav_commit, Icons.Rounded.EmojiEvents),
    SETTINGS(R.string.nav_settings, Icons.Rounded.Settings),
    DUAS(R.string.nav_duas, Icons.Rounded.MenuBook, inBar = false),
    QURAN(R.string.nav_quran, Icons.Rounded.AutoStories, inBar = false)
}

/** Opens the screen an outside launch asked for, so every screen is reachable on its own. */
private fun screenFrom(intent: Intent?): Screen = when (intent?.getStringExtra("screen")?.lowercase()) {
    "prayer" -> Screen.PRAYER
    "qibla" -> Screen.QIBLA
    "adhkar" -> Screen.ADHKAR
    "duas" -> Screen.DUAS
    "quran" -> Screen.QURAN
    "commit" -> Screen.COMMIT
    "settings" -> Screen.SETTINGS
    else -> Screen.HOME
}

class MainActivity : ComponentActivity() {
    /** The whole activity comes up in the language the reader chose, direction included. */
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase.inLang())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                55
            )
        }
        themeIndex.intValue = ThemeStore.read(this)
        themeMode.value = ThemeMode.of(ThemeStore.readMode(this))
        val debuggable = applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0
        if (debuggable) {
            val setup = intent?.getStringExtra("setup_key")?.takeIf { it.length >= 4 }
            if (setup != null) {
                val app = this
                Thread { SecretKey.save(app, setup) }.start()
            }
        }
        PrayerCalendar.ensure(this)
        Scheduler.scheduleAll(this)
        // Debug builds can put the lock on screen directly, so the lock can be
        // photographed without waiting for a prayer alarm to fire.
        if (debuggable && intent?.getBooleanExtra("show_lock", false) == true) {
            startActivity(
                android.content.Intent(this, LockActivity::class.java)
                    .putExtra("night", intent.getBooleanExtra("lock_night", false))
                    .putExtra("lock_until", System.currentTimeMillis() + 60 * 60_000L)
            )
        }
        Scheduler.restoreActiveWindow(this)
        if (PrayerTimesApi.needsRefresh(this)) {
            val app = this
            Thread {
                if (PrayerTimesApi.refresh(app).ok) {
                    PrayerCalendar.ensure(app)
                    Scheduler.scheduleAll(app)
                }
            }.start()
        }
        setContent { SakinaApp(this) }
    }

    private var lastLockPush = 0L

    /**
     * Opening the app inside a protection window presents the lock. Without this
     * the window was decorative: the home screen came up as usual and the only
     * sign of the protection was a notification.
     */
    override fun onResume() {
        super.onResume()
        val prefs = getSharedPreferences("sakina", MODE_PRIVATE)
        val until = prefs.getLong("lock_until", 0L)
        if (until <= System.currentTimeMillis()) return
        if (!SecretKey.hasKey(this)) return
        // A lock that closes itself would otherwise bounce straight back here.
        if (System.currentTimeMillis() - lastLockPush < 5_000L) return
        lastLockPush = System.currentTimeMillis()
        startActivity(
            android.content.Intent(this, LockActivity::class.java)
                .putExtra("lock_until", until)
                .putExtra("night", prefs.getBoolean("lock_is_night", false))
        )
    }
}

/** One short line the owner can act on, instead of only "the download failed". */
private fun explainDownload(context: android.content.Context, outcome: PrayerTimesApi.Outcome): String = when {
    outcome.ok -> context.getString(R.string.dl_ok)
    outcome.failure == PrayerTimesApi.Failure.NO_INTERNET_PERMISSION ->
        context.getString(R.string.dl_no_permission)
    outcome.failure == PrayerTimesApi.Failure.OFFLINE ->
        context.getString(R.string.dl_offline)
    outcome.failure == PrayerTimesApi.Failure.SERVER ->
        context.getString(R.string.dl_server, outcome.detail)
    outcome.failure == PrayerTimesApi.Failure.BAD_DATA ->
        context.getString(R.string.dl_bad_data)
    else -> context.getString(R.string.dl_failed, outcome.detail)
}

@Composable
private fun SakinaApp(activity: MainActivity) {
    val systemDark = isSystemInDarkTheme()
    val dark = when (themeMode.value) {
        ThemeMode.AUTO -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val chosen = AppTheme.of(themeIndex.intValue)
    val brand = brandFor(chosen, dark)
    val colors = schemeFor(chosen, dark)
    val bars = if (dark) brand.deeper else brand.paper
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        window.statusBarColor = bars.toArgb()
        window.navigationBarColor = bars.toArgb()
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !dark
    }
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalBrand provides brand,
        LocalDark provides dark
    ) {
        MaterialTheme(colorScheme = colors) {
            var screen by remember { mutableStateOf(screenFrom(activity.intent)) }
            // Back walks the app, not the task. From any tab it returns to the home
            // screen; from home it asks before closing, because the protection runs
            // whether or not the app is on screen.
            var confirmExit by remember { mutableStateOf(false) }
            BackHandler(enabled = screen != Screen.HOME) { screen = Screen.HOME }
            BackHandler(enabled = screen == Screen.HOME) { confirmExit = true }
            if (confirmExit) {
                AlertDialog(
                    onDismissRequest = { confirmExit = false },
                    title = { Text(stringResource(R.string.exit_title), color = MaterialTheme.colorScheme.onSurface) },
                    text = {
                        Text(
                            stringResource(R.string.exit_body),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            confirmExit = false
                            activity.finish()
                        }) { Text(stringResource(R.string.exit_leave)) }
                    },
                    dismissButton = {
                        TextButton(onClick = { confirmExit = false }) { Text(stringResource(R.string.exit_stay)) }
                    },
                    containerColor = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(24.dp)
                )
            }
            var lang by remember { mutableStateOf(LangStore.chosen(activity)) }
            if (lang == null) {
                CompositionLocalProvider(
                    LocalBrand provides brandFor(chosen, true),
                    LocalDark provides true
                ) {
                    LanguageScreen(selected = LangStore.chosen(activity) ?: Lang.AR) { picked ->
                        LangStore.set(activity, picked)
                        lang = picked
                        activity.recreate()
                    }
                }
                return@MaterialTheme
            }
            // One step for notifications between the language and the rest of the tour:
            // asked once, never a wall, and it can be changed later in settings.
            // The shade card follows the app: every time he opens it, the countdown is
            // pointed at the right prayer again.
            androidx.compose.runtime.LaunchedEffect(Unit) {
                runCatching { OngoingNotification.update(activity) }
            }
            var notifRefresh by remember { mutableIntStateOf(0) }
            var notifStepDone by remember {
                mutableStateOf(activity.getSharedPreferences("sakina", Context.MODE_PRIVATE)
                    .getBoolean("notif_step_done", false))
            }
            if (!notifStepDone) {
                CompositionLocalProvider(
                    LocalBrand provides brandFor(chosen, true),
                    LocalDark provides true
                ) {
                    val askPermission = androidx.activity.compose.rememberLauncherForActivityResult(
                        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
                    ) { _ ->
                        activity.getSharedPreferences("sakina", Context.MODE_PRIVATE)
                            .edit().putBoolean("notif_asked", true).apply()
                        notifRefresh++
                    }
                    NotificationsStep(
                        onDone = {
                            activity.getSharedPreferences("sakina", Context.MODE_PRIVATE)
                                .edit().putBoolean("notif_step_done", true).apply()
                            notifStepDone = true
                        },
                        onAsk = {
                            if (Build.VERSION.SDK_INT >= 33) {
                                askPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    )
                }
                return@MaterialTheme
            }
            var onboarded by remember {
                val saved = activity.getSharedPreferences("sakina", Context.MODE_PRIVATE).getBoolean("onboarded", false)
                mutableStateOf(saved || activity.intent?.getBooleanExtra("onboarded", false) == true)
            }
            var readyShown by remember {
                mutableStateOf(activity.intent?.getBooleanExtra("skip_intro", false) == true)
            }
            if (!onboarded) {
                if (!readyShown) {
                    // The welcome screen keeps the night identity in both modes: the
                    // gold script and the dark plate are the app's own colours, and
                    // the day palette would turn that gold into mud on the dark ground.
                    CompositionLocalProvider(
                        LocalBrand provides brandFor(chosen, true),
                        LocalDark provides true
                    ) {
                        OnboardingScreen { readyShown = true }
                    }
                } else {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        ReadinessScreen(activity) {
                            activity.getSharedPreferences("sakina", Context.MODE_PRIVATE).edit()
                                .putBoolean("onboarded", true).apply()
                            onboarded = true
                        }
                    }
                }
                return@MaterialTheme
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            if (dark) listOf(brand.deep, brand.deeper, brand.deeper)
                            else listOf(brand.paper, brand.panel, brand.paper)
                        )
                    )
            ) {
                if (dark) FaintPattern(brand.accent)
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f)) {
                        AnimatedContent(
                            targetState = screen,
                            transitionSpec = {
                                val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                                (slideInHorizontally(tween(340)) { full -> dir * full / 5 } + fadeIn(tween(240)))
                                    .togetherWith(
                                        slideOutHorizontally(tween(340)) { full -> -dir * full / 5 } + fadeOut(tween(180))
                                    )
                            },
                            label = "screen"
                        ) { current ->
                            when (current) {
                                Screen.HOME -> HomeScreen(
                                    activity = activity,
                                    onPrayer = { screen = Screen.PRAYER },
                                    onQibla = { screen = Screen.QIBLA },
                                    onAdhkar = { screen = Screen.ADHKAR },
                                    onDuas = { screen = Screen.DUAS },
                                    onQuran = { screen = Screen.QURAN },
                                    onCommit = { screen = Screen.COMMIT }
                                )
                                Screen.PRAYER -> PrayerScreen(activity)
                                Screen.QIBLA -> QiblaScreen(activity)
                                Screen.ADHKAR -> AdhkarScreen()
                                Screen.COMMIT -> CommitScreen(activity)
                                Screen.SETTINGS -> SettingsScreen(activity)
                                Screen.DUAS -> DuasScreen()
                                Screen.QURAN -> QuranScreen(
                                    initialSurah = activity.intent
                                        ?.getIntExtra("quran_surah", 0)
                                        ?.takeIf { it > 0 }
                                )
                            }
                        }
                    }
                    SakinaBottomBar(screen) { screen = it }
                }
            }
        }
    }
}

/** A whisper of the logo's geometry, so the dark background is never flat. */
@Composable
private fun FaintPattern(accent: Color) {
    val line = accent.copy(alpha = 0.05f)
    Canvas(Modifier.fillMaxSize()) {
        val step = size.width / 4f
        var x = -size.height
        while (x < size.width + size.height) {
            drawLine(color = line, start = Offset(x, 0f), end = Offset(x + size.height, size.height), strokeWidth = 1.4f)
            drawLine(color = line, start = Offset(x + size.height, 0f), end = Offset(x, size.height), strokeWidth = 1.4f)
            x += step
        }
    }
}

/** Each tab carries its own colour into the bar, so the icons are never white. */
@Composable
private fun accentOf(screen: Screen): Color = when (screen) {
    Screen.HOME -> Accent.prayer
    Screen.PRAYER -> Accent.qibla
    Screen.QIBLA -> Accent.dua
    Screen.ADHKAR -> Accent.adhkar
    Screen.COMMIT -> Accent.commit
    Screen.SETTINGS -> Accent.settings
    Screen.DUAS -> Accent.dua
    Screen.QURAN -> Accent.adhkar
}

@Composable
private fun SakinaBottomBar(current: Screen, onSelect: (Screen) -> Unit) {
    val view = LocalView.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        shadowElevation = 12.dp
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Screen.entries.filter { it.inBar }.forEach { item ->
                val selected = item == current
                val tint by animateFloatAsState(if (selected) 1f else 0f, tween(220), label = "tint")
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable {
                            Haptics.select(view)
                            onSelect(item)
                        }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    val accent = accentOf(item)
                    Surface(
                        color = if (selected) accent.copy(alpha = 0.22f) else Color.Transparent,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        androidx.compose.material3.Icon(
                            item.icon,
                            contentDescription = stringResource(item.title),
                            tint = accent.copy(alpha = 0.62f + 0.38f * tint),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp).size(22.dp)
                        )
                    }
                    Text(
                        stringResource(item.title),
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberNow(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000L)
        }
    }
    return now
}

// Day and month names are the reader's, not the source text's, so they are
// resources like every other word the app draws.
private val WEEKDAY_IDS = intArrayOf(
    R.string.weekday_1, R.string.weekday_2, R.string.weekday_3, R.string.weekday_4,
    R.string.weekday_5, R.string.weekday_6, R.string.weekday_7
)
private val MONTH_IDS = intArrayOf(
    R.string.month_1, R.string.month_2, R.string.month_3, R.string.month_4,
    R.string.month_5, R.string.month_6, R.string.month_7, R.string.month_8,
    R.string.month_9, R.string.month_10, R.string.month_11, R.string.month_12
)

internal fun localDate(context: Context, date: LocalDate): String = context.getString(
    R.string.date_line,
    context.getString(WEEKDAY_IDS[date.dayOfWeek.value % 7]),
    plainDigits(date.dayOfMonth),
    context.getString(MONTH_IDS[date.monthValue - 1])
)

/** What the protection window is called on screen: a prayer, or the night vigil. */
@Composable
private fun windowLabel(window: SchedulePlan.Window): String =
    window.prayer?.let { prayerNamed(it) } ?: stringResource(R.string.settings_night_vigil)

private data class PrayerEntry(val prayer: Prayer, val minute: Int, val sunrise: Boolean = false)

private fun dayPrayers(times: PrayerCalculator.Times): List<PrayerEntry> = listOf(
    PrayerEntry(Prayer.FAJR, times.fajr),
    PrayerEntry(Prayer.SUNRISE, times.sunrise, sunrise = true),
    PrayerEntry(Prayer.DHUHR, times.dhuhr),
    PrayerEntry(Prayer.ASR, times.asr),
    PrayerEntry(Prayer.MAGHRIB, times.maghrib),
    PrayerEntry(Prayer.ISHA, times.isha)
)

/**
 * The icon each prayer carries, drawn for this app and never plain white. The
 * drawn set is bright because it was cut for the night; the day gets the same
 * drawings with the same hues taken down until they hold on cream.
 */
@Composable
private fun prayerIcon(prayer: Prayer): Int {
    val light = !LocalDark.current
    return when (prayer) {
        Prayer.FAJR -> if (light) R.drawable.ic_prayer_fajr_light else R.drawable.ic_prayer_fajr
        Prayer.SUNRISE -> if (light) R.drawable.ic_prayer_sunrise_light else R.drawable.ic_prayer_sunrise
        Prayer.DHUHR -> if (light) R.drawable.ic_prayer_dhuhr_light else R.drawable.ic_prayer_dhuhr
        Prayer.ASR -> if (light) R.drawable.ic_prayer_asr_light else R.drawable.ic_prayer_asr
        Prayer.MAGHRIB -> if (light) R.drawable.ic_prayer_maghrib_light else R.drawable.ic_prayer_maghrib
        else -> if (light) R.drawable.ic_prayer_isha_light else R.drawable.ic_prayer_isha
    }
}

private fun minuteOfDay(now: Long): Int {
    val time = Instant.ofEpochMilli(now).atZone(PrayerCalculator.zone).toLocalTime()
    return time.hour * 60 + time.minute
}

@Composable
private fun HomeScreen(
    activity: MainActivity,
    onPrayer: () -> Unit,
    onQibla: () -> Unit,
    onAdhkar: () -> Unit,
    onDuas: () -> Unit,
    onQuran: () -> Unit,
    onCommit: () -> Unit
) {
    val now = rememberNow()
    val tick = now / 60_000L
    val today = LocalDate.now(PrayerCalculator.zone)
    val next = remember(tick) { SchedulePlan.upcoming(activity, now) }
    val times = remember(tick) { PrayerCalendar.get(activity, today) }
    // The strip was written and never placed on the home screen, so the fix to
    // it had nowhere to show. It lives under the hero now.
    val nextPrayer = remember(tick) {
        val five = dayPrayers(times).filter { !it.sunrise }
        five.firstOrNull { it.minute > minuteOfDay(now) }?.prayer ?: five.first().prayer
    }
    val streak = remember(tick) { Commitment.streak(activity) }
    val total = remember(tick) { Commitment.total(activity) }
    val place = remember(tick) { PrayerSettings.read(activity).label }
    val dua = remember(today) { Duas.ofDay(today.dayOfYear) }
    val running = next?.isRunning(now) == true
    val progress = if (next == null) 0f else if (running) {
        ((now - next.startAt).toFloat() / (next.endAt - next.startAt).coerceAtLeast(1L)).coerceIn(0f, 1f)
    } else 0f
    val gold = GoldBright
    val emerald = Accent.prayer
    val midnight = Accent.adhkar
    val sand = Accent.focus

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        HomeHeader(today)

        // The hero: the window that matters now, as a ring that fills.
        GlassCard(Modifier.fillMaxWidth(), accent = emerald) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Pill(place, gold)
                    Text(
                        next?.let { windowLabel(it) } ?: stringResource(R.string.home_no_window),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        when {
                            next == null -> stringResource(R.string.home_enable_windows)
                            running -> stringResource(R.string.home_window_running)
                            else -> stringResource(R.string.home_window_next)
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                    if (next != null) {
                        Text(
                            clockOf(next.startAt) + " — " + clockOf(next.endAt),
                            color = gold,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                if (next == null) {
                    Text("—", color = MaterialTheme.colorScheme.onSurface, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                } else {
                    WaitingClock(
                        remaining = if (running) next.endAt - now else next.startAt - now,
                        fraction = progress,
                        accent = gold
                    )
                }
            }
        }

        PrayerStrip(times, minuteOfDay(now), onPrayer)

        SectionTitle(stringResource(R.string.home_shortcuts), stringResource(R.string.nav_prayer), onPrayer)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                RailCard(
                    Icons.Rounded.AutoStories, stringResource(R.string.home_quran), stringResource(R.string.home_quran_sub),
                    stringResource(R.string.home_quran_note), Accent.adhkar, onQuran,
                    image = R.drawable.card_quran
                )
            }
            item {
                RailCard(
                    Icons.Rounded.AccessTime, stringResource(R.string.home_prayer), next?.let { windowLabel(it) } ?: stringResource(R.string.home_off),
                    if (next != null) clockOf(next.startAt) else stringResource(R.string.home_from_settings),
                    emerald, onPrayer,
                    image = sceneLandFor(nextPrayer)
                )
            }
            item {
                RailCard(
                    Icons.Rounded.MenuBook, stringResource(R.string.home_dua_today), dua.title,
                    stringResource(R.string.home_hisn), Accent.dua, onDuas,
                    image = R.drawable.card_dua
                )
            }
            item {
                RailCard(
                    Icons.Rounded.Explore, stringResource(R.string.nav_qibla), stringResource(R.string.home_qibla_sub),
                    stringResource(R.string.home_qibla_note), Accent.qibla, onQibla,
                    image = R.drawable.card_qibla
                )
            }
            item {
                RailCard(
                    Icons.Rounded.EmojiEvents, stringResource(R.string.nav_commit),
                    stringResource(R.string.home_streak, streak),
                    stringResource(R.string.home_total, total), Accent.commit, onCommit,
                    image = R.drawable.card_commitment
                )
            }
        }

        SectionTitle(stringResource(R.string.home_sections))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CategoryTile(
                Icons.Rounded.AccessTime, stringResource(R.string.nav_prayer), stringResource(R.string.home_prayer_note),
                emerald, onPrayer, Modifier.weight(1f),
                image = sceneLandFor(nextPrayer)
            )
            CategoryTile(
                Icons.Rounded.MenuBook, stringResource(R.string.nav_adhkar), stringResource(R.string.home_adhkar_note),
                Accent.adhkar, onAdhkar, Modifier.weight(1f),
                image = R.drawable.card_adhkar
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CategoryTile(
                Icons.Rounded.AutoStories, stringResource(R.string.home_quran), stringResource(R.string.home_quran_note2),
                Accent.adhkar, onQuran, Modifier.weight(1f),
                image = R.drawable.card_quran
            )
            CategoryTile(
                Icons.Rounded.MenuBook, stringResource(R.string.nav_duas), stringResource(R.string.home_duas_note),
                Accent.dua, onDuas, Modifier.weight(1f),
                image = R.drawable.card_dua
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CategoryTile(
                Icons.Rounded.Explore, stringResource(R.string.nav_qibla), stringResource(R.string.home_qibla_note2),
                Accent.qibla, onQibla, Modifier.weight(1f),
                image = R.drawable.card_qibla
            )
            CategoryTile(
                Icons.Rounded.EmojiEvents, stringResource(R.string.nav_commit), stringResource(R.string.home_commit_note),
                Accent.commit, onCommit, Modifier.weight(1f),
                image = R.drawable.card_commitment
            )
        }

        Text(
            stringResource(R.string.home_footer, appVersion(activity)),
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            textAlign = TextAlign.Center
        )
    }
}

/** One end of the night vigil, as a time he can tap and change. */
@Composable
private fun RowScope.NightTimeButton(label: String, minute: Int, onPick: (Int) -> Unit) {
    val context = LocalContext.current
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().clickable {
                // The phone's own clock dialog, so the numbers come out in his
                // language and his own way of reading a clock.
                TimePickerDialog(
                    context,
                    { _, hour, mins -> onPick(hour * 60 + mins) },
                    minute / 60,
                    minute % 60,
                    false
                ).show()
            }
        ) {
            Text(
                clockText(minute),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
            )
        }
    }
}

/** The version the phone actually has, so the footer cannot go stale again. */
private fun appVersion(activity: MainActivity): String = runCatching {
    activity.packageManager.getPackageInfo(activity.packageName, 0).versionName ?: ""
}.getOrDefault("")







@Composable
private fun NextWindowCard(window: SchedulePlan.Window?, now: Long) {
    val running = window?.isRunning(now) == true
    val span = if (window == null) 1L else (window.endAt - window.startAt).coerceAtLeast(1L)
    val done = if (window == null || !running) 0f else ((now - window.startAt).toFloat() / span.toFloat()).coerceIn(0f, 1f)
    GlassCard(Modifier.fillMaxWidth(), accent = Accent.prayer) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    stringResource(R.string.next_protection),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = GoldBright
                )
                Text(
                    window?.let { windowLabel(it) } ?: stringResource(R.string.next_none),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (window != null) {
                    Text(
                        clockOf(window.startAt) + " — " + clockOf(window.endAt),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    when {
                        window == null -> stringResource(R.string.next_enable)
                        running -> stringResource(R.string.next_running)
                        else -> stringResource(R.string.next_not_started)
                    },
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (window != null) {
                Spacer(Modifier.width(10.dp))
                HeroRing(done, GoldBright, diameter = 100.dp, stroke = 9f) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            shortSpan(if (running) window.endAt - now else window.startAt - now),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            if (running) stringResource(R.string.next_left) else stringResource(R.string.next_incoming),
                            fontSize = 9.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}



@Composable
private fun PrayerStrip(times: PrayerCalculator.Times, nowMinute: Int, onOpen: () -> Unit) {
    val entries = dayPrayers(times).filter { !it.sunrise }
    // After Isha the next prayer is Fajr, but at tomorrow's Fajr time. The card
    // says so instead of claiming the day has no times left.
    val found = entries.indexOfFirst { it.minute > nowMinute }
    val nextIndex = if (found < 0) 0 else found
    val nextIsTomorrow = found < 0
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(26.dp),
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth().clickable { onOpen() }
    ) {
        Column(Modifier.padding(vertical = 16.dp, horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                stringResource(R.string.prayer_times_today),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                entries.forEachIndexed { index, entry ->
                    val active = index == nextIndex
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (active) Gold.copy(alpha = 0.16f) else Color.Transparent)
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Image(
                            painter = painterResource(prayerIcon(entry.prayer)),
                            contentDescription = null,
                            modifier = Modifier.size(if (active) 26.dp else 22.dp)
                        )
                        Text(
                            stringResource(entry.prayer.label),
                            fontSize = 10.sp,
                            color = if (active) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            clockText(entry.minute),
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface
                        )
                        // Fajr after Isha is tomorrow's Fajr, and says so.
                        if (active && nextIsTomorrow) {
                            Text(
                                stringResource(R.string.tomorrow),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = GoldBright
                            )
                        }
                    }
                }
            }
        }
    }
}







/**
 * The gold used for text that sits on the cards' dark plates. The theme's own
 * bright gold is deeper in the light theme, where it measured 3.5:1 on those
 * plates, so this one is fixed and bright in both.
 */
internal val PlateGold = Color(0xFFF0D79B)

/** The prayer tab opens on the one prayer that matters now: its name and its ring. */
/** The landscape picture that belongs to each prayer, cut from its own scene. */
private fun sceneLandFor(prayer: Prayer): Int = when (prayer) {
    Prayer.FAJR -> R.drawable.scene_land_fajr
    Prayer.SUNRISE -> R.drawable.scene_land_sunrise
    Prayer.DHUHR -> R.drawable.scene_land_dhuhr
    Prayer.ASR -> R.drawable.scene_land_asr
    Prayer.MAGHRIB -> R.drawable.scene_land_maghrib
    else -> R.drawable.scene_land_isha
}

/**
 * The waiting clock: the remaining time as the loud thing, in Arabic-Indic
 * digits over a hairline that closes as the wait runs out. No bare ring, no
 * mm:ss on a circle.
 */
@Composable
private fun WaitingClock(remaining: Long, fraction: Float, accent: Color) {
    val left = remaining.coerceAtLeast(0L)
    val hours = (left / 3_600_000L).toInt()
    val minutes = ((left % 3_600_000L) / 60_000L).toInt()
    val seconds = ((left % 60_000L) / 1000L).toInt()
    // Ordinary digits, as he asked: no Arabic-Indic numerals in the clock.
    val shown = if (hours > 0) String.format(Locale.US, "%02d:%02d", hours, minutes)
    else String.format(Locale.US, "%02d:%02d", minutes, seconds)
    val face = Color(0xFF0C1513)
    val body = Color(0xFF14211E)
    // An alarm clock as the object: two bells and two feet on a dark enamel face,
    // with the remaining time as the most legible thing on the card.
    Box(Modifier.size(104.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            val c = Offset(size.width / 2f, size.height / 2f)
            // feet
            drawLine(body, Offset(c.x - r * 0.45f, c.y + r * 0.72f), Offset(c.x - r * 0.62f, c.y + r * 0.98f), strokeWidth = r * 0.10f, cap = StrokeCap.Round)
            drawLine(body, Offset(c.x + r * 0.45f, c.y + r * 0.72f), Offset(c.x + r * 0.62f, c.y + r * 0.98f), strokeWidth = r * 0.10f, cap = StrokeCap.Round)
            // bells
            drawCircle(accent.copy(alpha = 0.85f), radius = r * 0.17f, center = Offset(c.x - r * 0.52f, c.y - r * 0.72f))
            drawCircle(accent.copy(alpha = 0.85f), radius = r * 0.17f, center = Offset(c.x + r * 0.52f, c.y - r * 0.72f))
            // case and face
            drawCircle(body, radius = r * 0.90f, center = c)
            drawCircle(accent.copy(alpha = 0.55f), radius = r * 0.90f, center = c, style = Stroke(width = r * 0.07f))
            drawCircle(face, radius = r * 0.74f, center = c)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                shown,
                color = Color(0xFFF7F1E1),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Text(stringResource(R.string.clock_left), color = accent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** One horizontal prayer card: its own picture behind, its own name in front. */
@Composable
private fun PrayerLandscapeCard(
    title: String,
    name: Prayer,
    timeLabel: String,
    note: String,
    fraction: Float,
    remaining: Long?,
    accent: Color
) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(172.dp)
            .clip(RoundedCornerShape(26.dp))
    ) {
        Image(
            painter = painterResource(sceneLandFor(name)),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        // The words sit on the right of the card in this RTL layout, so the scrim
        // is deepest on the right and clears towards the picture on the left.
        // The screenshot harness is what settled which side that is.
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Ink.copy(alpha = 0.10f),
                            Ink.copy(alpha = 0.55f),
                            Ink.copy(alpha = 0.95f)
                        )
                    )
                )
        )
        Column(
            Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(prayerIcon(name)),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(7.dp))
                Text(title, color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Ink.copy(alpha = 0.58f))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(prayerNamed(name), color = CreamSoft, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // On the dark plate the accent must be the bright gold in
                        // both themes: the light theme's deeper gold measured
                        // 3.6:1 there, under the 4.5:1 a small line needs.
                        Text(timeLabel, color = PlateGold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("  ·  " + note, color = CreamSoft, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (remaining != null) {
                    // Same reason: bright gold on the clock's own dark plate.
                    WaitingClock(remaining, fraction, PlateGold)
                }
            }
        }
    }
}

/** The prayer the clock is inside now, and the one coming after it. */
@Composable
private fun PrayerNowCards(times: PrayerCalculator.Times, now: Long) {
    val context = LocalContext.current
    val entries = dayPrayers(times).filter { !it.sunrise }
    val nowMinute = minuteOfDay(now)
    val today = LocalDate.now(PrayerCalculator.zone)
    val laterIndex = entries.indexOfFirst { it.minute > nowMinute }
    val nextEntry = if (laterIndex < 0) entries.first() else entries[laterIndex]
    val nextTomorrow = laterIndex < 0
    val nextAt = EgyptTime.epoch(context, if (nextTomorrow) today.plusDays(1) else today, nextEntry.minute)
    val currentEntry = entries.lastOrNull { it.minute <= nowMinute } ?: entries.last()
    val currentIsYesterday = entries.none { it.minute <= nowMinute }
    val currentAt = EgyptTime.epoch(
        context,
        if (currentIsYesterday) today.minusDays(1) else today,
        currentEntry.minute
    )
    val span = (nextAt - currentAt).coerceAtLeast(60_000L)
    val fraction = ((now - currentAt).toFloat() / span.toFloat()).coerceIn(0f, 1f)
    val untilNext = (nextAt - now).coerceAtLeast(0L)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PrayerLandscapeCard(
            title = stringResource(R.string.prayer_current),
            name = currentEntry.prayer,
            timeLabel = clockText(currentEntry.minute),
            note = if (currentIsYesterday) stringResource(R.string.prayer_from_last_night) else stringResource(R.string.prayer_now_time),
            fraction = fraction,
            remaining = null,
            accent = Accent.prayer
        )
        PrayerLandscapeCard(
            title = stringResource(R.string.prayer_next),
            name = nextEntry.prayer,
            timeLabel = clockText(nextEntry.minute),
            note = if (nextTomorrow) stringResource(R.string.prayer_tomorrow) else stringResource(R.string.prayer_today),
            fraction = fraction,
            remaining = untilNext,
            accent = GoldBright
        )
    }
}

@Composable
private fun PrayerScreen(activity: MainActivity) {
    val now = rememberNow()
    val tick = now / 60_000L
    var refresh by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf("") }
    val times = remember(tick, refresh) { PrayerCalendar.get(activity, LocalDate.now(PrayerCalculator.zone)) }
    val place = remember(refresh) { PrayerSettings.read(activity) }
    val next = remember(tick, refresh) { SchedulePlan.upcoming(activity, now) }
    val entries = dayPrayers(times)
    val nowMinute = minuteOfDay(now)
    val nextIndex = entries.indexOfFirst { !it.sunrise && it.minute > nowMinute }
    var query by remember { mutableStateOf("") }
    var hits by remember { mutableStateOf<List<PlaceSearch.Hit>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }

    val locationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val fix = PrayerSettings.lastKnown(activity)
            if (fix == null) {
                status = activity.getString(R.string.prayer_no_location)
            } else {
                PrayerSettings.saveLocation(activity, fix.first, fix.second, activity.getString(R.string.prayer_my_location))
                PrayerCalendar.ensure(activity)
                Scheduler.scheduleAll(activity)
                refresh++
                status = activity.getString(R.string.prayer_location_updated)
            }
        } else {
            status = activity.getString(R.string.prayer_no_permission)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        var hijriShift by remember { mutableIntStateOf(Hijri.offset(activity)) }
        ScreenTitle(
            stringResource(R.string.nav_prayer),
            localDate(activity, LocalDate.now(PrayerCalculator.zone)) + " · " +
                Hijri.of(LocalDate.now(PrayerCalculator.zone), hijriShift).text(activity)
        )
        PrayerNowCards(times, now)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.prayer_hijri_date), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = {
                hijriShift -= 1
                Hijri.setOffset(activity, hijriShift)
            }) { Text(stringResource(R.string.prayer_day_minus)) }
            OutlinedButton(onClick = {
                hijriShift += 1
                Hijri.setOffset(activity, hijriShift)
            }) { Text(stringResource(R.string.prayer_day_plus)) }
            Text(
                if (hijriShift == 0) stringResource(R.string.prayer_hijri_by_calc) else stringResource(R.string.prayer_hijri_shift, hijriShift),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        GlassCard(Modifier.fillMaxWidth(), accent = Accent.prayer) {
            Column(Modifier.padding(vertical = 2.dp)) {
                entries.forEachIndexed { index, entry ->
                    val active = index == nextIndex
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) Gold.copy(alpha = 0.14f) else Color.Transparent)
                            .padding(horizontal = 10.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(prayerIcon(entry.prayer)),
                            contentDescription = null,
                            modifier = Modifier.size(if (active) 30.dp else 26.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            stringResource(entry.prayer.label),
                            fontSize = 14.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                            color = if (active) MaterialTheme.colorScheme.primary
                            else if (entry.sunrise) MaterialTheme.colorScheme.onSurfaceVariant
                            else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            clockText(entry.minute),
                            fontSize = 15.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        NextWindowCard(next, now)

        Block(Accent.prayer) {
            Text(
                stringResource(R.string.prayer_method),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            PrayerCalculator.Method.entries.forEach { method ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            PrayerSettings.saveMethod(activity, method)
                            PrayerCalendar.ensure(activity)
                            Scheduler.scheduleAll(activity)
                            refresh++
                            status = activity.getString(R.string.prayer_method_status, method.label(activity))
                        }
                ) {
                    RadioButton(
                        selected = place.method == method,
                        onClick = {
                            PrayerSettings.saveMethod(activity, method)
                            PrayerCalendar.ensure(activity)
                            Scheduler.scheduleAll(activity)
                            refresh++
                            status = activity.getString(R.string.prayer_method_status, method.label(activity))
                        }
                    )
                    Text(method.label(activity), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }

        Block(Accent.prayer) {
            Text(
                stringResource(R.string.prayer_place),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                place.label + " · " + String.format(Locale.US, "%.2f", place.latitude) + ", " +
                    String.format(Locale.US, "%.2f", place.longitude),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it.take(40) },
                label = { Text(stringResource(R.string.prayer_search_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    busy = true
                    val asked = query
                    Thread {
                        val found = PlaceSearch.find(activity, asked)
                        activity.runOnUiThread {
                            hits = found
                            busy = false
                            if (found.isEmpty()) status = activity.getString(R.string.prayer_search_not_found)
                        }
                    }.start()
                },
                enabled = query.trim().length >= 2 && !busy,
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (busy) activity.getString(R.string.prayer_searching) else activity.getString(R.string.prayer_search)) }
            hits.forEach { hit ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().clickable {
                        hits = emptyList()
                        query = ""
                        PrayerSettings.saveLocation(
                            activity, hit.latitude, hit.longitude, hit.label, PrayerSettings.PICKED
                        )
                        PrayerCalendar.ensure(activity)
                        status = activity.getString(R.string.prayer_place_saved, hit.label)
                        Thread {
                            val outcome = PrayerTimesApi.refresh(activity)
                            activity.runOnUiThread {
                                PrayerCalendar.ensure(activity)
                                Scheduler.scheduleAll(activity)
                                refresh++
                                status = explainDownload(activity, outcome)
                            }
                        }.start()
                    }
                ) {
                    Text(
                        hit.label,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    )
                }
            }
            Button(
                onClick = { locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION) },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.prayer_use_my_location)) }
            OutlinedButton(
                onClick = {
                    PrayerSettings.saveLocation(
                        activity, PrayerCalculator.LATITUDE, PrayerCalculator.LONGITUDE,
                        PrayerSettings.DEFAULT_LABEL, PrayerSettings.FALLBACK
                    )
                    PrayerCalendar.ensure(activity)
                    Scheduler.scheduleAll(activity)
                    refresh++
                    status = activity.getString(R.string.prayer_back_status)
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.prayer_back)) }
            val online = PrayerTimesApi.cached(activity, LocalDate.now(PrayerCalculator.zone)) != null
            Text(
                if (online) stringResource(R.string.prayer_offline_ready)
                else stringResource(R.string.prayer_local_calc),
                fontSize = 11.sp,
                color = if (online) Leaf else MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = {
                    status = activity.getString(R.string.prayer_downloading)
                    Thread {
                        val outcome = PrayerTimesApi.refresh(activity)
                        activity.runOnUiThread {
                            PrayerCalendar.ensure(activity)
                            Scheduler.scheduleAll(activity)
                            refresh++
                            status = explainDownload(activity, outcome)
                        }
                    }.start()
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.prayer_download_now)) }
            Text(
                PrayerTimesApi.lastFetchedLabel(activity),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                stringResource(R.string.prayer_privacy),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Block(Accent.prayer) {
            var dstMode by remember { mutableIntStateOf(EgyptTime.mode(activity)) }
            val ruleSummer = remember(refresh) { EgyptTime.ruleSaysSummer(LocalDate.now(PrayerCalculator.zone)) }
            Text(
                stringResource(R.string.prayer_dst),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                if (ruleSummer) stringResource(R.string.prayer_dst_summer)
                else stringResource(R.string.prayer_dst_winter),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    Triple(EgyptTime.AUTO, stringResource(R.string.prayer_dst_auto), stringResource(R.string.prayer_dst_auto_note)),
                    Triple(EgyptTime.ON, stringResource(R.string.prayer_dst_on), stringResource(R.string.prayer_dst_on_note)),
                    Triple(EgyptTime.OFF, stringResource(R.string.prayer_dst_off), stringResource(R.string.prayer_dst_off_note))
                ).forEach { (value, label, note) ->
                    CategoryChip(label, dstMode == value, Modifier.weight(1f)) {
                        dstMode = value
                        EgyptTime.setMode(activity, value)
                        Scheduler.scheduleAll(activity)
                        refresh++
                        status = activity.getString(R.string.prayer_dst_status, label, note)
                    }
                }
            }
            Text(
                stringResource(R.string.prayer_alert_note),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (status.isNotBlank()) {
            Text(status, fontSize = 12.sp, color = Leaf)
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun AdhkarScreen() {
    val hour = remember { java.time.LocalTime.now(PrayerCalculator.zone).hour }
    // Morning and evening are two separate sections that are never merged into
    // one list, and the app opens on the one that belongs to this hour.
    val shared = Adhkar.categories.first { it.title.contains("الصباح") }
    // The evening section is its own set now: the twenty-two entries of the page
    // he gave us, in that page's order, each carrying the count it prints.
    val eveningItems = AdhkarEvening.items.map { Adhkar.Dhikr(text = it.text, repeat = it.repeat) }
    val sections = listOf(stringResource(R.string.adhkar_morning) to shared.items, stringResource(R.string.adhkar_evening) to eveningItems)
    val others = Adhkar.categories.filter { !it.title.contains("الصباح") }
    var section by rememberSaveable { mutableIntStateOf(if (hour in 4..14) 0 else 1) }
    var otherIndex by rememberSaveable { mutableIntStateOf(-1) }
    var open by rememberSaveable { mutableIntStateOf(-1) }
    val list = if (otherIndex >= 0) others[otherIndex].items else sections[section].second
    val title = if (otherIndex >= 0) others[otherIndex].title else sections[section].first
    val accent = Accent.adhkar
    val view = LocalView.current

    Box(Modifier.fillMaxSize()) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScreenTitle(stringResource(R.string.nav_adhkar), stringResource(R.string.adhkar_subtitle))

        // The two halves of the day, each with its own counts.
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            sections.forEachIndexed { index, pair ->
                val chosen = otherIndex < 0 && section == index
                PressableCard(
                    accent = if (chosen) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    onClick = {
                        Haptics.select(view)
                        section = index
                        otherIndex = -1
                        // Straight into the full page at the first dhikr: no list
                        // in between, which is what he asked for.
                        open = 0
                    },
                    modifier = Modifier.weight(1f).height(104.dp),
                    shape = RoundedCornerShape(22.dp),
                    padding = 14.dp
                ) {
                    Text(
                        pair.first,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.adhkar_count, plainDigits(pair.second.size)),
                        color = accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        if (index == (if (hour in 4..14) 0 else 1)) stringResource(R.string.adhkar_now) else "",
                        color = accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // The section he is in stays named at the top of the list, not only in
        // the tab, so the two never blur into one.
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                if (otherIndex < 0 && section == 1)
                    stringResource(R.string.adhkar_evening_note)
                else stringResource(R.string.adhkar_morning_note),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Everything else stays one tap away, never mixed into the two sections.
        Text(stringResource(R.string.adhkar_occasions), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            others.chunked(2).forEachIndexed { rowIndex, pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEachIndexed { columnIndex, category ->
                        val index = rowIndex * 2 + columnIndex
                        val chosen = otherIndex == index
                        Surface(
                            color = if (chosen) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(14.dp),
                            tonalElevation = if (chosen) 0.dp else 1.dp,
                            modifier = Modifier.weight(1f).clickable {
                                Haptics.select(view)
                                otherIndex = index
                                open = 0
                            }
                        ) {
                            Text(
                                category.title,
                                fontSize = 12.sp,
                                fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium,
                                color = if (chosen) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp)
                            )
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        Text(
            if (otherIndex < 0 && section == 1)
                "المصدر: أذكار المساء من حصن المسلم، كما هي على " + AdhkarEvening.source
            else
                "المصدر: حصن المسلم، سعيد بن علي بن وهف القحطاني، من الموقع الرسمي " + shared.source,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
    }

        // The dhikr opens on a page of its own, over the whole screen, not as a
        // card inside the list.
        if (open >= 0 && open < list.size) {
            DhikrPage(
                items = list,
                index = open,
                title = title,
                accent = accent,
                onBack = { open = -1 },
                onNext = { if (open < list.size - 1) open += 1 }
            )
        }
    }
}

/**
 * One dhikr on a full page: the words are the hero, the count sits under them,
 * and a tap anywhere counts the dhikr he is on. It only moves on when the count
 * is finished, so a stray tap can never skip a dhikr he has not done. On the last
 * one, finishing it ends the section with «بارك الله فيك» and a way back.
 */
@Composable
internal fun DhikrPage(
    items: List<Adhkar.Dhikr>,
    index: Int,
    title: String,
    accent: Color,
    onBack: () -> Unit,
    onNext: () -> Unit,
    startAt: Int? = null
) {
    val dhikr = items[index]
    val target = dhikr.repeat.coerceAtLeast(1)
    // startAt exists for the render harness, which cannot tap the counter; the app
    // always starts a dhikr at its full count.
    var left by rememberSaveable(index) { mutableIntStateOf(startAt ?: target) }
    val done = left <= 0
    val last = index == items.lastIndex
    val view = LocalView.current
    val finished = done && last

    fun advance() {
        if (finished) return
        if (done) {
            Haptics.select(view)
            onNext()
        } else {
            left -= 1
            if (left == 0) Haptics.done(view) else Haptics.tap(view)
        }
    }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { advance() }
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.dhikr_back),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onBack() }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        stringResource(R.string.dhikr_position, plainDigits(index + 1), plainDigits(items.size)),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accent)
                Spacer(Modifier.weight(1f))
                Column(
                    Modifier.fillMaxWidth().weight(3f, fill = false).verticalScroll(rememberScrollState())
                ) {
                    DhikrBody(dhikr.text, accent, big = true, align = TextAlign.Center)
                }
                Spacer(Modifier.weight(1f))
                Column(
                    Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (finished) {
                        Text(
                            stringResource(R.string.dhikr_done_title),
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            color = Accent.ok,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            stringResource(R.string.dhikr_finished, title),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Surface(
                            color = PlateGold,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.fillMaxWidth().height(48.dp).clickable { onBack() }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(stringResource(R.string.dhikr_back_to_list), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF20180A))
                            }
                        }
                    } else {
                        HeroRing(
                            progress = (target - left).toFloat() / target.toFloat(),
                            accent = if (done) Accent.ok else accent,
                            diameter = 86.dp,
                            stroke = 7f
                        ) {
                            Text(
                                if (done) stringResource(R.string.dhikr_done) else plainDigits(left),
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (done) Accent.ok else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            when {
                                done -> stringResource(R.string.dhikr_tap_next)
                                target > 1 -> stringResource(R.string.dhikr_tap_each, plainDigits(left), plainDigits(target))
                                else -> stringResource(R.string.dhikr_tap_finish)
                            },
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun CategoryChip(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(50),
        tonalElevation = if (selected) 0.dp else 2.dp,
        modifier = modifier.clickable { onClick() }
    ) {
        Text(
            text,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 11.dp).fillMaxWidth()
        )
    }
}

/** A section hero: its own colour, so no two tabs look the same. */
@Composable
private fun SectionHero(icon: ImageVector, title: String, note: String, accent: Color, big: String? = null, art: Int? = null) {
    if (art != null) {
        // A card with its own picture: the art rides the top of the card and fades
        // into the surface, and the words keep the theme's own colours.
        Block(accent = accent, art = art) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(46.dp).clip(CircleShape).background(accent.copy(alpha = Tint.chip)),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.material3.Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(23.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text(note, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                }
                if (big != null) {
                    Text(big, color = accent, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        return
    }
    GlassCard(Modifier.fillMaxWidth(), accent = accent) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(46.dp).clip(CircleShape).background(accent.copy(alpha = Tint.chip)),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.material3.Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(23.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text(note, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
            }
            if (big != null) {
                Text(big, color = accent, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** The du'as as a deck of cards you swipe through, each with its source. */
@Composable
private fun DuasScreen(initialQuery: String = "") {
    val all = remember { Duas.all() }
    val pager = rememberPagerState(pageCount = { all.size })
    val accent = Accent.dua
    val scope = rememberCoroutineScope()
    // Swiping through a hundred and thirty du'as to reach one is work, so a
    // title search jumps straight to the page.
    var query by rememberSaveable { mutableStateOf(initialQuery) }
    val matches = remember(query) {
        val q = query.trim()
        if (q.isEmpty()) emptyList()
        else all.withIndex().filter { it.value.title.contains(q) }.take(6)
    }
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenTitle(stringResource(R.string.duas_title), stringResource(R.string.duas_subtitle))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it.take(40) },
            label = { Text(stringResource(R.string.duas_search_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        if (query.isNotBlank()) {
            if (matches.isEmpty()) {
                Text(
                    stringResource(R.string.duas_no_match),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    matches.forEach { entry ->
                        Text(
                            entry.value.title,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(accent.copy(alpha = Tint.pill))
                                .clickable {
                                    query = ""
                                    scope.launch { pager.animateScrollToPage(entry.index) }
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }
        HorizontalPager(
            state = pager,
            pageSpacing = 14.dp,
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) { page ->
            val dua = all[page]
            GlassCard(Modifier.fillMaxSize(), accent = accent, shape = RoundedCornerShape(28.dp)) {
                Text(
                    dua.title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
                Spacer(Modifier.height(10.dp))
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    Text(
                        dua.text,
                        fontSize = 18.sp,
                        lineHeight = 34.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(Modifier.height(8.dp))
                GlowDivider(accent)
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.duas_source, dua.source.substringBefore('/')),
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr
            ) {
                Text(
                    "${pager.currentPage + 1} / ${all.size}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.duas_swipe), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * Everything the commitment screen needs to know, and the few things it can ask for.
 * The screen itself is [CommitContent], which takes this instead of an Activity, so a
 * render can draw the real screen with the real strings instead of a copy of it.
 */
internal interface CommitHost {
    fun streak(): Int
    fun total(): Int
    fun best(): Int
    fun recorded(): Set<String>
    fun markedToday(today: LocalDate): Set<Int>
    fun togglePrayer(today: LocalDate, index: Int)
    fun hasLog(): Boolean
    fun weekCount(today: LocalDate): Int
    fun clear(): String?
    fun restore(snapshot: String)
    fun nightStart(): Int
    fun nightEnd(): Int
    fun writeNight(start: Int, end: Int)
    fun separator(): String
    fun text(id: Int, vararg args: Any): String
}

@Composable
private fun CommitScreen(activity: MainActivity) {
    val host = remember(activity) {
        object : CommitHost {
            override fun streak() = Commitment.streak(activity)
            override fun total() = Commitment.total(activity)
            override fun best() = Commitment.best(activity)
            override fun recorded() = Commitment.recorded(activity).map { it.toString() }.toSet()
            override fun markedToday(today: LocalDate) = PrayerLog.of(activity, today)
            override fun togglePrayer(today: LocalDate, index: Int) = PrayerLog.toggle(activity, today, index)
            override fun hasLog() = !PrayerLog.isEmpty(activity)
            override fun weekCount(today: LocalDate) = PrayerLog.recentCount(activity, 7, today)
            override fun clear(): String? = PrayerLog.snapshot(activity).also { PrayerLog.clear(activity) }
            override fun restore(snapshot: String) = PrayerLog.restore(activity, snapshot)
            override fun nightStart() = Night.start(activity)
            override fun nightEnd() = Night.end(activity)
            override fun writeNight(start: Int, end: Int) {
                Night.write(activity, start, end)
                Scheduler.scheduleAll(activity)
            }
            override fun separator() = activity.getString(R.string.list_separator)
            override fun text(id: Int, vararg args: Any) = activity.getString(id, *args)
        }
    }
    CommitContent(host)
}

@Composable
internal fun CommitContent(host: CommitHost, initialScroll: Int = 0) {
    val ctx = LocalContext.current
    val now = rememberNow()
    val tick = now / 60_000L
    val streak = remember(tick) { host.streak() }
    val total = remember(tick) { host.total() }
    val best = remember(tick) { host.best() }
    val recorded = remember(tick) { host.recorded() }
    val today = LocalDate.now(PrayerCalculator.zone)
    // The night vigil is part of the commitment, so its two ends are editable
    // here as well as in settings, and both read the same stored pair.
    var nightStart by remember { mutableIntStateOf(host.nightStart()) }
    var nightEnd by remember { mutableIntStateOf(host.nightEnd()) }
    var nightStatus by remember { mutableStateOf("") }
    // His own record of the five prayers, kept on this phone only.
    var logRefresh by remember { mutableIntStateOf(0) }
    // One tap clears it; the same screen offers the way back for as long as he
    // stays here, so a stray tap cannot cost him the record.
    var clearedTo by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState(initialScroll))
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SectionHero(
            Icons.Rounded.EmojiEvents,
            stringResource(R.string.commit_hero_title),
            stringResource(R.string.commit_hero_sub),
            Accent.commit, "$streak", art = R.drawable.card_days
        )

        Surface(
            color = Forest,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box {
                // Its own picture, the companion of the one above: the night skyline,
                // laid under the green and covered by a scrim that deepens towards the
                // words so the gold number keeps its contrast.
                Image(
                    painter = painterResource(R.drawable.card_streak),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = 0.55f,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    Modifier.matchParentSize().background(
                        Brush.verticalGradient(
                            listOf(Forest.copy(alpha = 0.88f), Forest.copy(alpha = 0.55f))
                        )
                    )
                )
                Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.commit_streak_now), fontSize = 12.sp, color = CreamSoft)
                Text(
                    if (streak == 0) stringResource(R.string.commit_no_streak)
                    else pluralStringResource(R.plurals.commit_streak_days, streak, plainDigits(streak)),
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = GoldBright
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                    Column {
                        Text("$total", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = CreamSoft)
                        Text(stringResource(R.string.commit_total_days), fontSize = 10.sp, color = Mist)
                    }
                    Column {
                        Text("$best", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = CreamSoft)
                        Text(stringResource(R.string.commit_longest), fontSize = 10.sp, color = Mist)
                    }
                }
                }
            }
        }

        // The five prayers, marked by him, stored here and nowhere else. No
        // colour turns red over a missed one, and an empty record says nothing
        // rather than scolding him.
        Block(Accent.prayer) {
            Text(
                stringResource(R.string.commit_prayers_saved),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = GoldBright
            )
            val marked = remember(logRefresh, tick) { host.markedToday(today) }
            val markContext = LocalContext.current
            val markedNames = remember(marked) {
                marked.sorted().map { markContext.getString(Prayer.five[it].label) }
            }
            Text(
                if (marked.isEmpty()) stringResource(R.string.commit_prayers_empty)
                else stringResource(
                    R.string.commit_prayers_today,
                    markedNames.joinToString(host.separator())
                ),
                fontSize = 12.sp,
                color = Mist
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Prayer.five.forEachIndexed { index, prayer ->
                    val on = index in marked
                    Text(
                        stringResource(prayer.label),
                        fontSize = 11.sp,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                        color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (on) Accent.prayer
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .clickable {
                                host.togglePrayer(today, index)
                                logRefresh++
                            }
                            .padding(vertical = 9.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }
            // A count of what he did, with no total to measure himself against:
            // nothing here should read as a score. An empty record shows no
            // count at all rather than a zero.
            val week = remember(logRefresh, tick) { host.weekCount(today) }
            if (host.hasLog()) {
                Text(
                    pluralStringResource(R.plurals.commit_week_count, week, plainDigits(week)),
                    fontSize = 11.sp,
                    color = Mist
                )
            }
            Text(
                stringResource(R.string.commit_privacy_note),
                fontSize = 10.sp,
                color = Mist
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.commit_clear),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CreamSoft,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            clearedTo = host.clear()
                            logRefresh++
                        }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
                val back = clearedTo
                if (back != null) {
                    Text(
                        stringResource(R.string.commit_cleared_undo),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = GoldBright,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                host.restore(back)
                                clearedTo = null
                                logRefresh++
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // The two ends of the night, where the commitment itself lives.
        Block(Accent.commit, art = R.drawable.scene_night) {
            Text(
                stringResource(R.string.settings_night_vigil),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = GoldBright
            )
            Text(
                Night.line(ctx, nightStart, nightEnd),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                stringResource(R.string.settings_night_time_note),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NightTimeButton(stringResource(R.string.settings_night_starts), nightStart) { picked ->
                    if (!Night.valid(picked, nightEnd)) {
                        nightStatus = host.text(R.string.settings_night_same)
                    } else {
                        nightStart = picked
                        host.writeNight(nightStart, nightEnd)
                        nightStatus = host.text(R.string.settings_night_set, Night.line(ctx, nightStart, nightEnd))
                    }
                }
                NightTimeButton(stringResource(R.string.settings_night_ends), nightEnd) { picked ->
                    if (!Night.valid(nightStart, picked)) {
                        nightStatus = host.text(R.string.settings_night_same)
                    } else {
                        nightEnd = picked
                        host.writeNight(nightStart, nightEnd)
                        nightStatus = host.text(R.string.settings_night_set, Night.line(ctx, nightStart, nightEnd))
                    }
                }
            }
            if (nightStatus.isNotBlank()) {
                Text(nightStatus, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Leaf)
            }
        }

        Block(Accent.commit) {
            Text(
                stringResource(R.string.commit_two_weeks),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            val days = (13 downTo 0).map { today.minusDays(it.toLong()) }
            days.chunked(7).forEach { week ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    week.forEach { day ->
                        val done = day.toString() in recorded
                        Column(
                            Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(if (done) Leaf else MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                if (done) {
                                    androidx.compose.material3.Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        // White on the day's deep green, dark ink on the
                                        // night's sage: one of them was unreadable before.
                                        tint = if (LocalDark.current) LocalBrand.current.deeper else Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                "${day.dayOfMonth}",
                                fontSize = 9.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        Block(Accent.commit) {
            Text(
                stringResource(R.string.commit_badges),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(
                    3 to stringResource(R.string.commit_badge_3),
                    7 to stringResource(R.string.commit_badge_7),
                    30 to stringResource(R.string.commit_badge_30),
                    100 to stringResource(R.string.commit_badge_100)
                ).forEach { (days, label) ->
                    val earned = best >= days
                    Column(
                        Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(if (earned) Gold.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            androidx.compose.material3.Icon(
                                Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = if (earned) Gold else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Text(
                            label,
                            fontSize = 10.sp,
                            color = if (earned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Text(
                if (best == 0) stringResource(R.string.commit_badge_none)
                else stringResource(R.string.commit_badge_best, plainDigits(best)),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Block(Accent.commit) {
            Text(
                stringResource(R.string.commit_how_days),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                stringResource(R.string.commit_how_days_note),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun SettingsScreen(activity: MainActivity) {
    val prefs = activity.getSharedPreferences("sakina", Context.MODE_PRIVATE)
    var prayerEnabled by remember { mutableStateOf(prefs.getBoolean("prayer_enabled", true)) }
    var nightEnabled by remember { mutableStateOf(prefs.getBoolean("night_enabled", true)) }
    // Both ends of the night vigil, as he last saved them.
    var nightStart by remember { mutableIntStateOf(Night.start(activity)) }
    var nightEnd by remember { mutableIntStateOf(Night.end(activity)) }
    var status by remember { mutableStateOf("") }
    var before by remember { mutableStateOf(prefs.getInt("before_adhan", ScheduleRules.DEFAULT_BEFORE_ADHAN_MIN).toString()) }
    var iqama by remember { mutableStateOf(prefs.getInt("iqama_delay", ScheduleRules.DEFAULT_IQAMA_DELAY_MIN).toString()) }
    var duration by remember { mutableStateOf(prefs.getInt("prayer_duration", ScheduleRules.DEFAULT_PRAYER_DURATION_MIN).toString()) }
    var after by remember { mutableStateOf(prefs.getInt("after_prayer", ScheduleRules.DEFAULT_AFTER_PRAYER_MIN).toString()) }
    var remind by remember { mutableIntStateOf(prefs.getInt("remind_before", ScheduleRules.DEFAULT_REMIND_BEFORE_MIN)) }
    var hideCall by remember { mutableStateOf(prefs.getBoolean("hide_call_button", false)) }
    var hideExit by remember { mutableStateOf(prefs.getBoolean("hide_exit_button", false)) }
    var callLength by remember { mutableStateOf(EmergencyPass.minutes(activity).toString()) }
    var key by remember { mutableStateOf("") }
    var refresh by remember { mutableIntStateOf(0) }
    val dpm = activity.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    val admin = ComponentName(activity, SakinaAdminReceiver::class.java)
    val isOwner = remember(refresh) { dpm.isDeviceOwnerApp(activity.packageName) }
    val isAdmin = remember(refresh) { dpm.isAdminActive(admin) }
    val alarmManager = activity.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val exactAllowed = remember(refresh) { Build.VERSION.SDK_INT < 31 || alarmManager.canScheduleExactAlarms() }
    val powerManager = activity.getSystemService(Context.POWER_SERVICE) as PowerManager
    val batteryExempt = remember(refresh) { powerManager.isIgnoringBatteryOptimizations(activity.packageName) }
    val overlayAllowed = remember(refresh) { Settings.canDrawOverlays(activity) }
    val fullScreenAllowed = remember(refresh) {
        Build.VERSION.SDK_INT < 34 ||
            activity.getSystemService(android.app.AppOpsManager::class.java)
                .unsafeCheckOpNoThrow("android:use_full_screen_intent", android.os.Process.myUid(), activity.packageName) ==
            android.app.AppOpsManager.MODE_ALLOWED
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SectionHero(
            Icons.Rounded.Settings,
            stringResource(R.string.settings_hero_title),
            stringResource(R.string.settings_hero_sub),
            Accent.settings
        )

        // The shade card, with its price written under it and a preview of exactly what
        // the notification shows.
        var ongoingOn by remember { mutableStateOf(prefs.getBoolean("ongoing_notif", true)) }
        val nextPrayer = remember(refresh) { runCatching { OngoingNotification.nextPrayer(activity) }.getOrNull() }
        OngoingNotificationSetting(
            enabled = ongoingOn,
            onToggle = { on ->
                ongoingOn = on
                prefs.edit().putBoolean("ongoing_notif", on).apply()
                if (on) OngoingNotification.update(activity) else OngoingNotification.cancel(activity)
            },
            prayer = nextPrayer?.first?.let { activity.getString(it.label) } ?: "",
            hijri = Hijri.today(activity).text(activity),
            countdown = OngoingNotification.countdownText(
                (nextPrayer?.second ?: System.currentTimeMillis()) - System.currentTimeMillis()
            )
        )

        // Language after the first launch lives here too, not only on the welcome
        // screen: a reader who picked the wrong one on day one had no way back.
        var langOpen by remember { mutableStateOf(false) }
        val currentLang = LangStore.chosen(activity) ?: Lang.AR
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().clickable { langOpen = !langOpen }
        ) {
            Column(
                Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.settings_language),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Text(currentLang.label, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                }
                if (langOpen) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Lang.offered.forEach { lang ->
                            val on = lang == currentLang
                            Surface(
                                color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.weight(1f).clickable {
                                    LangStore.set(activity, lang)
                                    activity.recreate()
                                }
                            ) {
                                Text(
                                    lang.label,
                                    fontSize = 11.sp,
                                    textAlign = TextAlign.Center,
                                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // His answer to whatever he just tapped, at the top of the screen where
        // he can see it. It used to sit at the very bottom of a long scroll, so
        // a switch near the top confirmed itself somewhere off screen.
        if (status.isNotBlank()) {
            Surface(
                color = Leaf.copy(alpha = 0.16f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    status,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                )
            }
        }

        var showReady by remember { mutableStateOf(false) }
        // The readiness sheet is a screen of its own inside settings, so back
        // closes it before it leaves the settings screen.
        BackHandler(enabled = showReady) { showReady = false }
        if (showReady) {
            ReadinessScreen(activity) { showReady = false }
            return@Column
        }

        Surface(
            color = MaterialTheme.colorScheme.primary,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth().clickable { showReady = true }
        ) {
            Text(
                stringResource(R.string.settings_readiness),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 13.dp)
            )
        }

        Block(Accent.settings) {
            Text(
                stringResource(R.string.settings_appearance),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                stringResource(R.string.settings_appearance_note),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppTheme.values().forEach { option ->
                    CategoryChip(stringResource(option.label), themeIndex.intValue == option.ordinal, Modifier.weight(1f)) {
                        themeIndex.intValue = option.ordinal
                        ThemeStore.write(activity, option.ordinal)
                        status = activity.getString(R.string.settings_appearance_set, option.label)
                    }
                }
            }
            Text(
                stringResource(R.string.settings_daynight),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 6.dp)
            )
            Text(
                stringResource(R.string.settings_daynight_note),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.values().forEach { option ->
                    CategoryChip(stringResource(option.label), themeMode.value == option, Modifier.weight(1f)) {
                        themeMode.value = option
                        ThemeStore.writeMode(activity, option.ordinal)
                        status = activity.getString(R.string.settings_mode_set, activity.getString(option.label))
                    }
                }
            }
        }

        SettingSwitch(
            stringResource(R.string.settings_prayer_protection),
            stringResource(
                R.string.settings_prayer_protection_note,
                plainDigits(prefs.getInt("before_adhan", ScheduleRules.DEFAULT_BEFORE_ADHAN_MIN)),
                plainDigits(prefs.getInt("after_prayer", ScheduleRules.DEFAULT_AFTER_PRAYER_MIN))
            ),
            prayerEnabled
        ) {
            prayerEnabled = it
            prefs.edit().putBoolean("prayer_enabled", it).apply()
            Scheduler.scheduleAll(activity)
            status = activity.getString(if (it) R.string.settings_prayer_on else R.string.settings_prayer_off)
        }
        SettingSwitch(
            stringResource(R.string.settings_night_vigil),
            stringResource(
                R.string.settings_night_note,
                plainDigits(Night.GRACE_MIN),
                Night.line(activity, nightStart, nightEnd)
            ),
            nightEnabled
        ) {
            nightEnabled = it
            prefs.edit().putBoolean("night_enabled", it).apply()
            Scheduler.scheduleAll(activity)
            status = if (it) activity.getString(R.string.settings_night_on, Night.line(activity, nightStart, nightEnd))
            else activity.getString(R.string.settings_night_off)
        }

        // The two ends are his. A night window normally crosses midnight, so the
        // pair is read as one window: an end that is not after the start means
        // tomorrow morning, and equal times are refused out loud instead of
        // quietly producing an empty window.
        Block(Accent.commit) {
            Text(
                stringResource(R.string.settings_night_time),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                stringResource(R.string.settings_night_time_note),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NightTimeButton(stringResource(R.string.settings_night_starts), nightStart) { picked ->
                    if (!Night.valid(picked, nightEnd)) {
                        status = activity.getString(R.string.settings_night_same)
                    } else {
                        nightStart = picked
                        Night.write(activity, nightStart, nightEnd)
                        Scheduler.scheduleAll(activity)
                        status = activity.getString(R.string.settings_night_set, Night.line(activity, nightStart, nightEnd))
                    }
                }
                NightTimeButton(stringResource(R.string.settings_night_ends), nightEnd) { picked ->
                    if (!Night.valid(nightStart, picked)) {
                        status = activity.getString(R.string.settings_night_same)
                    } else {
                        nightEnd = picked
                        Night.write(activity, nightStart, nightEnd)
                        Scheduler.scheduleAll(activity)
                        status = activity.getString(R.string.settings_night_set, Night.line(activity, nightStart, nightEnd))
                    }
                }
            }
            Text(
                Night.line(activity, nightStart, nightEnd),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        // What the lock screen shows, and how long a call may run. Both are his
        // to change, and hiding a button never hides the way out: the secret key
        // still opens from a long press on the countdown.
        Block(Accent.prayer) {
            Text(
                stringResource(R.string.settings_lock_buttons),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                stringResource(R.string.settings_lock_buttons_note),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            // As device owner the lock is a true kiosk, so the call button is the
            // only way out of the phone that does not need the secret key. The
            // switch refuses there and says why; the exit switch below is his.
            val canHideCall = LockSwitches.callHideAllowed(isOwner)
            SettingSwitch(
                stringResource(R.string.settings_hide_call),
                if (canHideCall) stringResource(R.string.settings_hide_call_note)
                else stringResource(R.string.settings_hide_call_owner),
                hideCall && canHideCall,
                enabled = canHideCall
            ) {
                hideCall = it
                prefs.edit().putBoolean("hide_call_button", it).apply()
                status = activity.getString(if (it) R.string.settings_hidden_on else R.string.settings_hidden_off)
            }
            SettingSwitch(
                stringResource(R.string.settings_hide_exit),
                stringResource(R.string.settings_hide_exit_note),
                hideExit
            ) {
                hideExit = it
                prefs.edit().putBoolean("hide_exit_button", it).apply()
                status = activity.getString(if (it) R.string.settings_hidden_on else R.string.settings_hidden_off)
            }
            // How fast the pictures on the listening screen change. Two seconds is
            // his own default; the longer ones are there because two is fast.
            Text(
                stringResource(R.string.quran_photo_seconds),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 10.dp)
            )
            Text(
                stringResource(R.string.quran_photo_seconds_note),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            var photoSeconds by remember { mutableIntStateOf(QuranImages.seconds(activity)) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                QuranImages.CHOICES.forEach { choice ->
                    CategoryChip(
                        plainDigits(choice) + " " + stringResource(R.string.quran_seconds_short),
                        photoSeconds == choice,
                        Modifier.weight(1f)
                    ) {
                        photoSeconds = choice
                        QuranImages.setSeconds(activity, choice)
                    }
                }
            }
            Text(
                stringResource(R.string.settings_call_length),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 6.dp)
            )
            Text(
                stringResource(
                    R.string.settings_call_length_note,
                    plainDigits(EmergencyPass.MIN_CALL_MINUTES),
                    plainDigits(EmergencyPass.MAX_CALL_MINUTES)
                ),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            NumberSetting(stringResource(R.string.settings_call_length_field), callLength) { callLength = it }
            Button(
                onClick = {
                    val value = callLength.toIntOrNull()
                    if (value == null || value !in EmergencyPass.MIN_CALL_MINUTES..EmergencyPass.MAX_CALL_MINUTES) {
                        status = activity.getString(
                            R.string.settings_call_length_bad,
                            plainDigits(EmergencyPass.MIN_CALL_MINUTES),
                            plainDigits(EmergencyPass.MAX_CALL_MINUTES)
                        )
                    } else {
                        prefs.edit().putInt("call_minutes", value).apply()
                        status = activity.getString(R.string.settings_call_length_saved, plainDigits(value))
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.settings_call_length_save)) }
        }

        Block(Accent.settings) {
            Text(
                stringResource(R.string.settings_remind),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                if (remind == 0) stringResource(R.string.settings_remind_none)
                else stringResource(R.string.settings_remind_note, plainDigits(remind)),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0, 10, 15, 20).forEach { minutes ->
                    CategoryChip(
                        if (minutes == 0) stringResource(R.string.settings_remind_chip_none)
                        else stringResource(R.string.settings_remind_chip_min, plainDigits(minutes)),
                        remind == minutes,
                        Modifier.weight(1f)
                    ) {
                        remind = minutes
                        prefs.edit().putInt("remind_before", minutes).apply()
                        Scheduler.scheduleAll(activity)
                        status = if (minutes == 0) activity.getString(R.string.settings_remind_off)
                        else activity.getString(R.string.settings_remind_on, plainDigits(minutes))
                    }
                }
            }
        }

        Block(Accent.settings) {
            Text(
                stringResource(R.string.settings_durations),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            NumberSetting(stringResource(R.string.settings_duration_before), before) { before = it }
            NumberSetting(stringResource(R.string.settings_duration_iqama), iqama) { iqama = it }
            NumberSetting(stringResource(R.string.settings_duration_prayer), duration) { duration = it }
            NumberSetting(stringResource(R.string.settings_duration_after), after) { after = it }
            Button(
                onClick = {
                    val values = listOf(before, iqama, duration, after).map { it.toIntOrNull() }
                    if (values.any { it == null || it !in 0..180 }) {
                        status = activity.getString(R.string.settings_durations_bad)
                    } else if (values.sumOf { it!! } < 1) {
                        // All four at zero would make a window that opens and shuts
                        // in the same minute, so the lock would never appear and
                        // nothing would say why.
                        status = activity.getString(R.string.settings_durations_zero)
                    } else {
                        prefs.edit()
                            .putInt("before_adhan", values[0]!!)
                            .putInt("iqama_delay", values[1]!!)
                            .putInt("prayer_duration", values[2]!!)
                            .putInt("after_prayer", values[3]!!)
                            .apply()
                        Scheduler.scheduleAll(activity)
                        status = activity.getString(R.string.settings_durations_saved)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.settings_durations_save)) }
        }

        Block(Accent.settings) {
            Text(
                stringResource(R.string.settings_key_title),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                if (SecretKey.hasKey(activity)) stringResource(R.string.settings_key_saved)
                else stringResource(R.string.settings_key_none),
                fontSize = 12.sp,
                color = if (SecretKey.hasKey(activity)) Leaf else WarmAmber
            )
            OutlinedTextField(
                value = key,
                onValueChange = { key = it.filter(Char::isDigit).take(8) },
                colors = fieldColours(),
                label = { Text(stringResource(R.string.settings_key_new)) },
                supportingText = { Text(stringResource(R.string.settings_key_hint)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    if (key.length < 4) {
                        status = activity.getString(R.string.settings_key_short)
                    } else {
                        SecretKey.save(activity, key)
                        key = ""
                        status = activity.getString(R.string.settings_key_saved_status)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.settings_key_save)) }
        }

        Block(Accent.settings) {
            Text(
                stringResource(R.string.settings_strength),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            val allowed = stringResource(R.string.settings_state_allowed)
            // «الشاشة» is feminine, so its row keeps its own wording; the other rows are
            // about masculine subjects and share one. Arabic agrees the verb with the
            // subject of each row, so a single string would put a wrong ending on one.
            val needsPermission = stringResource(R.string.settings_state_needs_permission)
            val needsPermissionF = stringResource(R.string.settings_state_needs_permission_f)
            val off = stringResource(R.string.settings_state_off)
            StatusLine(
                stringResource(R.string.settings_row_admin),
                if (isOwner) stringResource(R.string.settings_admin_owner)
                else if (isAdmin) stringResource(R.string.settings_admin_plain) else off,
                isOwner
            )
            // «التنبيهات» is a non-human plural, which Arabic agrees as feminine singular.
            StatusLine(stringResource(R.string.settings_row_exact), if (exactAllowed) allowed else needsPermissionF, exactAllowed)
            StatusLine(stringResource(R.string.settings_row_fullscreen), if (fullScreenAllowed) allowed else needsPermissionF, fullScreenAllowed)
            StatusLine(stringResource(R.string.settings_row_overlay), if (overlayAllowed) allowed else needsPermission, overlayAllowed)
            StatusLine(stringResource(R.string.settings_row_battery), if (batteryExempt) allowed else off, batteryExempt)
            Text(
                stringResource(R.string.settings_strength_note),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = {
                    if (!isAdmin) {
                        val request = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                            .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin)
                            .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, activity.getString(R.string.settings_admin_explanation))
                        activity.startActivity(request)
                    } else if (isOwner) {
                        try {
                            val dialer = activity.packageManager
                                .resolveActivity(Intent(Intent.ACTION_DIAL), 0)?.activityInfo?.packageName
                            val allowed = mutableSetOf(activity.packageName)
                            if (!dialer.isNullOrBlank()) allowed.add(dialer)
                            dpm.setLockTaskPackages(admin, allowed.toTypedArray())
                            if (Build.VERSION.SDK_INT >= 28) {
                                dpm.setLockTaskFeatures(admin, DevicePolicyManager.LOCK_TASK_FEATURE_NONE)
                            }
                            status = activity.getString(R.string.settings_restricted_ready)
                        } catch (e: Exception) {
                            status = activity.getString(
                                R.string.settings_restricted_failed,
                                e.localizedMessage ?: activity.getString(R.string.settings_unknown_error)
                            )
                        }
                    } else {
                        status = activity.getString(R.string.settings_restricted_needs_owner)
                    }
                    refresh++
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (isOwner) stringResource(R.string.settings_prepare_strong)
                    else if (isAdmin) stringResource(R.string.settings_check_mode)
                    else stringResource(R.string.settings_enable_admin)
                )
            }
            OutlinedButton(
                onClick = {
                    Scheduler.scheduleAll(activity)
                    refresh++
                    status = activity.getString(R.string.settings_schedule_updated)
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.settings_schedule_update)) }
            if (Build.VERSION.SDK_INT >= 31 && !exactAllowed) {
                OutlinedButton(
                    onClick = {
                        activity.startActivity(
                            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                                .setData(Uri.parse("package:" + activity.packageName))
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.settings_allow_exact)) }
            }
            if (!overlayAllowed) {
                OutlinedButton(
                    onClick = {
                        runCatching {
                            activity.startActivity(
                                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
                                    .setData(Uri.parse("package:" + activity.packageName))
                            )
                        }.onFailure { status = activity.getString(R.string.settings_allow_overlay_note) }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.settings_allow_overlay)) }
            }
            if (Build.VERSION.SDK_INT >= 34 && !fullScreenAllowed) {
                OutlinedButton(
                    onClick = {
                        activity.startActivity(
                            Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
                                .setData(Uri.parse("package:" + activity.packageName))
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.settings_allow_fullscreen)) }
            }
            if (!batteryExempt) {
                OutlinedButton(
                    onClick = {
                        runCatching {
                            activity.startActivity(
                                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                                    .setData(Uri.parse("package:" + activity.packageName))
                            )
                        }.onFailure { status = activity.getString(R.string.settings_battery_note) }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.settings_allow_battery)) }
            }
        }

        // The footer said 1.2.0 for six versions because it was typed by hand.
        // It now reads the version the phone actually installed.
        val versionName = remember {
            runCatching {
                activity.packageManager.getPackageInfo(activity.packageName, 0).versionName
            }.getOrNull().orEmpty()
        }
        SourcesBlock(Accent.settings)
        Text(
            stringResource(R.string.settings_version_footer, versionName),
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(4.dp))
    }
}

/**
 * The home header: the greeting, today's two dates, and the mark. Extracted so the
 * snapshot tests can render the real header instead of a copy of it.
 */
@Composable
internal fun HomeHeader(today: LocalDate) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                stringResource(R.string.greeting),
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                localDate(LocalContext.current, today) + " · " + Hijri.of(today).text(LocalContext.current),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp
            )
        }
        // The full mark, plate and lettering included, as he drew it.
        Image(
            painter = painterResource(R.drawable.sakina_mark),
            contentDescription = null,
            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)),
            contentScale = ContentScale.Crop
        )
    }
}

/** Renders the real header for the snapshot tests. */
@Composable
internal fun SnapshotHeader(dark: Boolean) {
    val brand = brandFor(AppTheme.SAKINA, dark)
    val colors = schemeFor(AppTheme.SAKINA, dark)
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalBrand provides brand,
        LocalDark provides dark
    ) {
        MaterialTheme(colorScheme = colors) {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(16.dp)
            ) { HomeHeader(LocalDate.now(PrayerCalculator.zone)) }
        }
    }
}

/** Just the compass, so the Kaaba and the dial can be judged at the size they appear. */
@Composable
internal fun SnapshotCompass(dark: Boolean, onTarget: Boolean = false) {
    val brand = brandFor(AppTheme.SAKINA, dark)
    val colors = schemeFor(AppTheme.SAKINA, dark)
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalBrand provides brand,
        LocalDark provides dark
    ) {
        MaterialTheme(colorScheme = colors) {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // No shadow here: the real screen draws the Kaaba with none, and a
                // shadow above the mark read as a stray dot on the ring.
                Image(
                    painter = painterResource(R.drawable.kaaba_mark),
                    contentDescription = null,
                    modifier = Modifier.height(if (onTarget) 92.dp else 82.dp),
                    contentScale = ContentScale.Fit
                )
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
                    QiblaDial(
                        roseRotation = 0f,
                        needleAngle = if (onTarget) 0f else 40f,
                        northAngle = 0f,
                        trustworthy = true,
                        needleVisible = true,
                        onTarget = onTarget
                    )
                }
                // The three sizes he specified, at the sizes the screen uses: the
                // degree small, the guidance large, "تم" largest and green.
                Text(
                    "139 درجة",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    if (onTarget) "تم" else "وجّه هاتفك نحو اليمين",
                    color = if (onTarget) Accent.ok else MaterialTheme.colorScheme.onSurface,
                    fontSize = if (onTarget) 42.sp else 26.sp,
                    fontWeight = FontWeight.Bold
                )
                if (!onTarget) {
                    Text(
                        "يُحتسب الاتجاه صحيحًا داخل ±2°",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(10.dp))
                // The nudge as it sits on the real screen: under the dial, quiet.
                CalibrationTab(onOpen = {})
            }
        }
    }
}

/**
 * The calibration guide over a dial, so the scrim and the oval button can be
 * judged in both themes before anything reaches a phone.
 */
@Composable
internal fun SnapshotGuide(dark: Boolean) {
    val brand = brandFor(AppTheme.SAKINA, dark)
    val colors = schemeFor(AppTheme.SAKINA, dark)
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalBrand provides brand,
        LocalDark provides dark
    ) {
        MaterialTheme(colorScheme = colors) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                Column(
                    Modifier.fillMaxSize().padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
                        QiblaDial(
                            roseRotation = 0f,
                            needleAngle = 40f,
                            northAngle = 0f,
                            trustworthy = true,
                            needleVisible = true,
                            onTarget = false
                        )
                    }
                    Text(
                        "139 درجة",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                CalibrationGuide(onClose = {})
            }
        }
    }
}

/**
 * The adhkar home as it now looks: the two section cards, which are the way in,
 * and the occasions under them. No preview list anywhere.
 */
@Composable
internal fun SnapshotAdhkarHome(dark: Boolean) {
    val brand = brandFor(AppTheme.SAKINA, dark)
    val colors = schemeFor(AppTheme.SAKINA, dark)
    val hour = 19
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalBrand provides brand,
        LocalDark provides dark
    ) {
        MaterialTheme(colorScheme = colors) {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                ScreenTitle(stringResource(R.string.nav_adhkar), stringResource(R.string.adhkar_subtitle))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    listOf(
                        stringResource(R.string.adhkar_morning_card) to Adhkar.categories.first { it.title.contains("الصباح") }.items.size,
                        stringResource(R.string.adhkar_evening_card) to AdhkarEvening.items.size
                    ).forEachIndexed { index, pair ->
                        val chosen = index == 1
                        PressableCard(
                            accent = if (chosen) Accent.adhkar else MaterialTheme.colorScheme.onSurfaceVariant,
                            onClick = {},
                            modifier = Modifier.weight(1f).height(104.dp),
                            shape = RoundedCornerShape(22.dp),
                            padding = 14.dp
                        ) {
                            Text(
                                pair.first,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                pluralStringResource(R.plurals.adhkar_count, pair.second, plainDigits(pair.second)),
                                color = Accent.adhkar,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                if (index == (if (hour in 4..14) 0 else 1)) stringResource(R.string.adhkar_now) else "",
                                color = Accent.adhkar,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Text(stringResource(R.string.adhkar_occasions), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Adhkar.categories.filter { !it.title.contains("الصباح") }.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { category ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(14.dp),
                                    tonalElevation = 1.dp,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        category.title,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp)
                                    )
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/**
 * The two key fields with a key typed in, on the same dark ground the onboarding
 * uses, so the harness can photograph what he actually sees.
 */
@Composable
internal fun SnapshotSecretKey() {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            Modifier
                .fillMaxSize()
                .background(Color(0xFF0B1224))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(stringResource(R.string.secret_title), color = CreamSoft, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(
                stringResource(R.string.secret_body),
                color = Mist,
                fontSize = 12.sp,
                lineHeight = 20.sp
            )
            SecretKeyFields(key = "4712", confirm = "4712", onKey = {}, onConfirm = {})
        }
    }
}

/**
 * The evening list as the harness photographs it: the section name, how many
 * entries it holds, and the first two as they sit in the list.
 */
@Composable
internal fun SnapshotEveningList(dark: Boolean) {
    val brand = brandFor(AppTheme.SAKINA, dark)
    val colors = schemeFor(AppTheme.SAKINA, dark)
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalBrand provides brand,
        LocalDark provides dark
    ) {
        MaterialTheme(colorScheme = colors) {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "أذكار المساء",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    plainDigits(AdhkarEvening.items.size) + " ذكرًا · بنصها وعددها وترتيبها كما في الصفحة",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AdhkarEvening.items.take(2).forEachIndexed { index, entry ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(18.dp),
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                plainDigits(index + 1),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Accent.adhkar
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                entry.text,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 4,
                                modifier = Modifier.weight(1f)
                            )
                            if (entry.repeat > 1) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "×" + plainDigits(entry.repeat),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                Text(
                    "المصدر: " + AdhkarEvening.source,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** The night card as it now looks, for the harness to photograph. */
@Composable
internal fun SnapshotNightCard(dark: Boolean) {
    val brand = brandFor(AppTheme.SAKINA, dark)
    val colors = schemeFor(AppTheme.SAKINA, dark)
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalBrand provides brand,
        LocalDark provides dark
    ) {
        MaterialTheme(colorScheme = colors) {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Block(Accent.commit, art = R.drawable.scene_night) {
                    Text(
                        "المجاهدة الليلية",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "11:10 م — 4:20 ص",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        stringResource(R.string.settings_night_time_note),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NightTimeButton("تبدأ", 23 * 60 + 10) {}
                        NightTimeButton("تنتهي", 4 * 60 + 20) {}
                    }
                }
            }
        }
    }
}

/**
 * The screenshot harness's way in: the new pieces composed with fixed sample
 * data and no Activity, so the JVM renderer can draw them and I can look at the
 * result before anything reaches a phone.
 */
@Composable
internal fun SnapshotGallery(dark: Boolean) {
    val brand = brandFor(AppTheme.SAKINA, dark)
    val colors = schemeFor(AppTheme.SAKINA, dark)
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalBrand provides brand,
        LocalDark provides dark
    ) {
        MaterialTheme(colorScheme = colors) {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                PrayerLandscapeCard(
                    title = stringResource(R.string.prayer_current),
                    name = Prayer.ASR,
                    timeLabel = "3:42 م",
                    note = "وقتها الآن",
                    fraction = 0.42f,
                    remaining = null,
                    accent = Accent.prayer
                )
                PrayerLandscapeCard(
                    title = stringResource(R.string.prayer_next),
                    name = Prayer.FAJR,
                    timeLabel = "5:12 ص",
                    note = "بكرة",
                    fraction = 0.7f,
                    remaining = 3 * 3_600_000L + 25 * 60_000L,
                    accent = GoldBright
                )
                DhikrCard(
                    Adhkar.categories.first().items.first(),
                    Accent.adhkar,
                    big = true,
                    slot = "snapshot"
                )
                // The compass as he will see it: the Kaaba in front of the dial,
                // the needle swinging to it, here 40 degrees off.
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(
                        painter = painterResource(R.drawable.kaaba_mark),
                        contentDescription = null,
                        modifier = Modifier.height(48.dp),
                        contentScale = ContentScale.Fit
                    )
                    Box(Modifier.fillMaxWidth(0.86f).aspectRatio(1f)) {
                        QiblaDial(
                            roseRotation = 0f,
                            needleAngle = 40f,
                            northAngle = 0f,
                            trustworthy = true,
                            needleVisible = true,
                            onTarget = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ScreenTitle(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun Block(accent: Color? = null, art: Int? = null, content: @Composable ColumnScope.() -> Unit) {
    if (art != null) {
        // A card with its own picture: the artwork rides the top of the card and
        // fades into its surface, so the words below keep the theme's own colours
        // and stay readable in both themes.
        val shape = RoundedCornerShape(22.dp)
        val surface = MaterialTheme.colorScheme.surface
        Surface(
            color = surface,
            shape = shape,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Box(Modifier.fillMaxWidth().height(104.dp)) {
                    Image(
                        painter = painterResource(art),
                        contentDescription = null,
                        modifier = Modifier.matchParentSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        Modifier.matchParentSize().background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, surface.copy(alpha = 0.92f))
                            )
                        )
                    )
                }
                Column(
                    Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                    content = content
                )
            }
        }
        return
    }
    if (accent == null) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(22.dp),
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp), content = content)
        }
    } else {
        GlassCard(Modifier.fillMaxWidth(), accent = accent, shape = RoundedCornerShape(22.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp), content = content)
        }
    }
}

@Composable
private fun SettingSwitch(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
        }
    }
}

/**
 * One set of colours for every text field in the app, so what he types is always
 * visible: the text and the mask dots take the surface colour, and the cursor and
 * the focused label take the accent. A field that inherits a dark-on-dark pair is
 * a field he cannot use.
 */
@Composable
internal fun fieldColours() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent,
    cursorColor = MaterialTheme.colorScheme.primary,
    focusedLabelColor = MaterialTheme.colorScheme.primary,
    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant
)

@Composable
private fun NumberSetting(label: String, value: String, onValue: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { onValue(it.filter(Char::isDigit).take(3)) },
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun StatusLine(label: String, value: String, ok: Boolean) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (ok) Leaf else WarmAmber)
    }
}

@Composable
private fun DhikrCard(
    dhikr: Adhkar.Dhikr,
    accent: Color = Accent.adhkar,
    big: Boolean = false,
    slot: String = ""
) {
    val target = dhikr.repeat.coerceAtLeast(1)
    // The count runs down to zero the way a tally is kept by hand: 33, 32, 31,
    // and when it reaches zero it says so instead of running into negatives.
    var left by rememberSaveable(dhikr.text + slot) { mutableIntStateOf(target) }
    val done = left <= 0
    val view = LocalView.current
    GlassCard(Modifier.fillMaxWidth(), accent = accent) {
        // Arabic for an Arabic reader; for anyone else the sourced pronunciation and
        // meaning first, with the Arabic kept verbatim behind its own chevron.
        DhikrBody(dhikr.text, accent, big)
        if (dhikr.repeat > 1) {
            Spacer(Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    Modifier.clickable {
                        if (done) {
                            left = target
                            Haptics.tap(view)
                        } else {
                            left -= 1
                            if (left == 0) Haptics.done(view) else Haptics.tap(view)
                        }
                    }
                ) {
                    HeroRing(
                        progress = (target - left).toFloat() / target.toFloat(),
                        accent = if (done) Accent.ok else accent,
                        diameter = 68.dp,
                        stroke = 6f
                    ) {
                        Text(
                            if (done) stringResource(R.string.dhikr_done) else plainDigits(left),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (done) Accent.ok else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Text(
                    if (done) stringResource(R.string.dhikr_finished_count, plainDigits(target))
                    else stringResource(R.string.dhikr_count_each, plainDigits(left), plainDigits(target)),
                    fontSize = 11.sp,
                    color = if (done) Accent.ok else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        // The text is never retyped anywhere, so a copy carries the same words.
        val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
        var copied by remember(dhikr.text) { mutableStateOf(false) }
        Text(
            if (copied) stringResource(R.string.dhikr_copied) else stringResource(R.string.dhikr_copy),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (copied) Accent.ok else accent,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable {
                    clipboard.setText(androidx.compose.ui.text.AnnotatedString(dhikr.text))
                    copied = true
                    Haptics.tap(view)
                }
                .padding(horizontal = 6.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun clockOf(epochMillis: Long): String = clockText(epochMillis)

private fun shortSpan(millis: Long): String {
    val seconds = (millis / 1000L).coerceAtLeast(0L)
    val hours = seconds / 3600L
    val minutes = (seconds % 3600L) / 60L
    val rest = seconds % 60L
    return if (hours > 0) String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, rest)
    else String.format(Locale.US, "%02d:%02d", minutes, rest)
}

/**
 * The home screen as the harness photographs it, built from the same pieces the app
 * puts there. The prayer times are the app's own calculation for its default place
 * and today's date, not invented numbers, and the window comes from the same plan
 * the app schedules from.
 */
@Composable
internal fun SnapshotHomeScreen(dark: Boolean) {
    val brand = brandFor(AppTheme.SAKINA, dark)
    val colors = schemeFor(AppTheme.SAKINA, dark)
    val today = LocalDate.now()
    val times = PrayerCalculator.forDate(today)
    val clock = java.time.LocalTime.now(PrayerCalculator.zone)
    val nowMinute = clock.hour * 60 + clock.minute
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalBrand provides brand,
        LocalDark provides dark
    ) {
        MaterialTheme(colorScheme = colors) {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HomeHeader(today)
                PrayerStrip(times, nowMinute) {}
            }
        }
    }
}

/** The du'as screen as the harness photographs it: the list, not a search result. */
@Composable
internal fun SnapshotDuas(dark: Boolean) {
    val brand = brandFor(AppTheme.SAKINA, dark)
    val colors = schemeFor(AppTheme.SAKINA, dark)
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalBrand provides brand,
        LocalDark provides dark
    ) {
        MaterialTheme(colorScheme = colors) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                DuasScreen()
            }
        }
    }
}

/** The top of the home screen alone, with nothing below it: greeting, date, strip. */
@Composable
internal fun SnapshotHomeTop(dark: Boolean) {
    val brand = brandFor(AppTheme.SAKINA, dark)
    val colors = schemeFor(AppTheme.SAKINA, dark)
    val today = LocalDate.now()
    val times = PrayerCalculator.forDate(today)
    val clock = java.time.LocalTime.now(PrayerCalculator.zone)
    val nowMinute = clock.hour * 60 + clock.minute
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalBrand provides brand,
        LocalDark provides dark
    ) {
        MaterialTheme(colorScheme = colors) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HomeHeader(today)
                PrayerStrip(times, nowMinute) {}
            }
        }
    }
}

/** The dhikr page mid-count, as the harness photographs it. */
@Composable
internal fun SnapshotDhikrPage(dark: Boolean, indexOverride: Int = -1, left: Int = -1) {
    val brand = brandFor(AppTheme.SAKINA, dark)
    val colors = schemeFor(AppTheme.SAKINA, dark)
    val category = Adhkar.categories.first()
    val items = category.items
    // A dhikr that is actually counted, so the picture shows a count in progress.
    val index = (if (indexOverride >= 0) indexOverride else items.indexOfFirst { it.repeat >= 3 })
        .coerceIn(0, items.lastIndex)
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalBrand provides brand,
        LocalDark provides dark
    ) {
        MaterialTheme(colorScheme = colors) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                DhikrPage(
                    items = items,
                    index = index,
                    title = category.title,
                    accent = Accent.adhkar,
                    onBack = {},
                    onNext = {},
                    startAt = if (left >= 0) left
                    else (items[index].repeat.coerceAtLeast(1) * 2 / 3).coerceAtLeast(1)
                )
            }
        }
    }
}

/**
 * The four calculation methods as the settings screen lists them. Umm al-Qura is
 * the one whose own name carries a number, so this is the render that shows the
 * number sitting inside the sentence in each language.
 */
@Composable
internal fun SnapshotMethodRows(dark: Boolean) {
    val colors = schemeFor(AppTheme.SAKINA, dark)
    val context = LocalContext.current
    MaterialTheme(colorScheme = colors) {
        Column(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                stringResource(R.string.prayer_method),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            PrayerCalculator.Method.entries.forEach { method ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = method == PrayerCalculator.Method.UMM_AL_QURA, onClick = null)
                    Text(method.label(context), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

/**
 * The two lock switches as the settings screen draws them. With the app as device
 * owner the call switch refuses and the exit switch is untouched, which is the
 * pair this render exists to show.
 */
@Composable
internal fun SnapshotLockSwitches(owner: Boolean, dark: Boolean) {
    val colors = schemeFor(AppTheme.SAKINA, dark)
    MaterialTheme(colorScheme = colors) {
        Column(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val canHideCall = LockSwitches.callHideAllowed(owner)
            SettingSwitch(
                stringResource(R.string.settings_hide_call),
                if (canHideCall) stringResource(R.string.settings_hide_call_note)
                else stringResource(R.string.settings_hide_call_owner),
                checked = !owner,
                enabled = canHideCall,
                onChange = {}
            )
            SettingSwitch(
                stringResource(R.string.settings_hide_exit),
                stringResource(R.string.settings_hide_exit_note),
                checked = true,
                onChange = {}
            )
        }
    }
}

/**
 * The prayer times as the promo needs them: the app's own home header, prayer strip and
 * the current/next cards, scrolled by a given amount and with the clock moved forward,
 * so a frame sequence shows a real scroll over a live countdown.
 */
@Composable
internal fun SnapshotPrayerTimes(scrollPx: Int = 0, secondsAhead: Int = 0, dark: Boolean = false) {
    val brand = brandFor(AppTheme.SAKINA, dark)
    val colors = schemeFor(AppTheme.SAKINA, dark)
    val today = LocalDate.now(PrayerCalculator.zone)
    val times = PrayerCalculator.forDate(today)
    val nowMillis = System.currentTimeMillis() + secondsAhead * 1000L
    val nowMinute = minuteOfDay(nowMillis)
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalBrand provides brand,
        LocalDark provides dark
    ) {
        MaterialTheme(colorScheme = colors) {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .statusBarsPadding()
                    .verticalScroll(rememberScrollState(scrollPx))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HomeHeader(today)
                PrayerStrip(times, nowMinute) {}
                PrayerNowCards(times, nowMillis)
            }
        }
    }
}

/**
 * The appearance block of the settings screen on its own: the theme colours and the
 * day/night mode chips, drawn with the chosen chip filled. `modeIndex` lets a frame
 * sequence show the choice moving from automatic to dark.
 */
@Composable
internal fun SnapshotThemeChips(modeIndex: Int = 0, dark: Boolean = false) {
    val colors = schemeFor(AppTheme.SAKINA, dark)
    val context = LocalContext.current
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, LocalDark provides dark) {
        MaterialTheme(colorScheme = colors) {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .statusBarsPadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    stringResource(R.string.settings_appearance),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    stringResource(R.string.settings_appearance_note),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppTheme.values().forEach { option ->
                        CategoryChip(stringResource(option.label), option == AppTheme.SAKINA, Modifier.weight(1f)) {}
                    }
                }
                Text(
                    stringResource(R.string.settings_daynight),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 6.dp)
                )
                Text(
                    stringResource(R.string.settings_daynight_note),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.values().forEach { option ->
                        CategoryChip(
                            stringResource(option.label),
                            option.ordinal == modeIndex,
                            Modifier.weight(1f)
                        ) {}
                    }
                }
                Text(
                    stringResource(R.string.settings_mode_set, stringResource(ThemeMode.of(modeIndex).label)),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

/** The du'a screen with a search typed into it, so a frame can show the result appearing. */
@Composable
internal fun SnapshotDuasSearch(query: String, dark: Boolean = false) {
    val colors = schemeFor(AppTheme.SAKINA, dark)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, LocalDark provides dark) {
        MaterialTheme(colorScheme = colors) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                DuasScreen(initialQuery = query)
            }
        }
    }
}
