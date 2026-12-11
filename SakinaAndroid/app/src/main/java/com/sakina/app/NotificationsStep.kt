package com.sakina.app

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The welcome step that asks for notifications, once, between choosing a language and
 * the rest of the tour.
 *
 * The app's prayer and commitment alerts live in notifications, so this asks on the
 * way in rather than surprising him later. A refusal is never a wall: the step says
 * where to change his mind and lets him carry on either way.
 */
@Composable
internal fun NotificationsStep(
    onDone: () -> Unit,
    onAsk: () -> Unit,
    /** Only for the snapshot: the phone's real answer is read below. */
    grantedOverride: Boolean? = null
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("sakina", android.content.Context.MODE_PRIVATE) }
    // Asked once is remembered, and the answer is read from the phone itself rather
    // than from a remembered flag, so a permission changed in settings shows here.
    val asked = prefs.getBoolean("notif_asked", false)
    val granted = grantedOverride ?: Notifications.allowed(context)

    fun openSettings() {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Forest, Ink)))) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            androidx.compose.foundation.Image(
                painter = painterResource(R.drawable.sakina_badge),
                contentDescription = null,
                modifier = Modifier.size(84.dp).shadow(10.dp, RoundedCornerShape(19.dp))
            )
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.notif_step_title),
                color = CreamSoft,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                stringResource(R.string.notif_step_body),
                color = GoldBright,
                fontSize = 13.sp,
                lineHeight = 20.sp
            )
            Spacer(Modifier.height(8.dp))
            if (granted) {
                Text(
                    stringResource(R.string.notif_step_granted),
                    color = CreamSoft,
                    fontSize = 13.sp
                )
            } else if (asked) {
                Text(
                    stringResource(R.string.notif_step_refused),
                    color = CreamSoft,
                    fontSize = 13.sp,
                    lineHeight = 20.sp
                )
            }
            Spacer(Modifier.height(6.dp))
            if (!granted) {
                Surface(
                    color = GoldBright,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth().clickable {
                        if (asked || Build.VERSION.SDK_INT < 33) openSettings() else onAsk()
                    }
                ) {
                    Text(
                        stringResource(
                            if (asked || Build.VERSION.SDK_INT < 33) R.string.notif_step_open_settings
                            else R.string.notif_step_allow
                        ),
                        color = Ink,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp)
                    )
                }
                if (asked) {
                    Spacer(Modifier.height(2.dp))
                    Surface(
                        color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth().clickable { onAsk() }
                    ) {
                        Text(
                            stringResource(R.string.notif_step_ask_again),
                            color = CreamSoft,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                        )
                    }
                }
            }
            Surface(
                color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.10f),
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth().clickable(onClick = onDone)
            ) {
                Text(
                    stringResource(R.string.notif_step_skip),
                    color = CreamSoft,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 13.dp)
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(R.string.notif_step_note),
                color = CreamSoft.copy(alpha = 0.7f),
                fontSize = 11.sp,
                lineHeight = 17.sp
            )
        }
    }
}

/** Whether the phone will let the app post notifications right now. */
internal object Notifications {
    fun allowed(context: android.content.Context): Boolean =
        if (Build.VERSION.SDK_INT >= 33) {
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
        } else {
            androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
}
