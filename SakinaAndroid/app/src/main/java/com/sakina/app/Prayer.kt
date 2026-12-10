package com.sakina.app

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

/**
 * The six moments the app names, in the order the day runs.
 *
 * The name is a resource id, never a literal, so a prayer reads in whatever
 * language the phone is set to. Nothing here is stored: PrayerLog keeps an
 * index into [five], which is why that order is data and must not change.
 */
enum class Prayer(@StringRes val label: Int) {
    FAJR(R.string.prayer_fajr),
    SUNRISE(R.string.prayer_sunrise),
    DHUHR(R.string.prayer_dhuhr),
    ASR(R.string.prayer_asr),
    MAGHRIB(R.string.prayer_maghrib),
    ISHA(R.string.prayer_isha);

    companion object {
        /** The five that are prayed; sunrise is a time on the clock, not a prayer. */
        val five: List<Prayer> = listOf(FAJR, DHUHR, ASR, MAGHRIB, ISHA)
    }
}

/**
 * The prayer as a line of text names it: "صلاة الفجر", "The Fajr prayer".
 * Sunrise keeps its bare name because it is not one of the five.
 */
fun Prayer.named(context: Context): String =
    if (this == Prayer.SUNRISE) context.getString(label)
    else context.getString(R.string.prayer_named, context.getString(label))

@Composable
internal fun prayerNamed(prayer: Prayer): String =
    if (prayer == Prayer.SUNRISE) stringResource(prayer.label)
    else stringResource(R.string.prayer_named, stringResource(prayer.label))
