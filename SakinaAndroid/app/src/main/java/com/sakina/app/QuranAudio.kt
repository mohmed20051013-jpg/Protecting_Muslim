package com.sakina.app

import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.annotation.StringRes

/**
 * The fifteen reciters the app offers, in the order it shows them.
 *
 * The list is written out rather than read from the edition catalogue: the
 * catalogue also lists ids that return nothing, and the "-2" ids are the same
 * recordings as these, so reading it would put dead and repeated rows in front
 * of him. Every id here was checked against the CDN.
 */
enum class Reciter(
    val id: String,
    @StringRes val label: Int,
    val fresh: Boolean = false,
    /**
     * The bitrate this edition is actually served at. Five of these have no 128 kbps
     * files on the host at all and answer 403 for every ayah, which is why a single
     * shared 128 used to break them: measured over all 114 surahs on 2026-12-10.
     */
    val bit: Int = 128
) {
    ALAFASY("ar.alafasy", R.string.reciter_alafasy),
    ABDULBASIT("ar.abdulbasitmurattal", R.string.reciter_abdulbasit, bit = 64),
    SUDAIS("ar.abdurrahmaansudais", R.string.reciter_sudais, bit = 64),
    SHAATREE("ar.shaatree", R.string.reciter_ashaatree),
    MUAIQLY("ar.mahermuaiqly", R.string.reciter_muaiqly),
    HUDHAIFY("ar.hudhaify", R.string.reciter_hudhaify, fresh = true),
    HUSARY("ar.husary", R.string.reciter_husary),
    MINSHAWI("ar.minshawi", R.string.reciter_minshawi),
    SHURAIM("ar.saoodshuraym", R.string.reciter_shuraim, bit = 64),
    AYYOUB("ar.muhammadayyoub", R.string.reciter_ayyoub),
    JIBREEL("ar.muhammadjibreel", R.string.reciter_jibreel),
    AJAMY("ar.ahmedajamy", R.string.reciter_ajamy),
    RIFAI("ar.hanirifai", R.string.reciter_rifai, fresh = true, bit = 64),
    BASFAR("ar.abdullahbasfar", R.string.reciter_basfar, bit = 64),
    HUSARY_MUJAWWAD("ar.husarymujawwad", R.string.reciter_husary_mujawwad, fresh = true)
}

/** Where an ayah's recitation lives, at the bitrate that reciter is really served at. */
object QuranAudio {
    /**
     * Ayahs the host serves at 64 kbps only. The 128 kbps objects for these eight
     * (husarymujawwad 45:25-32, global 4498-4505) answer 416 InvalidRange for every
     * request while the 64 kbps files are intact, measured 2026-12-12 across all
     * 93,540 ayahs of the fifteen reciters. Asking for the bitrate that exists is
     * better than a retry loop that can never succeed.
     */
    private val onlyAt64 = setOf(4498, 4499, 4500, 4501, 4502, 4503, 4504, 4505)

    fun bitFor(reciter: Reciter, globalAyah: Int): Int =
        if (reciter == Reciter.HUSARY_MUJAWWAD && globalAyah in onlyAt64) 64 else reciter.bit

    fun ayahUrl(reciter: Reciter, globalAyah: Int): String =
        "https://cdn.islamic.network/quran/audio/${bitFor(reciter, globalAyah)}/${reciter.id}/$globalAyah.mp3"

    /**
     * What the player should open for this ayah: the file on the phone when it is
     * there, and the network only when it is not. A downloaded surah has to play in
     * airplane mode, so the local file is chosen before anything is asked of the host.
     */
    fun sourceFor(context: android.content.Context, reciter: Reciter, surah: Int, globalAyah: Int, index: Int): String =
        sourceFor(QuranDownloads.ayahFile(context, reciter, surah, index), reciter, globalAyah)

    /** The decision itself, without Android in it, so a test can hold it to account. */
    fun sourceFor(file: java.io.File, reciter: Reciter, globalAyah: Int): String =
        if (file.exists() && file.length() > 1024L) file.absolutePath else ayahUrl(reciter, globalAyah)
}

/**
 * Plays one surah ayah by ayah.
 *
 * The ayah boundary is the sync: the file ends where the ayah ends, so the screen
 * needs no timing file to know which ayah is being recited. Every file is opened
 * with prepareAsync and started from the prepared callback, so nothing touches the
 * network on the thread that draws the screen. The next ayah is opened the moment
 * the current one starts and is handed to the player with setNextMediaPlayer, so
 * it downloads while the current ayah plays and joins without a gap.
 *
 * A file the host will not give is skipped and counted; three in a row is treated
 * as a dead connection and stops the recitation with a sentence.
 */
class AyahPlayer {

