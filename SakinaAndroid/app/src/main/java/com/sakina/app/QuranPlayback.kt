package com.sakina.app

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The recitation as one thing the whole app shares.
 *
 * Playback does not belong to a screen: it belongs to the app, so that closing the
 * screen, locking the phone or walking into another app does not stop the Quran
 * mid-ayah. The screen draws this state, the service keeps it alive, and the
 * notification and the lock screen talk to it through the same object.
 */
object QuranPlayback {

    /** What a screen needs to draw the recitation without owning it. */
    data class State(
        val reciter: Reciter = Reciter.ALAFASY,
        val surah: Int = 0,
        val surahName: String = "",
        val ayah: Int = -1,
        val total: Int = 0,
        val loading: Boolean = false,
        val playing: Boolean = false,
        val failed: Boolean = false,
        val skipped: Int = 0,
        /** Why the last ayah that would not open would not open: the ayah and the code. */
        val lastReason: String = ""
    )

    var state by mutableStateOf(State())
        private set

    private var player: AyahPlayer? = null
    private var urls: List<String> = emptyList()

    private fun engine(): AyahPlayer = player ?: AyahPlayer().also { fresh ->
        player = fresh
        fresh.onLoading = { index -> state = state.copy(loading = true, ayah = index) }
        fresh.onAyah = { index ->
            state = state.copy(ayah = index, loading = false, failed = false, playing = true)
            QuranPlayerService.notifyNow()
        }
        fresh.onSkipped = { count -> state = state.copy(skipped = count) }
        fresh.onReason = { _, reason -> state = state.copy(lastReason = reason) }
        fresh.onFailed = { state = state.copy(failed = true, loading = false, playing = false) }
        fresh.onEnded = { state = state.copy(playing = false, loading = false) }
    }

    /** Starts a surah and brings the service up so the sound survives the screen. */
    fun start(context: Context, reciter: Reciter, surah: Int, surahName: String, urls: List<String>) {
        val already = state.surah == surah && state.reciter == reciter && state.ayah >= 0
        state = State(reciter = reciter, surah = surah, surahName = surahName, total = urls.size)
        this.urls = urls
        if (!already) engine().play(urls, 0)
        QuranPlayerService.start(context)
    }

    fun toggle() {
        val running = engine()
        if (state.playing) { running.pause(); state = state.copy(playing = false) }
        else { running.resume(); state = state.copy(playing = true) }
        QuranPlayerService.notifyNow()
    }

    /** The ayah after this one, and the one before it. */
    fun next() {
        val target = (state.ayah + 1).coerceAtMost(urls.lastIndex)
        if (urls.isEmpty() || target < 0) return
        engine().play(urls, target)
    }

    fun previous() {
        val target = (state.ayah - 1).coerceAtLeast(0)
        if (urls.isEmpty() || target < 0) return
        engine().play(urls, target)
    }

    fun stop() {
        player?.stop()
        player = null
        state = State()
        QuranPlayerService.requestStop()
    }

    val isActive: Boolean get() = state.surah > 0
}
