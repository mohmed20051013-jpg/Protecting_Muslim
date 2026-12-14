package com.sakina.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

/**
 * What the ongoing notification looks like in the shade, drawn here so it can be
 * argued over before any of it is wired to a real notification.
 *
 * The card is the same pieces Android draws for us: the app icon, the app name, the
 * prayer as the title, the countdown and the time, and the Hijri date under it. It
 * is shown on both a light and a dark shade because the shade follows the phone, not
 * the app.
 */
@Composable
internal fun SnapshotOngoingNotification(english: Boolean) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prayer = if (english) "Asr" else "العصر"
    val remaining = if (english) "58m left" else "باقي ٥٨ دقيقة"
    // The app's own clock formatter, which isolates the am/pm so it cannot land on
    // the wrong side of the time in an Arabic line.
    val clock = clockText(15 * 60 + 42)
    val hijri = Hijri.of(LocalDate.of(2026, 12, 11)).text(context)
    val appName = stringResource(R.string.app_name)

    Column(Modifier.fillMaxSize()) {
        // The same notification on the light shade ...
        Column(
            Modifier.weight(1f).fillMaxWidth().background(Color(0xFFEDEFF3)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(if (english) "Light shade" else "شريط فاتح", fontSize = 10.sp, color = Color(0xFF6B7078))
            NotificationCard(
                card = Color.White, title = Color(0xFF1B1C1F), body = Color(0xFF5A5F66),
                appName = appName, prayer = prayer, remaining = remaining, clock = clock, hijri = hijri
            )
        }
        // ... and on the dark one, because the shade follows the phone and not the app.
        Column(
            Modifier.weight(1f).fillMaxWidth().background(Color(0xFF101114)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(if (english) "Dark shade" else "شريط غامق", fontSize = 10.sp, color = Color(0xFF9AA0A8))
            NotificationCard(
                card = Color(0xFF23252A), title = Color(0xFFEDEDED), body = Color(0xFFB9BCC2),
                appName = appName, prayer = prayer, remaining = remaining, clock = clock, hijri = hijri
            )
        }
    }
}

@Composable
private fun NotificationCard(
    card: Color,
    title: Color,
    body: Color,
    appName: String,
    prayer: String,
    remaining: String,
    clock: String,
    hijri: String
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(card)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            painterResource(R.drawable.sakina_badge),
            contentDescription = null,
            tint = Color.Unspecified,
            modifier = Modifier.size(26.dp).clip(RoundedCornerShape(7.dp))
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(appName, fontSize = 11.sp, color = body)
            Text(prayer, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = title)
            Text("$remaining · $clock", fontSize = 12.sp, color = body)
            Text(hijri, fontSize = 11.sp, color = body)
        }
    }
}


/**
 * The card he asked for after the reference: the prayer name is the first thing the
 * eye lands on, the remaining time is a big number, the sides carry an ornament, and
 * the Hijri date is small underneath. Sakina's own green and cream, not the reference's
 * brown and gold.
 */
@Composable
internal fun SnapshotOngoingNotificationV2(english: Boolean, dark: Boolean, shadeLabel: Boolean = true) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prayer = if (english) "Asr" else "العصر"
    // No invented abbreviations: the reference's own "00h 58m" in English, and the
    // plain clock form in Arabic, which needs no explaining.
    val big = if (english) "00h 58m" else "00:58"
    val small = if (english) "remaining" else "الوقت المتبقي"
    val hijri = Hijri.of(LocalDate.of(2026, 12, 11)).text(context)
    val appName = stringResource(R.string.app_name)

    val shade = if (dark) Color(0xFF0C1512) else Color(0xFFEDEFF3)
    val card = if (dark) Color(0xFF232B62) else Color(0xFFFBF6EA)
    val edge = if (dark) Color(0xFFC9A84E) else Color(0xFFD8C79A)
    val accent = if (dark) Color(0xFFE0C77E) else Color(0xFF8C6F2E)
    val onCard = if (dark) Color(0xFFF3EFE2) else Color(0xFF14332A)
    val muted = if (dark) Color(0xFFAEB6D6) else Color(0xFF5B6B63)

    Column(
        Modifier.fillMaxSize().background(shade).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // The harness names the shade it drew; a promo frame must not carry that label.
        if (shadeLabel) Text(if (dark) "Dark shade" else "Light shade", fontSize = 10.sp, color = muted)
        OrnamentedNotificationCard(
            card = card, edge = edge, accent = accent, onCard = onCard, muted = muted,
            appName = appName, prayer = prayer, big = big, small = small, hijri = hijri
        )
    }
}

@Composable
internal fun NotificationCardArt(
    prayer: String,
    hijri: String,
    countdown: String,
    dark: Boolean,
    modifier: Modifier = Modifier,
    smallLabel: String = "",
    appName: String = ""
) {
    val card = if (dark) Color(0xFF232B62) else Color(0xFFFBF6EA)
    val edge = if (dark) Color(0xFFC9A84E) else Color(0xFFD8C79A)
    val accent = if (dark) Color(0xFFE0C77E) else Color(0xFF8C6F2E)
    val onCard = if (dark) Color(0xFFF3EFE2) else Color(0xFF14332A)
    val muted = if (dark) Color(0xFFAEB6D6) else Color(0xFF5B6B63)
    OrnamentedNotificationCard(
        card = card, edge = edge, accent = accent, onCard = onCard, muted = muted,
        appName = appName.ifEmpty { stringResource(R.string.app_name) },
        prayer = prayer, big = countdown,
        small = smallLabel.ifEmpty { stringResource(R.string.notif_remaining_label) },
        hijri = hijri, modifier = modifier
    )
}

@Composable
private fun OrnamentedNotificationCard(
    card: Color,
    edge: Color,
    accent: Color,
    onCard: Color,
    muted: Color,
    appName: String,
    prayer: String,
    big: String,
    small: String,
    hijri: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(card)
            .padding(3.dp)
    ) {
        // The ornament: a drawn border with a diamond at each corner, so the card has
        // the decorated edge he asked for without shipping a picture of someone else's.
        Canvas(Modifier.matchParentSize()) {
            val stroke = 1.5.dp.toPx()
            drawRoundRect(
                color = edge,
                cornerRadius = CornerRadius(18.dp.toPx()),
                style = Stroke(width = stroke)
            )
            val inset = 7.dp.toPx()
            drawRoundRect(
                color = edge.copy(alpha = 0.55f),
                topLeft = Offset(inset, inset),
                size = Size(size.width - inset * 2, size.height - inset * 2),
                cornerRadius = CornerRadius(14.dp.toPx()),
                style = Stroke(width = stroke * 0.7f)
            )
            val d = 4.dp.toPx()
            listOf(
                Offset(inset + 6.dp.toPx(), size.height / 2),
                Offset(size.width - inset - 6.dp.toPx(), size.height / 2)
            ).forEach { c ->
                val path = Path().apply {
                    moveTo(c.x, c.y - d); lineTo(c.x + d, c.y); lineTo(c.x, c.y + d); lineTo(c.x - d, c.y); close()
                }
                drawPath(path, accent.copy(alpha = 0.75f))
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painterResource(R.drawable.sakina_badge),
                contentDescription = null,
                tint = Color.Unspecified,
                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp))
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(appName, fontSize = 10.sp, color = muted)
                Text(prayer, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = onCard)
                Text(hijri, fontSize = 10.sp, color = muted)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(small, fontSize = 9.sp, color = muted)
                Text(big, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = accent)
            }
        }
    }
}
