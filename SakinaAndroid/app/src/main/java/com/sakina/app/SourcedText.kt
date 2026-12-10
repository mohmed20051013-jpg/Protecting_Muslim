package com.sakina.app

import android.content.Context
import org.json.JSONObject
import java.security.MessageDigest

/**
 * The extra layers a dhikr carries for a reader whose language is not Arabic.
 *
 * The Arabic text itself is never touched: it stays exactly as the source gave it.
 * Under it come two layers written in the reader's own script: how the dhikr is
 * pronounced, and what it means. Both are sourced text, so neither is ever written
 * by the app, and both live in one place:
 *
 *   assets/dhikr/<language>.json
 *
 * shaped as
 *
 *   { "<id>": { "pronunciation": "...", "meaning": "...", "source": "..." } }
 *
 * where <id> is [DhikrText.id] of the Arabic text, and <language> is a language tag
 * such as "en" or "ru". The files ship empty on purpose: a dhikr with no entry shows
 * only its Arabic text, so an unsourced transliteration cannot reach a reader.
 *
 * Arabic readers (فصحى and مصري) never see these layers.
 */
data class DhikrLayer(
    val pronunciation: String,
    val meaning: String,
    val source: String
)

/**
 * A tafsir for one surah in one language. Same rule as the dhikr layers: the text is
 * sourced, never written here, and lives in assets/tafsir/<language>/<surah>.json.
 * Arabic is the default and the fallback.
 */
data class TafsirText(val ayah: Int, val text: String)

object SourcedText {
    /** True for a reader whose language is not Arabic: only they see the extra layers. */
    fun showsLayers(tag: String): Boolean = !tag.startsWith("ar")

    private val cache = HashMap<String, Map<String, DhikrLayer>>()

    private fun readAsset(context: Context, path: String): String? = runCatching {
        context.assets.open(path).bufferedReader().use { it.readText() }
    }.getOrNull()

    /** The layers for one dhikr, or null when nothing has been sourced for it yet. */
    fun dhikrLayer(context: Context, tag: String, arabic: String): DhikrLayer? {
        if (!showsLayers(tag)) return null
        val lang = tag.substringBefore('-')
        val table = cache.getOrPut(lang) {
            val raw = readAsset(context, "dhikr/$lang.json") ?: return@getOrPut emptyMap()
            runCatching {
                val root = JSONObject(raw)
                root.keys().asSequence().associateWith { key ->
                    val entry = root.getJSONObject(key)
                    DhikrLayer(
                        pronunciation = entry.optString("pronunciation"),
                        meaning = entry.optString("meaning"),
                        source = entry.optString("source")
                    )
                }
            }.getOrDefault(emptyMap())
        }
        val layer = table[DhikrText.id(arabic)] ?: return null
        return if (layer.pronunciation.isBlank() && layer.meaning.isBlank()) null else layer
    }

    /** True when any tafsir exists for this language, so the choice is worth showing. */
    fun hasTafsir(context: Context, tag: String): Boolean = runCatching {
        context.assets.list("tafsir/${tag.substringBefore('-')}")?.isNotEmpty() == true
    }.getOrDefault(false)

    /** The languages a tafsir actually exists for, Arabic included when it is sourced. */
    fun tafsirLanguages(context: Context, candidates: List<String>): List<String> =
        candidates.filter { it == "ar" || hasTafsir(context, it) }

    /** The tafsir of one ayah, or null when that language has not been sourced. */
    fun tafsir(context: Context, tag0: String, surah: Int, ayah: Int): TafsirText? {
        val tag = tag0.substringBefore('-')
        val raw = readAsset(context, "tafsir/$tag/$surah.json") ?: return null
        return runCatching {
            val entry = JSONObject(raw).optJSONObject(ayah.toString()) ?: return null
            TafsirText(ayah, entry.optString("text"))
        }.getOrNull()
    }
}

/**
 * A dhikr's identity, so the sourced layers can be keyed to it without touching the
 * sourced Arabic. Diacritics, tatweel and spacing are ignored, so the same dhikr
 * keeps its id even if the copy is reformatted.
 */
object DhikrText {
    fun id(arabic: String): String {
        val bytes = normalize(arabic).toByteArray(Charsets.UTF_8)
        val digest = MessageDigest.getInstance("SHA-1").digest(bytes)
        return digest.take(6).joinToString("") { "%02x".format(it.toInt() and 0xFF) }
    }

    fun normalize(arabic: String): String = buildString {
        for (ch in arabic) {
            when {
                ch in '\u0610'..'\u061A' -> {}
                ch in '\u064B'..'\u065F' -> {}
                ch == '\u0670' || ch in '\u06D6'..'\u06ED' -> {}
                ch == '\u0640' -> {}
                ch.isWhitespace() -> {}
                else -> append(ch)
            }
        }
    }
}
