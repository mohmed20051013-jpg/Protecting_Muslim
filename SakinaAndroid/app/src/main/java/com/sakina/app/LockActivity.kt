package com.sakina.app

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

private val LockInk: Color
    @Composable @ReadOnlyComposable get() = LocalBrand.current.deeper

private val LockGold: Color
    @Composable @ReadOnlyComposable get() = LocalBrand.current.accentBright

private val LockCream: Color
    @Composable @ReadOnlyComposable get() = LocalBrand.current.soft

private val LockMint: Color
    @Composable @ReadOnlyComposable get() = LocalBrand.current.muted

class LockActivity : ComponentActivity() {
    private val handler = Handler(Looper.getMainLooper())
    private var allowLeaveUntil = 0L
    // Android shows its own "pin this app" dialog the first time; the re-assert
    // stands back for a moment so that dialog can be answered.
    private var pinGraceUntil = 0L
    @Volatile private var exiting = false
    // True only while this screen is in front: every timer and every redraw of
    // ours is gated on it, so a dark or covered phone costs nothing.
    private val resumedState = mutableStateOf(false)
    private var watchJob: Job? = null

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase.inLang())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The glass is only asked to light when the alarm opens the window at its
        // own prayer time. A re-assert, a return from the dialer or a relaunch must
        // never light a dark screen: the power button belongs to him, and a lock
        // that refuses to go dark is also a lock that burns the battery.
        val forWindow = intent.getLongExtra("lock_until", 0L) > 0L
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            if (forWindow) setTurnScreenOn(true)
        } else {
            // Android 5 and 6 have no show-when-locked call, only the window flags.
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
            if (forWindow) {
                @Suppress("DEPRECATION")
                window.addFlags(WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
            }
        }
        hideSystemBars()

        val prefs = getSharedPreferences("sakina", MODE_PRIVATE)
        // A notification or a test harness may hand us the window directly.
        val requested = intent.getLongExtra("lock_until", 0L)
        if (requested > System.currentTimeMillis()) {
            prefs.edit()
                .putLong("lock_until", requested)
                .putBoolean("lock_is_night", intent.getBooleanExtra("night", false))
                .apply()
        }

        // Pin the lock on every install, not only when the app is device owner.
        // As device owner this is a true kiosk with no exit combo; as a normal app
        // the system shows its own one-time "pin this app" confirmation, and after
        // that Home and Recents are blocked by Android itself instead of by our
        // re-assert. Both are better than a re-assert alone, so try it either way.
        val dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        pinGraceUntil = System.currentTimeMillis() + 6_000L
        // Remember whether the phone let us pin, so the readiness card can tell the truth
        // instead of guessing; a refusal here is what the owner has to fix in settings.
        runCatching { startLockTask() }
            .onSuccess { prefs.edit().putBoolean("pinning_ok", true).apply() }
            .onFailure { prefs.edit().putBoolean("pinning_ok", false).apply() }

        // The watchdog runs only while this screen is in front. Paused or dark,
        // there is no timer of ours left running at all.

        setContent {
            val resumed by resumedState
            themeIndex.intValue = ThemeStore.read(this)
            val brand = brandFor(AppTheme.of(themeIndex.intValue), dark = true)
            val night = prefs.getBoolean("lock_is_night", false)
            val adhkar = remember(night) { Adhkar.forLock(night) }
            var dhikrIndex by remember { mutableIntStateOf(0) }
            var remaining by remember {
                mutableLongStateOf((prefs.getLong("lock_until", 0L) - System.currentTimeMillis()).coerceAtLeast(0L))
            }
            // The picture follows the prayer the clock is in, so a night window
            // that crosses Fajr changes from night to dawn while it is up.
            var scene by remember { mutableIntStateOf(Scene.of(this@LockActivity)) }
            var prayerNow by remember { mutableStateOf(Scene.name(this@LockActivity)) }
            LaunchedEffect(resumed) {
                if (!resumed) return@LaunchedEffect
                while (true) {
                    delay(30_000L)
                    scene = Scene.of(this@LockActivity)
                    prayerNow = Scene.name(this@LockActivity)
                }
            }
            // Set by the receiver when the lock comes back from an emergency pass.
            val cameBack = remember { prefs.getBoolean("returned_from_pass", false) }
            LaunchedEffect(Unit) {
                if (cameBack) prefs.edit().putBoolean("returned_from_pass", false).apply()
            }
            var showPin by remember { mutableStateOf(false) }
            var pin by remember { mutableStateOf("") }
            var wrong by remember { mutableStateOf(false) }

            // The countdown ticks only while this screen is resumed. The moment the
            // glass goes dark the effect is cancelled, so nothing of ours runs in the
            // background; on the way back it recomputes from the stored end time, so
            // the number he sees after turning the screen on is the true one.
            LaunchedEffect(resumed) {
                if (!resumed) return@LaunchedEffect
                while (true) {
                    remaining = (prefs.getLong("lock_until", 0L) - System.currentTimeMillis()).coerceAtLeast(0L)
                    if (remaining <= 0L) break
                    delay(1_000L)
                }
            }
            BackHandler(enabled = true) { /* the reminder stays until the time ends or the key is entered */ }

            CompositionLocalProvider(LocalBrand provides brand) {
                MaterialTheme(
                    colorScheme = darkColorScheme(
                        primary = brand.accentBright,
                        background = brand.deeper,
                        surface = brand.deep,
                        onSurface = brand.soft,
                        onBackground = brand.soft
                    )
                ) {
                LockScreen(
                    night = night,
                    scene = scene,
                    remaining = remaining,
                    dhikr = adhkar[dhikrIndex % adhkar.size],
                    onNextDhikr = { dhikrIndex = (dhikrIndex + 1) % adhkar.size },
                    onEmergencyCall = {
                        android.util.Log.i("SakinaLock", "emergency call tapped")
                        // A pinned app cannot hand over to the dialer, and a screen
                        // that shows over the keyguard would sit on top of it, so both
                        // are released for the call. The lock comes back and re-pins as
                        // soon as this screen is in front again.
                        runCatching { stopLockTask() }
                        if (Build.VERSION.SDK_INT >= 27) setShowWhenLocked(false)
                        else runCatching {
                            @Suppress("DEPRECATION")
                            window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
                        }
                        // Five minutes, counted down where he can see it: the
                        // system's chronometer in the shade, because this screen is
                        // gone while the dialer is in front.
                        val passUntil = EmergencyPass.start(this@LockActivity)
                        allowLeaveUntil = passUntil
                        // The dialer is an ordinary app and cannot show over the
                        // keyguard, so the keyguard is asked to step aside first.
                        runCatching {
                            (getSystemService(Context.KEYGUARD_SERVICE) as android.app.KeyguardManager)
                                .requestDismissKeyguard(this@LockActivity, null)
                        }
                        val dial = Intent(Intent.ACTION_DIAL)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                        // Leaving lock task and dropping the show-when-locked flag both
                        // settle a moment later on the system side; launching the dialer
                        // in the same breath can leave the lock sitting on top of it.
                        handler.postDelayed(
                            {
                                android.util.Log.i("SakinaLock", "emergency pass: opening the dialer")
                                runCatching { startActivity(dial) }
                                    .onFailure { android.util.Log.e("SakinaLock", "dialer refused", it) }
                                // A screen shown over the keyguard can sit above an
                                // ordinary app even after that app is started, so the
                                // lock leaves the screen entirely for the pass. The
                                // window is still open: the re-check puts the lock back
                                // once the pass ends.
                                exiting = true
                                handler.removeCallbacks(returnToLock)
                                finish()
                            },
                            600L
                        )
                    },
                    showCallButton = !LockSwitches.callButtonHidden(
                        getSharedPreferences("sakina", MODE_PRIVATE).getBoolean("hide_call_button", false),
                        LockSwitches.isDeviceOwner(this@LockActivity)
                    ),
                    showExitButton = !getSharedPreferences("sakina", MODE_PRIVATE)
                        .getBoolean("hide_exit_button", false),
                    callMinutes = EmergencyPass.minutes(this@LockActivity),
                    onOpenPin = { showPin = true; pin = ""; wrong = false },
                    prayerNow = prayerNow,
                    cameBack = cameBack,
                    showPin = showPin,
                    pin = pin,
                    wrong = wrong,
                    onPinChange = { pin = it.filter(Char::isDigit).take(8); wrong = false },
                    onPinDismiss = { showPin = false; pin = ""; wrong = false },
                    onPinConfirm = {
                        if (SecretKey.matches(this@LockActivity, pin)) {
                            showPin = false
                            closeLock()
                        } else {
                            wrong = true
                        }
                    }
                )
            }
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        reassertSoon()
    }

    override fun onResume() {
        super.onResume()
        resumedState.value = true
        startWatch()
        // Back from the dialer (or from any system screen): pin again and hold.
        val until = getSharedPreferences("sakina", MODE_PRIVATE).getLong("lock_until", 0L)
        if (!exiting && until > System.currentTimeMillis()) {
            if (Build.VERSION.SDK_INT >= 27) setShowWhenLocked(true)
            runCatching { startLockTask() }
                .onSuccess { getSharedPreferences("sakina", MODE_PRIVATE).edit().putBoolean("pinning_ok", true).apply() }
                .onFailure { getSharedPreferences("sakina", MODE_PRIVATE).edit().putBoolean("pinning_ok", false).apply() }
            reassertSoon()
        }
    }

    override fun onPause() {
        super.onPause()
        resumedState.value = false
        watchJob?.cancel()
        watchJob = null
        // Leaving the lock for any reason at all brings it back in a third of a
        // second; only the emergency call gets the short pass below.
        reassertSoon()
    }

    override fun onStart() {
        super.onStart()
        // The watchdog reads this: a lock already on top is left alone.
        getSharedPreferences("sakina", MODE_PRIVATE).edit().putBoolean("lock_showing", true).apply()
    }

    override fun onStop() {
        super.onStop()
        getSharedPreferences("sakina", MODE_PRIVATE).edit().putBoolean("lock_showing", false).apply()
        reassertSoon()
    }

    override fun onDestroy() {
        handler.removeCallbacks(returnToLock)
        super.onDestroy()
    }

    /** Watches the window's end while the screen is in front, and nowhere else. */
    private fun startWatch() {
        watchJob?.cancel()
        watchJob = lifecycleScope.launch {
            val prefs = getSharedPreferences("sakina", MODE_PRIVATE)
            while (isActive) {
                val until = prefs.getLong("lock_until", 0L)
                if (until <= System.currentTimeMillis()) {
                    closeLock()
                    break
                }
                delay(15_000L)
            }
        }
    }

    private fun closeLock() {
        exiting = true
        handler.removeCallbacks(returnToLock)
        val prefs = getSharedPreferences("sakina", MODE_PRIVATE)
        // The owner opened this window with their key, so the watcher must not
        // put the same window back on screen a moment later.
        val dismissedEnd = prefs.getLong("lock_until", 0L)
        prefs.edit()
            .putLong("lock_until", 0L)
            .putBoolean("lock_is_night", false)
            .putLong("dismissed_end", dismissedEnd)
            .apply()
        Scheduler.cancelRecheck(this)
        runCatching { stopLockTask() }
        finishAndRemoveTask()
    }

    /**
     * Without device-owner rights Android cannot forbid Home or Recents, so the
     * reminder brings itself back to the front instead. Calls stay possible: the
     * dialer gets a five minute pass.
     */
    private fun screenOn(): Boolean = runCatching {
        (getSystemService(Context.POWER_SERVICE) as android.os.PowerManager).isInteractive
    }.getOrDefault(true)

    private fun reassertSoon() {
        if (exiting) return
        // A dark screen stays dark. This was the bug he felt: pressing power let
        // this screen bring itself back a third of a second later.
        if (!screenOn()) return
        val until = getSharedPreferences("sakina", MODE_PRIVATE).getLong("lock_until", 0L)
        if (until <= System.currentTimeMillis()) return
        if (System.currentTimeMillis() < allowLeaveUntil) return
        if (System.currentTimeMillis() < leaveUntilFromStore()) return
        if (System.currentTimeMillis() < pinGraceUntil) return
        handler.removeCallbacks(returnToLock)
        handler.postDelayed(returnToLock, 350L)
    }

    private val returnToLock = Runnable {
        if (exiting) return@Runnable
        if (!screenOn()) return@Runnable
        val prefs = getSharedPreferences("sakina", MODE_PRIVATE)
        if (prefs.getLong("lock_until", 0L) <= System.currentTimeMillis()) return@Runnable
        if (System.currentTimeMillis() < allowLeaveUntil) return@Runnable
        if (System.currentTimeMillis() < leaveUntilFromStore()) return@Runnable
        if (System.currentTimeMillis() < pinGraceUntil) return@Runnable
        startActivity(
            Intent(this, LockActivity::class.java)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
                .putExtra("night", prefs.getBoolean("lock_is_night", false))
        )
    }

    /** The emergency pass as any instance of this screen sees it. */
    private fun leaveUntilFromStore(): Long =
        getSharedPreferences("sakina", MODE_PRIVATE).getLong("leave_until", 0L)

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}

@Composable
internal fun LockScreen(
    night: Boolean,
    scene: Int,
    remaining: Long,
    dhikr: Adhkar.Dhikr,
    onNextDhikr: () -> Unit,
    onEmergencyCall: () -> Unit,
    showCallButton: Boolean = true,
    showExitButton: Boolean = true,
    callMinutes: Int = EmergencyPass.MINUTES,
    onOpenPin: () -> Unit,
    prayerNow: String,
    cameBack: Boolean,
    showPin: Boolean,
    pin: String,
    wrong: Boolean,
    onPinChange: (String) -> Unit,
    onPinDismiss: () -> Unit,
    onPinConfirm: () -> Unit
) {
    Box(Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(scene),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            LockInk.copy(alpha = 0.34f),
                            LockInk.copy(alpha = 0.52f),
                            Accent.prayer.copy(alpha = 0.22f),
                            LockInk.copy(alpha = 0.95f)
                        )
                    )
                )
        )
        // The way out and the way to a call are pinned to the bottom of the
        // screen, outside the scroll: a person reaching for an emergency call
        // must never have to scroll a lock screen to find it.
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(R.drawable.sakina_mark),
                contentDescription = null,
                modifier = Modifier
                    .size(68.dp)
                    .clip(RoundedCornerShape(22.dp)),
                contentScale = ContentScale.Crop
            )
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.lock_title), color = LockCream, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text(
                // Which prayer this window is for, not just "prayer time".
                if (night) stringResource(R.string.lock_night_line) else stringResource(R.string.lock_prayer_line, prayerNow),
                color = LockGold, fontSize = 18.sp, fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(16.dp))

            Surface(
                color = Accent.qibla.copy(alpha = 0.20f),
                shape = RoundedCornerShape(24.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, Accent.qibla.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (night) stringResource(R.string.lock_night_dhikr) else stringResource(R.string.lock_after_prayer_dhikr),
                        color = LockGold, fontSize = 14.sp, fontWeight = FontWeight.Bold
                    )
                    Text(
                        dhikr.text,
                        color = LockCream, fontSize = 18.sp, lineHeight = 30.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (dhikr.repeat > 1) {
                        Text(stringResource(R.string.lock_repeat, dhikr.repeat), color = LockMint, fontSize = 13.sp)
                    }
                    Surface(
                        color = Accent.prayer.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .align(Alignment.End)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onNextDhikr)
                    ) {
                        Text(
                            stringResource(R.string.lock_next_dhikr),
                            color = Accent.prayer,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }
            }

        }

            Spacer(Modifier.height(14.dp))
            Text(stringResource(R.string.lock_remaining), color = LockGold, fontSize = 13.sp)
            // The way out stays reachable when he hides its button: a long press on
            // the countdown asks for the secret key. An accessibility service takes
            // the raw gesture for itself, so the same door is offered as an action
            // TalkBack can announce and run.
            val openKeyLabel = stringResource(R.string.lock_open_key_action)
            Text(
                formatRemaining(remaining),
                color = LockGold, fontSize = 40.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .pointerInput(Unit) { detectTapGestures(onLongPress = { onOpenPin() }) }
                    .semantics {
                        customActions = listOf(
                            CustomAccessibilityAction(openKeyLabel) {
                                onOpenPin()
                                true
                            }
                        )
                    }
            )
            Text(stringResource(R.string.lock_ends_alone), color = LockMint, fontSize = 12.sp)
            if (cameBack) {
                // Said plainly when the lock returns from an emergency pass, so it
                // is never an unexplained jump back to this screen.
                Text(
                    stringResource(R.string.lock_back_after_call),
                    color = LockMint, fontSize = 12.sp, textAlign = TextAlign.Center
                )
            }
            Spacer(Modifier.height(14.dp))

            if (showCallButton) {
                Button(
                    onClick = onEmergencyCall,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Accent.prayer.copy(alpha = 0.24f),
                        contentColor = Accent.prayer
                    ),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.lock_emergency_call, plainDigits(callMinutes))) }
            }

            if (showExitButton) {
                TextButton(onClick = onOpenPin) {
                    Text(stringResource(R.string.lock_exit_key), color = Accent.qibla)
                }
            }
        }
    }

    if (showPin) {
        AlertDialog(
            onDismissRequest = onPinDismiss,
            title = { Text(stringResource(R.string.lock_key_title)) },
            text = {
                Column {
                    OutlinedTextField(
                        value = pin,
                        onValueChange = onPinChange,
                        label = { Text(stringResource(R.string.lock_key_field)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                    if (wrong) Text(stringResource(R.string.lock_key_wrong), color = Color(0xFFE8A0A0), fontSize = 13.sp)
                }
            },
            confirmButton = { TextButton(onClick = onPinConfirm) { Text(stringResource(R.string.lock_confirm)) } },
            dismissButton = { TextButton(onClick = onPinDismiss) { Text(stringResource(R.string.lock_cancel)) } }
        )
    }
}

private fun formatRemaining(milliseconds: Long): String {
    val seconds = (milliseconds / 1000L).coerceAtLeast(0L)
    val hours = seconds / 3600L
    val minutes = (seconds % 3600L) / 60L
    val remainder = seconds % 60L
    return if (hours > 0) String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, remainder)
    else String.format(Locale.US, "%02d:%02d", minutes, remainder)
}

/**
 * The lock screen as the harness photographs it: the app's own LockScreen composable
 * in the same brand and the same dark scheme the activity builds, with the countdown
 * running. The remaining time is a fixed number because a render has no saved window;
 * the dhikr, the scene and the wording are the app's own.
 */
@Composable
internal fun SnapshotLockScreen(
    hidden: Boolean = false,
    remaining: Long = 22L * 60L * 1000L + 40L * 1000L,
    scene: Int = R.drawable.scene_land_fajr
) {
    val brand = brandFor(AppTheme.SAKINA, dark = true)
    val adhkar = Adhkar.forLock(false)
    CompositionLocalProvider(LocalBrand provides brand) {
        MaterialTheme(
            colorScheme = androidx.compose.material3.darkColorScheme(
                primary = brand.accentBright,
                background = brand.deeper,
                surface = brand.deep,
                onSurface = brand.soft,
                onBackground = brand.soft
            )
        ) {
            LockScreen(
                night = false,
                scene = scene,
                remaining = remaining,
                dhikr = adhkar.first(),
                onNextDhikr = {},
                onEmergencyCall = {},
                showCallButton = !hidden,
                showExitButton = !hidden,
                onOpenPin = {},
                prayerNow = "صلاة الفجر",
                cameBack = false,
                showPin = false,
                pin = "",
                wrong = false,
                onPinChange = {},
                onPinDismiss = {},
                onPinConfirm = {}
            )
        }
    }
}
