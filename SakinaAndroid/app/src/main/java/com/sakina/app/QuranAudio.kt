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
enum class Reciter(val id: String, @StringRes val label: Int) {
    ALAFASY("ar.alafasy", R.string.reciter_alafasy),
    ABDULBASIT("ar.abdulbasitmurattal", R.string.reciter_abdulbasit),
    SUDAIS("ar.abdurrahmaansudais", R.string.reciter_sudais),
    SHAATREE("ar.shaatree", R.string.reciter_ashaatree),
    MUAIQLY("ar.mahermuaiqly", R.string.reciter_muaiqly),
    HUDHAIFY("ar.hudhaify", R.string.reciter_hudhaify),
    HUSARY("ar.husary", R.string.reciter_husary),
    MINSHAWI("ar.minshawi", R.string.reciter_minshawi),
    SHURAIM("ar.saoodshuraym", R.string.reciter_shuraim),
    AYYOUB("ar.muhammadayyoub", R.string.reciter_ayyoub),
    JIBREEL("ar.muhammadjibreel", R.string.reciter_jibreel),
    AJAMY("ar.ahmedajamy", R.string.reciter_ajamy),
    RIFAI("ar.hanirifai", R.string.reciter_rifai),
    BASFAR("ar.abdullahbasfar", R.string.reciter_basfar),
    HUSARY_MUJAWWAD("ar.husarymujawwad", R.string.reciter_husary_mujawwad)
}

/** Where an ayah's recitation lives. Only 64 and 128 kbps exist on this host. */
object QuranAudio {
    const val BITRATE = 128
    fun ayahUrl(reciter: Reciter, globalAyah: Int): String =
        "https://cdn.islamic.network/quran/audio/$BITRATE/${reciter.id}/$globalAyah.mp3"
}

/**
 * Plays one surah ayah by ayah.
 *
 * The ayah boundary is the sync: the file ends where the ayah ends, so the screen
 * does not need a timing file to know which ayah is being recited. Two players
 * are chained with setNextMediaPlayer, which downloads the next ayah while the
 * current one plays and joins them without a gap.
 *
 * Every call is guarded: a phone with no network, or a host that refuses a file,
 * must leave the screen standing with a message rather than take it down.
 */
class AyahPlayer {

    private val players = arrayOfNulls<MediaPlayer>(2)
    private var slot = 0
    private var urls: List<String> = emptyList()
    private var index = -1
    private var nextPrepared = -1

    var onAyah: (Int) -> Unit = {}
    var onSkipped: (Int) -> Unit = {}
    var onFailed: () -> Unit = {}
    var onEnded: () -> Unit = {}
    private var failures = 0

    private fun player(at: Int): MediaPlayer = players[at] ?: MediaPlayer().also {
        it.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        players[at] = it
    }

    private fun release(at: Int) {
        runCatching { players[at]?.release() }
        players[at] = null
    }

    /** Starts at [from], with the ayah after it downloading while it plays. */
    fun start(urls: List<String>, from: Int) {
        stop()
        if (from !in urls.indices) return
        this.urls = urls
        index = from
        slot = 0
        playCurrent()
    }

    private fun playCurrent() {
        if (index !in urls.indices) return
        runCatching {
            val me = player(slot)
            me.reset()
            me.setDataSource(urls[index])
            me.setOnCompletionListener { onAyahFinished(slot) }
            me.setOnErrorListener { _, _, _ -> ayahUnavailable(index); true }
            me.prepare()
            me.start()
        }.onFailure { ayahUnavailable(index); return }
        failures = 0
        onAyah(index)
        prefetch(slot)
    }

    /** The next ayah downloads now, while the current one is being recited. */
    private fun prefetch(playingSlot: Int) {
        val ahead = index + 1
        if (ahead !in urls.indices) { nextPrepared = -1; return }
        val other = 1 - playingSlot
        runCatching {
            val next = player(other)
            next.reset()
            next.setDataSource(urls[ahead])
            next.setOnCompletionListener { onAyahFinished(other) }
            // A failed download of the next ayah is not a failed recitation: it
            // only means nothing is chained, and the next one is fetched when the
            // current ayah ends.
            next.setOnErrorListener { _, _, _ -> nextPrepared = -1; true }
            next.prepare()
            players[playingSlot]?.setNextMediaPlayer(next)
            nextPrepared = ahead
        }.onFailure { nextPrepared = -1 }
    }

    /**
     * One ayah the host will not give. The recitation moves on and the screen says
     * so; three in a row is treated as a dead connection, where the only honest
     * thing left is to stop and say that instead of racing through the surah.
     */
    private fun ayahUnavailable(at: Int) {
        failures += 1
        if (failures >= 3) { onFailed(); return }
        onSkipped(at)
        if (at + 1 !in urls.indices) { onEnded(); return }
        index = at + 1
        playCurrent()
    }

    private fun onAyahFinished(finishedSlot: Int) {
        // The chained player takes over on its own; this only moves the bookkeeping.
        if (nextPrepared != index + 1) {
            // Nothing was chained, so start the next one directly.
            if (index + 1 in urls.indices) { index += 1; slot = 1 - finishedSlot; playCurrent() }
            else onEnded()
            return
        }
        index = nextPrepared
        slot = 1 - finishedSlot
        onAyah(index)
        prefetch(slot)
        if (index == urls.lastIndex) onEnded()
    }

    fun pause() = runCatching { players[slot]?.pause() }.let { }

    fun resume() = runCatching { players[slot]?.start() }.let { }

    fun stop() {
        for (at in 0..1) release(at)
        index = -1
        nextPrepared = -1
        urls = emptyList()
    }

    val isPlaying: Boolean get() = runCatching { players[slot]?.isPlaying == true }.getOrDefault(false)
}
