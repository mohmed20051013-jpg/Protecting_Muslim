package com.sakina.app

import android.content.Context
import org.json.JSONObject

/** One surah as the app shows it in the list. */
data class SurahInfo(
    val number: Int,
    val nameAr: String,
    val revelation: String,
    val ayahCount: Int,
    val pageStart: Int,
    val pageEnd: Int
) {
    val meccan: Boolean get() = revelation.equals("Meccan", ignoreCase = true)
}

/** One ayah, with its tafsir and the mushaf page it belongs to. */
data class Ayah(
    val n: Int,
    val nGlobal: Int,
    val text: String,
    val tafsir: String,
    val page: Int,
    val juz: Int,
    val sajda: Boolean
)

data class SurahDetail(
    val info: SurahInfo,
    val nameVocalized: String,
    val bismillahText: String?,
    val ayahs: List<Ayah>
)

/**
 * The Quran that ships inside the app: text from Tanzil, tafsir al-Muyassar,
 * page and juz numbers taken from the source. One surah is loaded at a time,
 * because the whole book is about 4 MB of JSON and no screen needs all of it.
 * Nothing here changes a single letter of the text or the tafsir.
 */
object QuranData {
    private var index: List<SurahInfo>? = null
    private val loaded = HashMap<Int, SurahDetail>()

    fun index(context: Context): List<SurahInfo> {
        index?.let { return it }
        val root = JSONObject(read(context, "quran/index.json"))
        val array = root.getJSONArray("surahs")
        val out = ArrayList<SurahInfo>(array.length())
        for (i in 0 until array.length()) {
            val o = array.getJSONObject(i)
            out += SurahInfo(
                number = o.getInt("number"),
                nameAr = o.getString("name_ar"),
                revelation = o.optString("revelation"),
                ayahCount = o.getInt("ayah_count"),
                pageStart = o.optInt("page_start"),
                pageEnd = o.optInt("page_end")
            )
        }
        index = out
        return out
    }

    fun surah(context: Context, number: Int): SurahDetail {
        loaded[number]?.let { return it }
        val o = JSONObject(read(context, "quran/surah/%03d.json".format(number)))
        val info = index(context).first { it.number == number }
        val array = o.getJSONArray("ayahs")
        val ayahs = ArrayList<Ayah>(array.length())
        for (i in 0 until array.length()) {
            val a = array.getJSONObject(i)
            ayahs += Ayah(
                n = a.getInt("n"),
                nGlobal = a.optInt("n_global"),
                text = a.getString("text"),
                tafsir = a.optString("tafsir"),
                page = a.optInt("page"),
                juz = a.optInt("juz"),
                sajda = a.optBoolean("sajda", false)
            )
        }
        val detail = SurahDetail(
            info = info,
            nameVocalized = o.optString("name_ar_vocalized").ifBlank { info.nameAr },
            bismillahText = o.optString("bismillah_text").takeIf { it.isNotBlank() },
            ayahs = ayahs
        )
        loaded[number] = detail
        return detail
    }

    private fun read(context: Context, path: String): String =
        context.assets.open(path).bufferedReader().use { it.readText() }
}

/**
 * Ordinary digits: he reads every number in the app as a number, so times,
 * counters, degrees and page numbers are written 7, not in Arabic-Indic digits.
 * only inside the scripture and dhikr text itself, which is quoted, not formatted.
 */
fun plainDigits(value: Int): String = value.toString()

/** Whatever digits he types, Arabic-Indic or not, compared as ordinary digits. */
fun normalizeDigits(text: String): String = text.map { c ->
    when (c) {
        in '\u0660'..'\u0669' -> '0' + (c - '\u0660')
        in '\u06F0'..'\u06F9' -> '0' + (c - '\u06F0')
        else -> c
    }
}.joinToString("")
