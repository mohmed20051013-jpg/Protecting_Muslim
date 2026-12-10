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

    /**
     * OpenDua is CC BY 4.0, and attribution is a condition of that licence, so the
     * data file and the credit block are one thing: if a dhikr layer exists in
     * en.json, every locale must carry the credit, in the same words. This test is
     * the mechanical half of the rule written down in docs/opendua-mapping.md.
     */
    @Test
    fun theDataAndTheCreditNeverShipApart() {
        val en = java.io.File("src/main/assets/dhikr/en.json")
        val layers = if (en.exists()) en.readText() else "{}"
        val hasLayers = layers.trim().length > 4
        val locales = listOf("values", "values-ar-rEG", "values-en", "values-ru")
        for (locale in locales) {
            val xml = java.io.File("src/main/res/$locale/strings.xml").readText()
            val match = Regex("<string name=\"sources_opendua_body\">(.*?)</string>", RegexOption.DOT_MATCHES_ALL)
                .find(xml)
            if (hasLayers) {
                assert(match != null) { "$locale has no OpenDua credit while en.json has layers" }
                assert(match!!.groupValues[1].contains("CC BY 4.0")) { "$locale credit lost its licence line" }
                assert(match.groupValues[1].contains("https://opendua.org")) { "$locale credit lost its link" }
            }
        }
    }
}
