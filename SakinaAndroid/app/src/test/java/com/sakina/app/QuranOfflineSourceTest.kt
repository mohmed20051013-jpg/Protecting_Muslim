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
}
