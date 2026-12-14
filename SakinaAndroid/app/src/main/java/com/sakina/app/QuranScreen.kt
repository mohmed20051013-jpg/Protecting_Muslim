package com.sakina.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The Quran as a mushaf rather than a feed: the surah list opens a reader for
 * one surah, every ayah carries its number, and the page opens as text alone.
 * The tafsir is never forced on the reader: a single button under the page opens
 * it for the ayah he has selected, and it closes again and gives the page back.
 * The text and the tafsir are shown exactly as they came from Tanzil and from the
 * Muyassar tafsir, with the credit lines the sources require next to them.
 */
@Composable
fun QuranScreen(initialSurah: Int? = null) {
    var open by remember { mutableStateOf(initialSurah) }
    var listen by remember { mutableStateOf(false) }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        val number = open
        when {
            listen -> QuranListenScreen(onBack = { listen = false })
            number == null -> SurahList(onOpen = { open = it }, onListen = { listen = true })
            else -> SurahReader(number = number, onBack = { open = null })
        }
    }
}

@Composable
private fun SurahList(onOpen: (Int) -> Unit, onListen: () -> Unit) {
    val context = LocalContext.current
    val surahs by produceState(initialValue = emptyList<SurahInfo>()) {
        value = withContext(Dispatchers.IO) { QuranData.index(context) }
    }
    // Scrolling a hundred and fourteen names to find one is work; a name or a
    // number is enough to narrow it.
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(surahs, query) {
        val q = query.trim()
        if (q.isEmpty()) surahs
        else surahs.filter { surah ->
            surah.nameAr.contains(q) ||
                surah.number.toString() == q ||
                plainDigits(surah.number) == normalizeDigits(q)
        }
    }
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenTitle(stringResource(R.string.quran_title), stringResource(R.string.quran_subtitle))
        PressableCard(
            accent = Accent.adhkar,
            onClick = onListen,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            padding = 14.dp
        ) {
            Text(
                stringResource(R.string.quran_listen),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                stringResource(R.string.quran_listen_note),
                fontSize = 11.sp,
                color = Accent.adhkar
            )
        }
        val lastNumber = remember(surahs) {
            context.getSharedPreferences("sakina", android.content.Context.MODE_PRIVATE)
                .getInt("quran_last_surah", 0)
        }
        val lastSurah = surahs.firstOrNull { it.number == lastNumber }
        if (lastSurah != null) {
            PressableCard(
                accent = Accent.adhkar,
                onClick = { onOpen(lastSurah.number) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                padding = 14.dp
            ) {
                Text(
                    stringResource(R.string.quran_resume),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    stringResource(R.string.quran_last_surah, lastSurah.nameAr),
                    fontSize = 11.sp,
                    color = Accent.adhkar
                )
            }
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it.take(30) },
            label = { Text(stringResource(R.string.quran_search_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        if (shown.isEmpty()) {
            Text(
                stringResource(R.string.quran_no_match),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        LazyColumn(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(shown, key = { it.number }) { surah ->
                SurahRow(surah) { onOpen(surah.number) }
            }
        }
    }
}

@Composable
private fun SurahRow(surah: SurahInfo, onClick: () -> Unit) {
    val accent = Accent.adhkar
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.20f)),
            contentAlignment = Alignment.Center
        ) {
            Text(plainDigits(surah.number), color = accent, fontSize = 13.sp)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(surah.nameAr, color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp)
            Text(
                (if (surah.meccan) stringResource(R.string.quran_meccan) else stringResource(R.string.quran_medinan)) +
                    " · " +
                    pluralStringResource(
                        R.plurals.quran_ayah_count, surah.ayahCount, plainDigits(surah.ayahCount)
                    ) + " · " +
                    stringResource(R.string.quran_page, plainDigits(surah.pageStart)),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
internal fun SurahReader(
    number: Int,
    onBack: () -> Unit,
    chosenAyah: Int = 1,
    tafsirOpenAtStart: Boolean = false,
    preloaded: SurahDetail? = null,
    preloadedTafsir: String? = null
) {
    val context = LocalContext.current
    // A surah that will not open says so and offers the tap again. Before this it
    // threw inside the coroutine and took the whole app down on a core screen.
    var attempt by remember(number) { mutableIntStateOf(0) }
    var openFailed by remember(number) { mutableStateOf(false) }
    val detail by produceState<SurahDetail?>(initialValue = preloaded, number, attempt) {
        if (preloaded != null) { value = preloaded; return@produceState }
        value = withContext(Dispatchers.IO) {
            runCatching { QuranData.surah(context, number) }
                .onFailure {
                    android.util.Log.e("SakinaQuran", "surah $number refused", it)
                    openFailed = true
                }
                .getOrNull()
        }
    }
    val accent = Accent.adhkar
    // Remembered so the list can offer to carry on where he stopped.
    LaunchedEffect(number) {
        context.getSharedPreferences("sakina", android.content.Context.MODE_PRIVATE)
            .edit().putInt("quran_last_surah", number).apply()
    }
    var selected by remember(number) { mutableStateOf(chosenAyah) }
    var tafsirOpen by remember(number) { mutableStateOf(tafsirOpenAtStart) }
    // The tafsir is read when he asks for it, not carried with the surah.
    var tafsirText by remember(number, selected) { mutableStateOf<String?>(preloadedTafsir) }
    LaunchedEffect(tafsirOpen, selected, number) {
        if (!tafsirOpen) return@LaunchedEffect
        if (preloadedTafsir != null) { tafsirText = preloadedTafsir; return@LaunchedEffect }
        tafsirText = null
        tafsirText = withContext(Dispatchers.IO) { QuranData.tafsir(context, number, selected) }
    }
    // Back closes the tafsir first, then the surah, then the list: it never
    // closes the app from inside a page he is reading.
    BackHandler(enabled = tafsirOpen) { tafsirOpen = false }
    BackHandler(enabled = !tafsirOpen) { onBack() }
    val loaded = detail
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
                tint = accent,
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onBack)
            )
            Column(Modifier.weight(1f)) {
                Text(
                    loaded?.info?.nameAr ?: "…",
                    fontSize = 24.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                if (loaded != null && loaded.ayahs.isNotEmpty()) {
                    Text(
                        (if (loaded.info.meccan) stringResource(R.string.quran_meccan) else stringResource(R.string.quran_medinan)) +
                            " · " +
                            pluralStringResource(
                                R.plurals.quran_ayah_count,
                                loaded.info.ayahCount,
                                plainDigits(loaded.info.ayahCount)
                            ) + " · " +
                            stringResource(R.string.quran_juz, plainDigits(loaded.ayahs.first().juz)),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        if (loaded == null) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (openFailed) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            stringResource(R.string.quran_load_failed),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            stringResource(R.string.quran_retry),
                            color = accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { openFailed = false; attempt += 1 }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                } else {
                    Text(stringResource(R.string.quran_loading), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                }
            }
        } else if (loaded.ayahs.isEmpty()) {
            // A file that parses but carries no ayahs is shown as that, not as a crash.
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(R.string.quran_empty),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp
                )
            }
        } else {
            val chosen = loaded.ayahs.firstOrNull { it.n == selected } ?: loaded.ayahs.first()
            // The page is the text. Nothing competes with it until he asks.
            Column(
                Modifier
                    .weight(if (tafsirOpen) 0.55f else 1f)
                    .verticalScroll(rememberScrollState())
            ) {
                GlassCard(Modifier.fillMaxWidth(), accent = accent, shape = RoundedCornerShape(26.dp)) {
                    loaded.bismillahText?.let { text ->
                        Text(
                            text,
                            fontFamily = quranFont,
                            fontSize = 22.sp,
                            lineHeight = 44.sp,
                            color = accent,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        GlowDivider(accent)
                        Spacer(Modifier.height(8.dp))
                    }
                    var page = 0
                    loaded.ayahs.forEach { ayah ->
                        if (page != 0 && ayah.page != page) {
                            Text(
                                stringResource(R.string.quran_page, plainDigits(ayah.page)),
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                        page = ayah.page
                        AyahLine(
                            ayah = ayah,
                            accent = accent,
                            isSelected = ayah.n == chosen.n,
                            onClick = { selected = ayah.n }
                        )
                    }
                }
            }
            if (tafsirOpen) {
                TafsirPanel(
                    ayahNumber = chosen.n,
                    tafsir = tafsirText,
                    onClose = { tafsirOpen = false },
                    modifier = Modifier
                        .weight(0.45f)
                        .fillMaxWidth()
                )
            } else {
                // One control, always in the same place under his thumb, and it
                // names the ayah it will open.
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Accent.dua.copy(alpha = 0.16f))
                        .clickable { tafsirOpen = true }
                        .padding(vertical = 13.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(R.string.quran_tafsir_title, plainDigits(chosen.n)),
                        color = Accent.dua,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Text(
                quranCredit,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                textAlign = TextAlign.Center
            )
        }
    }
}

/** One ayah: its number in a marker at the head of the line, then the text. */
@Composable
private fun AyahLine(ayah: Ayah, accent: Color, isSelected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isSelected) accent.copy(alpha = 0.10f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = if (isSelected) 0.85f else 0.30f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                plainDigits(ayah.n),
                fontSize = 11.sp,
                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else accent
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                ayah.text,
                fontFamily = quranFont,
                fontSize = 24.sp,
                lineHeight = 48.sp,
                textAlign = TextAlign.Justify,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (ayah.sajda) {
                Text(stringResource(R.string.quran_sajda), fontSize = 10.sp, color = accent)
            }
        }
    }
}

@Composable
private fun TafsirPanel(
    ayahNumber: Int,
    tafsir: String?,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier, accent = Accent.dua, shape = RoundedCornerShape(24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.quran_tafsir_source, plainDigits(ayahNumber)),
                fontSize = 12.sp,
                color = Accent.dua,
                modifier = Modifier.weight(1f)
            )
            Text(
                stringResource(R.string.quran_close),
                fontSize = 12.sp,
                color = Accent.dua,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onClose)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                tafsir ?: stringResource(R.string.quran_tafsir_loading),
                fontSize = 15.sp,
                lineHeight = 29.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(8.dp))
            // The source line travels with the tafsir, wherever it is shown.
            Text(
                tafsirCredit,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private val quranFont = FontFamily(Font(R.font.amiri_quran))

// The two credit lines the sources require, kept exactly as they were given.
private const val quranCredit = "النص القرآني: مشروع تنزيل — tanzil.net"
private const val tafsirCredit = "التفسير الميسر — مجمع الملك فهد لطباعة المصحف الشريف، عن alquran.cloud"

/**
 * The reader with one ayah chosen and its tafsir open, drawn by the same composable
 * the app shows, so a promo frame carries the real text, the real tafsir and the real
 * highlight.
 */
@Composable
internal fun SnapshotQuranReader(
    surah: Int,
    ayah: Int,
    tafsir: Boolean,
    dark: Boolean = false
) {
    val colors = schemeFor(AppTheme.SAKINA, dark)
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalBrand provides brandFor(AppTheme.SAKINA, dark),
        LocalDark provides dark
    ) {
        MaterialTheme(colorScheme = colors) {
            // Loaded here rather than in an effect: a render has no second frame in
            // which a coroutine could land, so the text is read before it is drawn.
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val loaded = remember(surah) { kotlinx.coroutines.runBlocking { QuranData.surah(ctx, surah) } }
            val tafsirNow = remember(surah, ayah) {
                if (!tafsir) null
                else kotlinx.coroutines.runBlocking { QuranData.tafsir(ctx, surah, ayah) }
            }
            SurahReader(
                number = surah, onBack = {}, chosenAyah = ayah,
                tafsirOpenAtStart = tafsir, preloaded = loaded, preloadedTafsir = tafsirNow
            )
        }
    }
}
