package com.sakina.app

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

/**
 * What the phone must allow for the lock to work, checked live, with one button
 * per item that opens the exact system screen. Each item carries a drawn picture
 * of the control to look for and the steps in plain Egyptian Arabic, because the
 * settings names differ from one phone to the next.
 */
object Readiness {
    data class Item(
        val key: String,
        val title: String,
        val note: String,
        val done: Boolean,
        val canOpen: Boolean,
        val unverifiable: Boolean = false,
        val rejected: Boolean = false,
        /** Done because he said so, on a step the app cannot read itself. */
        val byWord: Boolean = false
    )

    /** Steps the app cannot read are finished by his word, and the word is kept. */
    fun acked(activity: Activity, key: String): Boolean =
        activity.getSharedPreferences("sakina", Context.MODE_PRIVATE)
            .getBoolean("readiness_word_" + key, false)

    fun ack(activity: Activity, key: String) {
        activity.getSharedPreferences("sakina", Context.MODE_PRIVATE)
            .edit().putBoolean("readiness_word_" + key, true).apply()
    }

    /** What the lock itself reported the last time it tried to pin the screen. */
    /** "Display over other apps": without it the lock cannot come up by itself. */
    fun overlayDone(activity: Activity): Boolean =
        android.provider.Settings.canDrawOverlays(activity)

    fun pinningState(activity: Activity): Boolean? {
        val prefs = activity.getSharedPreferences("sakina", Context.MODE_PRIVATE)
        return if (prefs.contains("pinning_ok")) prefs.getBoolean("pinning_ok", false) else null
    }

