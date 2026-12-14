package com.sakina.app

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.activity.compose.BackHandler
import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.withContext
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** Direction to the Kaaba, worked out on the phone from the saved place. */
object Qibla {
    private const val KAABA_LAT = 21.4224779
    private const val KAABA_LON = 39.8251832

    /**
     * The great-circle initial bearing from the given point to the Kaaba, in
     * degrees clockwise from true north. Not a flat-map approximation.
     */
    fun bearing(latitude: Double, longitude: Double): Double {
        val lat1 = Math.toRadians(latitude)
        val lat2 = Math.toRadians(KAABA_LAT)
        val deltaLon = Math.toRadians(KAABA_LON - longitude)
        val y = sin(deltaLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(deltaLon)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }

    /**
     * How far magnetic north is from true north at this place, in degrees, east
     * positive. Android ships the world magnetic model, so no network is needed.
     */
    fun declination(latitude: Double, longitude: Double): Float = runCatching {
        GeomagneticField(
            latitude.toFloat(), longitude.toFloat(), 0f, System.currentTimeMillis()
        ).declination
    }.getOrDefault(0f)

    /** "139.76" with Arabic-Indic digits, the way the owner writes numbers. */
    fun degreesText(value: Double): String {
        // Ordinary digits: he reads this as a number, not as scripture, and asked
        // for 139 درجة, not Arabic-Indic digits.
        return String.format(Locale.US, "%.0f", value)
    }
}

/**
 * Where the compass points from.
 *
 * The stored place used to be read once and never replaced, so a phone that had never
 * been moved by the app's own "my location" button stayed on Mansoura for good, which
 * is exactly what he saw: a compass fixed on a city he is not in. The rule here is
 * that a live fix wins over the stored place as soon as it is a different spot, and
 * the stored place is only what remains when the phone gives no fix at all.
 */
object QiblaPlace {

    /** A position from the phone's own location provider. */
    data class Fix(val latitude: Double, val longitude: Double)

    /** Anything closer than this counts as the same spot, so the saved label survives a walk. */
    const val SAME_SPOT_METERS = 1_500.0

    fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
            Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
            Math.sin(dLon / 2) * Math.sin(dLon / 2)
        return 2 * r * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
    }

    fun sameSpot(place: PrayerSettings.Current, fix: Fix): Boolean =
        distanceMeters(place.latitude, place.longitude, fix.latitude, fix.longitude) < SAME_SPOT_METERS

    /**
     * The place to use: the live fix with the name found for it, or the stored place
     * when there is no fix, when the fix is where he already was, or when the fix
     * carries no usable name and the stored one is real.
     */
    fun resolve(place: PrayerSettings.Current, fix: Fix?, labelForFix: String?): PrayerSettings.Current {
        // A city or village he picked in the prayer times is the answer for the qibla
        // too, and a passing GPS fix does not overrule his choice.
        if (place.isPicked) return place
        if (fix == null) return place
        if (sameSpot(place, fix) && !place.isDefault) return place
        val label = labelForFix?.takeIf { it.isNotBlank() }
            ?: if (place.isDefault) place.label else place.label
        return place.copy(latitude = fix.latitude, longitude = fix.longitude, label = label)
    }
}

private enum class CompassAccuracy { UNRELIABLE, LOW, MEDIUM, HIGH }

