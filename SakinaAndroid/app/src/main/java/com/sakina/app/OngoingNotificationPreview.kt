package com.sakina.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.graphics.Color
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
