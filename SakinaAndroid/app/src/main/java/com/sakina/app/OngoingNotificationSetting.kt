package com.sakina.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The switch for the shade card, with the honest price written under it and a preview
 * of what he will get, so turning it on is not a guess.
 */
@Composable
internal fun OngoingNotificationSetting(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    prayer: String,
    hijri: String,
    countdown: String,
    /** The preview follows the app's own theme, so it shows the card he will really see. */
    dark: Boolean = androidx.compose.foundation.isSystemInDarkTheme()
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.settings_ongoing_title),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Switch(checked = enabled, onCheckedChange = onToggle)
            }
            Text(
                stringResource(R.string.settings_ongoing_note),
                fontSize = 11.sp,
                lineHeight = 17.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                stringResource(R.string.settings_ongoing_preview),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            NotificationCardArt(
                prayer = prayer,
                hijri = hijri,
                countdown = countdown,
                dark = dark,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** Renders the setting for the snapshot tests, with the switch in a chosen position. */
@Composable
internal fun SnapshotOngoingSetting(on: Boolean, dark: Boolean = false) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var state by remember { mutableStateOf(on) }
    OngoingNotificationSetting(
        enabled = state,
        onToggle = { state = it },
        prayer = context.getString(R.string.prayer_asr),
        hijri = Hijri.of(java.time.LocalDate.of(2026, 12, 11)).text(context),
        countdown = OngoingNotification.countdownText(58 * 60 * 1000L),
        dark = dark
    )
}