    private var current: MediaPlayer? = null
    private var following: MediaPlayer? = null
    private var urls: List<String> = emptyList()
    private var index = -1
    private var startedFor = -1
    private var failures = 0
    /** Told the last refusal with its ayah and the code behind it, for the screen and the log. */
    var onReason: (Int, String) -> Unit = { _, _ -> }

    /** An ayah is being opened. */
    var onLoading: (Int) -> Unit = {}

    /** An ayah is audibly playing. */
    var onAyah: (Int) -> Unit = {}

    /** An ayah was skipped, with how many have been skipped so far. */
    var onSkipped: (Int) -> Unit = {}

    /** Nothing more can be played: one sentence for the screen. */
    var onFailed: () -> Unit = {}

    var onEnded: () -> Unit = {}

    private fun attributes() = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    /** Starts a surah, and never starts the same ayah of the same list twice. */
    fun play(urls: List<String>, from: Int) {
        if (this.urls == urls && startedFor == from && current != null) return
        stop()
        if (from !in urls.indices) return
        this.urls = urls
        index = from
        failures = 0
        open()
    }

    private fun open() {
        val at = index
        if (at !in urls.indices) { onEnded(); return }
        onLoading(at)
        val player = MediaPlayer()
        current = player
        player.setAudioAttributes(attributes())
        player.setOnPreparedListener { prepared ->
            // A newer ayah may have been asked for while this one was opening.
            if (index != at || current !== prepared) return@setOnPreparedListener
            failures = 0
            attempts = 0
            runCatching { prepared.start() }
            startedFor = at
            onAyah(at)
            prefetch(at)
        }
        player.setOnCompletionListener { onAyahFinished(at) }
        player.setOnErrorListener { _, what, extra ->
            onUnavailable(at, what, extra)
            true
        }
        runCatching {
            player.setDataSource(urls[at])
            player.prepareAsync()
        }.onFailure { onUnavailable(at, -1, -1) }
    }

    /** The next ayah opens now, while the current one is being recited. */
    private fun prefetch(after: Int) {
        val ahead = after + 1
        releaseFollowing()
        if (ahead !in urls.indices) return
        val next = MediaPlayer()
        following = next
        next.setAudioAttributes(attributes())
        next.setOnPreparedListener { prepared ->
            if (following !== prepared || index != after) return@setOnPreparedListener
            runCatching { current?.setNextMediaPlayer(prepared) }
        }
        next.setOnCompletionListener { onAyahFinished(ahead) }
        // A next ayah that will not open only means nothing is chained; the player
        // then opens it itself when the current one ends.
        next.setOnErrorListener { _, _, _ -> releaseFollowing(); true }
        runCatching {
            next.setDataSource(urls[ahead])
            next.prepareAsync()
        }.onFailure { releaseFollowing() }
    }

    private fun onAyahFinished(finished: Int) {
        // setNextMediaPlayer hands over on its own; this only moves the bookkeeping.
        if (finished != index) return
        if (index + 1 !in urls.indices) { onEnded(); return }
        index += 1
        onAyah(index)
        releaseCurrent()
        current = following
        following = null
        startedFor = index
        prefetch(index)
    }

    /** How many times the same ayah is opened again before it is given up on. */
    private var attempts = 0

    /**
     * One ayah the host will not give. It is opened again first, twice, with a short
     * pause, because most refusals are a hiccup and skipping an ayah he is listening
     * to is worse than waiting a second. Only after that does the recitation move on,
     * and three refusals in a row still means the connection is gone.
     */
    private fun onUnavailable(at: Int, what: Int, extra: Int) {
        attempts += 1
        android.util.Log.w(
            "SakinaQuran",
            "ayah ${at + 1} of surah refused (attempt $attempts): what=$what extra=$extra url=${urls.getOrNull(at)}"
        )
        onReason(at, "ayah " + (at + 1) + ": what=" + what + " extra=" + extra)
        if (attempts <= 2) {
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                if (index == at) { releaseCurrent(); open() }
            }, if (attempts == 1) 400L else 1_200L)
            return
        }
        attempts = 0
        failures += 1
        if (failures >= 3) { onFailed(); return }
        onSkipped(failures)
        if (at + 1 !in urls.indices) { onEnded(); return }
        index = at + 1
        open()
    }

    fun pause() = runCatching { current?.takeIf { it.isPlaying }?.pause() }.let { }

    fun resume() = runCatching { current?.start() }.let { }

    private fun releaseCurrent() {
        runCatching { current?.release() }
        current = null
    }

    private fun releaseFollowing() {
        runCatching { following?.release() }
        following = null
    }

    fun stop() {
        releaseCurrent()
        releaseFollowing()
        urls = emptyList()
        index = -1
        startedFor = -1
        failures = 0
        attempts = 0
    }

    val isPlaying: Boolean get() = runCatching { current?.isPlaying == true }.getOrDefault(false)
}
