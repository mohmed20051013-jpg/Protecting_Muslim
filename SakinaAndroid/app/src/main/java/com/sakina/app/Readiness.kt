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
                "overlay", "الظهور فوق التطبيقات",
                if (overlayDone(activity))
                    "مسموح، فشاشة الحماية تقدر تطلع لوحدها في وقتها."
                else
                    "مطلوب لتطلع شاشة الحماية لوحدها. من الإعدادات: التطبيقات، سكينة، «الظهور فوق التطبيقات».",
                overlayDone(activity), true
            ),
            Item(
                "pinning", "قفل المهام (تثبيت الشاشة)",
                when {
                    pinning == true -> "التثبيت اشتغل في القفل اللي فات، وزر الرئيسية مقفول."
                    pinning == false -> "النظام رفض التثبيت في القفل اللي فات، فشغّله من تحت."
                    acked(activity, "pinning") -> "قلت إنك شغّلته. مش بنقدر نتأكد منه من هنا، وماشي بكلمتك."
                    else -> "مش بنقدر نتأكد من الخطوة دي من هنا. لو متأكد إنها مفعّلة، كمّل عادي."
                },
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
    val diagram: Int,
    val steps: List<String>,
    val vendorHint: String?,
    val alternatives: List<AltName>
)

internal object Guides {
    private val all: Map<String, Guide> = mapOf(
        "key" to Guide(
            R.drawable.guide_key,
            listOf(
                "اضغط «افتح الإعداد» تحت؛ هتفتح صفحة الإعدادات جوه سكينة.",
                "تحت «المفتاح السري» اكتب 4 أرقام على الأقل تحبها.",
                "دوس «حفظ المفتاح»، وارجع هنا."
            ),
            null,
            emptyList()
        ),
        "notifications" to Guide(
            R.drawable.guide_notifications,
            listOf(
                "هتفتح شاشة إشعارات سكينة.",
                "شغّل مفتاح «الإشعارات» من فوق.",
                "لو سألك «السماح بالإشعارات؟»، دوس «سماح»."
            ),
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
            R.drawable.guide_exact,
            listOf(
                "هتفتح شاشة «التنبيهات والتذكيرات».",
                "شغّل «السماح بالتنبيهات الدقيقة»، أو دوس «السماح».",
                "ارجع هنا، والكارت هيقول «تم»."
            ),
            "على شاومي الاسم غالباً «التنبيهات والتذكيرات» جوه صفحة التطبيق نفسها.",
            listOf(
                AltName("أندرويد الأصلي", "التنبيهات والتذكيرات", "الإعدادات ثم التطبيقات ثم سكينة ثم التنبيهات والتذكيرات"),
                AltName("شاومي (MIUI وHyperOS)", "التنبيهات والتذكيرات أو المنبهات والتذكيرات", "إدارة التطبيقات ثم سكينة ثم التنبيهات والتذكيرات"),
                AltName("سامسونج (One UI)", "المنبهات والتذكيرات", "الإعدادات ثم التطبيقات ثم سكينة ثم المنبهات والتذكيرات"),
                AltName("أوبو (ColorOS)", "المنبهات والتذكيرات", "الإعدادات ثم إدارة التطبيقات ثم سكينة"),
                AltName("إنفينكس (XOS)", "المنبهات والتذكيرات", "الإعدادات ثم التطبيقات ثم سكينة")
            )
        ),
        "fullscreen" to Guide(
            // The same settings screen carries both switches, so both cards show
            // the one picture: the ring is on الإشعارات, the dashed mark is on
            // الإشعارات المنبثقة.
            R.drawable.guide_notifications,
            listOf(
                "هتفتح صفحة سكينة في إعدادات الموبايل.",
                "دوس على «إشعارات ملء الشاشة» (في بعض الهواتف تحت «التطبيقات الخاصة»).",
                "شغّل المفتاح، وارجع هنا."
            ),
            "لو مش لاقيها بالاسم ده على شاومي، دوّر جوه «إشعارات» التطبيق على «الإشعارات المنبثقة».",
            listOf(
                AltName("أندرويد 14 وما بعده", "إشعارات ملء الشاشة", "الإعدادات ثم التطبيقات ثم التطبيقات الخاصة ثم إشعارات ملء الشاشة"),
                AltName("شاومي (MIUI وHyperOS)", "الإشعارات المنبثقة", "إدارة التطبيقات ثم سكينة ثم الإشعارات"),
                AltName("سامسونج (One UI)", "إشعارات ملء الشاشة", "الإعدادات ثم التطبيقات ثم سكينة ثم الإشعارات"),
                AltName("أوبو (ColorOS)", "الإشعارات المنبثقة", "الإعدادات ثم إدارة التطبيقات ثم سكينة ثم الإشعارات"),
                AltName("إنفينكس (XOS)", "الإشعارات المنبثقة", "الإعدادات ثم التطبيقات ثم سكينة ثم الإشعارات")
            )
        ),
        "battery" to Guide(
            R.drawable.guide_battery,
            listOf(
                "هتفتح شاشة البطارية.",
                "اختار «بدون قيود» (اسمها في سامسونج «غير مقيد»).",
                "لو ظهرت نافذة تأكيد، دوس «سماح»."
            ),
            "على شاومي: «موفر البطارية» ثم «بدون قيود»، وفعّل «التشغيل التلقائي» لو موجودة.",
            listOf(
                AltName("أندرويد الأصلي", "بدون قيود", "الإعدادات ثم التطبيقات ثم سكينة ثم البطارية"),
                AltName("شاومي (MIUI وHyperOS)", "بدون قيود", "إدارة التطبيقات ثم سكينة ثم موفر البطارية (أو «البطارية» في HyperOS)"),
                AltName("سامسونج (One UI)", "غير مقيد", "الإعدادات ثم التطبيقات ثم سكينة ثم البطارية"),
                AltName("أوبو (ColorOS)", "السماح بالتشغيل في الخلفية", "إدارة التطبيقات ثم سكينة ثم إدارة البطارية"),
                AltName("إنفينكس (XOS)", "بدون قيود", "التطبيقات ثم سكينة ثم البطارية")
            )
        ),
        "pinning" to Guide(
            R.drawable.guide_pinning,
            listOf(
                "هتفتح إعدادات الموبايل. دوّر على «قفل المهام».",
                "شغّله. الأندرويد الأصلي اسمه «تثبيت الشاشة».",
                "أول قفل هيظهرلك سؤال «تثبيت التطبيق؟»، دوس «تثبيت»."
            ),
            "على شاومي الاسم «قفل المهام»، وغالباً تحت «كلمات المرور والأمان».",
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
                                        item.rejected -> "مرفوض"
                                        item.unverifiable -> "أول قفل"
                                        item.byWord -> "بكلمتك"
                                        item.done -> "تم"
                                        else -> "مطلوب"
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
                                    "لسه مقفول. لو الشاشة اللي فتحت عندك مختلفة عن الصورة، دوس «مش لاقيها؟» تحت."
                                else "لسه مش محفوظ. كمّل الخطوات اللي تحت وارجع.",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                        }

                        if (guide != null) {
                            // The pictures are phone screenshots, so they are shown
                            // as a phone: portrait, centred, nothing stretched.
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f))
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(guide.diagram),
                                    contentDescription = "صورة توضّح المكان اللي تدوس عليه",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .height(360.dp)
                                        .aspectRatio(9f / 16f)
                                        .clip(RoundedCornerShape(16.dp))
                                )
                            }

                            Row(
                                Modifier.fillMaxWidth().clickable {
                                    onToggleSteps()
                                },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    if (open) "إخفاء الخطوات" else "إزاي؟",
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
                                    "${guide.steps.size} خطوات",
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
                                                step,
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
                                                guide.vendorHint,
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(12.dp)
                                            )
                                        }
                                    }
                                    if (guide.alternatives.isNotEmpty()) {
                                        Text(
                                            "مش لاقيها؟",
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
                                    "مش لاقيها؟",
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
                                    "أنا مفعّلها، كمّل",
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
                                if (item.done) "تم" else "افتح الإعداد",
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
            ScreenTitle("جهّز هاتفك", "كل بند مرة واحدة، وبعدها سيبها تعمل")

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
                        else "$ready من ${items.size} جاهزة. تحت كل بند صورة تقول لك تدوس فين.",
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
        ScreenTitle("مش لاقيها؟", title)
        Text(
            "الأسماء بتختلف من هاتف لهاتف. الاسم اللي في الكارت هو اللي على أغلب الأجهزة، ولو مش موجود عندك دوّر على الأسماء اللي تحت.",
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
                "رجوع",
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
