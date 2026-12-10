package com.sakina.app

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The language tag the screen is actually drawn in, from the app's own configuration. */
@Composable
fun readerTag(): String {
    val locales = LocalConfiguration.current.locales
    return if (locales.isEmpty) "ar" else locales[0].toLanguageTag()
}

/**
 * A dhikr as the reader meets it.
 *
 * For a reader whose language is Arabic (فصحى or مصري) this is the Arabic text, as it
 * has always been. For any other reader it is the reverse order: how the dhikr is
 * said, then what it means, both in the reader's own language, and the Arabic itself
 * kept verbatim behind a chevron that this dhikr opens on its own.
 *
 * Nothing is invented here. The two layers come from [SourcedText], which reads
 * assets/dhikr/<language>.json; until real sourced text lands for a dhikr, that dhikr
 * shows its Arabic alone and no chevron, so an unsourced transliteration cannot reach
 * a reader and the screen never looks broken or half-translated.
 */
/**
 * The row that hides and shows the Arabic: the whole row is the target, the label
 * says what it opens in the reader's own language, and the chevron only says which
 * way it will go. Both the real screen and the render test draw this one composable,
 * so a render can never show a row the app does not actually draw.
 */
@Composable
internal fun ArabicDisclosureRow(open: Boolean, accent: Color, onToggle: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = 0.07f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onToggle() }
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            stringResource(R.string.dhikr_arabic_text),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = accent,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
fun DhikrBody(
    arabic: String,
    accent: Color,
    big: Boolean = false,
    align: TextAlign = TextAlign.Start,
    arabicFontSize: TextUnit = if (big) 23.sp else 18.sp,
    arabicLineHeight: TextUnit = if (big) 44.sp else 32.sp
) {
    val context = LocalContext.current
    val tag = readerTag()
    val layer = remember(tag, arabic) { SourcedText.dhikrLayer(context, tag, arabic) }
    if (layer == null) {
        Text(
            arabic,
            fontSize = arabicFontSize,
            lineHeight = arabicLineHeight,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = align,
            modifier = Modifier.fillMaxWidth()
        )
        return
    }
    // Open state belongs to this dhikr alone: opening one card never opens the rest.
    var open by rememberSaveable(arabic) { mutableStateOf(false) }
    val view = LocalView.current
    Column(Modifier.fillMaxWidth()) {
        DhikrLayersBlock(layer, accent, big, align)
        Spacer(Modifier.height(if (big) 20.dp else 14.dp))
        ArabicDisclosureRow(open = open, accent = accent) {
            open = !open
            Haptics.tap(view)
        }
        if (open) {
            Spacer(Modifier.height(if (big) 16.dp else 12.dp))
            // The Arabic keeps its own direction whatever the screen is in: read from
            // the right, right-aligned, even inside an English or Russian layout. It is
            // the one place the reader is looking at scripture, and scripture laid out
            // left-to-right in a Latin app reads as a mistake.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Text(
                    arabic,
                    fontSize = arabicFontSize,
                    lineHeight = arabicLineHeight,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Right,
                    style = LocalTextStyle.current.copy(textDirection = TextDirection.Rtl),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun DhikrLayersBlock(
    arabic: String,
    accent: Color,
    big: Boolean = false,
    align: TextAlign = TextAlign.Start
) {
    val context = LocalContext.current
    val tag = readerTag()
    val layer = remember(tag, arabic) { SourcedText.dhikrLayer(context, tag, arabic) }
    DhikrLayersBlock(layer, accent, big, align)
}

/** Draws the two sourced layers, or nothing at all when there are none. */
@Composable
fun DhikrLayersBlock(
    layer: DhikrLayer?,
    accent: Color,
    big: Boolean = false,
    align: TextAlign = TextAlign.Start
) {
    if (layer == null) return
    val body = if (big) 17.sp else 15.sp
    val lead = if (big) 30.sp else 26.sp
    Column(Modifier.fillMaxWidth()) {
        if (layer.pronunciation.isNotBlank()) {
            Spacer(Modifier.height(if (big) 18.dp else 14.dp))
            LayerLabel(stringResource(R.string.dhikr_pronunciation), accent, align)
            Text(
                layer.pronunciation,
                fontSize = body,
                lineHeight = lead,
                fontStyle = FontStyle.Italic,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = align,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (layer.meaning.isNotBlank()) {
            Spacer(Modifier.height(if (big) 18.dp else 14.dp))
            LayerLabel(stringResource(R.string.dhikr_meaning), accent, align)
            Text(
                layer.meaning,
                fontSize = body,
                lineHeight = lead,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = align,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (layer.source.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                layer.source,
                fontSize = 10.sp,
                lineHeight = 15.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                textAlign = align,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun LayerLabel(text: String, accent: Color, align: TextAlign) {
    Text(
        text,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = accent.copy(alpha = 0.85f),
        textAlign = align,
        modifier = Modifier.fillMaxWidth()
    )
}

/**
 * Which language the tafsir is read in. Arabic is one of the choices, not a hidden
 * default, and the reader's own language is the default when it has been sourced.
 * Nothing is stored until the reader picks, so the choice follows the app language.
 */
object TafsirLangStore {
    private const val PREFS = "sakina"
    private const val KEY = "tafsir_lang"

    fun get(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "") ?: ""

    fun set(context: Context, tag: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, tag).apply()
    }

    /** Arabic first, then the reader's language, then every other sourced one. */
    fun ordered(context: Context, reader: String): List<String> {
        val base = reader.substringBefore('-')
        val available = SourcedText.tafsirLanguages(context, listOf("ar", "en", "ru", base).distinct())
        return available.sortedBy { tag ->
            when {
                tag == "ar" -> 0
                tag == base -> 1
                else -> 2
            }
        }
    }

    /** The language a tafsir is drawn in right now, falling back to Arabic. */
    fun resolved(context: Context, reader: String): String {
        val chosen = get(context)
        val available = ordered(context, reader)
        return when {
            chosen.isNotBlank() && available.contains(chosen) -> chosen
            available.contains(reader.substringBefore('-')) -> reader.substringBefore('-')
            else -> "ar"
        }
    }
}

/**
 * Layout proof for the dhikr as a non-Arabic reader gets it: the two sourced layers
 * first, then the Arabic behind its own chevron. Drawn with obvious placeholders so a
 * render can never be mistaken for sourced text; the real strings arrive only through
 * assets/dhikr/<language>.json. The labels and the row are the app's own composables,
 * not copies of them, so what the render shows is what the screen draws.
 */
@androidx.compose.runtime.Composable
internal fun SnapshotDhikrLayers() {
    val placeholder = DhikrLayer(
        pronunciation = "PLACEHOLDER pronunciation line, not sourced",
        meaning = "PLACEHOLDER meaning line, not sourced. Two lines of it, so the block can be seen at the size a real meaning takes on a phone.",
        source = "PLACEHOLDER source line"
    )
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalLayoutDirection provides LayoutDirection.Ltr
    ) {
        MaterialTheme {
            androidx.compose.foundation.layout.Column(
                Modifier
                    .fillMaxWidth()
                    .background(androidx.compose.ui.graphics.Color(0xFFFBF7EE))
                    .padding(20.dp)
            ) {
                DhikrLayersBlock(placeholder, accent = Accent.adhkar)
                Spacer(Modifier.height(14.dp))
                ArabicDisclosureRow(open = false, accent = Accent.adhkar) {}
                Spacer(Modifier.height(24.dp))
                DhikrLayersBlock(placeholder, accent = Accent.adhkar)
                Spacer(Modifier.height(14.dp))
                ArabicDisclosureRow(open = true, accent = Accent.adhkar) {}
                Spacer(Modifier.height(12.dp))
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Text(
                        "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ، سُبْحَانَ اللَّهِ الْعَظِيمِ",
                        fontSize = 18.sp,
                        lineHeight = 32.sp,
                        color = androidx.compose.ui.graphics.Color(0xFF20180A),
                        textAlign = TextAlign.Right,
                        style = LocalTextStyle.current.copy(textDirection = TextDirection.Rtl),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

/**
 * The credit the OpenDua licence requires, on the settings screen beside the other
 * sources: the block exactly as their licence page gives it, the link to the licence,
 * and nothing that suggests they endorse the app. It is shown in every locale in the
 * same words, because a licence condition is not a sentence to be translated.
 */
@Composable
fun SourcesBlock(accent: Color) {
    val context = LocalContext.current
    Block(accent) {
        Text(
            stringResource(R.string.settings_sources),
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            stringResource(R.string.sources_opendua_title),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            stringResource(R.string.sources_opendua_body),
            fontSize = 11.sp,
            lineHeight = 17.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            stringResource(R.string.sources_licence_link),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = accent,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable {
                    runCatching {
                        context.startActivity(
                            android.content.Intent(
                                android.content.Intent.ACTION_VIEW,
                                android.net.Uri.parse("https://opendua.org/licence/data")
                            )
                        )
                    }
                }
                .padding(horizontal = 6.dp, vertical = 4.dp)
        )
    }
}

/**
 * One real dhikr in the layout a non-Arabic reader gets, drawn by the same DhikrBody
 * the app draws, with the layers coming from the shipped assets/dhikr/<language>.json
 * and the labels from the locale resources. Nothing here is typed by hand except the
 * Arabic of the dhikr itself, which is the app's own source text.
 */
@androidx.compose.runtime.Composable
internal fun SnapshotDhikrReal(arabic: String) {
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalLayoutDirection provides LayoutDirection.Ltr
    ) {
        MaterialTheme {
            androidx.compose.foundation.layout.Column(
                Modifier
                    .fillMaxWidth()
                    .background(androidx.compose.ui.graphics.Color(0xFFFBF7EE))
                    .padding(20.dp)
            ) {
                DhikrBody(arabic, Accent.adhkar)
            }
        }
    }
}

/**
 * The commitment screen as a render sees it: the app's own CommitContent composable
 * with the real resource strings, fed a fixed set of numbers so the picture is
 * repeatable. Nothing about the layout or the wording is copied here.
 */
@androidx.compose.runtime.Composable
internal fun SnapshotCommit(scroll: Int = 0) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val host = object : CommitHost {
        override fun streak() = 5
        override fun total() = 41
        override fun best() = 12
        override fun recorded() = setOf("2026-12-08", "2026-12-07")
        override fun markedToday(today: java.time.LocalDate) = setOf(0, 1, 3)
        override fun togglePrayer(today: java.time.LocalDate, index: Int) {}
        override fun hasLog() = true
        override fun weekCount(today: java.time.LocalDate) = 9
        override fun clear(): String? = null
        override fun restore(snapshot: String) {}
        override fun nightStart() = 22 * 60
        override fun nightEnd() = 5 * 60
        override fun writeNight(start: Int, end: Int) {}
        override fun separator() = ctx.getString(com.sakina.app.R.string.list_separator)
        override fun text(id: Int, vararg args: Any) = ctx.getString(id, *args)
    }
    // The app's own wrapper: same brand, same scheme, same forced RTL direction as MainActivity.
    val theme = com.sakina.app.AppTheme.of(0)
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Rtl,
        com.sakina.app.LocalBrand provides com.sakina.app.brandFor(theme, false),
        com.sakina.app.LocalDark provides false
    ) {
        MaterialTheme(colorScheme = com.sakina.app.schemeFor(theme, false)) {
            CommitContent(host, scroll)
        }
    }
}
