package com.sakina.app

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.AppOpsManager
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.platform.LocalLifecycleOwner

/**
 * What the phone must allow for the lock to work, checked live, with one button
 * per item that opens the exact system screen. Nothing here tells the user to go
 * hunting through menus: the button lands on the screen, and the row flips to
 * "تم" when the user comes back.
 */
object Readiness {
    data class Item(
        val key: String,
        val title: String,
        val note: String,
        val done: Boolean,
        val canOpen: Boolean,
        val unverifiable: Boolean = false
    )

    fun items(activity: Activity): List<Item> {
        val notifications = notificationsDone(activity)
        val exact = exactAlarmsDone(activity)
        val fullScreen = fullScreenDone(activity)
        val battery = batteryDone(activity)
        val hasKey = SecretKey.hasKey(activity)
        return listOf(
            Item(
                "key", "المفتاح السري",
                if (hasKey) "محدد ومحفوظ مشفّراً، ولا تبدأ الحماية قبله." else "مطلوب: بدونه لا تبدأ الحماية إطلاقاً.",
                hasKey, true
            ),
            Item(
                "notifications", "الإشعارات",
                if (notifications) "مسموحة، وسيظهر تنبيه الصلاة." else "مطلوبة ليظهر تنبيه الصلاة.",
                notifications, true
            ),
            Item(
                "exact", "التنبيهات الدقيقة",
                if (exact) "مسموحة، والتنبيه يضرب في وقته." else "مطلوبة ليضرب التنبيه في دقيقته.",
                exact, true
            ),
            Item(
                "fullscreen", "شاشة التنبيه الكاملة",
                if (fullScreen) "مسموحة، وتظهر شاشة سكينة وحدها." else "مطلوبة لتظهر الشاشة دون فتح التطبيق.",
                fullScreen, true
            ),
            Item(
                "battery", "استثناء البطارية",
                if (battery) "مستثنى، فلا يؤجل النظام التنبيه." else "مطلوب كي لا يؤجل النظام تنبيه الصلاة.",
                battery, true
            ),
            Item(
                "pinning", "تثبيت الشاشة",
                "يُطلب مرة واحدة عند أول قفل، ويُغلق بها زر الرئيسية.",
                false, true, unverifiable = true
            )
        )
    }

    fun notificationsDone(activity: Activity): Boolean =
        if (Build.VERSION.SDK_INT >= 33) {
            activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(activity).areNotificationsEnabled()
        }

    fun exactAlarmsDone(activity: Activity): Boolean {
        if (Build.VERSION.SDK_INT < 31) return true
        val manager = activity.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return manager.canScheduleExactAlarms()
    }

    fun fullScreenDone(activity: Activity): Boolean {
        if (Build.VERSION.SDK_INT < 34) return true
        val ops = activity.getSystemService(AppOpsManager::class.java)
        return ops.unsafeCheckOpNoThrow(
            "android:use_full_screen_intent", android.os.Process.myUid(), activity.packageName
        ) == AppOpsManager.MODE_ALLOWED
    }

    fun batteryDone(activity: Activity): Boolean {
        val power = activity.getSystemService(Context.POWER_SERVICE) as PowerManager
        return power.isIgnoringBatteryOptimizations(activity.packageName)
    }

    fun open(activity: Activity, key: String) {
        val packageUri = Uri.fromParts("package", activity.packageName, null)
        val candidates = when (key) {
            "notifications" -> listOf(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, activity.packageName),
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri)
            )
            "exact" -> buildList {
                if (Build.VERSION.SDK_INT >= 31) {
                    add(
                        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, packageUri)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, activity.packageName)
                    )
                }
                add(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri))
            }
            "fullscreen" -> buildList {
                if (Build.VERSION.SDK_INT >= 34) {
                    add(
                        Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, packageUri)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, activity.packageName)
                    )
                }
                add(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri))
            }
            "battery" -> listOf(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri),
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri)
            )
            "pinning" -> listOf(
                Intent("android.settings.SCREEN_PINNING_SETTINGS"),
                Intent(Settings.ACTION_SECURITY_SETTINGS),
                Intent(Settings.ACTION_SETTINGS)
            )
            "key" -> listOf(Intent(activity, MainActivity::class.java).putExtra("screen", "settings"))
            else -> listOf(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri))
        }
        for (candidate in candidates) {
            candidate.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (activity.packageManager.resolveActivity(candidate, 0) != null) {
                runCatching { activity.startActivity(candidate) }
                return
            }
        }
        runCatching { activity.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}

