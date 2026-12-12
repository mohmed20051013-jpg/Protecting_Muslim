package com.sakina.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * A surah that is on the phone must play from the phone, with no connection at all.
 * This holds the player's source decision to that rule: the local file when it is
 * there, the host only when it is not.
 */
class QuranOfflineSourceTest {

    private fun tempFile(bytes: Int): File {
        val file = File.createTempFile("sakina-ayah-", ".mp3")
        file.writeBytes(ByteArray(bytes) { 0x41 })
        file.deleteOnExit()
        return file
    }

    @Test
    fun aFileOnThePhoneIsChosenOverTheNetwork() {
        val file = tempFile(4096)
        val chosen = QuranAudio.sourceFor(file, Reciter.SUDAIS, 8)
        assertEquals(file.absolutePath, chosen)
        assertTrue("must not touch the network", !chosen.startsWith("http"))
    }

    @Test
    fun aFileThatIsNotThereFallsBackToTheHost() {
        val missing = File(File(System.getProperty("java.io.tmpdir")), "sakina-not-here-${System.nanoTime()}.mp3")
        val chosen = QuranAudio.sourceFor(missing, Reciter.SUDAIS, 8)
        assertEquals("https://cdn.islamic.network/quran/audio/64/ar.abdurrahmaansudais/8.mp3", chosen)
    }

    @Test
    fun anEmptyFileIsNotTrusted() {
        val file = tempFile(10)
        val chosen = QuranAudio.sourceFor(file, Reciter.ALAFASY, 8)
        assertTrue("a truncated file must not be played as if it were whole", chosen.startsWith("https://"))
    }

    @Test
    fun theEightAyahsTheHostOnlyHasAt64AreAskedForAt64() {
        assertEquals(64, QuranAudio.bitFor(Reciter.HUSARY_MUJAWWAD, 4498))
        assertEquals(64, QuranAudio.bitFor(Reciter.HUSARY_MUJAWWAD, 4505))
        assertEquals(128, QuranAudio.bitFor(Reciter.HUSARY_MUJAWWAD, 4497))
        assertEquals(128, QuranAudio.bitFor(Reciter.HUSARY_MUJAWWAD, 4506))
        // Another reciter's ayah 4498 is served at 128 and must not be downgraded.
        assertEquals(128, QuranAudio.bitFor(Reciter.ALAFASY, 4498))
        assertTrue(QuranAudio.ayahUrl(Reciter.HUSARY_MUJAWWAD, 4498).contains("/audio/64/"))
    }

    @Test
    fun everyAyahOfASavedSurahPlaysFromThePhoneAndNoAyahAsksTheNetwork() {
        val dir = File(System.getProperty("java.io.tmpdir"), "sakina-saved-" + System.nanoTime())
        dir.mkdirs()
        dir.deleteOnExit()
        val chosen = (1..7).map { n ->
            val file = File(dir, "$n.mp3")
            file.writeBytes(ByteArray(2048) { 0x41 })
            file.deleteOnExit()
            QuranAudio.sourceFor(file, Reciter.ALAFASY, n)
        }
        assertEquals(7, chosen.size)
        assertTrue("a saved surah must not stream: " + chosen, chosen.none { it.startsWith("http") })
        dir.deleteRecursively()
    }

    @Test
    fun anAyahWithNoFileIsTheOnlyOneThatGoesToTheHost() {
        val missing = File(System.getProperty("java.io.tmpdir"), "sakina-absent-" + System.nanoTime() + ".mp3")
        val chosen = QuranAudio.sourceFor(missing, Reciter.ALAFASY, 613)
        assertTrue("only a missing file may use the network: " + chosen, chosen.startsWith("https://"))
    }
}
