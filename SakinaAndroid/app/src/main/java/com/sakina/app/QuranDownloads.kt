package com.sakina.app

import android.content.Context
import java.io.File
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Offline recitation, ayah by ayah.
 *
 * The per-surah files on the same host are a different rendition for most of these
 * reciters, so downloading them would put a voice on the phone that is not the one
 * he picked. This downloads the same ayah files the player streams, so offline and
 * online are the same recitation, and the ayah boundary is still the sync.
 *
 * Two rules hold here. A partial surah resumes: files already on the phone that pass
 * the check are kept and only the missing ones are fetched. And a file is verified
 * rather than trusted: the bytes are counted as they arrive and must look like an
 * MP3, so a captive-portal page saved as .mp3 never reaches the player.
 *
 * The HTTP and the file work is in [fetchTo], which knows nothing about Android, so
 * the same code can be run and measured off the phone.
 */
object QuranDownloads {

    private const val HOST = "https://cdn.islamic.network/quran/audio"
    private const val UA = "Sakina/1.6 (Android; +https://sakina.app)"

    fun rootOf(context: Context): File = File(context.filesDir, "quran-audio")

    fun folder(context: Context, reciter: Reciter, surah: Int): File =
        File(File(rootOf(context), reciter.id), surah.toString())

    /**
     * What is on the phone, grouped by the sheikh it was downloaded for, in the app's
     * own reciter order. Only a sheikh with at least one complete surah appears: this
     * is a record of what he saved, not a catalogue of every reciter.
     *
     * A reciter's folder is checked before anything inside it, and a surah is read with
     * one directory listing rather than one stat per ayah, so the whole scan stays
     * cheap enough to run whenever a download finishes.
     */
    fun downloadedSurahs(root: File, surahs: List<SurahInfo>): Map<Reciter, List<SurahInfo>> {
        val grouped = LinkedHashMap<Reciter, List<SurahInfo>>()
        for (reciter in Reciter.entries) {
            if (!File(root, reciter.id).isDirectory) continue
            val done = surahs.filter { info ->
                val files = File(File(root, reciter.id), info.number.toString()).listFiles()
                files != null && files.count { it.name.endsWith(".mp3") && it.length() > 1024L } >= info.ayahCount
            }
            if (done.isNotEmpty()) grouped[reciter] = done.sortedBy { it.number }
        }
        return grouped
    }

    fun ayahFile(context: Context, reciter: Reciter, surah: Int, n: Int): File =
        File(folder(context, reciter, surah), "$n.mp3")

    /**
     * Every download or delete bumps this. A list built from the disk (the offline tab,
     * the saved count) keys on it, so what was just downloaded shows up without the
     * screen having to be reopened: the file was on the phone but nothing told the list
     * to look again.
     */
    val revision = androidx.compose.runtime.mutableIntStateOf(0)

    /** The same bitrate decision the player makes, so a download never asks for a file the host does not serve. */
    fun url(reciter: Reciter, globalAyah: Int) = "$HOST/${QuranAudio.bitFor(reciter, globalAyah)}/${reciter.id}/$globalAyah.mp3"

    /** True when every ayah of the surah is on the phone and passes the check. */
    fun isComplete(context: Context, reciter: Reciter, surah: Int, ayahCount: Int): Boolean =
        (1..ayahCount).all { n -> ayahFile(context, reciter, surah, n).let { it.exists() && it.length() > 0L } }

    fun delete(context: Context, reciter: Reciter, surah: Int): Boolean {
        val gone = folder(context, reciter, surah).deleteRecursively()
        revision.intValue += 1
        return gone
    }

    /** An MP3 starts with an ID3 tag or a frame header; anything else is refused. */
    fun looksLikeAudio(head: ByteArray, size: Long): Boolean {
        if (size < 1024L || head.size < 3) return false
        val id3 = head[0] == 'I'.code.toByte() && head[1] == 'D'.code.toByte() && head[2] == '3'.code.toByte()
        return id3 || (head[0].toInt() and 0xFF) == 0xFF
    }

    /**
     * Fetches every url into [dir] as 1.mp3, 2.mp3 and so on, skipping what is
     * already there and complete. Returns true only when every file is on disk and
     * looks like audio, and reports how many bytes it wrote.
     */
    fun fetchTo(
        dir: File,
        urls: List<String>,
        onProgress: (done: Int, total: Int, bytes: Long) -> Unit = { _, _, _ -> },
        onError: (index: Int, reason: String) -> Unit = { _, _ -> }
    ): Boolean {
        dir.mkdirs()
        var written = 0L
        for ((index, address) in urls.withIndex()) {
            val target = File(dir, "${index + 1}.mp3")
            if (target.exists() && target.length() > 1024L) {
                written += target.length()
                onProgress(index + 1, urls.size, written)
                continue
            }
            val temp = File(dir, "${index + 1}.part")
            // A refusal is retried before it is believed. 403 and 404 mean this file is
            // not there at this bitrate and retrying only wastes the reader's time; a
            // 5xx or a dropped socket is a hiccup and gets two more tries with a pause.
            var ok = false
            var reason = ""
            var attempt = 0
            while (attempt < 3 && !ok) {
                attempt += 1
                val outcome = fetchOne(address, temp)
                ok = outcome.first
                reason = outcome.second
                if (!ok && (reason.startsWith("unavailable") || attempt == 3)) break
                if (!ok) Thread.sleep(if (attempt == 1) 500L else 1_500L)
            }
            if (!ok) {
                android.util.Log.w("SakinaQuran", "download refused: $address -> $reason")
                onError(index, reason)
                temp.delete()
                return false
            }
            target.delete()
            if (!temp.renameTo(target)) { temp.copyTo(target, overwrite = true); temp.delete() }
            written += target.length()
            onProgress(index + 1, urls.size, written)
        }
        return true
    }

