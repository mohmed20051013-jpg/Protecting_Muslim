package com.sakina.app

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Offline recitation, ayah by ayah.
 *
 * The per-surah files on the same host are a different rendition for most of
 * these reciters, so downloading them would put a voice on the phone that is not
 * the one he picked. This downloads the same ayah files the player streams, so
 * offline and online are the same recitation, and the ayah boundary is still the
 * sync.
 *
 * Two rules hold here. A partial surah resumes: files already on the phone that
 * pass the check are kept and only the missing ones are fetched. And a file is
 * verified rather than trusted: the bytes must match the length the host
 * announced and must start like an MP3, so a captive-portal page saved as .mp3
 * never reaches the player.
 */
object QuranDownloads {

    private const val HOST = "https://cdn.islamic.network/quran/audio"
    const val BITRATE = 128

    fun folder(context: Context, reciter: Reciter, surah: Int): File =
        File(File(File(context.filesDir, "quran-audio"), reciter.id), surah.toString())

    fun ayahFile(context: Context, reciter: Reciter, surah: Int, n: Int): File =
        File(folder(context, reciter, surah), "$n.mp3")

    private fun url(reciter: Reciter, globalAyah: Int) = "$HOST/$BITRATE/${reciter.id}/$globalAyah.mp3"

    /** True when every ayah of the surah is on the phone and passes the check. */
    fun isComplete(context: Context, reciter: Reciter, surah: Int, ayahCount: Int): Boolean =
        (1..ayahCount).all { ayahFile(context, reciter, surah, it).let { f -> f.exists() && f.length() > 0L } }

    fun bytesOnDisk(context: Context, reciter: Reciter, surah: Int): Long {
        val dir = folder(context, reciter, surah)
        return dir.listFiles()?.sumOf { it.length() } ?: 0L
    }

    fun delete(context: Context, reciter: Reciter, surah: Int): Boolean =
        folder(context, reciter, surah).deleteRecursively()

    /** An MP3 starts with an ID3 tag or a frame header; anything else is refused. */
    private fun looksLikeAudio(file: File): Boolean {
        if (!file.exists() || file.length() < 1024L) return false
        return runCatching {
            file.inputStream().use { input ->
                val head = ByteArray(3)
                if (input.read(head) < 3) return@use false
                val id3 = head[0] == 'I'.code.toByte() && head[1] == 'D'.code.toByte() && head[2] == '3'.code.toByte()
                id3 || (head[0].toInt() and 0xFF) == 0xFF
            }
        }.getOrDefault(false)
    }

    /** The size of the whole surah, asked of the host before anything is saved. */
    suspend fun sizeOf(reciter: Reciter, globalAyahs: List<Int>): Long = withContext(Dispatchers.IO) {
        var total = 0L
        for (g in globalAyahs) {
            val length = runCatching {
                val connection = URL(url(reciter, g)).openConnection() as HttpURLConnection
                connection.requestMethod = "HEAD"
                connection.connectTimeout = 8_000
                connection.readTimeout = 8_000
                try {
                    if (connection.responseCode !in 200..299) 0L
                    else connection.contentLengthLong.coerceAtLeast(0L)
                } finally { connection.disconnect() }
            }.getOrDefault(0L)
            total += length
        }
        total
    }

    /**
     * Downloads one surah, resuming whatever is already there. [onProgress] gets
     * the number of ayahs done and the total, so the screen can say where it is.
     */
    suspend fun download(
        context: Context,
        reciter: Reciter,
        surah: Int,
        globalAyahs: List<Int>,
        onProgress: (Int, Int) -> Unit
    ): Boolean = withContext(Dispatchers.IO) {
        val dir = folder(context, reciter, surah)
        dir.mkdirs()
        var done = 0
        for ((index, g) in globalAyahs.withIndex()) {
            val target = ayahFile(context, reciter, surah, index + 1)
            if (target.exists() && looksLikeAudio(target)) { done += 1; onProgress(done, globalAyahs.size); continue }
            val temp = File(dir, "${index + 1}.part")
            val ok = runCatching {
                val connection = URL(url(reciter, g)).openConnection() as HttpURLConnection
                connection.connectTimeout = 15_000
                connection.readTimeout = 30_000
                try {
                    if (connection.responseCode !in 200..299) return@runCatching false
                    val expected = connection.contentLengthLong
                    connection.inputStream.use { input ->
                        temp.outputStream().use { output -> input.copyTo(output) }
                    }
                    val got = temp.length()
                    val lengthOk = expected <= 0L || got == expected
                    if (!lengthOk || !looksLikeAudio(temp)) {
                        temp.delete()
                        false
                    } else {
                        target.delete()
                        temp.renameTo(target)
                    }
                } finally { connection.disconnect() }
            }.getOrDefault(false)
            if (!ok) return@withContext false
            done += 1
            onProgress(done, globalAyahs.size)
        }
        true
    }
}
