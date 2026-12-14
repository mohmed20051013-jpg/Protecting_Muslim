package com.sakina.app

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Every screen moves on the same clock. */
object Motion {
    const val TAP = 120
    const val FAST = 180
    const val MEDIUM = 280
    const val SLOW = 420
}

/** A short physical answer to a touch, so the app feels handled, not clicked. */
object Haptics {
    fun tap(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    fun select(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
    }

    fun done(view: View) {
        val kind = if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS
        view.performHapticFeedback(kind)
    }
}

/** True while the app is drawing its dark side. Provided once, at the top. */
internal val LocalDark = staticCompositionLocalOf { true }

/**
 * How hard an accent is allowed to tint a surface. The night needs a strong wash
 * for the glass to read; on cream the same numbers turn the cards muddy, so the
 * day uses much less of the same colour.
 */
internal object Tint {
    val card: Float @Composable @ReadOnlyComposable get() = if (LocalDark.current) 0.34f else 0.15f
    val cardEnd: Float @Composable @ReadOnlyComposable get() = if (LocalDark.current) 0.12f else 0.05f
    val cardFloor: Float @Composable @ReadOnlyComposable get() = if (LocalDark.current) 0.85f else 0.55f
    val pressTop: Float @Composable @ReadOnlyComposable get() = if (LocalDark.current) 0.52f else 0.24f
    val pressMid: Float @Composable @ReadOnlyComposable get() = if (LocalDark.current) 0.22f else 0.10f
    val pressEnd: Float @Composable @ReadOnlyComposable get() = if (LocalDark.current) 0.06f else 0.02f
    val chip: Float @Composable @ReadOnlyComposable get() = if (LocalDark.current) 0.24f else 0.13f
    val pill: Float @Composable @ReadOnlyComposable get() = if (LocalDark.current) 0.16f else 0.09f
    val edge: Float @Composable @ReadOnlyComposable get() = if (LocalDark.current) 0.30f else 0.20f
}

/**
 * Per-category colour, so each part of the app has its own identity: emerald for
 * prayer, midnight for adhkar, gold for du'as, sand for focus, teal for the qibla.
 *
 * Two sets, not one set dimmed. The vivid set is built to glow on the dark
 * ground; the second set is the same hue taken down until it clears 4.5:1 on the
 * light paper, because a vivid accent used as text on cream is unreadable.
 */
object Accent {
    val prayer: Color @Composable @ReadOnlyComposable
        get() = if (LocalDark.current) Color(0xFF2FC3AE) else Color(0xFF0E6E62)
    val prayerDeep = Color(0xFF0B3B36)
    // The prayer green, not a blue-violet: the palette is gold, green and cream.
    // 6.0:1 on the card surface and 5.4:1 on the paper, so it passes AA as text.
    val adhkar: Color @Composable @ReadOnlyComposable
        get() = if (LocalDark.current) Color(0xFF2FC3AE) else Color(0xFF0E6E62)
    val adhkarDeep = Color(0xFF131C46)
    val dua: Color @Composable @ReadOnlyComposable
        get() = if (LocalDark.current) Color(0xFFF0A63C) else Color(0xFF8A5909)
    val duaDeep = Color(0xFF3A2708)
    val focus: Color @Composable @ReadOnlyComposable
        get() = if (LocalDark.current) Color(0xFFE86FA0) else Color(0xFFA53A66)
    val focusDeep = Color(0xFF3A1226)
    // Deep green, not purple: the app's palette is gold, green and cream, and he
    // has flagged the purple three times. The gold does the accents on this screen.
    val qibla: Color @Composable @ReadOnlyComposable
        get() = if (LocalDark.current) Color(0xFF3FB98F) else Color(0xFF0E6249)
    val qiblaDeep = Color(0xFF1B1240)
    val commit: Color @Composable @ReadOnlyComposable
        get() = if (LocalDark.current) Color(0xFFF07A5A) else Color(0xFFB0402A)
    val commitDeep = Color(0xFF3D1A14)
    val settings: Color @Composable @ReadOnlyComposable
        get() = if (LocalDark.current) Color(0xFF9B7BF0) else Color(0xFF6544C2)
    val settingsDeep = Color(0xFF241A4A)

    /**
     * The colour of a thing that is done: the check on the dial, the end of a
     * count. Green, and darker on paper so it still reads as green there.
     */
    val ok: Color @Composable @ReadOnlyComposable
        get() = if (LocalDark.current) Color(0xFF34D399) else Color(0xFF0F7A4B)

    /** One colour per adhkar category, so no two sections look alike. */
    val categories: List<Color> @Composable @ReadOnlyComposable
        get() = if (LocalDark.current) listOf(
            Color(0xFF2FC3AE), Color(0xFF6F8BF5), Color(0xFFE86FA0),
            Color(0xFFF0A63C), Color(0xFF5AC8E8), Color(0xFFF07A5A)
        ) else listOf(
            Color(0xFF0E6E62), Color(0xFF3A4CC0), Color(0xFFA53A66),
            Color(0xFF8A5909), Color(0xFF1E6E86), Color(0xFFB0402A)
        )
}

/** A card of tinted glass: the page gradient always shows through it. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    accent: Color? = null,
    shape: RoundedCornerShape = RoundedCornerShape(26.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val edge = accent ?: MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier
            .clip(shape)
            .background(
                if (accent == null) {
                    Brush.verticalGradient(listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surfaceVariant))
                } else {
                    Brush.linearGradient(
                        listOf(
                            accent.copy(alpha = Tint.card),
                            accent.copy(alpha = Tint.cardEnd),
                            MaterialTheme.colorScheme.surface.copy(alpha = Tint.cardFloor)
                        )
                    )
                }
            )
            .border(1.dp, edge.copy(alpha = Tint.edge), shape)
            .padding(18.dp),
        content = content
    )
}

/** A card that answers the finger: it dips, it buzzes, then it acts. */
@Composable
fun PressableCard(
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(24.dp),
    padding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.965f else 1f,
        spring(dampingRatio = 0.55f, stiffness = 900f),
        label = "press"
    )
    Column(
        modifier
            .scale(scale)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(accent.copy(alpha = Tint.pressTop), accent.copy(alpha = Tint.pressMid), accent.copy(alpha = Tint.pressEnd))
                )
            )
            .border(1.dp, accent.copy(alpha = Tint.edge), shape)
            .clickable(interactionSource = interaction, indication = null) {
                Haptics.tap(view)
                onClick()
            }
            .padding(padding),
        content = content
    )
}