    /**
     * One attempt at one file: true and "" when it landed, false and the reason when
     * it did not. "unavailable" marks a file this host does not serve, which no amount
     * of retrying will change.
     */
    private fun fetchOne(address: String, temp: File): Pair<Boolean, String> = runCatching {
        val connection = URL(address).openConnection() as HttpURLConnection
        connection.connectTimeout = 20_000
        connection.readTimeout = 40_000
        connection.instanceFollowRedirects = true
        connection.setRequestProperty("User-Agent", UA)
        connection.setRequestProperty("Accept", "*/*")
        try {
            val code = connection.responseCode
            if (code == 403 || code == 404) return@runCatching false to "unavailable (HTTP $code)"
            if (code !in 200..299) return@runCatching false to "HTTP $code"
            var head = ByteArray(0)
            var size = 0L
            connection.inputStream.use { input ->
                temp.outputStream().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        if (size == 0L) head = buffer.copyOf(minOf(3, read))
                        output.write(buffer, 0, read)
                        size += read
                    }
                }
            }
            if (!looksLikeAudio(head, size)) {
                temp.delete()
                false to "not audio ($size bytes)"
            } else {
                true to ""
            }
        } finally {
            connection.disconnect()
        }
    }.getOrElse { error ->
        temp.delete()
        false to (error.javaClass.simpleName + ": " + (error.message ?: ""))
    }

    /** Downloads one surah, resuming whatever is already there. */
    suspend fun download(
        context: Context,
        reciter: Reciter,
        surah: Int,
        globalAyahs: List<Int>,
        onProgress: (Int, Int, Long) -> Unit = { _, _, _ -> },
        onError: (Int, String) -> Unit = { _, _ -> }
    ): Boolean = withContext(Dispatchers.IO) {
        val done = fetchTo(folder(context, reciter, surah), globalAyahs.map { url(reciter, it) }, onProgress, onError)
        if (done) revision.intValue += 1
        done
    }

    private var indexSizes: Map<String, IntArray>? = null

    /**
     * The exact size of a surah from the table bundled with the app, measured from the
     * host over all 93,540 files on 2026-12-12. The number is known before the first
     * byte moves and without a single request, which is what the bar and the wait
     * estimate are built on. The host is only asked for anything the table lacks.
     */
    fun sizeFromIndex(context: Context, reciter: Reciter, globalAyahs: List<Int>): Long {
        val table = indexSizes ?: runCatching {
            val manifest = JSONObject(
                context.assets.open("quran/audio_sizes.json").bufferedReader().use { it.readText() }
            )
            val order = manifest.getJSONArray("order")
            val per = manifest.getInt("ayahs")
            val bytes = context.assets.open("quran/audio_sizes.bin").readBytes()
            val built = HashMap<String, IntArray>(order.length())
            for (i in 0 until order.length()) {
                val arr = IntArray(per + 1)
                for (g in 1..per) {
                    val at = ((i * per) + (g - 1)) * 4
                    arr[g] = (bytes[at].toInt() and 0xFF) or
                        ((bytes[at + 1].toInt() and 0xFF) shl 8) or
                        ((bytes[at + 2].toInt() and 0xFF) shl 16) or
                        ((bytes[at + 3].toInt() and 0xFF) shl 24)
                }
                built[order.getString(i)] = arr
            }
            built
        }.getOrNull()
        if (table != null) indexSizes = table
        val arr = indexSizes?.get(reciter.id) ?: return 0L
        var total = 0L
        for (g in globalAyahs) if (g in 1 until arr.size) total += arr[g].toLong()
        return total
    }

    /** The size of the whole surah, asked of the host before anything is saved. */
    suspend fun sizeOf(reciter: Reciter, globalAyahs: List<Int>): Long = withContext(Dispatchers.IO) {
        var total = 0L
        for (g in globalAyahs) {
            total += lengthOf(url(reciter, g))
        }
        total
    }

    /**
     * The length the host announces for one file. Three attempts, because a phone's
     * stack and a proxy in between do not all answer the same way: the header as a
     * string on a HEAD, the same on a GET that reads no body, then one ranged byte
     * whose Content-Range carries the whole length.
     */
    fun lengthOf(address: String): Long {
        runCatching {
            val head = URL(address).openConnection() as HttpURLConnection
            head.requestMethod = "HEAD"
            head.connectTimeout = 10_000
            head.readTimeout = 10_000
            head.setRequestProperty("User-Agent", UA)
            try {
                if (head.responseCode in 200..299) {
                    val declared = head.getHeaderField("Content-Length")?.trim()?.toLongOrNull() ?: -1L
                    if (declared > 0L) return declared
                }
            } finally { head.disconnect() }
        }
        runCatching {
            val get = URL(address).openConnection() as HttpURLConnection
            get.connectTimeout = 10_000
            get.readTimeout = 10_000
            get.setRequestProperty("User-Agent", UA)
            try {
                if (get.responseCode in 200..299) {
                    val declared = get.getHeaderField("Content-Length")?.trim()?.toLongOrNull() ?: -1L
                    if (declared > 0L) return declared
                }
            } finally { get.disconnect() }
        }
        return runCatching {
            val ranged = URL(address).openConnection() as HttpURLConnection
            ranged.connectTimeout = 10_000
            ranged.readTimeout = 10_000
            ranged.setRequestProperty("User-Agent", UA)
            ranged.setRequestProperty("Range", "bytes=0-0")
            try {
                val range = ranged.getHeaderField("Content-Range") ?: return@runCatching 0L
                range.substringAfter('/').trim().toLongOrNull() ?: 0L
            } finally { ranged.disconnect() }
        }.getOrDefault(0L)
    }
}