@Composable
internal fun ReadinessScreen(activity: Activity, onClose: () -> Unit) {
    var refresh by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val items = remember(refresh) { Readiness.items(activity) }
    val ready = items.count { it.done }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenTitle("جهّز هاتفك", "ثلاث خطوات، ثم لا تلمس شيئاً بعدها")

        Surface(
            color = if (ready == items.size) Forest else MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    if (ready == items.size) "جاهز" else "يحتاج انتباه",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (ready == items.size) GoldBright else MaterialTheme.colorScheme.primary
                )
                Text(
                    if (ready == items.size) "كل ما يحتاجه سكينة مفعّل. يكفي أن تتركه يعمل."
                    else "$ready من ${items.size} جاهزة. افتح كل بند مرة واحدة فقط.",
                    fontSize = 12.sp,
                    color = CreamSoft
                )
            }
        }

        items.forEach { item ->
            val accent = accentFor(item.key)
            GlassCard(Modifier.fillMaxWidth(), accent = accent, shape = RoundedCornerShape(22.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                item.title,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                item.note,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Surface(
                            color = when {
                                item.unverifiable -> MaterialTheme.colorScheme.surfaceVariant
                                item.done -> accent.copy(alpha = 0.30f)
                                else -> accent
                            },
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                when {
                                    item.unverifiable -> "عند أول قفل"
                                    item.done -> "تم"
                                    else -> "مطلوب"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    item.unverifiable -> MaterialTheme.colorScheme.onSurfaceVariant
                                    item.done -> accent
                                    else -> Color(0xFF0A0D1E)
                                },
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                    GuideIllustration(done = item.done, accent = accent)
                    Surface(
                        color = if (item.done) MaterialTheme.colorScheme.surfaceVariant
                        else MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().clickable {
                            when (item.key) {
                                "notifications" -> if (Build.VERSION.SDK_INT >= 33 && !item.done) {
                                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else Readiness.open(activity, item.key)
                                else -> Readiness.open(activity, item.key)
                            }
                        }
                    ) {
                        Text(
                            if (item.done) "إعادة الفتح" else "افتح الإعداد",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (item.done) MaterialTheme.colorScheme.onSurfaceVariant
                            else MaterialTheme.colorScheme.onPrimary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                        )
                    }
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.primary,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth().clickable { onClose() }
        ) {
            Text(
                "تم، ابدأ",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp)
            )
        }
        Text(
            "المكالمات والطوارئ تبقى متاحة دائماً، والوقت ينتهي وحده، ويمكنك الخروج بالمفتاح السري.",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(4.dp))
    }
}

/** Each readiness item has its own colour, so the screen is a set of coloured cards. */
private fun accentFor(key: String): Color = when (key) {
    "key" -> Accent.settings
    "notifications" -> Accent.adhkar
    "exact" -> Accent.dua
    "fullscreen" -> Accent.qibla
    "battery" -> Accent.prayer
    else -> Accent.commit
}

/** A tiny drawing of a phone with the switch the user is about to flip. */
@Composable
private fun GuideIllustration(done: Boolean, accent: Color = Accent.adhkar) {
    val frame = accent.copy(alpha = 0.55f)
    val on = if (done) accent else accent.copy(alpha = 0.85f)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(width = 96.dp, height = 58.dp)) {
            val stroke = 2.5f
            drawRoundRect(
                color = frame,
                topLeft = Offset(2f, 2f),
                size = androidx.compose.ui.geometry.Size(size.width - 4f, size.height - 4f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(10f, 10f),
                style = Stroke(width = stroke)
            )
            val rowY = size.height * 0.34f
            drawCircle(color = frame, radius = 4f, center = Offset(size.width * 0.18f, rowY))
            drawLine(
                color = frame,
                start = Offset(size.width * 0.28f, rowY),
                end = Offset(size.width * 0.62f, rowY),
                strokeWidth = stroke
            )
            drawRoundRect(
                color = on,
                topLeft = Offset(size.width * 0.68f, rowY - 6f),
                size = androidx.compose.ui.geometry.Size(size.width * 0.24f, 12f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f)
            )
            val secondY = size.height * 0.62f
            drawLine(
                color = frame.copy(alpha = 0.6f),
                start = Offset(size.width * 0.28f, secondY),
                end = Offset(size.width * 0.72f, secondY),
                strokeWidth = stroke
            )
            drawCircle(color = on, radius = 9f, center = Offset(size.width * 0.5f, size.height * 0.86f))
        }
    }
}
