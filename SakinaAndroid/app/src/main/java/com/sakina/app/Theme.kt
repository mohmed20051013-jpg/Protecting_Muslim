package com.sakina.app

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color

/**
 * Four looks, each with a light and a dark side. The names are the app's own:
 * سكينة is the forest-and-gold identity, نيل is deep blue, حبر is charcoal,
 * رمل is warm sand.
 */
enum class AppTheme(@StringRes val label: Int) {
    SAKINA(R.string.theme_sakina),
    NILE(R.string.theme_nile),
    INK(R.string.theme_ink),
    SAND(R.string.theme_sand);

    companion object {
        fun of(index: Int): AppTheme = values().getOrElse(index) { SAKINA }
    }
}

/** The colours the hand-written parts of the UI use. */
data class Brand(
    val deep: Color,
    val deeper: Color,
    val accent: Color,
    val accentBright: Color,
    val soft: Color,
    val muted: Color,
    val leaf: Color,
    val amber: Color,
    val paper: Color,
    val panel: Color
)

/**
 * Day or night. تلقائي follows the phone; فاتح and غامق are his own choice and
 * override the phone from then on. تلقائي hands control back.
 */
enum class ThemeMode(@StringRes val label: Int) {
    AUTO(R.string.theme_auto),
    LIGHT(R.string.theme_light),
    DARK(R.string.theme_dark);

    companion object {
        fun of(index: Int): ThemeMode = values().getOrElse(index) { AUTO }
    }
}

/** Chosen theme, shared by the whole app so the settings screen can change it. */
internal val themeIndex = mutableIntStateOf(0)

/** Day or night, as chosen in the settings. تلقائي is the default. */
internal val themeMode = mutableStateOf(ThemeMode.AUTO)

object ThemeStore {
    private const val PREFS = "sakina"
    private const val KEY = "theme"
    private const val MODE = "theme_mode"

