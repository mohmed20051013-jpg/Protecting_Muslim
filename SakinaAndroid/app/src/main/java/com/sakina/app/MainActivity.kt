package com.sakina.app

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.view.WindowCompat
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.util.Locale

private val Forest = Color(0xFF174638)
private val Leaf = Color(0xFF47765B)
private val Cream = Color(0xFFF4F0E4)
private val Gold = Color(0xFFC9A85C)
private val Ink = Color(0xFF0F2A22)
private val GoldBright = Color(0xFFD8BD76)
private val CreamSoft = Color(0xFFF1ECDF)
private val Mist = Color(0xFFAFC7BA)

private enum class Screen { HOME, ADHKAR, SETTINGS }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                55
            )
        }
        PrayerCalendar.ensure(this)
        Scheduler.scheduleAll(this)
        setContent { SakinaApp(this) }
    }
}

@Composable
private fun SakinaApp(activity: MainActivity) {
    val dark = isSystemInDarkTheme()
    val colors = if (dark) darkColorScheme(
        primary = GoldBright,
        onPrimary = Ink,
        secondary = Gold,
        background = Ink,
        onBackground = CreamSoft,
        surface = Color(0xFF173D32),
        onSurface = CreamSoft,
        surfaceVariant = Color(0xFF1E4A3D),
        onSurfaceVariant = Color(0xFFC9D6CC)
    ) else lightColorScheme(
        primary = Forest,
        onPrimary = Color.White,
        secondary = Gold,
        background = Cream,
        onBackground = Color(0xFF1B1B1B),
        surface = Color.White,
        onSurface = Color(0xFF1B1B1B),
        surfaceVariant = Color(0xFFEDE7D8),
        onSurfaceVariant = Color(0xFF4A4A4A)
    )
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        window.statusBarColor = if (dark) Ink.toArgb() else Cream.toArgb()
        window.navigationBarColor = if (dark) Ink.toArgb() else Cream.toArgb()
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !dark
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(colorScheme = colors) {
            var screen by remember { mutableStateOf(Screen.HOME) }
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                when (screen) {
                    Screen.HOME -> HomeScreen(
                        activity = activity,
                        onAdhkar = { screen = Screen.ADHKAR },
                        onSettings = { screen = Screen.SETTINGS }
                    )
                    Screen.ADHKAR -> AdhkarScreen { screen = Screen.HOME }
                    Screen.SETTINGS -> SettingsScreen(activity) { screen = Screen.HOME }
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(activity: MainActivity, onAdhkar: () -> Unit, onSettings: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000L)
        }
    }
    val tick = now / 60_000L
    val times = remember(tick) { PrayerCalendar.get(activity, LocalDate.now(PrayerCalculator.zone)) }
    val next = remember(tick) { SchedulePlan.upcoming(activity, now) }
    val streak = remember(tick) { Commitment.streak(activity) }
    val total = remember(tick) { Commitment.total(activity) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        HeaderCard(PrayerSettings.read(activity).label)
        NextWindowCard(next, now)

        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("مواقيت اليوم", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                PrayerRow("الفجر", times.fajr, MaterialTheme.colorScheme.onSurface)
                PrayerRow("الشروق", times.sunrise, MaterialTheme.colorScheme.onSurfaceVariant)
                PrayerRow("الظهر", times.dhuhr, MaterialTheme.colorScheme.onSurface)
                PrayerRow("العصر", times.asr, MaterialTheme.colorScheme.onSurface)
                PrayerRow("المغرب", times.maghrib, MaterialTheme.colorScheme.onSurface)
                PrayerRow("العشاء", times.isha, MaterialTheme.colorScheme.onSurface)
            }
        }

        Surface(
            color = Forest,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("أيام الالتزام", fontSize = 13.sp, color = CreamSoft)
                    Text(
                        if (streak == 0) "ابدأ اليوم" else "$streak يوم متواصل",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = GoldBright
                    )
                }
                Text("$total يوم إجمالاً", fontSize = 12.sp, color = Mist)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile("الأذكار", "بعد الصلاة وقبل النوم", Modifier.weight(1f), onAdhkar)
            Tile("الإعدادات", "الأوقات والمفتاح السري", Modifier.weight(1f), onSettings)
        }

        Text(
            "الحساب فلكي على الجهاز: الفجر 19.5° والعشاء 17.5° (الهيئة المصرية العامة للمساحة). قارنه بتقويم مسجدك.",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun HeaderCard(place: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Forest, Ink)), RoundedCornerShape(28.dp))
            .padding(22.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(R.drawable.sakina_mark),
                contentDescription = null,
                modifier = Modifier.size(62.dp).clip(RoundedCornerShape(20.dp)),
                contentScale = ContentScale.Crop
            )
            Spacer(Modifier.width(14.dp))
            Column {
                Text("سَكِينَة", color = CreamSoft, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Text("وقتك لله، وهاتفك ينتظر", color = GoldBright, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(place, color = CreamSoft, fontSize = 13.sp)
        Text("مواقيت محسوبة على الجهاز دون إنترنت", color = Mist, fontSize = 11.sp)
    }
}

@Composable
private fun NextWindowCard(window: SchedulePlan.Window?, now: Long) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("الحماية القادمة", fontSize = 13.sp, color = MaterialTheme.colorScheme.secondary)
            if (window == null) {
                Text(
                    "لا توجد فترة حماية مجدولة. فعّلها من الإعدادات.",
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            } else {
                Text(window.label, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                val running = window.isRunning(now)
                Text(
                    if (running) "جارية الآن · يتبقى " + shortSpan(window.endAt - now)
                    else "تبدأ بعد " + shortSpan(window.startAt - now),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    clockOf(window.startAt) + " — " + clockOf(window.endAt),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun Tile(title: String, subtitle: String, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
        tonalElevation = 2.dp,
        modifier = modifier.clickable { onClick() }
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PrayerRow(name: String, minute: Int, color: Color) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(name, color = color, fontSize = 14.sp)
        Text(PrayerCalculator.label(minute), color = color, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun AdhkarScreen(onBack: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenHeader("الأذكار", onBack)
        GroupTitle("أذكار بعد السلام من الصلاة")
        Adhkar.afterPrayer.forEach { DhikrCard(it) }
        GroupTitle("أذكار النوم")
        Adhkar.beforeSleep.forEach { DhikrCard(it) }
        Text(
            "المصدر: حصن المسلم، سعيد بن علي بن وهف القحطاني، من الموقع الرسمي hisnmuslim.com (بابا الأذكار بعد السلام من الصلاة وأذكار النوم).",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun DhikrCard(dhikr: Adhkar.Dhikr) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                dhikr.text,
                fontSize = 18.sp,
                lineHeight = 32.sp,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Start
            )
            if (dhikr.repeat > 1) {
                Text(
                    "تُكرَّر ${dhikr.repeat} مرة",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}

@Composable
private fun GroupTitle(text: String) {
    Text(text, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun ScreenHeader(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onBack) { Text("رجوع") }
        Spacer(Modifier.width(6.dp))
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun SettingsScreen(activity: MainActivity, onBack: () -> Unit) {
    val prefs = activity.getSharedPreferences("sakina", Context.MODE_PRIVATE)
    var prayerEnabled by remember { mutableStateOf(prefs.getBoolean("prayer_enabled", true)) }
    var nightEnabled by remember { mutableStateOf(prefs.getBoolean("night_enabled", true)) }
    var status by remember { mutableStateOf("") }
    var before by remember { mutableStateOf(prefs.getInt("before_adhan", ScheduleRules.DEFAULT_BEFORE_ADHAN_MIN).toString()) }
    var iqama by remember { mutableStateOf(prefs.getInt("iqama_delay", ScheduleRules.DEFAULT_IQAMA_DELAY_MIN).toString()) }
    var duration by remember { mutableStateOf(prefs.getInt("prayer_duration", ScheduleRules.DEFAULT_PRAYER_DURATION_MIN).toString()) }
    var after by remember { mutableStateOf(prefs.getInt("after_prayer", ScheduleRules.DEFAULT_AFTER_PRAYER_MIN).toString()) }
    var key by remember { mutableStateOf("") }
    var refresh by remember { mutableIntStateOf(0) }
    val times = remember(refresh) { PrayerCalendar.get(activity, LocalDate.now(PrayerCalculator.zone)) }
    val dpm = activity.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    val admin = ComponentName(activity, SakinaAdminReceiver::class.java)
    val isOwner = dpm.isDeviceOwnerApp(activity.packageName)
    val isAdmin = dpm.isAdminActive(admin)
    val alarmManager = activity.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val exactAllowed = Build.VERSION.SDK_INT < 31 || alarmManager.canScheduleExactAlarms()
    val powerManager = activity.getSystemService(Context.POWER_SERVICE) as PowerManager
    val batteryExempt = powerManager.isIgnoringBatteryOptimizations(activity.packageName)

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScreenHeader("الإعدادات", onBack)

        SettingSwitch(
            "الحماية وقت الصلاة",
            "تبدأ قبل الأذان بـ5 دقائق وتنتهي بعده بـ30 دقيقة افتراضياً",
            prayerEnabled
        ) {
            prayerEnabled = it
            prefs.edit().putBoolean("prayer_enabled", it).apply()
            Scheduler.scheduleAll(activity)
            status = if (it) "تم تشغيل حماية الصلاة." else "تم إيقاف حماية الصلاة."
        }
        SettingSwitch(
            "المجاهدة الليلية",
            "تنبيه 10:30 مساءً، ثم الحماية 11:10 مساءً حتى 11:59 صباحاً",
            nightEnabled
        ) {
            nightEnabled = it
            prefs.edit().putBoolean("night_enabled", it).apply()
            Scheduler.scheduleAll(activity)
            status = if (it) "تم تشغيل المجاهدة الليلية." else "تم إيقاف المجاهدة الليلية."
        }

        Block {
            Text("تخصيص وقت الصلاة", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            NumberSetting("قبل الأذان بدقائق", before) { before = it }
            NumberSetting("من الأذان إلى الإقامة", iqama) { iqama = it }
            NumberSetting("مدة الصلاة بالدقائق", duration) { duration = it }
            NumberSetting("بعد الصلاة بالدقائق", after) { after = it }
            Button(
                onClick = {
                    val values = listOf(before, iqama, duration, after).map { it.toIntOrNull() }
                    if (values.any { it == null || it !in 0..180 }) {
                        status = "أدخل أرقاماً من 0 إلى 180 دقيقة."
                    } else {
                        prefs.edit()
                            .putInt("before_adhan", values[0]!!)
                            .putInt("iqama_delay", values[1]!!)
                            .putInt("prayer_duration", values[2]!!)
                            .putInt("after_prayer", values[3]!!)
                            .apply()
                        Scheduler.scheduleAll(activity)
                        status = "حُفظت المدد وأُعيدت جدولة المواعيد."
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("حفظ مدد الصلاة") }
        }

        Block {
            Text("المفتاح السري", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(
                if (SecretKey.isCustomised(activity)) "مفتاحك السري مخصص ومحفوظ مشفّراً."
                else "المفتاح الحالي هو 2580 الافتراضي. غيّره الآن.",
                fontSize = 12.sp,
                color = if (SecretKey.isCustomised(activity)) Leaf else Color(0xFF9A6A20)
            )
            OutlinedTextField(
                value = key,
                onValueChange = { key = it.filter(Char::isDigit).take(8) },
                label = { Text("مفتاح جديد") },
                supportingText = { Text("من 4 إلى 8 أرقام. لا يمكن قراءته بعد الحفظ.") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    if (key.length < 4) {
                        status = "اجعل المفتاح 4 أرقام على الأقل."
                    } else {
                        SecretKey.save(activity, key)
                        key = ""
                        status = "تم حفظ المفتاح السري."
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("حفظ المفتاح") }
        }

        Block {
            Text("قوة الحماية", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            StatusLine("مسؤول الجهاز", if (isOwner) "مالك الجهاز مفعّل" else if (isAdmin) "مسؤول جهاز عادي فقط" else "غير مفعّل", isOwner)
            StatusLine("التنبيهات الدقيقة", if (exactAllowed) "مسموح" else "يحتاج إذناً", exactAllowed)
            StatusLine("استثناء البطارية", if (batteryExempt) "مسموح" else "غير مفعّل", batteryExempt)
            Text(
                "بدون صلاحية مالك الجهاز لا يستطيع أي تطبيق منع زر الهوم. سكينة تعيد نفسها للمقدمة خلال ثانية، والمكالمات تبقى متاحة، والوقت ينتهي وحده.",
                fontSize = 11.sp,
                color = Color(0xFF6B4F20)
            )
            Button(
                onClick = {
                    if (!isAdmin) {
                        val request = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                            .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin)
                            .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, "يستخدم سكينة إدارة وضع التركيز الذي تختاره أنت.")
                        activity.startActivity(request)
                    } else if (isOwner) {
                        try {
                            val dialer = activity.packageManager
                                .resolveActivity(Intent(Intent.ACTION_DIAL), 0)?.activityInfo?.packageName
                            val allowed = mutableSetOf(activity.packageName)
                            if (!dialer.isNullOrBlank()) allowed.add(dialer)
                            dpm.setLockTaskPackages(admin, allowed.toTypedArray())
                            if (Build.VERSION.SDK_INT >= 28) {
                                dpm.setLockTaskFeatures(admin, DevicePolicyManager.LOCK_TASK_FEATURE_NONE)
                            }
                            status = "تم تجهيز وضع الحماية المقيد."
                        } catch (e: Exception) {
                            status = "تعذر تجهيز الوضع المقيد: ${e.localizedMessage ?: "خطأ غير معروف"}"
                        }
                    } else {
                        status = "مسؤول الجهاز مفعّل، لكن الوضع المقيد يحتاج تعيين سكينة مالكاً للجهاز."
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isOwner) "تجهيز وضع الحماية القوي" else if (isAdmin) "فحص وضع الحماية" else "تفعيل مسؤول الجهاز")
            }
            OutlinedButton(
                onClick = {
                    Scheduler.scheduleAll(activity)
                    refresh++
                    status = "تم تحديث جدول المواعيد."
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("تحديث جدول المواعيد") }
            if (Build.VERSION.SDK_INT >= 31 && !exactAllowed) {
                OutlinedButton(
                    onClick = {
                        activity.startActivity(
                            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                                .setData(Uri.parse("package:${activity.packageName}"))
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("السماح بالتنبيهات الدقيقة") }
            }
            if (Build.VERSION.SDK_INT >= 34) {
                OutlinedButton(
                    onClick = {
                        activity.startActivity(
                            Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
                                .setData(Uri.parse("package:${activity.packageName}"))
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("السماح بشاشة التنبيه الكاملة") }
            }
            if (!batteryExempt) {
                OutlinedButton(
                    onClick = {
                        runCatching {
                            activity.startActivity(
                                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                                    .setData(Uri.parse("package:${activity.packageName}"))
                            )
                        }.onFailure { status = "افتح إعدادات البطارية يدوياً واسمح لسكينة بالعمل في الخلفية." }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("السماح بالعمل دون قيود البطارية") }
            }
        }

        Block {
            val place = PrayerSettings.read(activity)
            Text("الموقع وطريقة الحساب", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(
                place.label + " · " + String.format(Locale.US, "%.2f", place.latitude) + ", " +
                    String.format(Locale.US, "%.2f", place.longitude),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val locationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                if (granted) {
                    val fix = PrayerSettings.lastKnown(activity)
                    if (fix == null) {
                        status = "لم يصل موقع بعد. افتح التطبيق في مكان مكشوف وأعد المحاولة."
                    } else {
                        PrayerSettings.saveLocation(activity, fix.first, fix.second, "موقعي الحالي")
                        PrayerCalendar.ensure(activity)
                        Scheduler.scheduleAll(activity)
                        refresh++
                        status = "تم تحديث الموقع وإعادة حساب المواقيت."
                    }
                } else {
                    status = "بدون إذن الموقع يبقى الحساب على المنصورة."
                }
            }
            OutlinedButton(
                onClick = { locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION) },
                modifier = Modifier.fillMaxWidth()
            ) { Text("استخدم موقعي") }
            OutlinedButton(
                onClick = {
                    PrayerSettings.saveLocation(
                        activity, PrayerCalculator.LATITUDE, PrayerCalculator.LONGITUDE, PrayerSettings.DEFAULT_LABEL
                    )
                    PrayerCalendar.ensure(activity)
                    Scheduler.scheduleAll(activity)
                    refresh++
                    status = "رجعنا إلى حساب المنصورة."
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("رجوع إلى المنصورة") }
            PrayerCalculator.Method.entries.forEach { method ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            PrayerSettings.saveMethod(activity, method)
                            PrayerCalendar.ensure(activity)
                            Scheduler.scheduleAll(activity)
                            refresh++
                            status = "طريقة الحساب: " + method.arabic
                        }
                ) {
                    RadioButton(
                        selected = place.method == method,
                        onClick = {
                            PrayerSettings.saveMethod(activity, method)
                            PrayerCalendar.ensure(activity)
                            Scheduler.scheduleAll(activity)
                            refresh++
                            status = "طريقة الحساب: " + method.arabic
                        }
                    )
                    Text(method.arabic, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                }
            }
            Text(
                "الأوقات تُحسب على الجهاز بتوقيت القاهرة. لو غيّرت الموقع خارج مصر، غيّر المنطقة الزمنية للهاتف أيضاً.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Block {
            Text("مواقيت اليوم", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            PrayerRow("الفجر", times.fajr, MaterialTheme.colorScheme.onSurface)
            PrayerRow("الظهر", times.dhuhr, MaterialTheme.colorScheme.onSurface)
            PrayerRow("العصر", times.asr, MaterialTheme.colorScheme.onSurface)
            PrayerRow("المغرب", times.maghrib, MaterialTheme.colorScheme.onSurface)
            PrayerRow("العشاء", times.isha, MaterialTheme.colorScheme.onSurface)
        }

        if (status.isNotBlank()) {
            Text(status, fontSize = 12.sp, color = Leaf)
        }
        Text("سكينة 1.1.0 · Android 8 وما بعده", fontSize = 11.sp, color = Color.Gray)
    }
}

@Composable
private fun Block(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp), content = content)
    }
}

@Composable
private fun SettingSwitch(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = onChange)
        }
    }
}

@Composable
private fun NumberSetting(label: String, value: String, onValue: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { onValue(it.filter(Char::isDigit).take(3)) },
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun StatusLine(label: String, value: String, ok: Boolean) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (ok) Leaf else Color(0xFF9A6A20))
    }
}

private fun clockOf(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(PrayerCalculator.zone).toLocalTime().let {
        String.format(Locale.US, "%02d:%02d", it.hour, it.minute)
    }

private fun shortSpan(millis: Long): String {
    val seconds = (millis / 1000L).coerceAtLeast(0L)
    val hours = seconds / 3600L
    val minutes = (seconds % 3600L) / 60L
    val rest = seconds % 60L
    return if (hours > 0) String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, rest)
    else String.format(Locale.US, "%02d:%02d", minutes, rest)
}
