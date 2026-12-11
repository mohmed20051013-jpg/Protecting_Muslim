package com.sakina.app

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The downloader, run for real against the host the app uses.
 *
 * This is the test that answers "do the bytes actually arrive": it fetches three
 * real ayahs into a temporary folder and holds that each file is on disk, that the
 * byte count grows, and that a second run resumes instead of refetching.
 */
class QuranDownloadsTest {

    private val urls = listOf(1, 2, 3).map { QuranDownloads.url(Reciter.ALAFASY, it) }

    @Test
    fun fetchesRealAyahFilesAndCountsTheirBytes() {
        val dir = File(System.getProperty("java.io.tmpdir"), "sakina-dl-" + System.nanoTime())
        var lastBytes = 0L
        var lastDone = 0
        val ok = QuranDownloads.fetchTo(dir, urls, onProgress = { done, _, bytes ->
            lastDone = done
            lastBytes = bytes
        }, onError = { index, reason -> println("ayah $index failed: $reason") })

        val files = dir.listFiles()?.filter { it.name.endsWith(".mp3") }.orEmpty()
        println("files=${files.size} sizes=${files.map { it.length() }} bytes=$lastBytes")
        assertTrue("fetch returned false", ok)
        assertEquals(3, files.size)
        assertTrue("no bytes were written", lastBytes > 10_000L)
        assertEquals(3, lastDone)
        assertTrue("files are too small to be audio", files.all { it.length() > 1024L })
        dir.deleteRecursively()
    }

    @Test
    fun aSecondRunKeepsWhatIsAlreadyThere() {
        val dir = File(System.getProperty("java.io.tmpdir"), "sakina-dl2-" + System.nanoTime())
        val ok = QuranDownloads.fetchTo(dir, urls)
        assertTrue(ok)
        val before = dir.listFiles()?.associate { it.name to it.lastModified() }.orEmpty()
        var calls = 0
        val again = QuranDownloads.fetchTo(dir, urls, onProgress = { _, _, _ -> calls++ })
        val after = dir.listFiles()?.associate { it.name to it.lastModified() }.orEmpty()
        assertTrue(again)
        assertEquals(before, after)
        assertEquals(3, calls)
        dir.deleteRecursively()
    }

    @Test
    fun theHostAnnouncesASizeForAnAyah() {
        val size = QuranDownloads.lengthOf(QuranDownloads.url(Reciter.ALAFASY, 1))
        println("announced size: $size")
        assertTrue("the host announced no size", size > 10_000L)
    }
}
