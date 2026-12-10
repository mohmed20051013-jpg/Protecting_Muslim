package com.sakina.app

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The id a dhikr's sourced layers are keyed by is computed in two places: the app
 * (DhikrText.id) and tools/dhikr_manifest.py, which prints the list the sourced text
 * is filled in against. If the two ever drift, every layer silently stops matching,
 * so the pinned ids below are the manifest's own and a change here is a bug.
 */
class SourcedTextTest {

    @Test
    fun idMatchesTheManifestForTheFirstDhikr() {
        val first = "((أَسْتَغْفِرُ اللَّهَ (ثَلاَثَاً) اللَّهُمَّ أَنْتَ السَّلاَمُ، وَمِنْكَ السَّلاَمُ، تَبَارَكْتَ يَا ذَا الْجَلاَلِ وَالْإِكْرَامِ))."
        assertEquals("f51e4aad5292", DhikrText.id(first))
    }

    @Test
    fun diacriticsAndSpacingDoNotChangeTheId() {
        assertEquals(DhikrText.id("سبحان الله"), DhikrText.id("سُبْحَانَ  اللَّهِ"))
    }

    @Test
    fun arabicReadersSeeNoLayers() {
        assertEquals(false, SourcedText.showsLayers("ar"))
        assertEquals(false, SourcedText.showsLayers("ar-EG"))
        assertEquals(true, SourcedText.showsLayers("en"))
        assertEquals(true, SourcedText.showsLayers("ru"))
    }
}
