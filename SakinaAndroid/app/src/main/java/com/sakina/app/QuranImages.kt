package com.sakina.app

import android.content.Context

/**
 * The twenty pictures the listening screen cycles while the recitation runs.
 *
 * All twenty are nature, with no person, no animal, no bird and no fish in any of
 * them, chosen and checked one by one, and each one carries its source, author and
 * licence in `quran-nature-licences.md` in the repository. They ship inside the app
 * so the screen works with no connection.
 */
object QuranImages {
    val all: List<Int> = listOf(
        R.drawable.nature_01, R.drawable.nature_02, R.drawable.nature_03, R.drawable.nature_04,
        R.drawable.nature_05, R.drawable.nature_06, R.drawable.nature_07, R.drawable.nature_08,
        R.drawable.nature_09, R.drawable.nature_10, R.drawable.nature_11, R.drawable.nature_12,
        R.drawable.nature_13, R.drawable.nature_14, R.drawable.nature_15, R.drawable.nature_16,
        R.drawable.nature_17, R.drawable.nature_18, R.drawable.nature_19, R.drawable.nature_20
    )

    /** How long each picture stays on screen, in seconds. Two is the default he asked for. */
    const val DEFAULT_SECONDS = 2
    val CHOICES = listOf(2, 5, 10, 30)

    fun seconds(context: Context): Int {
        val saved = context.getSharedPreferences("sakina", Context.MODE_PRIVATE)
            .getInt("photo_seconds", DEFAULT_SECONDS)
        return if (saved in CHOICES) saved else DEFAULT_SECONDS
    }

    fun setSeconds(context: Context, value: Int) {
        context.getSharedPreferences("sakina", Context.MODE_PRIVATE)
            .edit().putInt("photo_seconds", if (value in CHOICES) value else DEFAULT_SECONDS).apply()
    }

    /** Whether he wants the pictures at all. */
    fun shown(context: Context): Boolean =
        context.getSharedPreferences("sakina", Context.MODE_PRIVATE).getBoolean("photo_shown", true)

    fun setShown(context: Context, value: Boolean) {
        context.getSharedPreferences("sakina", Context.MODE_PRIVATE)
            .edit().putBoolean("photo_shown", value).apply()
    }
}