/** The hero ring: a wide soft glow under a gold arc that fills as time passes. */
@Composable
fun HeroRing(
    progress: Float,
    accent: Color,
    diameter: Dp = 190.dp,
    stroke: Float = 13f,
    label: @Composable () -> Unit
) {
    val filled by animateFloatAsState(progress.coerceIn(0f, 1f), tween(Motion.SLOW), label = "ring")
    Box(Modifier.size(diameter), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawArc(
                color = accent.copy(alpha = 0.10f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(stroke * 2.4f, cap = StrokeCap.Round)
            )
            drawArc(
                color = accent.copy(alpha = 0.18f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = accent,
                startAngle = -90f,
                sweepAngle = 360f * filled,
                useCenter = false,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
        }
        label()
    }
}

/** A section heading with an optional quiet action on the far side. */
@Composable
fun SectionTitle(text: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text, color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        if (action != null && onAction != null) {
            Text(
                action,
                color = Gold,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onAction() }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

/** A category tile: its own colour, its own icon, its own door into a screen. */
@Composable
fun CategoryTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 132.dp,
    image: Int? = null
) {
    if (image != null) {
        PressableCard(
            accent = accent,
            onClick = onClick,
            modifier = modifier.height(height + 58.dp),
            padding = 0.dp
        ) {
            Box(Modifier.fillMaxWidth().height(78.dp)) {
                Image(
                    painter = painterResource(image),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, accent.copy(alpha = 0.10f), Color.Black.copy(alpha = 0.45f))
                            )
                        )
                )
                Box(
                    Modifier
                        .padding(8.dp)
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.42f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(17.dp))
                }
            }
            Column(Modifier.padding(horizontal = 13.dp, vertical = 10.dp)) {
                Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, maxLines = 2)
            }
        }
        return
    }
    PressableCard(accent = accent, onClick = onClick, modifier = modifier.height(height)) {
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = Tint.chip)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(2.dp))
        Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, maxLines = 2)
    }
}

/** A small pill of text, used for places, dates and states. */
@Composable
fun Pill(text: String, accent: Color, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(accent.copy(alpha = Tint.pill))
            .border(1.dp, accent.copy(alpha = Tint.edge), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(text, color = accent, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

/** A thin gold divider that fades at both ends, for layering without lines. */
@Composable
fun GlowDivider(accent: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(
                Brush.horizontalGradient(
                    listOf(Color.Transparent, accent.copy(alpha = 0.35f), Color.Transparent)
                )
            )
    )
}

/** A one-line entry card used by the horizontal rails. */
@Composable
fun RailCard(
    icon: ImageVector,
    kicker: String,
    title: String,
    note: String,
    accent: Color,
    onClick: () -> Unit,
    width: Dp = 168.dp,
    image: Int? = null
) {
    // A card that carries its own picture leads with it: the artwork sits in a
    // band across the top, the icon rides on it, and the words keep the space
    // below. Cards without artwork keep the smaller shape.
    if (image != null) {
        PressableCard(
            accent = accent,
            onClick = onClick,
            modifier = Modifier.width(width).height(202.dp),
            padding = 0.dp
        ) {
            Box(Modifier.fillMaxWidth().height(88.dp)) {
                Image(
                    painter = painterResource(image),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, accent.copy(alpha = 0.10f), Color.Black.copy(alpha = 0.45f))
                            )
                        )
                )
                Box(
                    Modifier
                        .padding(8.dp)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.42f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                }
            }
            Column(Modifier.padding(horizontal = 13.dp, vertical = 10.dp)) {
                Text(kicker, color = accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(2.dp))
                Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Spacer(Modifier.height(2.dp))
                Text(note, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, maxLines = 2)
            }
        }
        return
    }
    PressableCard(accent = accent, onClick = onClick, modifier = Modifier.width(width).height(158.dp)) {
        Box(
            Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = Tint.chip)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(kicker, color = accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(2.dp))
        Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 2)
        Spacer(Modifier.weight(1f))
        Text(note, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, maxLines = 2)
    }
}

/** The closing card: the mark, the name, and the one line that tells him what to do. */
@Composable
internal fun SnapshotLogoCard() {
    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Forest, Ink))),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(R.drawable.sakina_mark),
            contentDescription = null,
            modifier = Modifier.size(150.dp).clip(RoundedCornerShape(48.dp)),
            contentScale = ContentScale.Crop
        )
        Spacer(Modifier.size(26.dp))
        Text(
            stringResource(R.string.onboard_name),
            color = CreamSoft,
            fontSize = 40.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.size(10.dp))
        Text(
            stringResource(R.string.onboard_tagline),
            color = GoldBright,
            fontSize = 16.sp
        )
    }
}