    fun readMode(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(MODE, ThemeMode.AUTO.ordinal)

    fun writeMode(context: Context, index: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(MODE, index).apply()
    }

    fun read(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY, 0)

    fun write(context: Context, index: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(KEY, index).apply()
    }
}

fun brandFor(theme: AppTheme, dark: Boolean): Brand = when (theme) {
    AppTheme.SAKINA -> if (dark) Brand(
        // A modern night: indigo depth, teal light, violet second light.
        deep = Color(0xFF1B2158), deeper = Color(0xFF090C1E), accent = Color(0xFF35C4B5),
        accentBright = Color(0xFF5AE3D3), soft = Color(0xFFEEF2FF), muted = Color(0xFFA6B4DC),
        leaf = Color(0xFF8A6BF0), amber = Color(0xFFFFB65C), paper = Color(0xFF090C1E),
        panel = Color(0xFF232B62)
    ) else Brand(
        deep = Color(0xFF174638), deeper = Color(0xFF0F2A22), accent = Color(0xFF8A6A24),
        accentBright = Color(0xFF9A7628), soft = Color(0xFFF1ECDF), muted = Color(0xFFAFC7BA),
        leaf = Color(0xFF47765B), amber = Color(0xFF9A6A20), paper = Color(0xFFF4F0E4),
        panel = Color(0xFFEDE7D8)
    )

    AppTheme.NILE -> if (dark) Brand(
        deep = Color(0xFF123A55), deeper = Color(0xFF0A2233), accent = Color(0xFF7E6526),
        accentBright = Color(0xFF8C6F2A), soft = Color(0xFFEAF1F5), muted = Color(0xFFB9C9D4),
        leaf = Color(0xFF6FA6C4), amber = Color(0xFFD8A24A), paper = Color(0xFF0A2233),
        panel = Color(0xFF1B3F58)
    ) else Brand(
        deep = Color(0xFF123A55), deeper = Color(0xFF0A2233), accent = Color(0xFFC2A878),
        accentBright = Color(0xFFD6BE8E), soft = Color(0xFFEEF3F6), muted = Color(0xFFA8BECD),
        leaf = Color(0xFF3E7FA0), amber = Color(0xFF9A6A20), paper = Color(0xFFF1F5F7),
        panel = Color(0xFFE2EAEF)
    )

    AppTheme.INK -> if (dark) Brand(
        deep = Color(0xFF2A2A28), deeper = Color(0xFF141412), accent = Color(0xFF7A6428),
        accentBright = Color(0xFF8A702E), soft = Color(0xFFF3EFE7), muted = Color(0xFFCFC9BC),
        leaf = Color(0xFF93A07C), amber = Color(0xFFD8A24A), paper = Color(0xFF141412),
        panel = Color(0xFF3A3A36)
    ) else Brand(
        deep = Color(0xFF2A2A28), deeper = Color(0xFF141412), accent = Color(0xFFC0A062),
        accentBright = Color(0xFFD3B67C), soft = Color(0xFFF3EFE7), muted = Color(0xFFC3BDB0),
        leaf = Color(0xFF6F7A5E), amber = Color(0xFF9A6A20), paper = Color(0xFFF6F3EC),
        panel = Color(0xFFE8E2D6)
    )

    AppTheme.SAND -> if (dark) Brand(
        deep = Color(0xFF6B4A2E), deeper = Color(0xFF4A3120), accent = Color(0xFF7A5622),
        accentBright = Color(0xFF8A6228), soft = Color(0xFFFBF3E6), muted = Color(0xFFDCCBB2),
        leaf = Color(0xFFB6A57C), amber = Color(0xFFD8A24A), paper = Color(0xFF4A3120),
        panel = Color(0xFF7A5636)
    ) else Brand(
        deep = Color(0xFF6B4A2E), deeper = Color(0xFF4A3120), accent = Color(0xFFB4844A),
        accentBright = Color(0xFFC99A61), soft = Color(0xFFFBF3E6), muted = Color(0xFFD8C7AE),
        leaf = Color(0xFF7A6A45), amber = Color(0xFF9A6A20), paper = Color(0xFFF8F2E7),
        panel = Color(0xFFEFE4D2)
    )
}

fun schemeFor(theme: AppTheme, dark: Boolean): ColorScheme {
    val brand = brandFor(theme, dark)
    return if (dark) darkColorScheme(
        primary = brand.accentBright,
        onPrimary = brand.deeper,
        secondary = brand.leaf,
        onSecondary = brand.soft,
        tertiary = Color(0xFFE86FA0),
        background = brand.deeper,
        onBackground = brand.soft,
        // Translucent so the page gradient shows through: glass cards, not slabs.
        surface = brand.deep.copy(alpha = 0.78f),
        onSurface = brand.soft,
        surfaceVariant = brand.panel.copy(alpha = 0.55f),
        onSurfaceVariant = brand.muted
    ) else lightColorScheme(
        primary = brand.deep,
        onPrimary = Color.White,
        secondary = brand.accent,
        onSecondary = Color.White,
        tertiary = brand.leaf,
        background = brand.paper,
        onBackground = Color(0xFF1B1B1B),
        surface = Color(0xFFFFFCF4),
        onSurface = Color(0xFF1B1B1B),
        surfaceVariant = brand.panel,
        onSurfaceVariant = Color(0xFF4A4A4A)
    )
}

internal val LocalBrand = staticCompositionLocalOf { brandFor(AppTheme.SAKINA, false) }

internal val Forest: Color
    @Composable @ReadOnlyComposable get() = LocalBrand.current.deep

internal val Ink: Color
    @Composable @ReadOnlyComposable get() = LocalBrand.current.deeper

internal val Leaf: Color
    @Composable @ReadOnlyComposable get() = LocalBrand.current.leaf

internal val Cream: Color
    @Composable @ReadOnlyComposable get() = LocalBrand.current.paper

internal val Gold: Color
    @Composable @ReadOnlyComposable get() = LocalBrand.current.accent

internal val GoldBright: Color
    @Composable @ReadOnlyComposable get() = LocalBrand.current.accentBright

internal val CreamSoft: Color
    @Composable @ReadOnlyComposable get() = LocalBrand.current.soft

internal val Mist: Color
    @Composable @ReadOnlyComposable get() = LocalBrand.current.muted

internal val WarmAmber: Color
    @Composable @ReadOnlyComposable get() = LocalBrand.current.amber
