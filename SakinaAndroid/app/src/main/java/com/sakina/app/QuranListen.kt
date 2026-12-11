package com.sakina.app

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Listening to the Quran: pick a reciter, pick a surah, and the page follows the
 * recitation ayah by ayah. There is no timing file anywhere in this: the audio is
 * one file per ayah, so the end of the file is the end of the ayah, and that is
 * what moves the highlight and the scroll.
 */
@Composable
fun QuranListenScreen(onBack: () -> Unit) {
    var reciter by remember { mutableStateOf(Reciter.ALAFASY) }
    var open by remember { mutableStateOf<Int?>(null) }
    val surah = open
    var offline by remember { mutableStateOf(false) }
    when {
        offline -> QuranOfflineScreen(onBack = { offline = false })
        surah == null -> QuranListenList(
            reciter,
            onReciter = { reciter = it },
            onOpen = { open = it },
            onOffline = { offline = true },
            onBack = onBack
        )
        else -> QuranListenReader(surah, reciter, onBack = { open = null })
    }
}

@Composable
private fun QuranListenList(
    reciter: Reciter,
    onReciter: (Reciter) -> Unit,
    onOpen: (Int) -> Unit,
    onOffline: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val surahs by produceState(initialValue = emptyList<SurahInfo>()) {
        value = withContext(Dispatchers.IO) { runCatching { QuranData.index(context) }.getOrDefault(emptyList()) }
    }
    BackIfPossible(onBack)
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(
                Icons.Rounded.ArrowForward,
                contentDescription = stringResource(R.string.dhikr_back),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp).clip(CircleShape).clickable(onClick = onBack)
            )
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.quran_listen),
                    fontSize = 22.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    stringResource(R.string.quran_listen_note),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(50),
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth().clickable(onClick = onOffline)
        ) {
            Text(
                stringResource(R.string.quran_offline_button),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp),
                textAlign = TextAlign.Center
            )
        }
        Text(
            stringResource(R.string.quran_reciter),
            fontSize = 13.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(Reciter.entries.toList(), key = { it.id }) { entry ->
                val picked = entry == reciter
                Surface(
                    color = if (picked) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(50),
                    tonalElevation = if (picked) 0.dp else 2.dp
                ) {
                    Text(
                        stringResource(entry.label),
                        fontSize = 12.sp,
                        color = if (picked) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            .clickable { onReciter(entry) }
                    )
                }
            }
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(surahs, key = { it.number }) { info ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth().clickable { onOpen(info.number) }
                ) {
                    Row(
                        Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(plainDigits(info.number), fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                        Text(
                            info.nameAr,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            Icons.Rounded.Headphones,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuranListenReader(number: Int, reciter: Reciter, onBack: () -> Unit) {
    val context = LocalContext.current
    val detail by produceState<SurahDetail?>(initialValue = null, number) {
        value = withContext(Dispatchers.IO) { runCatching { QuranData.surah(context, number) }.getOrNull() }
    }
    var current by remember { mutableIntStateOf(-1) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var skipped by remember { mutableIntStateOf(0) }
    var paused by remember { mutableStateOf(false) }
    val state = rememberLazyListState()
    val player = remember { AyahPlayer() }

    DisposableEffect(player) {
        player.onLoading = { loading = true }
        player.onAyah = { current = it; loading = false; failed = false; paused = false }
        player.onSkipped = { skipped = it }
        player.onFailed = { failed = true; loading = false }
        player.onEnded = { paused = true; loading = false }
        onDispose { player.stop() }
    }

    // The moment the surah and the reciter are both here, the recitation starts.
    // This waits on the loaded surah itself rather than on a key that never
    // changes, which is what left the screen silent before.
    LaunchedEffect(detail, reciter, number) {
        val loaded = detail ?: return@LaunchedEffect
        if (loaded.ayahs.isEmpty()) return@LaunchedEffect
        player.play(loaded.ayahs.map { QuranAudio.ayahUrl(reciter, it.nGlobal) }, 0)
    }

    // The page follows the reciter: one line, because the ayah is the sync.
    LaunchedEffect(current) {
        if (current >= 0) runCatching { state.animateScrollToItem(current) }
    }

    BackIfPossible(onBack)
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(
                Icons.Rounded.ArrowForward,
                contentDescription = stringResource(R.string.dhikr_back),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp).clip(CircleShape).clickable(onClick = onBack)
            )
            Column(Modifier.weight(1f)) {
                Text(
                    detail?.info?.nameAr ?: stringResource(R.string.quran_listen),
                    fontSize = 22.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    stringResource(reciter.label),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                contentDescription = stringResource(if (paused) R.string.quran_play else R.string.quran_pause),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(34.dp).clip(CircleShape).clickable {
                    when {
                        failed -> {
                            failed = false
                            skipped = 0
                            val loaded = detail
                            if (loaded != null) {
                                player.play(loaded.ayahs.map { QuranAudio.ayahUrl(reciter, it.nGlobal) }, 0)
                            }
                        }
                        paused -> { player.resume(); paused = false }
                        else -> { player.pause(); paused = true }
                    }
                }
            )
        }
        if (loading && !failed) {
            Text(
                stringResource(R.string.quran_audio_loading),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (skipped > 0) {
            Text(
                stringResource(R.string.quran_audio_skipped, plainDigits(skipped)),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (failed) {
            Text(
                stringResource(R.string.quran_audio_error),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Start
            )
        }
        val ayahs = detail?.ayahs.orEmpty()
        LazyColumn(state = state, modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ayahs, key = { it.n }) { ayah ->
                val playing = ayah.n - 1 == current
                Surface(
                    color = if (playing) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                    else MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    tonalElevation = if (playing) 0.dp else 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            plainDigits(ayah.n),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            ayah.text,
                            fontSize = 19.sp,
                            lineHeight = 34.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

/**
 * Offline recitation: pick a reciter, pick the surahs, see what they cost in
 * megabytes before anything is saved, then download them. A surah that is already
 * on the phone can be deleted from the same row.
 */
@Composable
fun QuranOfflineScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val surahs by produceState(initialValue = emptyList<SurahInfo>()) {
        value = withContext(Dispatchers.IO) { runCatching { QuranData.index(context) }.getOrDefault(emptyList()) }
    }
    var reciter by remember { mutableStateOf(Reciter.ALAFASY) }
    var picked by remember { mutableStateOf(setOf<Int>()) }
    var sizes by remember { mutableStateOf(mapOf<Int, Long>()) }
    var busy by remember { mutableStateOf("") }
    var progress by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf("") }
    var refresh by remember { mutableIntStateOf(0) }

    // The size of what he picked, asked of the host, so the number is real before
    // a byte is written rather than a guess from an average.
    LaunchedEffect(picked, reciter, surahs) {
        if (picked.isEmpty() || surahs.isEmpty()) { sizes = emptyMap(); return@LaunchedEffect }
        sizes = emptyMap()
        val fresh = mutableMapOf<Int, Long>()
        for (number in picked) {
            val info = surahs.firstOrNull { it.number == number } ?: continue
            val globals = withContext(Dispatchers.IO) {
                runCatching { QuranData.surah(context, number).ayahs.map { it.nGlobal } }.getOrDefault(emptyList())
            }
            fresh[number] = QuranDownloads.sizeOf(reciter, globals)
            sizes = fresh.toMap()
            if (info.ayahCount <= 0) continue
        }
    }

    BackIfPossible(onBack)
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(
                Icons.Rounded.ArrowForward,
                contentDescription = stringResource(R.string.dhikr_back),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp).clip(CircleShape).clickable(onClick = onBack)
            )
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.quran_offline),
                    fontSize = 22.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    stringResource(R.string.quran_offline_note),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(Reciter.entries.toList(), key = { it.id }) { entry ->
                val on = entry == reciter
                Surface(
                    color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(50),
                    tonalElevation = if (on) 0.dp else 2.dp
                ) {
                    Text(
                        stringResource(entry.label),
                        fontSize = 12.sp,
                        color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp).clickable {
                            reciter = entry
                            refresh++
                        }
                    )
                }
            }
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(surahs, key = { it.number }) { info ->
                val onPhone = QuranDownloads.isComplete(context, reciter, info.number, info.ayahCount)
                val on = info.number in picked
                Surface(
                    color = if (on) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                    else MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    tonalElevation = if (on) 0.dp else 1.dp,
                    modifier = Modifier.fillMaxWidth().clickable {
                        picked = if (on) picked - info.number else picked + info.number
                    }
                ) {
                    Row(
                        Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(plainDigits(info.number), fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                        Text(info.nameAr, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                        when {
                            onPhone -> Text(
                                stringResource(R.string.quran_offline_on_phone),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clickable {
                                    QuranDownloads.delete(context, reciter, info.number)
                                    refresh++
                                }
                            )
                            on && sizes.containsKey(info.number) -> Text(
                                megabytes(sizes[info.number] ?: 0L),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            on -> Text("…", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        if (busy.isNotEmpty()) {
            Text(
                stringResource(R.string.quran_offline_progress, busy, plainDigits(progress)),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (message.isNotEmpty()) {
            Text(message, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val total = sizes.values.sum()
        Text(
            if (picked.isEmpty()) stringResource(R.string.quran_offline_pick)
            else stringResource(R.string.quran_offline_total, plainDigits(picked.size), megabytes(total)),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurface
        )
        val ready = picked.isNotEmpty() && sizes.size == picked.size && busy.isEmpty()
        Surface(
            color = if (ready) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(50),
            modifier = Modifier.fillMaxWidth().clickable(enabled = ready) {
                scope.launch {
                    var ok = true
                    for (number in picked) {
                        busy = surahs.firstOrNull { it.number == number }?.nameAr ?: plainDigits(number)
                        progress = 0
                        val globals = withContext(Dispatchers.IO) {
                            runCatching { QuranData.surah(context, number).ayahs.map { it.nGlobal } }.getOrDefault(emptyList())
                        }
                        ok = QuranDownloads.download(context, reciter, number, globals) { done, _ -> progress = done } && ok
                    }
                    busy = ""
                    message = context.getString(if (ok) R.string.quran_offline_done else R.string.quran_offline_failed)
                    picked = emptySet()
                    refresh++
                }
            }
        ) {
            Text(
                stringResource(R.string.quran_offline_start),
                fontSize = 14.sp,
                color = if (ready) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                textAlign = TextAlign.Center
            )
        }
    }
}

/** Megabytes as one decimal place, which is what a download list needs. */
fun megabytes(bytes: Long): String = String.format(java.util.Locale.US, "%.1f", bytes / 1_048_576.0) + " MB"

/**
 * Back closes this screen when there is a back dispatcher to listen to. The render
 * harness has none, and a screen must not refuse to draw because of that.
 */
@Composable
private fun BackIfPossible(onBack: () -> Unit) {
    if (LocalOnBackPressedDispatcherOwner.current != null) BackHandler { onBack() }
}
