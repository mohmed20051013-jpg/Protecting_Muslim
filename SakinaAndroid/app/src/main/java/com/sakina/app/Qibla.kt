package com.sakina.app

import androidx.activity.compose.BackHandler
import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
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
        val text = String.format(Locale.US, "%.2f", value)
        val digits = "٠١٢٣٤٥٦٧٨٩"
        return text.map { if (it.isDigit()) digits[it - '0'] else it }.joinToString("")
    }
}

private enum class CompassAccuracy { UNRELIABLE, LOW, MEDIUM, HIGH }

@Composable
internal fun QiblaScreen(activity: MainActivity) {
    val place = remember { PrayerSettings.read(activity) }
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
    // An open help card or compass option closes on back instead of the app.
    BackHandler(enabled = showHelp || showOptions) {
        showHelp = false
        showOptions = false
    }

    DisposableEffect(Unit) {
        val sensors = activity.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val rotation = sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val magnetic = sensors.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        val gravity = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listeners = mutableListOf<SensorEventListener>()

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
                    SensorManager.getRotationMatrixFromVector(matrix, event.values)
                    SensorManager.getOrientation(matrix, orientation)
                    azimuth = ((Math.toDegrees(orientation[0].toDouble()).toFloat()) + 360f) % 360f
                }

                override fun onAccuracyChanged(sensor: Sensor?, value: Int) {
                    accuracy = accuracyOf(value)
                }
            }
            listeners += listener
            sensors.registerListener(listener, rotation, SensorManager.SENSOR_DELAY_UI)
        } else if (magnetic != null && gravity != null) {
            // Older phones without a fused rotation vector still have the two raw
            // sensors, and their azimuth is a real reading rather than a guess.
            val listener = object : SensorEventListener {
                private var lastGravity: FloatArray? = null
                private var lastMagnetic: FloatArray? = null
                private val matrix = FloatArray(9)
                private val orientation = FloatArray(3)

                override fun onSensorChanged(event: SensorEvent) {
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
            listeners += listener
            sensors.registerListener(listener, magnetic, SensorManager.SENSOR_DELAY_UI)
            sensors.registerListener(listener, gravity, SensorManager.SENSOR_DELAY_UI)
        } else {
            hasCompass = false
        }

        onDispose { listeners.forEach { sensors.unregisterListener(it) } }
    }

    // The sensor reads magnetic north; the bearing is measured from true north.
    val trueAzimuth = if (showTrueNorth) azimuth + declination else azimuth
    val shownBearing = if (showTrueNorth) bearing else bearing - declination
    val turn = ((bearing - trueAzimuth + 540.0) % 360.0 - 180.0).toFloat()
    val trustworthy = accuracy == CompassAccuracy.HIGH || accuracy == CompassAccuracy.MEDIUM
    // Two degrees either side: wide enough to settle on, narrow enough to mean it.
    // And never claimed on a compass we cannot trust.
    val onTarget = abs(turn) <= 2f && trustworthy
    val needleAngle = (bearing - trueAzimuth).toFloat()

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScreenTitle("القبلة", "اتجاه الكعبة من " + place.label)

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
                    Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
                        QiblaDial(
                            roseRotation = -trueAzimuth.toFloat(),
                            needleAngle = needleAngle,
                            northAngle = -trueAzimuth.toFloat(),
                            trustworthy = trustworthy,
                            needleVisible = accuracy != CompassAccuracy.UNRELIABLE,
                            onTarget = onTarget
                        )
                        CornerButton(
                            icon = Icons.Rounded.Settings,
                            label = "إعدادات البوصلة",
                            modifier = Modifier.align(Alignment.TopStart),
                            onClick = {
                                showOptions = !showOptions
                                if (showOptions) showHelp = false
                            }
                        )
                        CornerButton(
                            icon = Icons.Rounded.HelpOutline,
                            label = "مساعدة",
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
                        Qibla.degreesText(shownBearing) + " درجة",
                        fontSize = 40.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                // With a dial the number is a reference, not the instruction: he
                // reads the guidance line, so the number stays small.
                Text(
                    Qibla.degreesText(shownBearing) + " درجة",
                    fontSize = if (hasCompass) 14.sp else 18.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    if (showTrueNorth) "من الشمال" else "من الشمال المغناطيسي",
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
                        !hasCompass -> "هاتفك لا يستطيع قياس الاتجاه، فاستخدم الرقم من الشمال بالبوصلة أو بأقرب تطبيق خرائط."
                        accuracy == CompassAccuracy.UNRELIABLE ->
                            "قراءة البوصلة غير موثوقة الآن، فمش هنرسم إبرة. حرّك الهاتف على شكل رقم ٨ في الهوا شوية، واستنى ثانية، وابعد عن أي معدن أو مغناطيس."
                        accuracy == CompassAccuracy.LOW ->
                            "دقة البوصلة ضعيفة. حرّك الهاتف على شكل رقم ٨ في الهوا، وابعد عن المعادن والأجهزة، ثم استنى الدقة تتحسن."
                        aligned -> "تم"
                        // The real difference between where the phone points and
                        // the bearing, not a fixed sentence.
                        turn > 0f -> "وجّه هاتفك نحو اليمين"
                        else -> "وجّه هاتفك نحو اليسار"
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

                if (hasCompass) {
                    AccuracyChip(accuracy)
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
                    "الرقم محسوب من إحداثيات مكانك المحفوظ إلى الكعبة على شكل الأرض، داخل الهاتف دون إنترنت. البوصلة تتأثر بالمعادن والمغناطيس، فابتعد عن الأجهزة المعدنية عند القياس.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("الذهبي: إبرة الكعبة", fontSize = 11.sp, color = LocalBrand.current.amber)
                    Text("الفيروزي: الشمال", fontSize = 11.sp, color = LocalBrand.current.accentBright)
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun AccuracyChip(accuracy: CompassAccuracy) {
    val (text, colour) = when (accuracy) {
        CompassAccuracy.HIGH -> "دقة البوصلة: عالية" to Leaf
        CompassAccuracy.MEDIUM -> "دقة البوصلة: متوسطة" to MaterialTheme.colorScheme.onSurfaceVariant
        CompassAccuracy.LOW -> "دقة البوصلة: ضعيفة" to MaterialTheme.colorScheme.secondary
        CompassAccuracy.UNRELIABLE -> "دقة البوصلة: غير موثوقة" to MaterialTheme.colorScheme.secondary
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
            NorthOption("الشمال الحقيقي", showTrueNorth, Modifier.weight(1f)) { onSwitch(true) }
            NorthOption("المغناطيسي", !showTrueNorth, Modifier.weight(1f)) { onSwitch(false) }
        }
        Text(
            "الفرق بين الشمالين عند مكانك " + Qibla.degreesText(abs(declination).toDouble()) +
                "° " + (if (declination >= 0) "شرقاً" else "غرباً") +
                ". الشمال الحقيقي هو اللي بنحسب منه اتجاه الكعبة.",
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
            Text("إزاي تستخدم البوصلة", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            listOf(
                "حط الهاتف أفقي على إيدك، بعيد عن أي حديد أو مغناطيس.",
                "لف بجسمك لحد ما إبرة الكعبة تبقى في أعلى الدائرة جوه العلامة، وساعتها بتظهر علامة صح في النص. الخط تحت الدائرة بيقولك تلف يمين ولا شمال.",
                "لو الدقة ضعيفة، حرّك الهاتف على شكل رقم ٨ في الهوا دقيقتين.",
                "الشمال الحقيقي والمغناطيسي بيفرقوا درجات، والفرق مكتوب في إعدادات البوصلة."
            ).forEach { line ->
                Text("• " + line, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
            }
            Text(
                "إغلاق",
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
 * The dial: an engraved rose with fine ticks and the cardinal letters, a patterned
 * medallion, one teardrop needle pointing at the Kaaba, the Kaaba riding the rim
 * and a green north marker. It turns with the phone, so the needle only sits at
 * the top when the phone is really facing the Kaaba.
 */
@Composable
private fun QiblaDial(
    roseRotation: Float,
    needleAngle: Float,
    northAngle: Float,
    trustworthy: Boolean,
    needleVisible: Boolean,
    onTarget: Boolean
) {
    val measurer = rememberTextMeasurer()
    val brand = LocalBrand.current
    // Three colours with three meanings: violet is the instrument, amber is the
    // qibla, teal is north. Nothing here is decorative only.
    val rose = Accent.qibla
    val roseSoft = rose.copy(alpha = 0.65f)
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val faint = ink.copy(alpha = 0.18f)
    val north = brand.accentBright
    val ok = Accent.ok
    val needleTop = if (trustworthy) brand.amber else ink.copy(alpha = 0.50f)
    val needleBottom = if (trustworthy) Accent.dua else ink.copy(alpha = 0.32f)
    val disc = MaterialTheme.colorScheme.background.copy(alpha = 0.50f)
    val surface = MaterialTheme.colorScheme.background

    Canvas(Modifier.fillMaxSize()) {
        val radius = size.minDimension / 2f
        val centre = Offset(size.width / 2f, size.height / 2f)

        drawCircle(color = disc, radius = radius - 1f, center = centre)
        drawCircle(color = roseSoft, radius = radius - 2f, center = centre, style = Stroke(width = 2.5f))
        drawCircle(color = ink.copy(alpha = 0.30f), radius = radius - 13f, center = centre, style = Stroke(width = 1f))
        drawCircle(color = faint, radius = radius * 0.74f, center = centre, style = Stroke(width = 1.5f))
        drawCircle(color = faint, radius = radius * 0.52f, center = centre, style = Stroke(width = 1f))

        // The target window at the top is exactly the tolerance: plus or minus
        // two degrees. A wider, fainter band shows the approach.
        drawArc(
            color = faint,
            startAngle = -9f,
            sweepAngle = 18f,
            useCenter = false,
            topLeft = Offset(centre.x - radius + 10f, centre.y - radius + 10f),
            size = androidx.compose.ui.geometry.Size(2 * (radius - 10f), 2 * (radius - 10f)),
            style = Stroke(width = 2f, cap = StrokeCap.Round)
        )
        drawArc(
            color = if (onTarget) north else roseSoft,
            startAngle = -2f,
            sweepAngle = 4f,
            useCenter = false,
            topLeft = Offset(centre.x - radius + 6f, centre.y - radius + 6f),
            size = androidx.compose.ui.geometry.Size(2 * (radius - 6f), 2 * (radius - 6f)),
            style = Stroke(width = 6f, cap = StrokeCap.Round)
        )

        rotate(degrees = roseRotation, pivot = centre) {
            // Fine ticks: every 2 degrees, longer every 10, longest every 30.
            for (i in 0 until 180) {
                val degrees = i * 2f
                val angle = Math.toRadians(degrees.toDouble())
                val outer = radius - 15f
                val inner = when {
                    i % 15 == 0 -> radius - 31f
                    i % 5 == 0 -> radius - 25f
                    else -> radius - 20f
                }
                drawLine(
                    color = when {
                        i % 15 == 0 -> roseSoft
                        i % 5 == 0 -> ink.copy(alpha = 0.42f)
                        else -> faint
                    },
                    start = Offset(centre.x + (sin(angle) * outer).toFloat(), centre.y - (cos(angle) * outer).toFloat()),
                    end = Offset(centre.x + (sin(angle) * inner).toFloat(), centre.y - (cos(angle) * inner).toFloat()),
                    strokeWidth = if (i % 15 == 0) 2.4f else 1f,
                    cap = StrokeCap.Round
                )
            }

            // The cardinal letters, in the order the reference uses them.
            listOf("N" to 0f, "E" to 90f, "S" to 180f, "W" to 270f).forEach { (letter, degrees) ->
                val angle = Math.toRadians(degrees.toDouble())
                val at = radius - 44f
                val x = centre.x + (sin(angle) * at).toFloat()
                val y = centre.y - (cos(angle) * at).toFloat()
                val layout = measurer.measure(
                    letter,
                    TextStyle(
                        color = if (letter == "N") north else rose,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                drawText(layout, topLeft = Offset(x - layout.size.width / 2f, y - layout.size.height / 2f))
            }

            // The medallion: a ring of small diamonds and dots, then an eight-point star.
            for (i in 0 until 24) {
                val angle = Math.toRadians((i * 15f).toDouble())
                val at = radius * 0.63f
                val x = centre.x + (sin(angle) * at).toFloat()
                val y = centre.y - (cos(angle) * at).toFloat()
                if (i % 2 == 0) {
                    drawDiamond(Offset(x, y), radius * 0.018f, roseSoft)
                } else {
                    drawCircle(color = faint, radius = radius * 0.008f, center = Offset(x, y))
                }
            }
            drawStar(centre, radius * 0.30f, radius * 0.14f, faint, 8)
            drawCircle(color = roseSoft, radius = radius * 0.06f, center = centre, style = Stroke(width = 1.2f))
        }

        // The north marker rides the rim, in green.
        val northAt = radius - 9f
        val northRad = Math.toRadians(northAngle.toDouble())
        val nx = centre.x + (sin(northRad) * northAt).toFloat()
        val ny = centre.y - (cos(northRad) * northAt).toFloat()
        drawCircle(color = north, radius = 5.5f, center = Offset(nx, ny))

        // The needle and the Kaaba marker, both at the bearing of the Kaaba.
        val needleRad = Math.toRadians(needleAngle.toDouble())
        val tip = Offset(
            centre.x + (sin(needleRad) * radius * 0.64f).toFloat(),
            centre.y - (cos(needleRad) * radius * 0.64f).toFloat()
        )
        // The round end of the teardrop sits on the hub, so the needle reads as one
        // shape instead of a blade with a ball behind it.
        val tail = centre
        if (needleVisible) {
            drawNeedle(centre, tip, tail, radius, needleTop, needleBottom, trustworthy, surface)
        }

        val kaabaAt = radius * 0.85f
        val kx = centre.x + (sin(needleRad) * kaabaAt).toFloat()
        val ky = centre.y - (cos(needleRad) * kaabaAt).toFloat()
        drawKaaba(Offset(kx, ky), radius * 0.045f, needleTop, surface)

        if (onTarget && needleVisible) {
            // Aligned: a big green check in the middle of the dial. Nothing turns
            // red when he is off it; the check simply appears when he is on it.
            val mark = radius * 0.19f
            drawCircle(color = surface, radius = mark, center = centre)
            drawCircle(color = ok.copy(alpha = 0.55f), radius = mark, center = centre, style = Stroke(width = 3f))
            val w = mark * 0.66f
            val a = Offset(centre.x - w * 0.60f, centre.y + w * 0.06f)
            val b = Offset(centre.x - w * 0.12f, centre.y + w * 0.50f)
            val c = Offset(centre.x + w * 0.62f, centre.y - w * 0.48f)
            drawLine(color = ok, start = a, end = b, strokeWidth = mark * 0.26f, cap = StrokeCap.Round)
            drawLine(color = ok, start = b, end = c, strokeWidth = mark * 0.26f, cap = StrokeCap.Round)
        } else {
            drawCircle(color = surface, radius = radius * 0.045f, center = centre)
            drawCircle(color = needleTop, radius = radius * 0.045f, center = centre, style = Stroke(width = 1.8f))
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
