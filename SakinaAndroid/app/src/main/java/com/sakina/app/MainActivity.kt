package com.sakina.app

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
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import java.time.LocalDate

private val Forest = Color(0xFF174638)
private val Leaf = Color(0xFF47765B)
private val Cream = Color(0xFFF4F0E4)
private val Gold = Color(0xFFC9A85C)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) {
            ActivityCompat.requestPermissions(this, arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 55)
        }
        PrayerCalendar.ensure(this)
        Scheduler.scheduleAll(this)
        setContent { SakinaHome(this) }
    }
}

@Composable
private fun SakinaHome(activity: MainActivity) {
    val prefs = activity.getSharedPreferences("sakina", Context.MODE_PRIVATE)
    var prayerEnabled by remember { mutableStateOf(prefs.getBoolean("prayer_enabled", true)) }
    var nightEnabled by remember { mutableStateOf(prefs.getBoolean("night_enabled", true)) }
    var status by remember { mutableStateOf("") }
    var exitPin by remember { mutableStateOf("") }
    var before by remember { mutableStateOf(prefs.getInt("before_adhan", ScheduleRules.DEFAULT_BEFORE_ADHAN_MIN).toString()) }
    var iqama by remember { mutableStateOf(prefs.getInt("iqama_delay", ScheduleRules.DEFAULT_IQAMA_DELAY_MIN).toString()) }
    var duration by remember { mutableStateOf(prefs.getInt("prayer_duration", ScheduleRules.DEFAULT_PRAYER_DURATION_MIN).toString()) }
    var after by remember { mutableStateOf(prefs.getInt("after_prayer", ScheduleRules.DEFAULT_AFTER_PRAYER_MIN).toString()) }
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

    MaterialTheme(colorScheme = lightColorScheme(primary = Forest, secondary = Gold, background = Cream, surface = Color.White)) {
        Surface(Modifier.fillMaxSize(), color = Cream) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(
                    Modifier.fillMaxWidth().background(Forest, RoundedCornerShape(26.dp)).padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("☾", color = Gold, style = MaterialTheme.typography.displaySmall)
                    Text("سَكِينَة", color = Color.White, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                    Text("وقتك لله، وهاتفك ينتظر", color = Color(0xFFE6E0CF))
                    Spacer(Modifier.height(8.dp))
                    Text("المنصورة · مصر", color = Gold, fontWeight = FontWeight.SemiBold)
                    Text("Africa/Cairo · حساب محلي دون إنترنت", color = Color(0xFFE6E0CF), style = MaterialTheme.typography.labelSmall)
                }

                SectionTitle("مواقيت الصلاة اليوم")
                CardBlock {
                    PrayerRow("الفجر", times.fajr)
                    PrayerRow("الشروق", times.sunrise)
                    PrayerRow("الظهر", times.dhuhr)
                    PrayerRow("العصر", times.asr)
                    PrayerRow("المغرب", times.maghrib)
                    PrayerRow("العشاء", times.isha)
                }

                SectionTitle("أنظمة الحماية")
                SettingSwitch("الحماية وقت الصلاة", "تبدأ قبل الأذان بـ5 دقائق وتنتهي بعده بـ30 دقيقة افتراضياً", prayerEnabled) {
                    prayerEnabled = it
                    prefs.edit().putBoolean("prayer_enabled", it).apply()
                    Scheduler.scheduleAll(activity)
                    status = if (it) "تم تشغيل حماية الصلاة." else "تم إيقاف حماية الصلاة."
                }
                SettingSwitch("المجاهدة الليلية", "تنبيه 10:30 مساءً، 40 دقيقة متاحة، ثم الحماية 11:10 مساءً حتى 11:59 صباحاً", nightEnabled) {
                    nightEnabled = it
                    prefs.edit().putBoolean("night_enabled", it).apply()
                    Scheduler.scheduleAll(activity)
                    status = if (it) "تم تشغيل المجاهدة الليلية اليومية." else "تم إيقاف المجاهدة الليلية."
                }

                SectionTitle("تخصيص وقت الصلاة")
                CardBlock {
                    NumberSetting("قبل الأذان بدقائق", before, { before = it })
                    NumberSetting("من الأذان إلى الإقامة", iqama, { iqama = it })
                    NumberSetting("مدة الصلاة بالدقائق", duration, { duration = it })
                    NumberSetting("بعد الصلاة بالدقائق", after, { after = it })
                    Button(onClick = {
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
                    }, modifier = Modifier.fillMaxWidth()) { Text("حفظ مدد الصلاة") }
                    Text("الإعداد الافتراضي: 5 قبل الأذان + 10 للإقامة + 15 للصلاة + 5 بعدها.", color = Color.DarkGray, style = MaterialTheme.typography.bodySmall)
                }

                SectionTitle("قوة الحماية")
                CardBlock {
                    StatusLine("مسؤول الجهاز", if (isOwner) "مالك الجهاز مفعّل" else if (isAdmin) "مسؤول جهاز عادي فقط" else "غير مفعّل", isOwner)
                    StatusLine("التنبيهات الدقيقة", if (exactAllowed) "مسموح" else "يحتاج إذناً من الإعدادات", exactAllowed)
                    StatusLine("استثناء توفير البطارية", if (batteryExempt) "مسموح" else "غير مفعّل", batteryExempt)
                    Text(
                        "مهم: تفعيل مسؤول الجهاز العادي لا يساوي Device Owner. أقوى وضع تقييد (Lock Task/Kiosk) لا يعمل إلا بعد تعيين سكينة مالكاً للجهاز من إعداد الجهاز أو ADB. لا يمكن للتطبيق منح نفسه هذه الصلاحية.",
                        color = Color(0xFF6B4F20), style = MaterialTheme.typography.bodySmall
                    )
                    Button(onClick = {
                        if (!isAdmin) {
                            val request = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                                .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin)
                                .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, "يستخدم سكينة إدارة وضع التركيز الذي تختاره أنت.")
                            activity.startActivity(request)
                        } else if (isOwner) {
                            try {
                                val dialIntent = Intent(Intent.ACTION_DIAL)
                                val dialer = activity.packageManager.resolveActivity(dialIntent, 0)?.activityInfo?.packageName
                                val allowed = mutableSetOf(activity.packageName)
                                if (!dialer.isNullOrBlank()) allowed.add(dialer)
                                dpm.setLockTaskPackages(admin, allowed.toTypedArray())
                                if (Build.VERSION.SDK_INT >= 28) dpm.setLockTaskFeatures(admin, DevicePolicyManager.LOCK_TASK_FEATURE_NONE)
                                status = "تم تجهيز وضع الحماية المقيد."
                            } catch (e: Exception) {
                                status = "تعذر تجهيز الوضع المقيد: ${e.localizedMessage ?: "خطأ غير معروف"}"
                            }
                        } else {
                            status = "تم تفعيل مسؤول الجهاز، لكن وضع Device Owner يحتاج إعداداً خارج التطبيق. راجع دليل الإعداد."
                        }
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (isOwner) "تجهيز وضع الحماية القوي" else if (isAdmin) "فحص وضع الحماية" else "تفعيل مسؤول الجهاز")
                    }
                    OutlinedButton(onClick = {
                        Scheduler.scheduleAll(activity)
                        refresh++
                        status = "تم تحديث جدول المواعيد للأيام القادمة."
                    }, modifier = Modifier.fillMaxWidth()) { Text("تحديث جدول المواعيد") }
                    if (Build.VERSION.SDK_INT >= 31 && !exactAllowed) {
                        OutlinedButton(onClick = {
                            activity.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).setData(Uri.parse("package:${activity.packageName}")))
                        }, modifier = Modifier.fillMaxWidth()) { Text("السماح بالتنبيهات الدقيقة") }
                    }
                    if (Build.VERSION.SDK_INT >= 34) {
                        OutlinedButton(onClick = {
                            activity.startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).setData(Uri.parse("package:${activity.packageName}")))
                        }, modifier = Modifier.fillMaxWidth()) { Text("السماح بشاشة التنبيه الكاملة") }
                    }
                    if (!batteryExempt) {
                        OutlinedButton(onClick = {
                            runCatching {
                                activity.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).setData(Uri.parse("package:${activity.packageName}")))
                            }.onFailure { status = "افتح إعدادات البطارية يدوياً واسمح لسكينة بالعمل في الخلفية." }
                        }, modifier = Modifier.fillMaxWidth()) { Text("السماح بالعمل دون قيود البطارية") }
                    }
                    OutlinedTextField(
                        value = exitPin,
                        onValueChange = { exitPin = it.filter(Char::isDigit).take(8) },
                        label = { Text("رمز الخروج الاحتياطي") },
                        supportingText = { Text("اكتب مفتاحاً جديداً من 4 أرقام على الأقل. يُحفظ مشفّراً ولا يمكن قراءته بعد ذلك.") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(onClick = {
                        if (exitPin.length < 4) status = "اجعل المفتاح 4 أرقام على الأقل."
                        else {
                            SecretKey.save(activity, exitPin)
                            exitPin = ""
                            status = "تم حفظ المفتاح السري."
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text("حفظ رمز الخروج") }
                    if (status.isNotBlank()) Text(status, color = Leaf, style = MaterialTheme.typography.bodySmall)
                }

                CardBlock {
                    Text("جدول المواقيت", color = Forest, fontWeight = FontWeight.Bold)
                    Text("يُنشئ التطبيق تقويماً محلياً لمدة 731 يوماً، ويعيد جدولة التنبيهات المتحركة للأيام الـ16 القادمة. يعتمد على منطقة Africa/Cairo لتغييرات التوقيت الصيفي والشتوي المسجلة في Android.", style = MaterialTheme.typography.bodySmall)
                    Text("تنبيه: الحساب الفلكي تقديري وفق زوايا 19.5° للفجر و17.5° للعشاء، والعصر قياسي. قارنه بتقويم مسجدك؛ لا يوجد توقيت إقامة موحد لكل مساجد المنصورة.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF765C2E))
                }
                Text("سكينة 1.0.0 · Android 8 وما بعده", color = Color.Gray, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, color = Forest, fontWeight = FontWeight.Bold)
}

@Composable private fun CardBlock(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(18.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp), content = content)
}

@Composable private fun PrayerRow(name: String, minute: Int) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(name, color = Forest, fontWeight = FontWeight.Medium)
        Text(PrayerCalculator.label(minute), color = Color(0xFF333333), fontWeight = FontWeight.SemiBold)
    }
}

@Composable private fun SettingSwitch(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(18.dp)).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Forest, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable private fun NumberSetting(label: String, value: String, onValue: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = { onValue(it.filter(Char::isDigit).take(3)) },
        label = { Text(label) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true, modifier = Modifier.fillMaxWidth()
    )
}

@Composable private fun StatusLine(label: String, value: String, ok: Boolean) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Forest)
        Text(value, color = if (ok) Leaf else Color(0xFF9A6A20), fontWeight = FontWeight.SemiBold)
    }
}
