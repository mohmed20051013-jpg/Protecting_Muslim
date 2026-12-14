package com.sakina.app
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.Download
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Box

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.height
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.foundation.layout.ColumnScope
import kotlinx.coroutines.delay
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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
            onOpenAs = { who, number -> reciter = who; open = number },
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
    onOpenAs: (Reciter, Int) -> Unit,
    onOffline: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val surahs by produceState(initialValue = emptyList<SurahInfo>()) {
        value = withContext(Dispatchers.IO) { runCatching { QuranData.index(context) }.getOrDefault(emptyList()) }
    }
    var query by remember { mutableStateOf("") }
    var online by remember { mutableStateOf(true) }
    // A reciter is a step, not a shortcut: choosing one shows every surah for him to
    // pick from, because jumping straight into a surah he did not choose is not his.
    var choseReciter by remember { mutableStateOf(false) }
    // The online section only says it needs a connection when the phone has none,
    // and a tap that needs the network is checked first so it shows a sentence
    // instead of opening an empty player.
    var netUp by remember { mutableStateOf(NetworkUp.now(context)) }
    var opening by remember { mutableStateOf(false) }
    // The offline section is two levels: the sheikhs he has downloads for, then the
    // surahs saved for the one he taps.
    var openSheikh by remember { mutableStateOf<Reciter?>(null) }
    val scope = rememberCoroutineScope()
    // The tab lists each sheikh's surahs, so a tap opens that surah as that sheikh:
    // the recitation he saved is the one that must play.
    val openFor: (Reciter, Int) -> Unit = { who, number ->
        val info = surahs.firstOrNull { it.number == number }
        // Reading the folder can only ever answer a question; it must never be able to
        // stop the screen, so a failure here counts as "not on the phone".
        val local = runCatching {
            info != null && QuranDownloads.isComplete(context, who, number, info.ayahCount)
        }.getOrDefault(false)
        // What is already on the phone opens in airplane mode: the connection is only
        // asked about when the surah would have to come from the network.
        if (!local && !NetworkUp.now(context)) {
            netUp = false
        } else {
            netUp = true
            opening = true
            scope.launch { delay(if (local) 120 else 500); onOpenAs(who, number); opening = false }
        }
    }
    val openSurah: (Int) -> Unit = { number -> openFor(reciter, number) }
    LaunchedEffect(online) {
        while (true) { netUp = NetworkUp.now(context); delay(3_000) }
    }
    val playback = QuranPlayback.state
    val shown = remember(query) {
        val q = query.trim()
        if (q.isEmpty()) Reciter.entries.toList()
        else Reciter.entries.filter { context.getString(it.label).contains(q, ignoreCase = true) }
    }
    val saved by produceState(
        initialValue = emptyMap<Reciter, List<SurahInfo>>(),
        online, surahs, QuranDownloads.revision.intValue
    ) {
        if (online || surahs.isEmpty()) { value = emptyMap(); return@produceState }
        value = withContext(Dispatchers.IO) {
            runCatching { QuranDownloads.downloadedSurahs(QuranDownloads.rootOf(context), surahs) }
                .getOrDefault(emptyMap())
        }
    }
    BackIfPossible(if (openSheikh != null) ({ openSheikh = null }) else onBack)
    val insideSheikh = if (online) null else openSheikh
    if (insideSheikh != null) {
        QuranSheikhDownloads(
            reciter = insideSheikh,
            surahs = saved[insideSheikh].orEmpty(),
            onOpen = { number -> openFor(insideSheikh, number) },
            onBack = { openSheikh = null }
        )
        return
    }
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
                modifier = Modifier.size(28.dp).clip(CircleShape).clickable(onClick = onBack)
            )
            Text(
                stringResource(R.string.quran_listen_title),
                fontSize = 21.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
        }
        // Search, and the way to the download screen on the far side of it.
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(16.dp),
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                androidx.compose.foundation.text.BasicTextField(
                    value = query,
                    onValueChange = { query = it.take(30) },
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 14.sp
                    ),
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                )
                if (query.isEmpty()) {
                    Text(
                        stringResource(R.string.quran_listen_search),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onOffline).padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Icon(
                        Icons.Rounded.Download,
                        contentDescription = stringResource(R.string.quran_offline_button),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                    Text(
                        stringResource(R.string.quran_download_short),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
        // Online and offline as two tabs, the chosen one filled.
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(true to R.string.quran_tab_online to Icons.Rounded.Wifi,
                   false to R.string.quran_tab_offline to Icons.Rounded.AirplanemodeActive)
                .forEach { entry ->
                    val (pair, icon) = entry
                    val (isOnline, label) = pair
                    val on = isOnline == online
                    Surface(
                        color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(50),
                        tonalElevation = if (on) 0.dp else 2.dp,
                        modifier = Modifier.weight(1f).clickable { online = isOnline }
                    ) {
                        Row(
                            Modifier.padding(vertical = 9.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                icon,
                                contentDescription = null,
                                tint = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                stringResource(label),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
        }
        if (online && !netUp) {
            Text(
                stringResource(R.string.quran_needs_internet),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.error
            )
        }
        if (opening) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    stringResource(R.string.quran_opening),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        if (online && choseReciter) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    stringResource(reciter.label),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    stringResource(R.string.quran_change_reciter),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clip(RoundedCornerShape(50)).clickable { choseReciter = false }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            LazyColumn(Modifier.weight(1f)) {
                itemsIndexed(surahs, key = { _, s -> s.number }) { index, info ->
                    Surface(
                        color = if (index % 2 == 1) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                        else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().clickable { openSurah(info.number) }
                    ) {
                        Row(
                            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(plainDigits(info.number), fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Text(info.nameAr, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                            Icon(
                                Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        } else if (online) {
            Text(
                stringResource(R.string.quran_reciters),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 2.dp)
            )
            LazyColumn(Modifier.weight(1f)) {
                itemsIndexed(shown, key = { _, r -> r.id }) { index, entry ->
                    ReciterRow(
                        reciter = entry,
                        chosen = entry == reciter,
                        striped = index % 2 == 1,
                        onClick = {
                            if (!NetworkUp.now(context)) netUp = false
                            else { onReciter(entry); choseReciter = true }
                        }
                    )
                }
            }
        } else {
            QuranOfflineTab(saved = saved, onSheikh = { openSheikh = it })
        }
        PlayerBar()
    }
}

/** A reciter as a row: initials in the app's colours, the name, and the badge. */
@Composable
private fun ReciterRow(reciter: Reciter, chosen: Boolean, striped: Boolean, onClick: () -> Unit) {
    val name = stringResource(reciter.label)
    Surface(
        color = when {
            chosen -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
            striped -> MaterialTheme.colorScheme.primary.copy(alpha = 0.07f)
            else -> MaterialTheme.colorScheme.surface
        },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp).clickable(onClick = onClick)
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // No photograph of a person anywhere in the app: the initials in a circle.
            Box(
                Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = if (chosen) 0.9f else 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    initials(name),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (chosen) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    stringResource(R.string.quran_reciter_kind),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (reciter.fresh) {
                Surface(color = MaterialTheme.colorScheme.error, shape = RoundedCornerShape(6.dp)) {
                    Text(
                        stringResource(R.string.quran_reciter_new),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onError,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

/** The first letters of the name, which is what a circle can hold. */
private fun initials(name: String): String =
    name.trim().split(" ").filter { it.isNotBlank() }.take(2).map { it.first() }.joinToString("")

/** The bar that stays at the bottom of the screen whatever the list is doing. */
@Composable
private fun PlayerBar() {
    val playback = QuranPlayback.state
    PlayerBarContent(
        playing = playback.playing,
        onStop = { QuranPlayback.stop() },
        onPrevious = { QuranPlayback.previous() },
        onPlay = { QuranPlayback.toggle() },
        onNext = { QuranPlayback.next() }
    )
}

/** The bar itself, with the state handed in, so a render can show it playing. */
@Composable
internal fun PlayerBarContent(
    playing: Boolean,
    onStop: () -> Unit,
    onPrevious: () -> Unit,
    onPlay: () -> Unit,
    onNext: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        tonalElevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            PlayerButton(Icons.Rounded.Stop, stringResource(R.string.quran_bg_stop), onClick = onStop)
            PlayerButton(Icons.Rounded.SkipPrevious, stringResource(R.string.quran_previous), onClick = onPrevious)
            PlayerButton(
                if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                stringResource(if (playing) R.string.quran_pause else R.string.quran_play),
                big = true,
                onClick = onPlay
            )
            PlayerButton(Icons.Rounded.SkipNext, stringResource(R.string.quran_next), onClick = onNext)
        }
    }
}

@Composable
private fun PlayerButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, big: Boolean = false, onClick: () -> Unit) {
    Icon(
        icon,
        contentDescription = label,
        tint = if (big) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .size(if (big) 40.dp else 30.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .padding(if (big) 4.dp else 6.dp)
    )
}

@Composable
internal fun QuranListenReader(number: Int, reciter: Reciter, onBack: () -> Unit) {
    val context = LocalContext.current
    val detail by produceState<SurahDetail?>(initialValue = null, number) {
        value = withContext(Dispatchers.IO) { runCatching { QuranData.surah(context, number) }.getOrNull() }
    }
    val state = rememberLazyListState()
    // The recitation lives in QuranPlayback, not in this screen, so leaving the
    // screen does not stop it: the service keeps it running and the notification
    // and lock screen control the same object this screen draws.
    val playback = QuranPlayback.state
    // The pictures: a band at the top that changes on its own, and two switches -
    // one that removes them, one that leaves the sound and the pictures alone.
    var imagesShown by remember { mutableStateOf(QuranImages.shown(context)) }
    var photoOnly by remember { mutableStateOf(false) }
    // The page follows the recitation unless he says otherwise. It is on out of the
    // box because that is what he is used to; a finger on the page turns it off, and
    // the choice is remembered.
    val prefs = context.getSharedPreferences("sakina", android.content.Context.MODE_PRIVATE)
    var follow by remember { mutableStateOf(prefs.getBoolean("quran_follow", true)) }
    var programmatic by remember { mutableStateOf(false) }
    var shot by remember { mutableIntStateOf(0) }
    val seconds = QuranImages.seconds(context)
    LaunchedEffect(imagesShown, seconds) {
        if (!imagesShown) return@LaunchedEffect
        while (true) {
            delay(seconds * 1000L)
            shot = (shot + 1) % QuranImages.all.size
        }
    }
    val current = if (playback.surah == number) playback.ayah else -1
    val loading = playback.surah == number && playback.loading
    val failed = playback.surah == number && playback.failed
    val skipped = if (playback.surah == number) playback.skipped else 0
    val reason = if (playback.surah == number) playback.lastReason else ""
    val paused = !playback.playing

    // The moment the surah and the reciter are both here, the recitation starts.
    // This waits on the loaded surah itself rather than on a key that never
    // changes, which is what left the screen silent before.
    LaunchedEffect(detail, reciter, number) {
        val loaded = detail ?: return@LaunchedEffect
        if (loaded.ayahs.isEmpty()) return@LaunchedEffect
        QuranPlayback.start(
            context, reciter, number, loaded.info.nameAr,
            loaded.ayahs.mapIndexed { i, ayah -> QuranAudio.sourceFor(context, reciter, number, ayah.nGlobal, i + 1) }
        )
    }

    // The page follows the reciter: one line, because the ayah is the sync. It only
    // moves while following is on, and it marks its own moves so his drag is not
    // mistaken for one of ours.
    LaunchedEffect(current, follow) {
        if (follow && current >= 0) {
            programmatic = true
            runCatching { state.animateScrollToItem(current) }
            programmatic = false
        }
    }
    LaunchedEffect(state, follow) {
        snapshotFlow { state.isScrollInProgress }.collect { moving ->
            if (moving && follow && !programmatic) {
                follow = false
                prefs.edit().putBoolean("quran_follow", false).apply()
            }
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
            if (imagesShown) {
                Text(
                    stringResource(if (photoOnly) R.string.quran_photo_back else R.string.quran_photo_only),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { photoOnly = !photoOnly }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            // A named chip, not a bare arrow: an arrow here reads as "download", and he
            // asked for a control he can recognise without being told what it is.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable {
                        follow = !follow
                        prefs.edit().putBoolean("quran_follow", follow).apply()
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Icon(
                    Icons.Rounded.SwapVert,
                    contentDescription = stringResource(if (follow) R.string.quran_follow_on else R.string.quran_follow_off),
                    tint = if (follow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    stringResource(R.string.quran_follow_label),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (follow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                if (imagesShown) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                contentDescription = stringResource(if (imagesShown) R.string.quran_photo_hide else R.string.quran_photo_show),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp).clip(CircleShape).clickable {
                    imagesShown = !imagesShown
                    QuranImages.setShown(context, imagesShown)
                    if (!imagesShown) photoOnly = false
                }
            )
            Icon(
                if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                contentDescription = stringResource(if (paused) R.string.quran_play else R.string.quran_pause),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(34.dp).clip(CircleShape).clickable {
                    when {
                        failed -> {
                            val loaded = detail
                            if (loaded != null) {
                                QuranPlayback.start(
                                    context, reciter, number, loaded.info.nameAr,
                                    loaded.ayahs.mapIndexed { i, ayah -> QuranAudio.sourceFor(context, reciter, number, ayah.nGlobal, i + 1) }
                                )
                            }
                        }
                        else -> QuranPlayback.toggle()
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
        // The reason itself, small, under the sentence: an ayah number and the code the
        // host answered with, so a failure can be reported instead of only counted.
        if (reason.isNotEmpty() && (skipped > 0 || failed)) {
            Text(
                reason,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Start
            )
        }
        if (imagesShown) {
            Crossfade(
                targetState = QuranImages.all[shot],
                animationSpec = tween(900),
                label = "nature"
            ) { picture ->
                Image(
                    painter = painterResource(picture),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (photoOnly) 430.dp else 190.dp)
                        .clip(RoundedCornerShape(22.dp))
                )
            }
        }
        val ayahs = detail?.ayahs.orEmpty()
        if (!photoOnly) LazyColumn(
            state = state,
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
    var measured by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf("") }
    var ayahDone by remember { mutableIntStateOf(0) }
    var ayahTotal by remember { mutableIntStateOf(0) }
    var bytesNow by remember { mutableLongStateOf(0L) }
    var bytesTotal by remember { mutableLongStateOf(0L) }
    var startedAt by remember { mutableLongStateOf(0L) }
    var message by remember { mutableStateOf("") }
    var lastReason by remember { mutableStateOf("") }
    var refresh by remember { mutableIntStateOf(0) }
    var onPhoneSet by remember { mutableStateOf(setOf<Int>()) }
    // Any finished download or delete moves this, so the saved rows and the count are
    // asked of the disk again instead of keeping the answer from before.
    val revision = QuranDownloads.revision.intValue

    // Which surahs are already on the phone: asked once per change, off the frame
    // thread, instead of hitting the disk for every visible row on every recompose.
    LaunchedEffect(refresh, reciter, surahs, revision) {
        if (surahs.isEmpty()) { onPhoneSet = emptySet(); return@LaunchedEffect }
        onPhoneSet = withContext(Dispatchers.IO) {
            surahs.filter { runCatching { QuranDownloads.isComplete(context, reciter, it.number, it.ayahCount) }.getOrDefault(false) }
                .map { it.number }.toSet()
        }
    }

    // The size comes from the table bundled with the app, so it is known the moment a
    // surah is picked: no request, no "reading the file" wait, and a real total for the
    // bar and the estimate. The host is asked only for a surah the table does not cover.
    LaunchedEffect(picked, reciter, surahs) {
        if (picked.isEmpty() || surahs.isEmpty()) { sizes = emptyMap(); measured = 0; return@LaunchedEffect }
        sizes = emptyMap()
        measured = 0
        val fresh = mutableMapOf<Int, Long>()
        for (number in picked.sorted()) {
            val globals = withContext(Dispatchers.IO) {
                runCatching { QuranData.surah(context, number).ayahs.map { it.nGlobal } }.getOrDefault(emptyList())
            }
            val bundled = withContext(Dispatchers.IO) { QuranDownloads.sizeFromIndex(context, reciter, globals) }
            fresh[number] = if (bundled > 0L) bundled
            else withContext(Dispatchers.IO) { QuranDownloads.sizeOf(reciter, globals) }
            sizes = fresh.toMap()
            measured += 1
        }
    }

    // The wait, from what has actually happened: once one ayah has landed the rate is
    // his connection's, before that the guess is the measured average of the whole set.
    val elapsedMs = if (startedAt > 0L) (System.currentTimeMillis() - startedAt).coerceAtLeast(0L) else 0L
    val etaSeconds: Int = when {
        busy.isEmpty() -> 0
        ayahDone >= 1 && elapsedMs > 0L ->
            (((elapsedMs.toDouble() / ayahDone) * (ayahTotal - ayahDone)) / 1000.0).toInt().coerceAtLeast(1)
        else -> (ayahTotal.coerceAtLeast(1) * 2).coerceAtLeast(10)
    }

    QuranOfflineContent(
        reciter = reciter,
        surahs = surahs,
        picked = picked,
        sizes = sizes,
        onPhone = onPhoneSet,
        busy = busy,
        ayahDone = ayahDone,
        ayahTotal = ayahTotal,
        bytesNow = bytesNow,
        bytesTotal = bytesTotal,
        etaSeconds = etaSeconds,
        measured = measured,
        message = message,
        onPick = { number -> picked = if (number in picked) picked - number else picked + number },
        onReciter = { entry -> reciter = entry; refresh++ },
        onDelete = { number -> QuranDownloads.delete(context, reciter, number); refresh++ },
        onBack = onBack,
        onStart = {
            scope.launch {
                var ok = true
                for (number in picked.sorted()) {
                    val info = surahs.firstOrNull { it.number == number }
                    busy = info?.nameAr ?: plainDigits(number)
                    ayahDone = 0
                    ayahTotal = info?.ayahCount ?: 0
                    bytesNow = 0L
                    bytesTotal = sizes[number] ?: 0L
                    startedAt = System.currentTimeMillis()
                    val globals = withContext(Dispatchers.IO) {
                        runCatching { QuranData.surah(context, number).ayahs.map { it.nGlobal } }.getOrDefault(emptyList())
                    }
                    var reason = ""
                    ok = QuranDownloads.download(
                        context, reciter, number, globals,
                        onProgress = { done, total, bytes ->
                            ayahDone = done
                            ayahTotal = total
                            bytesNow = bytes
                        },
                        onError = { _, why -> reason = why }
                    ) && ok
                    if (reason.isNotEmpty()) lastReason = reason
                }
                busy = ""
                startedAt = 0L
                message = context.getString(if (ok) R.string.quran_offline_done else R.string.quran_offline_failed) +
                    (if (!ok && lastReason.isNotEmpty()) " (" + lastReason + ")" else "")
                picked = emptySet()
                refresh++
            }
        }
    )
}

/**
 * The offline screen as it is drawn, with every number handed in. Keeping it free of
 * the network and the disk is what lets a render show the exact frame he would see
 * mid-download: the bar against a real total, the megabytes written so far, and the
 * wait in minutes.
 */
@Composable
internal fun QuranOfflineContent(
    reciter: Reciter,
    surahs: List<SurahInfo>,
    picked: Set<Int>,
    sizes: Map<Int, Long>,
    onPhone: Set<Int>,
    busy: String,
    ayahDone: Int,
    ayahTotal: Int,
    bytesNow: Long,
    bytesTotal: Long,
    etaSeconds: Int,
    measured: Int,
    message: String,
    onPick: (Int) -> Unit,
    onReciter: (Reciter) -> Unit,
    onDelete: (Int) -> Unit,
    onBack: () -> Unit,
    onStart: () -> Unit
) {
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
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp).clickable { onReciter(entry) }
                    )
                }
            }
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(surahs, key = { it.number }) { info ->
                val saved = info.number in onPhone
                val on = info.number in picked
                Surface(
                    color = if (on) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                    else MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    tonalElevation = if (on) 0.dp else 1.dp,
                    modifier = Modifier.fillMaxWidth().clickable { onPick(info.number) }
                ) {
                    Row(
                        Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(plainDigits(info.number), fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                        Text(info.nameAr, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                        when {
                            saved -> Text(
                                stringResource(R.string.quran_offline_on_phone),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clickable { onDelete(info.number) }
                            )
                            on && sizes.containsKey(info.number) -> Text(
                                stringResource(R.string.quran_offline_size, megabytes(sizes[info.number] ?: 0L)),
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
                stringResource(R.string.quran_offline_progress, busy, plainDigits(ayahDone)),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.primary
            )
            // The bar follows the bytes on disk against the surah's real size, and falls
            // back to the ayah count if a size was never obtained, so it can never sit
            // at zero while the download runs.
            val fraction = when {
                bytesTotal > 0L -> (bytesNow.toFloat() / bytesTotal).coerceIn(0f, 1f)
                ayahTotal > 0 -> (ayahDone.toFloat() / ayahTotal).coerceIn(0f, 1f)
                else -> 0f
            }
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth().height(6.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
            )
            Text(
                if (bytesTotal > 0L) stringResource(
                    R.string.quran_offline_bytes,
                    megabytes(bytesNow),
                    megabytes(bytesTotal),
                    plainDigits((fraction * 100).toInt())
                ) else stringResource(R.string.quran_offline_bytes_unknown, megabytes(bytesNow)),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (etaSeconds > 0) {
                Text(
                    stringResource(R.string.quran_offline_eta, waitText(etaSeconds)),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        if (message.isNotEmpty()) {
            Text(message, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val total = sizes.values.sum()
        val reading = picked.isNotEmpty() && sizes.size < picked.size
        if (reading) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    stringResource(R.string.quran_reading_file),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                if (measured > 0) {
                    Text(
                        stringResource(R.string.quran_offline_reading_progress, plainDigits(measured), plainDigits(picked.size)),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                // Even the short stage carries a number: a still label is what makes a
                // screen look hung.
                Text(
                    stringResource(R.string.quran_offline_eta, waitText(((picked.size - measured).coerceAtLeast(1)) * 3)),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        } else {
            Text(
                if (picked.isEmpty()) stringResource(R.string.quran_offline_pick)
                else pluralStringResource(
                    R.plurals.quran_offline_total,
                    picked.size,
                    plainDigits(picked.size),
                    stringResource(R.string.quran_offline_size, megabytes(total))
                ),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            // What it will take, from the size he is about to download, before a byte
            // moves: at a modest 250 KB/s so the promise is beaten, not missed.
            if (picked.isNotEmpty() && total > 0L && busy.isEmpty()) {
                Text(
                    stringResource(R.string.quran_offline_eta, waitText((total / 250_000L).toInt().coerceAtLeast(5))),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        // The download no longer waits for a size it may never get: a picked surah can
        // be downloaded at once, and the number fills in when it is known.
        val ready = picked.isNotEmpty() && busy.isEmpty()
        Surface(
            color = if (ready) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(50),
            modifier = Modifier.fillMaxWidth().clickable(enabled = ready) { onStart() }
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

/**
 * Level one of the offline section: the sheikhs he has downloads for, with how many
 * surahs each one has saved. A sheikh with nothing saved is not listed, and tapping a
 * sheikh opens his own list of surahs.
 */
@Composable
internal fun ColumnScope.QuranOfflineTab(saved: Map<Reciter, List<SurahInfo>>, onSheikh: (Reciter) -> Unit) {
    val total = saved.values.sumOf { it.size }
    Text(
        pluralStringResource(R.plurals.quran_offline_on_phone_count, total, plainDigits(total)),
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 2.dp)
    )
    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items(saved.keys.toList(), key = { it.id }) { reciter ->
            val count = saved[reciter].orEmpty().size
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(14.dp),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth().clickable { onSheikh(reciter) }
            ) {
                Row(
                    Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Rounded.Headphones,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        stringResource(reciter.label),
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        pluralStringResource(R.plurals.quran_offline_surah_count, count, plainDigits(count)),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Icon(
                        Icons.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

/**
 * Level two: the surahs saved for one sheikh, and only his. Every row opens his own
 * recitation, so what plays is what he downloaded.
 */
@Composable
internal fun QuranSheikhDownloads(
    reciter: Reciter,
    surahs: List<SurahInfo>,
    onOpen: (Int) -> Unit,
    onBack: () -> Unit
) {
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
                modifier = Modifier.size(28.dp).clip(CircleShape).clickable(onClick = onBack)
            )
            Text(
                stringResource(reciter.label),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
            Text(
                pluralStringResource(R.plurals.quran_offline_surah_count, surahs.size, plainDigits(surahs.size)),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            itemsIndexed(surahs, key = { _, s -> s.number }) { index, info ->
                Surface(
                    color = if (index % 2 == 1) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                    else MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().clickable { onOpen(info.number) }
                ) {
                    Row(
                        Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(plainDigits(info.number), fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Text(info.nameAr, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                        Icon(
                            Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * "about 5 minutes", with the unit in the reader's own language and the number in
 * Latin digits. Seconds under a minute and a half, because "1 minute" for 40 seconds
 * is a worse promise than the truth.
 */
@Composable
fun waitText(seconds: Int): String {
    val safe = seconds.coerceAtLeast(1)
    return if (safe >= 90) {
        val minutes = (safe + 30) / 60
        pluralStringResource(R.plurals.quran_offline_minutes, minutes, plainDigits(minutes))
    } else {
        pluralStringResource(R.plurals.quran_offline_seconds, safe, plainDigits(safe))
    }
}

/** Megabytes as one decimal place, which is what a download list needs. */
fun megabytes(bytes: Long): String = String.format(java.util.Locale.US, "%.1f", bytes / 1_048_576.0)

/**
 * Back closes this screen when there is a back dispatcher to listen to. The render
 * harness has none, and a screen must not refuse to draw because of that.
 */
@Composable
private fun BackIfPossible(onBack: () -> Unit) {
    if (LocalOnBackPressedDispatcherOwner.current != null) BackHandler { onBack() }
}