    fun items(activity: Activity): List<Item> {
        val notifications = notificationsDone(activity)
        val exact = exactAlarmsDone(activity)
        val fullScreen = fullScreenDone(activity)
        val battery = batteryDone(activity)
        val hasKey = SecretKey.hasKey(activity)
        val pinning = pinningState(activity)
        return listOf(
            Item(
                "key", activity.getString(R.string.ready_key),
                activity.getString(if (hasKey) R.string.ready_key_on else R.string.ready_key_off),
                hasKey, true
            ),
            Item(
                "notifications", activity.getString(R.string.ready_notifications),
                activity.getString(
                    if (notifications) R.string.ready_notifications_on else R.string.ready_notifications_off
                ),
                notifications, true
            ),
            Item(
                "exact", activity.getString(R.string.ready_exact),
                activity.getString(if (exact) R.string.ready_exact_on else R.string.ready_exact_off),
                exact, true
            ),
            Item(
                "fullscreen", activity.getString(R.string.ready_fullscreen),
                activity.getString(
                    if (fullScreen) R.string.ready_fullscreen_on else R.string.ready_fullscreen_off
                ),
                fullScreen, true
            ),
            Item(
                "battery", activity.getString(R.string.ready_battery),
                activity.getString(if (battery) R.string.ready_battery_on else R.string.ready_battery_off),
                battery, true
            ),
            Item(
                "overlay", activity.getString(R.string.ready_overlay),
                activity.getString(
                    if (overlayDone(activity)) R.string.ready_overlay_on else R.string.ready_overlay_off
                ),
                overlayDone(activity), true
            ),
            Item(
                "pinning", activity.getString(R.string.ready_pinning),
                activity.getString(
                    when {
                        pinning == true -> R.string.ready_pinning_ok
                        pinning == false -> R.string.ready_pinning_rejected
                        acked(activity, "pinning") -> R.string.ready_pinning_by_word
                        else -> R.string.ready_pinning_unknown
                    }
                ),
                pinning == true || (pinning == null && acked(activity, "pinning")), true,
                unverifiable = pinning == null,
                rejected = pinning == false,
                byWord = pinning == null && acked(activity, "pinning")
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

/** One row of the "مش لاقيها؟" screen: the phone brand, its name for the setting, and where it hides. */
internal data class AltName(val vendor: String, val name: String, val where: String)

/**
 * The picture, the steps and the vendor names for one readiness card.
 *
 * The picture is a rendered screenshot, not a drawing, and every word inside it
 * lives in tools/guides2/render_guides.py under `S`: the grounded labels and the
 * unverified grey sub-lines are listed separately there, so a real screenshot of
 * the phone corrects them in one edit and one re-render.
 */
internal data class Guide(
    val kind: String,
    val steps: List<Int>,
    val vendorHint: Int?,
    val alternatives: List<AltName>
)

internal object Guides {
    private val all: Map<String, Guide> = mapOf(
        "key" to Guide(
            "key",
            listOf(R.string.guide_key_s1, R.string.guide_key_s2, R.string.guide_key_s3),
            null,
            emptyList()
        ),
        "notifications" to Guide(
            "notifications",
            listOf(R.string.guide_notif_s1, R.string.guide_notif_s2, R.string.guide_notif_s3),
            null,
            listOf(
                AltName("أندرويد الأصلي", "الإشعارات", "الإعدادات ثم التطبيقات ثم سكينة ثم الإشعارات"),
                AltName("شاومي (MIUI وHyperOS)", "الإشعارات", "الإعدادات ثم التطبيقات ثم إدارة التطبيقات ثم سكينة ثم الإشعارات"),
                AltName("سامسونج (One UI)", "الإشعارات", "الإعدادات ثم التطبيقات ثم سكينة ثم الإشعارات"),
                AltName("أوبو (ColorOS)", "الإشعارات", "الإعدادات ثم إدارة التطبيقات ثم سكينة ثم الإشعارات"),
                AltName("إنفينكس (XOS)", "الإشعارات", "الإعدادات ثم التطبيقات ثم سكينة ثم الإشعارات")
            )
        ),
        "exact" to Guide(
            "exact",
            listOf(R.string.guide_exact_s1, R.string.guide_exact_s2, R.string.guide_exact_s3),
            R.string.guide_exact_hint,
            listOf(
                AltName("أندرويد الأصلي", "التنبيهات والتذكيرات", "الإعدادات ثم التطبيقات ثم سكينة ثم التنبيهات والتذكيرات"),
                AltName("شاومي (MIUI وHyperOS)", "التنبيهات والتذكيرات أو المنبهات والتذكيرات", "إدارة التطبيقات ثم سكينة ثم التنبيهات والتذكيرات"),
                AltName("سامسونج (One UI)", "المنبهات والتذكيرات", "الإعدادات ثم التطبيقات ثم سكينة ثم المنبهات والتذكيرات"),
                AltName("أوبو (ColorOS)", "المنبهات والتذكيرات", "الإعدادات ثم إدارة التطبيقات ثم سكينة"),
                AltName("إنفينكس (XOS)", "المنبهات والتذكيرات", "الإعدادات ثم التطبيقات ثم سكينة")
            )
        ),
        "fullscreen" to Guide(
            "fullscreen",
            listOf(R.string.guide_full_s1, R.string.guide_full_s2, R.string.guide_full_s3),
            R.string.guide_full_hint,
            listOf(
                AltName("أندرويد 14 وما بعده", "إشعارات ملء الشاشة", "الإعدادات ثم التطبيقات ثم التطبيقات الخاصة ثم إشعارات ملء الشاشة"),
                AltName("شاومي (MIUI وHyperOS)", "الإشعارات المنبثقة", "إدارة التطبيقات ثم سكينة ثم الإشعارات"),
                AltName("سامسونج (One UI)", "إشعارات ملء الشاشة", "الإعدادات ثم التطبيقات ثم سكينة ثم الإشعارات"),
                AltName("أوبو (ColorOS)", "الإشعارات المنبثقة", "الإعدادات ثم إدارة التطبيقات ثم سكينة ثم الإشعارات"),
                AltName("إنفينكس (XOS)", "الإشعارات المنبثقة", "الإعدادات ثم التطبيقات ثم سكينة ثم الإشعارات")
            )
        ),
        "battery" to Guide(
            "battery",
            listOf(R.string.guide_battery_s1, R.string.guide_battery_s2, R.string.guide_battery_s3),
            R.string.guide_battery_hint,
            listOf(
                AltName("أندرويد الأصلي", "بدون قيود", "الإعدادات ثم التطبيقات ثم سكينة ثم البطارية"),
                AltName("شاومي (MIUI وHyperOS)", "بدون قيود", "إدارة التطبيقات ثم سكينة ثم موفر البطارية (أو «البطارية» في HyperOS)"),
                AltName("سامسونج (One UI)", "غير مقيد", "الإعدادات ثم التطبيقات ثم سكينة ثم البطارية"),
                AltName("أوبو (ColorOS)", "السماح بالتشغيل في الخلفية", "إدارة التطبيقات ثم سكينة ثم إدارة البطارية"),
                AltName("إنفينكس (XOS)", "بدون قيود", "التطبيقات ثم سكينة ثم البطارية")
            )
        ),
        "pinning" to Guide(
            "pinning",
            listOf(R.string.guide_pin_s1, R.string.guide_pin_s2, R.string.guide_pin_s3),
            R.string.guide_pin_hint,
            listOf(
                AltName("أندرويد الأصلي", "تثبيت الشاشة", "الإعدادات ثم الأمان ثم تثبيت الشاشة"),
                AltName("شاومي (MIUI وHyperOS)", "قفل المهام", "الإعدادات ثم كلمات المرور والأمان ثم قفل المهام"),
                AltName("سامسونج (One UI)", "تثبيت التطبيق", "الإعدادات ثم الأمان والخصوصية ثم أخرى ثم تثبيت التطبيق"),
                AltName("أوبو (ColorOS)", "تثبيت التطبيق", "الإعدادات ثم الأمان ثم تثبيت التطبيق"),
                AltName("إنفينكس (XOS)", "تثبيت الشاشة", "الإعدادات ثم الأمان ثم تثبيت الشاشة")
            )
        )
    )

    fun of(key: String): Guide? = all[key]
}


/**
 * One card of the readiness list, on its own so it can be photographed without a
 * live phone: the state it is in decides the badge, the button and the line under
 * the note, and nothing here reaches for the device by itself.
 */
@Composable
internal fun ReadinessCard(
    item: Readiness.Item,
    open: Boolean,
    tried: Boolean,
    onToggleSteps: () -> Unit,
    onOpenSettings: () -> Unit,
    onAck: () -> Unit,
    onAlt: () -> Unit
) {
    val accent = accentFor(item.key)
    val guide = Guides.of(item.key)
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
                            if (!item.done) Surface(
                                color = when {
                                    item.rejected -> accent
                                    item.unverifiable -> MaterialTheme.colorScheme.surfaceVariant
                                    // A done pill on cream needs a lighter wash behind the
                                    // same colour, or the 11sp label drops under 4.5:1.
                                    item.done -> accent.copy(alpha = if (LocalDark.current) 0.30f else 0.18f)
                                    else -> accent
                                },
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    when {
                                        item.rejected -> stringResource(R.string.ready_badge_rejected)
                                        item.unverifiable -> stringResource(R.string.ready_badge_first_lock)
                                        item.byWord -> stringResource(R.string.ready_badge_by_word)
                                        item.done -> stringResource(R.string.ready_badge_done)
                                        else -> stringResource(R.string.ready_badge_required)
                                    },
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        item.unverifiable -> MaterialTheme.colorScheme.onSurfaceVariant
                                        item.done -> accent
                                        // The night's accents are bright, so a dark ink reads
                                        // on them; the day's accents are already dark, so the
                                        // pill needs light ink instead.
                                        LocalDark.current -> Color(0xFF0A0D1E)
                                        else -> Color(0xFFFFFCF4)
                                    },
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }

                        if (tried && !item.done && !item.unverifiable) {
                            Text(
                                if (guide != null && guide.alternatives.isNotEmpty())
                                    stringResource(R.string.ready_note_locked_alt)
                                else stringResource(R.string.ready_note_locked),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                        }

                        if (guide != null) {
                            // The picture is drawn, not shipped: a mock phone screen whose
                            // every word comes from the resources, so it follows the language.
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f))
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                MockPhone(
                                    kind = guide.kind,
                                    modifier = Modifier
                                        .height(360.dp)
                                        .aspectRatio(9f / 16f)
                                )
                            }

                            Row(
                                Modifier.fillMaxWidth().clickable {
                                    onToggleSteps()
                                },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    if (open) stringResource(R.string.ready_hide_steps) else stringResource(R.string.ready_how),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = accent
                                )
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(20.dp).rotate(if (open) 180f else 0f)
                                )
                                Spacer(Modifier.weight(1f))
                                Text(
                                    stringResource(R.string.ready_steps_count, guide.steps.size),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            AnimatedVisibility(
                                visible = open,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically()
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    guide.steps.forEachIndexed { index, step ->
                                        Row(verticalAlignment = Alignment.Top) {
                                            Box(
                                                Modifier
                                                    .size(20.dp)
                                                    .clip(CircleShape)
                                                    .background(accent.copy(alpha = 0.24f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    arabicDigit(index + 1),
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = accent
                                                )
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                stringResource(step),
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                    if (guide.vendorHint != null) {
                                        Surface(
                                            color = accent.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                stringResource(guide.vendorHint),
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(12.dp)
                                            )
                                        }
                                    }
                                    if (guide.alternatives.isNotEmpty()) {
                                        Text(
                                            stringResource(R.string.ready_not_found),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = accent,
                                            modifier = Modifier
                                                .clickable { onAlt() }
                                                .padding(vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            if (!open && guide.alternatives.isNotEmpty()) {
                                Text(
                                    stringResource(R.string.ready_not_found),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = accent,
                                    modifier = Modifier
                                        .clickable { onAlt() }
                                        .padding(vertical = 2.dp)
                                )
                            }
                        }

                        // A step we cannot read gets his word instead of a wall: he is
                        // never stuck on something he has already done, and the app never
                        // says it checked what it cannot see.
                        if (item.unverifiable && !item.done) {
                            Surface(
                                color = MaterialTheme.colorScheme.primary,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().clickable {
                                    onAck()
                                }
                            ) {
                                Text(
                                    stringResource(R.string.ready_i_turned_it_on),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                        }

                        Surface(
                            color = if (item.done) MaterialTheme.colorScheme.surfaceVariant
                            else MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().clickable { onOpenSettings() }
                        ) {
                            // Done cards say «تم» on the button too, in the quiet
                            // treatment, and the button still opens the settings so he
                            // can change it back. The badge above steps out when the
                            // card is done, so the card carries one done state, not two.
                            Text(
                                if (item.done) stringResource(R.string.ready_badge_done) else "افتح الإعداد",
                                fontSize = 13.sp,
                                fontWeight = if (item.done) FontWeight.SemiBold else FontWeight.Bold,
                                color = if (item.done) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.onPrimary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                            )
                        }
                    }
                }
        
}

@Composable
internal fun ReadinessScreen(activity: Activity, onClose: () -> Unit) {
    var refresh by remember { mutableIntStateOf(0) }
    var openSteps by remember { mutableStateOf(setOf<String>()) }
    var openedCards by remember { mutableStateOf(setOf<String>()) }
    var altKey by remember { mutableStateOf<String?>(null) }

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

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ScreenTitle(
                stringResource(R.string.ready_title),
                stringResource(R.string.ready_subtitle)
            )

            Surface(
                color = if (ready == items.size) Forest else MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        if (ready == items.size) stringResource(R.string.ready_done)
                        else stringResource(R.string.ready_needs_attention),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (ready == items.size) GoldBright else MaterialTheme.colorScheme.primary
                    )
                    Text(
                        if (ready == items.size) stringResource(R.string.ready_all_on)
                        else stringResource(
                            R.string.ready_count, plainDigits(ready), plainDigits(items.size)
                        ),
                        fontSize = 12.sp,
                        // Green plate on the finished card, paper on the other one:
                        // the line follows whatever ground it is actually on.
                        color = if (ready == items.size) CreamSoft else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items.forEach { item ->
                ReadinessCard(
                    item = item,
                    open = item.key in openSteps,
                    tried = item.key in openedCards,
                    onToggleSteps = {
                        openSteps = if (item.key in openSteps) openSteps - item.key else openSteps + item.key
                    },
                    onOpenSettings = {
                        openedCards = openedCards + item.key
                        when (item.key) {
                            "notifications" -> if (Build.VERSION.SDK_INT >= 33 && !item.done) {
                                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else Readiness.open(activity, item.key)
                            else -> Readiness.open(activity, item.key)
                        }
                    },
                    onAck = {
                        Readiness.ack(activity, item.key)
                        refresh++
                    },
                    onAlt = { altKey = item.key }
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.primary,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().clickable { onClose() }
            ) {
                Text(
                    stringResource(R.string.ready_start),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp)
                )
            }
            Text(
                stringResource(R.string.ready_footer),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(4.dp))
        }

        val showing = altKey
        if (showing != null) {
            val guide = Guides.of(showing)
            if (guide != null) {
                AltNamesScreen(
                    title = items.firstOrNull { it.key == showing }?.title ?: "",
                    accent = accentFor(showing),
                    alternatives = guide.alternatives,
                    onBack = { altKey = null }
                )
            }
        }
    }
}

/** The vendor names for one setting, so a phone that words it differently does not stop the user. */
@Composable
private fun AltNamesScreen(title: String, accent: Color, alternatives: List<AltName>, onBack: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { }
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenTitle(stringResource(R.string.ready_alt_title), title)
        Text(
            stringResource(R.string.ready_alt_body),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        alternatives.forEach { alt ->
            GlassCard(Modifier.fillMaxWidth(), accent = accent, shape = RoundedCornerShape(20.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(alt.vendor, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accent)
                    Text(alt.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Text(alt.where, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Surface(
            color = MaterialTheme.colorScheme.primary,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth().clickable { onBack() }
        ) {
            Text(
                stringResource(R.string.ready_back),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp)
            )
        }
        Spacer(Modifier.height(4.dp))
    }
}

/** Each readiness item has its own colour, so the screen is a set of coloured cards. */
@Composable
private fun accentFor(key: String): Color = when (key) {
    "key" -> Accent.settings
    "notifications" -> Accent.adhkar
    "exact" -> Accent.dua
    "fullscreen" -> Accent.qibla
    "battery" -> Accent.prayer
    else -> Accent.commit
}

/** Step numbers in the digits the rest of the app uses. */
private fun arabicDigit(value: Int): String {
    val digits = listOf("1", "2", "3", "4", "5", "6")
    return digits.getOrElse(value - 1) { value.toString() }
}

/**
 * One readiness card as the harness photographs it, in the two states that were
 * argued over: a step that is done, and a step the app cannot read at all.
 */
@Composable
internal fun SnapshotReadinessCard(dark: Boolean, done: Boolean) {
    val brand = brandFor(AppTheme.SAKINA, dark)
    val colors = schemeFor(AppTheme.SAKINA, dark)
    val item = if (done) {
        Readiness.Item(
            key = "pinning",
            title = "قفل المهام (تثبيت الشاشة)",
            note = "التثبيت اشتغل في القفل اللي فات، وزر الرئيسية مقفول.",
            done = true,
            canOpen = true
        )
    } else {
        Readiness.Item(
            key = "pinning",
            title = "قفل المهام (تثبيت الشاشة)",
            note = "مش بنقدر نتأكد من الخطوة دي من هنا. لو متأكد إنها مفعّلة، كمّل عادي.",
            done = false,
            canOpen = true,
            unverifiable = true
        )
    }
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalBrand provides brand,
        LocalDark provides dark
    ) {
        MaterialTheme(colorScheme = colors) {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ReadinessCard(
                    item = item,
                    open = false,
                    tried = false,
                    onToggleSteps = {},
                    onOpenSettings = {},
                    onAck = {},
                    onAlt = {}
                )
            }
        }
    }
}
