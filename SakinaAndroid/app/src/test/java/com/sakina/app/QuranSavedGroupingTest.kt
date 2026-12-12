package com.sakina.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The offline list is grouped by the sheikh a surah was downloaded for: his name
 * first, then his surahs. This holds the scan to that shape, and to the rule that a
 * sheikh with nothing saved does not appear at all.
 */
class QuranSavedGroupingTest {

    private val surahs = listOf(
        SurahInfo(1, "الفاتحة", "Meccan", 7, 1, 1),
        SurahInfo(2, "البقرة", "Medinan", 286, 2, 49),
        SurahInfo(18, "الكهف", "Meccan", 110, 293, 304),
        SurahInfo(36, "يس", "Meccan", 83, 440, 445)
    )

    private fun save(root: File, reciter: Reciter, info: SurahInfo) {
        val dir = File(File(root, reciter.id), info.number.toString())
        dir.mkdirs()
        for (n in 1..info.ayahCount) File(dir, "$n.mp3").writeBytes(ByteArray(2048) { 0x41 })
    }

    private fun root(): File {
        val dir = File(System.getProperty("java.io.tmpdir"), "sakina-group-" + System.nanoTime())
        dir.mkdirs()
        dir.deleteOnExit()
        return dir
    }

    @Test
    fun surahsAreListedUnderTheSheikhTheyWereSavedFor() {
        val root = root()
        save(root, Reciter.ALAFASY, surahs[0])
        save(root, Reciter.ALAFASY, surahs[2])
        save(root, Reciter.SUDAIS, surahs[3])

        val grouped = QuranDownloads.downloadedSurahs(root, surahs)

        assertEquals(listOf(Reciter.ALAFASY, Reciter.SUDAIS), grouped.keys.toList())
        assertEquals(listOf(1, 18), grouped[Reciter.ALAFASY]!!.map { it.number })
        assertEquals(listOf(36), grouped[Reciter.SUDAIS]!!.map { it.number })
        root.deleteRecursively()
    }

    @Test
    fun aSheikhWithNothingSavedDoesNotAppear() {
        val root = root()
        save(root, Reciter.HUSARY, surahs[1])

        val grouped = QuranDownloads.downloadedSurahs(root, surahs)

        assertEquals(1, grouped.size)
        assertTrue("only the sheikh with a saved surah", grouped.containsKey(Reciter.HUSARY))
        assertTrue("nothing for a sheikh with no files", !grouped.containsKey(Reciter.ALAFASY))
        root.deleteRecursively()
    }

    @Test
    fun aSurahWithMissingAyahsIsNotCountedAsSaved() {
        val root = root()
        val dir = File(File(root, Reciter.ALAFASY.id), "2")
        dir.mkdirs()
        for (n in 1 until surahs[1].ayahCount) File(dir, "$n.mp3").writeBytes(ByteArray(2048) { 0x41 })

        val grouped = QuranDownloads.downloadedSurahs(root, surahs)

        assertTrue("a partial surah must not be listed as saved", grouped.isEmpty())
        root.deleteRecursively()
    }
}