@Composable
internal fun QiblaScreen(activity: MainActivity) {
    val savedPlace = remember(PrayerSettings.revision.intValue) { PrayerSettings.read(activity) }
    // A live fix, so the compass follows where he is. It used to be read once and kept
    // for good, which left the needle pointing from Mansoura wherever he stood.
    var fix by remember { mutableStateOf<QiblaPlace.Fix?>(null) }
    var liveLabel by remember { mutableStateOf<String?>(null) }
    DisposableEffect(Unit) {
        val manager = activity.getSystemService(android.content.Context.LOCATION_SERVICE) as? android.location.LocationManager
        val listener = android.location.LocationListener { location ->
            if (location != null) fix = QiblaPlace.Fix(location.latitude, location.longitude)
        }
        if (manager != null) {
            for (provider in listOf(android.location.LocationManager.GPS_PROVIDER, android.location.LocationManager.NETWORK_PROVIDER)) {
                runCatching { manager.getLastKnownLocation(provider) }
                    .getOrNull()
                    ?.let { fix = QiblaPlace.Fix(it.latitude, it.longitude) }
                runCatching { manager.requestLocationUpdates(provider, 2_000L, 5f, listener, android.os.Looper.getMainLooper()) }
            }
        }
        onDispose {
            if (manager != null) runCatching { manager.removeUpdates(listener) }
        }
    }
    LaunchedEffect(fix) {
        val here = fix ?: return@LaunchedEffect
        if (QiblaPlace.sameSpot(savedPlace, here)) { liveLabel = null; return@LaunchedEffect }
        liveLabel = withContext(kotlinx.coroutines.Dispatchers.IO) { labelAt(activity, here.latitude, here.longitude) }
        // Saved as well, so the times and the qibla agree and the next launch starts
        // from where he actually is instead of from Mansoura again.
        PrayerSettings.saveLocation(
            activity, here.latitude, here.longitude,
            liveLabel ?: activity.getString(R.string.prayer_my_location),
            PrayerSettings.FROM_FIX
        )
        PrayerCalendar.ensure(activity)
        Scheduler.scheduleAll(activity)
    }
    val place = remember(savedPlace, fix, liveLabel) { QiblaPlace.resolve(savedPlace, fix, liveLabel) }
    val bearing = remember(place) { Qibla.bearing(place.latitude, place.longitude) }
    val declination = remember(place) { Qibla.declination(place.latitude, place.longitude) }
    var azimuth by remember { mutableFloatStateOf(0f) }
    var accuracy by remember { mutableStateOf(CompassAccuracy.UNRELIABLE) }
    var hasCompass by remember { mutableStateOf(true) }
    // True north or magnetic north is his choice, so it survives closing the app.
    val prefs = remember { activity.getSharedPreferences("sakina", android.content.Context.MODE_PRIVATE) }
    var showTrueNorth by remember { mutableStateOf(prefs.getBoolean("qibla_true_north", true)) }
    var showOptions by remember { mutableStateOf(false) }
    var showHelp by remember { mutableStateOf(false) }
    var showGuide by remember { mutableStateOf(false) }
    // The movement nudge stops for good once he says he has done it.
    var calibrated by remember { mutableStateOf(prefs.getBoolean("qibla_calibrated", false)) }
    var guideOffered by remember { mutableStateOf(false) }
    var sensorSeen by remember { mutableStateOf(false) }
    // An open help card or compass option closes on back instead of the app.
    BackHandler(enabled = showHelp || showOptions || showGuide) {
        showHelp = false
        showOptions = false
        showGuide = false
    }

    DisposableEffect(Unit) {
        val sensors = activity.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val rotation = sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val magnetic = sensors.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        val gravity = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        // Every listener with the sensor it belongs to, so the compass can be
        // switched off the moment the glass goes dark. A compass left running
        // behind a sleeping screen is the one real drain in this app.
        val listeners = mutableListOf<Pair<SensorEventListener, Sensor>>()

        fun startAll() {
            listeners.forEach { (listener, sensor) ->
                sensors.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
            }
        }

        fun stopAll() {
            listeners.forEach { (listener, _) -> sensors.unregisterListener(listener) }
        }

        fun accuracyOf(value: Int): CompassAccuracy = when (value) {
            SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> CompassAccuracy.HIGH
            SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> CompassAccuracy.MEDIUM
            SensorManager.SENSOR_STATUS_ACCURACY_LOW -> CompassAccuracy.LOW
            else -> CompassAccuracy.UNRELIABLE
        }

        if (rotation != null) {
            val listener = object : SensorEventListener {
                private val matrix = FloatArray(9)
                private val orientation = FloatArray(3)

                override fun onSensorChanged(event: SensorEvent) {
                    sensorSeen = true
                    SensorManager.getRotationMatrixFromVector(matrix, event.values)
                    SensorManager.getOrientation(matrix, orientation)
                    azimuth = ((Math.toDegrees(orientation[0].toDouble()).toFloat()) + 360f) % 360f
                }

                override fun onAccuracyChanged(sensor: Sensor?, value: Int) {
                    accuracy = accuracyOf(value)
                }
            }
            listeners += listener to rotation
        } else if (magnetic != null && gravity != null) {
            // Older phones without a fused rotation vector still have the two raw
            // sensors, and their azimuth is a real reading rather than a guess.
            val listener = object : SensorEventListener {
                private var lastGravity: FloatArray? = null
                private var lastMagnetic: FloatArray? = null
                private val matrix = FloatArray(9)
                private val orientation = FloatArray(3)

                override fun onSensorChanged(event: SensorEvent) {
                    sensorSeen = true
                    if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                        lastGravity = event.values.clone()
                    } else {
                        lastMagnetic = event.values.clone()
                        accuracy = accuracyOf(event.accuracy)
                    }
                    val g = lastGravity ?: return
                    val m = lastMagnetic ?: return
                    if (!SensorManager.getRotationMatrix(matrix, null, g, m)) return
                    SensorManager.getOrientation(matrix, orientation)
                    azimuth = ((Math.toDegrees(orientation[0].toDouble()).toFloat()) + 360f) % 360f
                }

                override fun onAccuracyChanged(sensor: Sensor?, value: Int) = Unit
            }
            listeners += listener to magnetic
            listeners += listener to gravity
        } else {
            hasCompass = false
        }

        // Registered only while this screen is up and the glass is awake.
        startAll()
        val screen = object : android.content.BroadcastReceiver() {
            override fun onReceive(context: Context, intent: android.content.Intent) {
                if (intent.action == android.content.Intent.ACTION_SCREEN_OFF) stopAll() else startAll()
            }
        }
        activity.registerReceiver(
            screen,
            android.content.IntentFilter().apply {
                addAction(android.content.Intent.ACTION_SCREEN_ON)
                addAction(android.content.Intent.ACTION_SCREEN_OFF)
            }
        )
        onDispose {
            runCatching { activity.unregisterReceiver(screen) }
            stopAll()
        }
    }

    // The sensor reads magnetic north; the bearing is measured from true north.
    val trueAzimuth = if (showTrueNorth) azimuth + declination else azimuth
    val shownBearing = if (showTrueNorth) bearing else bearing - declination
    val turn = ((bearing - trueAzimuth + 540.0) % 360.0 - 180.0).toFloat()
    val trustworthy = accuracy == CompassAccuracy.HIGH || accuracy == CompassAccuracy.MEDIUM
    // Two degrees either side: wide enough to settle on, narrow enough to mean it.
    // And never claimed on a compass we cannot trust.
    val onTarget = abs(turn) <= 2f && trustworthy
    // The dial no longer turns: it sits still and only the needle moves, which is
    // what he asked for. So the needle carries the turn itself, measured from the
    // top of the screen. Needle at the Kaaba means the phone faces the qibla.
    val needleTarget = turn
    // The needle follows the sensor instead of jumping to each reading: the shown
    // angle takes the shortest way round to the newest one. The sensor stays the
    // truth; the animation only smooths how the needle gets there.
    var needleShown by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(needleTarget) {
        val delta = ((needleTarget - needleShown + 540f) % 360f) - 180f
        val from = needleShown
        animate(0f, 1f, animationSpec = tween(420, easing = LinearEasing)) { v, _ ->
            needleShown = from + delta * v
        }
    }

    // When the sensor itself says it cannot be trusted, the movement guide opens
    // on its own, once per visit. After that it stays behind the tab.
    LaunchedEffect(accuracy, sensorSeen) {
        if (sensorSeen && hasCompass && !guideOffered && accuracy == CompassAccuracy.UNRELIABLE) {
            guideOffered = true
            showGuide = true
        }
    }

    Box(Modifier.fillMaxSize()) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScreenTitle(stringResource(R.string.qibla_title), stringResource(R.string.qibla_subtitle, place.label))

        GlassCard(
            Modifier.fillMaxWidth(),
            accent = Accent.qibla,
            shape = RoundedCornerShape(28.dp)
        ) {
            Column(
                Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (hasCompass) {
                    // The Kaaba is not on the dial: it stands in front of it, at the
                    // top, and he turns until the needle comes to it.
                    Image(
                        painter = painterResource(R.drawable.kaaba_mark),
                        contentDescription = stringResource(R.string.qibla_kaaba),
                        modifier = Modifier.height(if (onTarget && trustworthy) 76.dp else 66.dp),
                        contentScale = ContentScale.Fit
                    )
                    // Air between the Kaaba and the rim, so it stands in front of
                    // the instrument instead of looking like part of it.
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
                        QiblaDial(
                            roseRotation = 0f,
                            needleAngle = needleShown,
                            northAngle = 0f,
                            trustworthy = trustworthy,
                            needleVisible = accuracy != CompassAccuracy.UNRELIABLE,
                            onTarget = onTarget
                        )
                        CornerButton(
                            icon = Icons.Rounded.Settings,
                            label = stringResource(R.string.qibla_settings_label),
                            modifier = Modifier.align(Alignment.TopStart),
                            onClick = {
                                showOptions = !showOptions
                                if (showOptions) showHelp = false
                            }
                        )
                        CornerButton(
                            icon = Icons.Rounded.HelpOutline,
                            label = stringResource(R.string.qibla_help_label),
                            modifier = Modifier.align(Alignment.TopEnd),
                            onClick = {
                                showHelp = !showHelp
                                if (showHelp) showOptions = false
                            }
                        )
                    }
                } else {
                    // Without a compass the number is the whole answer, so it is
                    // the loud one on that screen.
                    Text(
                        stringResource(R.string.qibla_degrees, Qibla.degreesText(shownBearing)),
                        fontSize = 40.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                // With a dial the number is a reference, not the instruction: he
                // reads the guidance line, so the number stays small.
                Text(
                    stringResource(R.string.qibla_degrees, Qibla.degreesText(shownBearing)),
                    fontSize = if (hasCompass) 15.sp else 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    if (showTrueNorth) stringResource(R.string.qibla_from_north) else stringResource(R.string.qibla_from_magnetic),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Three sizes, and the one that matters is the loudest: the
                // number is small, the turn is large, and "تم" is the biggest
                // thing on the screen, in green.
                val aligned = onTarget && trustworthy
                val warning = !hasCompass || accuracy == CompassAccuracy.UNRELIABLE ||
                    accuracy == CompassAccuracy.LOW
                Text(
                    when {
                        !hasCompass -> stringResource(R.string.qibla_no_sensor)
                        accuracy == CompassAccuracy.UNRELIABLE -> stringResource(R.string.qibla_unreliable)
                        accuracy == CompassAccuracy.LOW -> stringResource(R.string.qibla_weak)
                        aligned -> stringResource(R.string.qibla_aligned)
                        // The real difference between where the phone points and
                        // the bearing, not a fixed sentence.
                        turn > 0f -> stringResource(R.string.qibla_turn_right)
                        else -> stringResource(R.string.qibla_turn_left)
                    },
                    fontSize = when {
                        aligned -> 42.sp
                        warning -> 13.sp
                        else -> 26.sp
                    },
                    fontWeight = if (warning) FontWeight.Normal else FontWeight.Bold,
                    lineHeight = when {
                        aligned -> 50.sp
                        warning -> 20.sp
                        else -> 34.sp
                    },
                    color = when {
                        aligned -> Accent.ok
                        warning -> MaterialTheme.colorScheme.onSurfaceVariant
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                    textAlign = TextAlign.Center
                )

                // The tolerance is said out loud instead of living only in the
                // code: the needle counts as on target inside two degrees.
                if (hasCompass && trustworthy && !aligned) {
                    Text(
                        stringResource(R.string.qibla_tolerance),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                if (hasCompass) {
                    AccuracyChip(accuracy)
                }

                // The quiet nudge: a picture of the movement and one line, under
                // the dial, until he says he has done it.
                if (hasCompass && !calibrated) {
                    CalibrationTab(onOpen = { showGuide = true })
                }

                if (showOptions && hasCompass) {
                    CompassOptions(
                        showTrueNorth = showTrueNorth,
                        declination = declination,
                        onSwitch = {
                            showTrueNorth = it
                            prefs.edit().putBoolean("qibla_true_north", it).apply()
                        }
                    )
                }

                if (showHelp) {
                    HelpCard(onClose = { showHelp = false })
                }
            }
        }

        GlassCard(
            Modifier.fillMaxWidth(),
            accent = Accent.qibla,
            shape = RoundedCornerShape(22.dp)
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.qibla_number_note),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(stringResource(R.string.qibla_legend_kaaba), fontSize = 11.sp, color = LocalBrand.current.amber)
                    Text(stringResource(R.string.qibla_dial_fixed), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }

        // The guide sits over the screen, never inside the dial, so the instrument
        // keeps its size and its place while he reads.
        if (showGuide) {
            CalibrationGuide(onClose = {
                showGuide = false
                calibrated = true
                prefs.edit().putBoolean("qibla_calibrated", true).apply()
            })
        }
    }
}

@Composable
private fun AccuracyChip(accuracy: CompassAccuracy) {
    val (text, colour) = when (accuracy) {
        CompassAccuracy.HIGH -> stringResource(R.string.qibla_acc_high) to Leaf
        CompassAccuracy.MEDIUM -> stringResource(R.string.qibla_acc_medium) to MaterialTheme.colorScheme.onSurfaceVariant
        CompassAccuracy.LOW -> stringResource(R.string.qibla_acc_low) to MaterialTheme.colorScheme.secondary
        CompassAccuracy.UNRELIABLE -> stringResource(R.string.qibla_acc_unreliable) to MaterialTheme.colorScheme.secondary
    }
    Surface(color = colour.copy(alpha = 0.16f), shape = RoundedCornerShape(50)) {
        Text(
            text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = colour,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun CompassOptions(showTrueNorth: Boolean, declination: Float, onSwitch: (Boolean) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            NorthOption(stringResource(R.string.qibla_north_true), showTrueNorth, Modifier.weight(1f)) { onSwitch(true) }
            NorthOption(stringResource(R.string.qibla_north_magnetic), !showTrueNorth, Modifier.weight(1f)) { onSwitch(false) }
        }
        Text(
            stringResource(
                R.string.qibla_north_diff,
                Qibla.degreesText(abs(declination).toDouble()),
                stringResource(if (declination >= 0) R.string.qibla_east else R.string.qibla_west)
            ),
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun NorthOption(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        color = if (selected) Accent.qibla.copy(alpha = 0.28f) else Color.Transparent,
        shape = RoundedCornerShape(13.dp),
        modifier = modifier.clickable { onClick() }
    ) {
        Text(
            text,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp)
        )
    }
}

@Composable
private fun HelpCard(onClose: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(stringResource(R.string.qibla_how_title), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            listOf(
                stringResource(R.string.qibla_how_1),
                stringResource(R.string.qibla_how_2),
                stringResource(R.string.qibla_how_3),
                stringResource(R.string.qibla_how_4)
            ).forEach { line ->
                Text("• " + line, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
            }
            Text(
                stringResource(R.string.qibla_close),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Accent.qibla,
                modifier = Modifier.clickable { onClose() }.padding(vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun CornerButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
        shape = CircleShape,
        border = androidx.compose.foundation.BorderStroke(1.dp, Accent.qibla.copy(alpha = 0.45f)),
        modifier = modifier.padding(10.dp).size(34.dp).clickable { onClick() }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
    }
}

/**
 * The dial: an engraved rose with fine ticks and the cardinal letters, and one
 * gold needle above it. The dial is fixed on the screen and never turns; the
 * needle is the only thing that moves, and it comes to the Kaaba at the top
 * exactly when the phone faces the qibla.
 */
/**
 * The dial, built the way he asked for it: the face is a picture of a real brass
 * instrument with an enamelled rose and engraved degrees, the needle is its own
 * picture on a cut-out background, and the Kaaba is a third picture that sits
 * outside the ring at the top. Only the motion is code: the face turns with the
 * phone, the needle swings to the bearing, and when the needle reaches the Kaaba
 * the green check appears. Nothing is drawn as a stock shape.
 */
@Composable
internal fun QiblaDial(
    roseRotation: Float,
    needleAngle: Float,
    northAngle: Float,
    trustworthy: Boolean,
    needleVisible: Boolean,
    onTarget: Boolean
) {
    val brand = LocalBrand.current
    val ok = Accent.ok
    val surface = MaterialTheme.colorScheme.background
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val dial = maxWidth
        // The needle picture is drawn centred, so its own middle is the pivot:
        // it turns around the dial's centre with no offset. Its tip reaches 92%
        // of the radius, just inside the rim where the Kaaba sits.
        val needleHeight = dial * 0.92f
        Image(
            painter = painterResource(R.drawable.compass_face),
            contentDescription = null,
            modifier = Modifier.fillMaxSize().rotate(roseRotation),
            contentScale = ContentScale.Fit
        )
        // The degrees are drawn here, not baked into the picture: crisp gold on the
        // green field, upright, the same weight all the way round, so they read at
        // any angle instead of sinking into the metal.
        val numeralRadius = dial * 0.372f
        for (i in 0 until 12) {
            val angle = Math.toRadians(i * 30.0 - 90.0)
            Text(
                plainDigits(i * 30),
                color = Color(0xFFF2DCA8),
                fontSize = (dial.value * 0.047f).sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.absoluteOffset(
                    x = numeralRadius * cos(angle).toFloat(),
                    y = numeralRadius * sin(angle).toFloat()
                )
            )
        }
        if (needleVisible) {
            Image(
                painter = painterResource(R.drawable.compass_needle),
                contentDescription = null,
                modifier = Modifier
                    .height(needleHeight)
                    .rotate(needleAngle),
                contentScale = ContentScale.Fit
            )
        }
        Canvas(Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            val centre = Offset(size.width / 2f, size.height / 2f)
            if (onTarget && needleVisible) {
                // On target is the needle at the Kaaba, and the green check says so.
                val mark = radius * 0.17f
                drawCircle(color = surface.copy(alpha = 0.92f), radius = mark, center = centre)
                drawCircle(color = ok.copy(alpha = 0.55f), radius = mark, center = centre, style = Stroke(width = 3f))
                val w = mark * 0.66f
                val a = Offset(centre.x - w * 0.60f, centre.y + w * 0.06f)
                val b = Offset(centre.x - w * 0.12f, centre.y + w * 0.50f)
                val c = Offset(centre.x + w * 0.62f, centre.y - w * 0.48f)
                drawLine(color = ok, start = a, end = b, strokeWidth = mark * 0.26f, cap = StrokeCap.Round)
                drawLine(color = ok, start = b, end = c, strokeWidth = mark * 0.26f, cap = StrokeCap.Round)
            } else if (!trustworthy) {
                // An unreliable sensor gets no needle and no claim: the face is
                // shown, dimmed, and the words underneath explain why.
                drawCircle(color = surface.copy(alpha = 0.55f), radius = radius, center = centre)
            }
        }
    }
}

private fun DrawScope.drawDiamond(at: Offset, size: Float, colour: Color) {
    val path = Path().apply {
        moveTo(at.x, at.y - size)
        lineTo(at.x + size, at.y)
        lineTo(at.x, at.y + size)
        lineTo(at.x - size, at.y)
        close()
    }
    drawPath(path, colour)
}

private fun DrawScope.drawStar(centre: Offset, outer: Float, inner: Float, colour: Color, points: Int) {
    val path = Path()
    for (i in 0 until points * 2) {
        val radius = if (i % 2 == 0) outer else inner
        val angle = Math.toRadians((i * 180.0 / points) - 90.0)
        val x = centre.x + (cos(angle) * radius).toFloat()
        val y = centre.y + (sin(angle) * radius).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, colour, style = Stroke(width = 1.2f))
}

/** A teardrop: a point at the Kaaba end, rounded at the tail, with a tick inside. */
private fun DrawScope.drawNeedle(
    centre: Offset,
    tip: Offset,
    tail: Offset,
    radius: Float,
    top: Color,
    bottom: Color,
    trustworthy: Boolean,
    surface: Color
) {
    val dx = tip.x - centre.x
    val dy = tip.y - centre.y
    val length = kotlin.math.hypot(dx, dy).coerceAtLeast(1f)
    val ux = dx / length
    val uy = dy / length
    val px = -uy
    val py = ux
    val half = radius * 0.085f
    val shoulder = Offset(centre.x + ux * length * 0.34f, centre.y + uy * length * 0.34f)

    val path = Path().apply {
        moveTo(tip.x, tip.y)
        cubicTo(
            shoulder.x + px * half, shoulder.y + py * half,
            centre.x + ux * radius * 0.10f + px * half, centre.y + uy * radius * 0.10f + py * half,
            tail.x, tail.y
        )
        cubicTo(
            centre.x + ux * radius * 0.10f - px * half, centre.y + uy * radius * 0.10f - py * half,
            shoulder.x - px * half, shoulder.y - py * half,
            tip.x, tip.y
        )
        close()
    }
    drawPath(
        path,
        Brush.linearGradient(colors = listOf(top, bottom), start = tip, end = tail)
    )
    drawCircle(color = bottom, radius = half, center = tail)
    val tickStart = Offset(centre.x + ux * length * 0.52f, centre.y + uy * length * 0.52f)
    val tickEnd = Offset(centre.x + ux * length * 0.26f, centre.y + uy * length * 0.26f)
    drawLine(
        color = surface.copy(alpha = if (trustworthy) 0.85f else 0.5f),
        start = tickStart,
        end = tickEnd,
        strokeWidth = radius * 0.012f,
        cap = StrokeCap.Round
    )
}

/** The Kaaba as a small upright cube with its band and door, riding the rim. */
private fun DrawScope.drawKaaba(at: Offset, half: Float, gold: Color, dark: Color) {
    val left = at.x - half
    val top = at.y - half
    drawRoundRect(
        color = gold,
        topLeft = Offset(left, top),
        size = androidx.compose.ui.geometry.Size(half * 2f, half * 2f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(half * 0.22f, half * 0.22f)
    )
    drawRect(
        color = dark.copy(alpha = 0.75f),
        topLeft = Offset(left, top + half * 0.72f),
        size = androidx.compose.ui.geometry.Size(half * 2f, half * 0.28f)
    )
    drawRect(
        color = dark.copy(alpha = 0.75f),
        topLeft = Offset(at.x + half * 0.18f, top + half * 1.08f),
        size = androidx.compose.ui.geometry.Size(half * 0.36f, half * 0.6f)
    )
}

/**
 * The small tab under the dial: a picture of the figure-eight movement, one line
 * and a way in. It is a tab, not a wall, so the dial stays the thing he uses, and
 * it disappears once he has done the movement.
 */
@Composable
internal fun CalibrationTab(onOpen: () -> Unit) {
    Surface(
        color = Accent.qibla.copy(alpha = 0.10f),
        shape = RoundedCornerShape(50),
        border = androidx.compose.foundation.BorderStroke(1.dp, Accent.qibla.copy(alpha = 0.38f)),
        modifier = Modifier.fillMaxWidth().clickable { onOpen() }
    ) {
        Row(
            Modifier.padding(start = 7.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // The movement itself, in motion: a gold figure eight traced round a phone. A
            // still cannot show a movement as clearly as the movement does.
            val loop = rememberInfiniteTransition(label = "calibration")
            val trace by loop.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(2600, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "trace"
            )
            Box(
                Modifier.size(48.dp).clip(CircleShape).background(Accent.prayerDeep),
                contentAlignment = Alignment.Center
            ) {
                CalibrationTrace(
                    progress = trace,
                    phoneOutline = true,
                    modifier = Modifier.fillMaxSize().padding(5.dp)
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    stringResource(R.string.qibla_need_eight),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    stringResource(R.string.qibla_guide_caption),
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(stringResource(R.string.qibla_how), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Accent.qibla)
        }
    }
}

/**
 * The guide itself: one picture of the movement, the two things that actually
 * break a phone compass, and one oval action that closes it and hands him back
 * to the dial.
 */
@Composable
internal fun CalibrationGuide(onClose: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            // The app's own deep green rather than a grey system scrim, so the
            // guide reads as part of the app.
            .background(Accent.prayerDeep.copy(alpha = 0.62f))
            .clickable(enabled = false) {},
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        ) {
            Column(
                Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                Text(
                    stringResource(R.string.qibla_activate),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                // His own picture, exactly as he sent it, cropped to the artwork.
                // The panel carries the framing: a warm paper card with a gold
                // hairline, so the picture never reads as a white hole in the dark
                // theme and never as a grey block in the light one.
                Surface(
                    // The picture's own paper is white, so the panel is white too and
                    // the gold hairline does the framing. On the dark theme the paper
                    // is toned to parchment instead, because a glowing white block on
                    // navy is the white hole again, only bigger.
                    color = if (LocalDark.current) Color(0xFFE9DDC4) else Color.White,
                    shape = RoundedCornerShape(20.dp),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, PlateGold.copy(alpha = 0.75f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))) {
                        Image(
                            painter = painterResource(R.drawable.guide_compass),
                            contentDescription = stringResource(R.string.qibla_eight_alt),
                            modifier = Modifier.fillMaxWidth(),
                            contentScale = ContentScale.FillWidth
                        )
                        if (LocalDark.current) {
                            // Parchment over the paper and a touch of shade, so the
                            // artwork keeps its own colours without glowing.
                            Box(
                                Modifier.matchParentSize()
                                    .background(Color(0xFFE9DDC4).copy(alpha = 0.34f))
                            )
                            Box(
                                Modifier.matchParentSize()
                                    .background(Color.Black.copy(alpha = 0.10f))
                            )
                        }
                    }
                }
                // Two short lines only: the picture carries the movement.
                listOf(
                    stringResource(R.string.qibla_guide_travel),
                    stringResource(R.string.qibla_guide_gps),
                    stringResource(R.string.qibla_guide_eight)
                ).forEach { line ->
                    Text(
                        line,
                        fontSize = 12.sp,
                        lineHeight = 19.sp,
                        // On the dark card the lines sat too dim to read at arm's
                        // length in a dark room; the cream reads there.
                        color = if (LocalDark.current) LocalBrand.current.soft
                        else MaterialTheme.colorScheme.onSurface
                    )
                }
                // One clear action, oval, as he asked: it closes the guide.
                // Gold in both themes, as he asked for the controls, with dark ink
                // on it because gold is a light surface.
                Surface(
                    color = PlateGold,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth().height(50.dp).clickable { onClose() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            stringResource(R.string.dialog_ok),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF20180A)
                        )
                    }
                }
            }
        }
    }
}

/**
 * The figure eight itself: two loops that cross in the middle, drawn in code so
 * the geometry is exact, with an arrowhead showing the way round and the trace
 * following a progress so it can be animated. The phone sits at the crossing.
 */
@Composable
internal fun CalibrationTrace(progress: Float, modifier: Modifier = Modifier, phoneOutline: Boolean = false) {
    val gold = Color(0xFFE8C27A)
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        if (phoneOutline) {
            // A phone at the crossing point, so the loops are round the device.
            val pw = w * 0.26f
            val ph = h * 0.50f
            drawRoundRect(
                color = gold.copy(alpha = 0.85f),
                topLeft = Offset(w / 2f - pw / 2f, h / 2f - ph / 2f),
                size = Size(pw, ph),
                cornerRadius = CornerRadius(pw * 0.20f, pw * 0.20f),
                style = Stroke(width = w * 0.045f)
            )
        }
        // A lemniscate: the crossing is real, not two circles touching.
        val steps = 260
        val cx = w / 2f
        val cy = h / 2f
        val a = w * 0.42f
        val b = h * 0.38f
        val points = (0..steps).map { i ->
            val t = i * 2.0 * Math.PI / steps
            val d = 1.0 + sin(t) * sin(t)
            Offset(
                (cx + (a * cos(t) / d)).toFloat(),
                (cy + (b * sin(t) * cos(t) / d)).toFloat()
            )
        }
        val head = ((progress.coerceIn(0f, 1f)) * steps).toInt().coerceIn(1, steps)
        val path = Path().apply {
            moveTo(points[0].x, points[0].y)
            for (i in 1..head) lineTo(points[i].x, points[i].y)
        }
        drawPath(path, gold.copy(alpha = 0.25f), style = Stroke(width = w * 0.075f, cap = StrokeCap.Round))
        drawPath(path, gold, style = Stroke(width = w * 0.030f, cap = StrokeCap.Round))
        // Arrowhead along the direction of travel at the head of the trace.
        val tip = points[head]
        val behind = points[(head - 3).coerceAtLeast(0)]
        val dx = tip.x - behind.x
        val dy = tip.y - behind.y
        val len = kotlin.math.hypot(dx, dy).coerceAtLeast(0.001f)
        val ux = dx / len
        val uy = dy / len
        val wing = w * 0.055f
        val left = Offset(tip.x - ux * wing - uy * wing * 0.8f, tip.y - uy * wing + ux * wing * 0.8f)
        val right = Offset(tip.x - ux * wing + uy * wing * 0.8f, tip.y - uy * wing - ux * wing * 0.8f)
        val arrow = Path().apply {
            moveTo(tip.x, tip.y)
            lineTo(left.x, left.y)
            lineTo(right.x, right.y)
            close()
        }
        drawPath(arrow, gold)
    }
}

/** The city and country for a coordinate, or null when the phone cannot name it. */
private fun labelAt(activity: MainActivity, latitude: Double, longitude: Double): String? = runCatching {
    val geocoder = android.location.Geocoder(activity, java.util.Locale("ar"))
    @Suppress("DEPRECATION")
    val found = geocoder.getFromLocation(latitude, longitude, 1)
    val address = found?.firstOrNull() ?: return@runCatching null
    val city = address.locality ?: address.subAdminArea ?: address.adminArea
    listOfNotNull(city, address.countryName).distinct().joinToString(" · ")
}.getOrNull()

/**
 * The compass with the needle at a given angle, assembled from the same pieces the
 * real screen uses: the title, the glass card, the Kaaba in front of the dial and the
 * dial itself. A frame sequence with a rising angle is a hand turning the phone.
 */
@Composable
internal fun SnapshotQibla(turnDegrees: Float, dark: Boolean = false) {
    val brand = brandFor(AppTheme.SAKINA, dark)
    val colors = schemeFor(AppTheme.SAKINA, dark)
    val place = PrayerSettings.read(androidx.compose.ui.platform.LocalContext.current)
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
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                ScreenTitle(
                    stringResource(R.string.qibla_title),
                    stringResource(R.string.qibla_subtitle, place.label)
                )
                GlassCard(Modifier.fillMaxWidth(), accent = Accent.qibla, shape = RoundedCornerShape(28.dp)) {
                    Column(
                        Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.kaaba_mark),
                            contentDescription = stringResource(R.string.qibla_kaaba),
                            modifier = Modifier.height(66.dp),
                            contentScale = ContentScale.Fit
                        )
                        Spacer(Modifier.height(8.dp))
                        Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
                            QiblaDial(
                                roseRotation = 0f,
                                needleAngle = turnDegrees,
                                northAngle = 0f,
                                trustworthy = true,
                                needleVisible = true,
                                onTarget = false
                            )
                        }
                        Text(
                            stringResource(R.string.qibla_degrees, Qibla.degreesText(Qibla.bearing(place.latitude, place.longitude).toDouble())),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}
