package com.sakina.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The compass must follow the phone. This holds the rule that a fix far from the
 * stored city replaces it, and that Mansoura is only ever what remains when there is
 * no fix at all. On the pre-fix tree the place was read once and never replaced, so
 * these fail there by construction: the seam did not exist.
 */
class QiblaPlaceTest {

    private val mansoura = PrayerSettings.Current(
        latitude = PrayerCalculator.LATITUDE,
        longitude = PrayerCalculator.LONGITUDE,
        label = PrayerSettings.DEFAULT_LABEL,
        method = PrayerCalculator.Method.EGYPT
    )

    @Test
    fun aFixFarFromTheStoredCityChangesTheBearingAndTheLabel() {
        val aswan = QiblaPlace.Fix(24.0889, 32.8998)
        val before = Qibla.bearing(mansoura.latitude, mansoura.longitude)
        val resolved = QiblaPlace.resolve(mansoura, aswan, "أسوان · مصر")
        val after = Qibla.bearing(resolved.latitude, resolved.longitude)

        assertEquals("أسوان · مصر", resolved.label)
        assertNotEquals("the city label must not stay on Mansoura", PrayerSettings.DEFAULT_LABEL, resolved.label)
        assertTrue(
            "the bearing must move: before $before, after $after",
            Math.abs(after - before) > 0.5
        )
    }

    @Test
    fun aFixWhereHeAlreadyIsKeepsTheStoredLabel() {
        val nearHome = QiblaPlace.Fix(mansoura.latitude + 0.002, mansoura.longitude + 0.002)
        val resolved = QiblaPlace.resolve(mansoura, nearHome, null)
        assertEquals(PrayerSettings.DEFAULT_LABEL, resolved.label)
    }

    @Test
    fun aCityPickedInThePrayerTimesDrivesTheQiblaAndBeatsAStrayFix() {
        val picked = mansoura.copy(
            latitude = 31.2001, longitude = 29.9187, label = "الإسكندرية · مصر",
            source = PrayerSettings.PICKED
        )
        val strayFix = QiblaPlace.Fix(mansoura.latitude, mansoura.longitude)
        val resolved = QiblaPlace.resolve(picked, strayFix, "المنصورة · مصر")

        assertEquals("الإسكندرية · مصر", resolved.label)
        assertTrue(
            "the bearing must be the picked city's, not the fix's",
            Math.abs(Qibla.bearing(resolved.latitude, resolved.longitude) - Qibla.bearing(mansoura.latitude, mansoura.longitude)) > 0.5
        )
    }

    @Test
    fun withNoFixTheStoredPlaceIsWhatIsUsed() {
        val resolved = QiblaPlace.resolve(mansoura, null, "القاهرة · مصر")
        assertEquals(mansoura, resolved)
    }

    @Test
    fun aMovedPhoneWithNoNameStillFollowsTheFix() {
        val cairo = QiblaPlace.Fix(30.0444, 31.2357)
        val resolved = QiblaPlace.resolve(mansoura, cairo, null)
        assertEquals(cairo.latitude, resolved.latitude, 1e-9)
        assertEquals(cairo.longitude, resolved.longitude, 1e-9)
        assertTrue(
            "a fix 120 km away is a different bearing even without a name",
            Math.abs(Qibla.bearing(resolved.latitude, resolved.longitude) - Qibla.bearing(mansoura.latitude, mansoura.longitude)) > 0.5
        )
    }
}
