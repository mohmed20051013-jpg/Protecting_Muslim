package com.sakina.app

import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.*

/** Offline approximation for Mansoura using Egypt-style angles (Fajr 19.5°, Isha 17.5°). */
object PrayerCalculator {
    const val LATITUDE = 31.03637
    const val LONGITUDE = 31.38069
    val zone: ZoneId = ZoneId.of("Africa/Cairo")

    data class Times(
        val fajr: Int, val sunrise: Int, val dhuhr: Int,
        val asr: Int, val maghrib: Int, val isha: Int
    )

    fun forDate(date: LocalDate): Times {
        val daysInYear = if (date.isLeapYear) 366.0 else 365.0
        val n = date.dayOfYear.toDouble()
        val gamma = 2.0 * Math.PI / daysInYear * (n - 1.0)
        val eq = 229.18 * (0.000075 + 0.001868 * cos(gamma) - 0.032077 * sin(gamma)
                - 0.014615 * cos(2 * gamma) - 0.040849 * sin(2 * gamma))
        val decl = 0.006918 - 0.399912 * cos(gamma) + 0.070257 * sin(gamma)
                - 0.006758 * cos(2 * gamma) + 0.000907 * sin(2 * gamma)
                - 0.002697 * cos(3 * gamma) + 0.00148 * sin(3 * gamma)
        val lat = Math.toRadians(LATITUDE)
        val noonOffset = date.atTime(12, 0).atZone(zone).offset.totalSeconds / 3600.0
        val solarNoon = 720.0 - 4.0 * LONGITUDE - eq + noonOffset * 60.0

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

        val sunrise = solarNoon - hourAngle(90.833)
        val sunset = solarNoon + hourAngle(90.833)
        val fajr = solarNoon - hourAngle(109.5)
        val isha = solarNoon + hourAngle(107.5)
        val asr = solarNoon + hourAngle(asrZenith())
        return Times(minute(fajr), minute(sunrise), minute(solarNoon), minute(asr), minute(sunset), minute(isha))
    }

    fun label(minutes: Int): String = "%02d:%02d".format(minutes / 60, minutes % 60)
}
