package com.sakina.app

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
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

    /** Degrees clockwise from true north. */
    fun bearing(latitude: Double, longitude: Double): Double {
        val lat1 = Math.toRadians(latitude)
        val lat2 = Math.toRadians(KAABA_LAT)
        val deltaLon = Math.toRadians(KAABA_LON - longitude)
        val y = sin(deltaLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(deltaLon)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }
}

@Composable
internal fun QiblaScreen(activity: MainActivity) {
    val place = remember { PrayerSettings.read(activity) }
    val bearing = remember(place) { Qibla.bearing(place.latitude, place.longitude) }
    var azimuth by remember { mutableFloatStateOf(0f) }
    var hasCompass by remember { mutableStateOf(true) }

    DisposableEffect(Unit) {
        val sensors = activity.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        var listener: SensorEventListener? = null
        if (sensor == null) {
            hasCompass = false
        } else {
            listener = object : SensorEventListener {
                private val rotation = FloatArray(9)
                private val orientation = FloatArray(3)

                override fun onSensorChanged(event: SensorEvent) {
                    SensorManager.getRotationMatrixFromVector(rotation, event.values)
                    SensorManager.getOrientation(rotation, orientation)
                    val degrees = Math.toDegrees(orientation[0].toDouble()).toFloat()
                    azimuth = (degrees + 360f) % 360f
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            sensors.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        }
        onDispose { listener?.let { sensors.unregisterListener(it) } }
    }

    val turn = ((bearing - azimuth + 540.0) % 360.0 - 180.0).toFloat()
    val onTarget = abs(turn) <= 6f

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScreenTitle("القبلة", "اتجاه الكعبة من " + place.label)

        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CompassDial(turn = if (hasCompass) turn else 0f, azimuth = azimuth, hasCompass = hasCompass)
                Text(
                    String.format(Locale.US, "%.0f°", bearing) + " من الشمال",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    if (!hasCompass) "هاتفك لا يحتوي على بوصلة، فاتبع الرقم من الشمال."
                    else if (onTarget) "أنت في اتجاه القبلة الآن."
                    else "لف الهاتف حتى تصبح الكعبة في أعلى الدائرة.",
                    fontSize = 13.sp,
                    color = if (hasCompass && onTarget) Leaf else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "الحساب من إحداثيات مكانك المحفوظ، داخل الهاتف دون إنترنت. البوصلة تتأثر بالمعادن والمغناطيس، فابتعد عن الأجهزة المعدنية عند القياس.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("اللون الذهبي: الكعبة", fontSize = 11.sp, color = MaterialTheme.colorScheme.secondary)
                    Text("الأخضر: الشمال", fontSize = 11.sp, color = Leaf)
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun CompassDial(turn: Float, azimuth: Float, hasCompass: Boolean) {
    val ring = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
    val north = Leaf
    val kaaba = MaterialTheme.colorScheme.secondary
    val hub = MaterialTheme.colorScheme.primary
    Canvas(Modifier.size(250.dp)) {
        val radius = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        drawCircle(color = ring, radius = radius - 4f, center = center, style = Stroke(width = 3f))
        drawCircle(color = ring.copy(alpha = 0.35f), radius = radius * 0.72f, center = center, style = Stroke(width = 1.5f))
        for (i in 0 until 60) {
            val angle = Math.toRadians(i * 6.0)
            val outer = radius - 8f
            val inner = if (i % 5 == 0) radius - 24f else radius - 15f
            drawLine(
                color = ring,
                start = Offset(center.x + (sin(angle) * outer).toFloat(), center.y - (cos(angle) * outer).toFloat()),
                end = Offset(center.x + (sin(angle) * inner).toFloat(), center.y - (cos(angle) * inner).toFloat()),
                strokeWidth = if (i % 5 == 0) 3f else 1.5f
            )
        }
        rotate(degrees = -azimuth, pivot = center) {
            drawLine(
                color = north,
                start = center,
                end = Offset(center.x, center.y - radius * 0.62f),
                strokeWidth = 6f,
                cap = StrokeCap.Round
            )
            drawCircle(color = north, radius = 7f, center = Offset(center.x, center.y - radius * 0.62f))
        }
        if (hasCompass) {
            rotate(degrees = turn, pivot = center) {
                drawLine(
                    color = kaaba,
                    start = center,
                    end = Offset(center.x, center.y - radius * 0.86f),
                    strokeWidth = 8f,
                    cap = StrokeCap.Round
                )
                drawCircle(color = kaaba, radius = 13f, center = Offset(center.x, center.y - radius * 0.86f))
            }
        }
        drawCircle(color = hub, radius = 9f, center = center)
    }
}
