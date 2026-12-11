package com.sakina.app

import android.content.Context
import android.content.res.Configuration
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

/**
 * The languages the app offers: فصحى (the base every new string is written in),
 * مصري (the wording the app already used, kept as its own locale), English and
 * Russian. The other eight are parked until their strings are written, because a
 * language row that does not change the screen is a lie. فصحى is the default until
 * the reader picks one, and the picker is the only place that asks.
 *
 * The label of each language is written in that language, which is why these names
 * are literals here and not in the resource files: a German reader looking for his
 * own language should not have to read it in Arabic.
 */
enum class Lang(val tag: String, val label: String, val rtl: Boolean) {
    AR("ar", "العربية الفصحى", true),
    EG("ar-EG", "مصري", true),
    EN("en", "English", false),
    RU("ru", "Русский", false);

    val locale: Locale get() = Locale.forLanguageTag(tag)

    companion object {
        /**
         * The languages this build offers: every one whose strings are complete in the
         * tree, which the parity gate checks before each build. All four are offered,
         * because a language that ships but cannot be chosen is a language nobody has.
         */
        val offered: List<Lang> = listOf(AR, EG, EN, RU)
    }
}

object LangStore {
    private const val PREFS = "sakina"
    private const val KEY = "lang"

    /** The language the reader chose, or null before he has chosen one. */
    fun chosen(context: Context): Lang? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null)
            ?.let { tag -> Lang.entries.firstOrNull { it.tag == tag } }

    fun set(context: Context, lang: Lang) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, lang.tag).apply()
    }

    fun current(context: Context): Lang = chosen(context) ?: Lang.AR
}

/**
 * A context that reads its strings in the chosen language. Applied to every activity
 * before it inflates anything, so the whole screen, its direction and the system
 * dialogs it opens all come up in one language.
 */
fun Context.inLang(): Context {
    val lang = LangStore.current(this)
    val config = Configuration(resources.configuration)
    Locale.setDefault(lang.locale)
    config.setLocale(lang.locale)
    config.setLayoutDirection(lang.locale)
    return createConfigurationContext(config)
}

/**
 * First launch asks once. Arabic is offered first because it is the default, and the
 * choice is remembered; it can be changed later from the settings screen.
 */
@Composable
internal fun LanguageScreen(selected: Lang = Lang.AR, onPick: (Lang) -> Unit) {
    // Tapping a row marks it; nothing changes until he confirms, so a stray tap on
    // the way to the button cannot rebuild the app in a language he did not choose.
    var picked by remember { mutableStateOf(selected) }
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Forest, Ink)))
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(R.drawable.sakina_badge),
                contentDescription = null,
                modifier = Modifier.size(84.dp).shadow(10.dp, RoundedCornerShape(19.dp))
            )
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(R.string.lang_title),
                color = CreamSoft,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                stringResource(R.string.lang_subtitle),
                color = GoldBright,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
            Spacer(Modifier.height(10.dp))
            Lang.offered.forEach { lang ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.06f))
                        .clickable { picked = lang }
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        lang.label,
                        color = CreamSoft,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    if (lang == picked) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = GoldBright,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            androidx.compose.material3.Surface(
                color = GoldBright,
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth().clickable { onPick(picked) }
            ) {
                Text(
                    stringResource(R.string.lang_confirm),
                    color = Ink,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp)
                )
            }
        }
    }
}

/** Renders the language screen for the snapshot tests. */
@Composable
internal fun SnapshotLanguage() {
    // Arabic is the default, so the snapshot is taken in the direction Arabic lays out in.
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Rtl
    ) {
        MaterialTheme { LanguageScreen {} }
    }
}
