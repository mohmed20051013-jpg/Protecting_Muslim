package com.sakina.app

import android.content.Context
import androidx.annotation.StringRes
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

/**
 * Offline prayer time calculation. The default is Mansoura with the Egyptian
 * General Authority of Survey angles (Fajr 19.5°, Isha 17.5°); the location and
 * the calculation method can be changed in the app.
 */
object PrayerCalculator {
    const val LATITUDE = 31.03637
    const val LONGITUDE = 31.38069
    val zone: ZoneId = ZoneId.of("Africa/Cairo")

    enum class Method(
        @StringRes val labelRes: Int,
        val fajrAngle: Double,
        val ishaAngle: Double,
        val ishaMinutesAfterMaghrib: Int
    ) {
        EGYPT(R.string.prayer_method_egypt, 19.5, 17.5, 0),
        MWL(R.string.prayer_method_mwl, 18.0, 17.0, 0),
        KARACHI(R.string.prayer_method_karachi, 18.0, 18.0, 0),
        UMM_AL_QURA(R.string.prayer_method_umm_al_qura, 18.5, 0.0, 90);

        /**
         * The method as a screen names it. Umm al-Qura is the one whose name carries
         * a number, and the number is the interval this method itself uses, so the
         * label cannot drift from the arithmetic.
         */
        fun label(context: Context): String =
            if (ishaMinutesAfterMaghrib > 0)
                context.getString(labelRes, ishaMinutesAfterMaghrib)
            else context.getString(labelRes)

        companion object {
            fun fromName(name: String?): Method =
                entries.firstOrNull { it.name == name } ?: EGYPT
        }
    }

    data class Times(
        val fajr: Int, val sunrise: Int, val dhuhr: Int,
        val asr: Int, val maghrib: Int, val isha: Int
    )

    fun forDate(
        date: LocalDate,
        latitude: Double = LATITUDE,
        longitude: Double = LONGITUDE,
        method: Method = Method.EGYPT
    ): Times {
        val daysInYear = if (date.isLeapYear) 366.0 else 365.0
        val n = date.dayOfYear.toDouble()
        val gamma = 2.0 * Math.PI / daysInYear * (n - 1.0)
        val eq = 229.18 * (0.000075 + 0.001868 * cos(gamma) - 0.032077 * sin(gamma)
                - 0.014615 * cos(2 * gamma) - 0.040849 * sin(2 * gamma))
        val decl = 0.006918 - 0.399912 * cos(gamma) + 0.070257 * sin(gamma)
                - 0.006758 * cos(2 * gamma) + 0.000907 * sin(2 * gamma)
                - 0.002697 * cos(3 * gamma) + 0.00148 * sin(3 * gamma)
        val lat = Math.toRadians(latitude)
        val noonOffset = date.atTime(12, 0).atZone(zone).offset.totalSeconds / 3600.0
        val solarNoon = 720.0 - 4.0 * longitude - eq + noonOffset * 60.0

        fun hourAngle(zenithDegrees: Double): Double {
            val z = Math.toRadians(zenithDegrees)
            val denominator = cos(lat) * cos(decl)
            val cosine = ((cos(z) - sin(lat) * sin(decl)) / denominator).coerceIn(-1.0, 1.0)
            return Math.toDegrees(acos(cosine)) * 4.0
        }

        fun asrZenith(): Double {
            val shadowAltitude = atan(1.0 / (1.0 + tan(abs(lat - decl))))
            return 90.0 - Math.toDegrees(shadowAltitude)
        }

        fun minute(value: Double) = value.roundToInt().coerceIn(0, 1439)

        val sunriseRaw = solarNoon - hourAngle(90.833)
        val sunsetRaw = solarNoon + hourAngle(90.833)
        val fajr = solarNoon - hourAngle(90.0 + method.fajrAngle)
        val isha = if (method.ishaMinutesAfterMaghrib > 0) {
            sunsetRaw + method.ishaMinutesAfterMaghrib
        } else {
            solarNoon + hourAngle(90.0 + method.ishaAngle)
        }
        val asr = solarNoon + hourAngle(asrZenith())
        return Times(minute(fajr), minute(sunriseRaw), minute(solarNoon), minute(asr), minute(sunsetRaw), minute(isha))
    }

    /** Prayer times are clock times, so they read the same way as every other clock. */
}
