package com.sakina.app

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

/**
 * The first minute with the app: what it does, what it never does, and the one
 * thing it needs from the owner before it can ever lock the phone: a secret key
 * of their own. There is no default key, so nothing on this screen can open a lock.
 */
@Composable
internal fun OnboardingScreen(onStart: () -> Unit) {
    val context = LocalContext.current
    // Device admin is what lets the lock hold the screen at all, so it is offered
    // here on the first screen rather than buried in settings. It is re-read when
    // he comes back from the system dialog, and it is never shown as a dead step
    // once it is already on.
    val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    val admin = ComponentName(context, SakinaAdminReceiver::class.java)
    var adminActive by remember { mutableStateOf(dpm.isAdminActive(admin)) }
    var adminTried by remember { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) adminActive = dpm.isAdminActive(admin)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var key by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    val ready = key.length >= 4 && key == confirm
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Forest, Ink)))
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(R.drawable.sakina_mark),
                    contentDescription = null,
                    modifier = Modifier.size(64.dp).clip(RoundedCornerShape(21.dp)),
                    contentScale = ContentScale.Crop
                )
                Spacer(Modifier.size(16.dp))
                Column {
                    Text(stringResource(R.string.onboard_name), color = CreamSoft, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.onboard_tagline), color = GoldBright, fontSize = 13.sp)
                }
            }

            OnboardingPoint(
                stringResource(R.string.onboard_1_title),
                stringResource(R.string.onboard_1_body)
            )
            OnboardingPoint(
                stringResource(R.string.onboard_2_title),
                stringResource(R.string.onboard_2_body)
            )
            OnboardingPoint(
                stringResource(R.string.onboard_3_title),
                stringResource(R.string.onboard_3_body)
            )
            OnboardingPoint(
                stringResource(R.string.onboard_4_title),
                stringResource(R.string.onboard_4_body)
            )

            // The one step the app cannot take for him.
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (adminActive) Leaf.copy(alpha = 0.20f) else GoldBright.copy(alpha = 0.10f))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    if (adminActive) "مسؤول الجهاز: مفعّل" else "مسؤول الجهاز",
                    color = CreamSoft,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    if (adminActive) {
                        "تم. سكينة تقدر تحمي وقت الصلاة وتقفل الشاشة، ومن غيره الحماية أضعف."
                    } else {
                        "بيه سكينة تقدر تقفل الشاشة في وقت الصلاة، وتمنع غلقها من الإعدادات. المكالمات والطوارئ تفضل متاحة في كل الأحوال، والوقت بينتهي لوحده."
                    },
                    color = Mist,
                    fontSize = 12.sp,
                    lineHeight = 20.sp
                )
                if (!adminActive) {
                    Button(
                        onClick = {
                            adminTried = true
                            val request = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                                .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin)
                                .putExtra(
                                    DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                                    "سكينة تستخدم مسؤول الجهاز لوضع الحماية اللي تختاره أنت. المكالمات تبقى متاحة والوقت بينتهي لوحده."
                                )
                            runCatching { context.startActivity(request) }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GoldBright,
                            contentColor = Ink
                        ),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("تفعيل مسؤول الجهاز", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "على شاومي (MIUI) النظام بيطلع رسالة تحذير، اقبلها. لو الرسالة مختفتش، افتح الإعدادات ← كلمة المرور والأمان ← مسؤولو الجهاز ← سكينة.",
                        color = Mist,
                        fontSize = 11.sp,
                        lineHeight = 18.sp
                    )
                    if (adminTried && !adminActive) {
                        Text(
                            "لو لسه مكتوب مش مفعّل، يبقى النظام رفض الطلب؛ جرّب من الإعدادات في نفس المسار اللي فوق.",
                            color = WarmAmber,
                            fontSize = 11.sp,
                            lineHeight = 18.sp
                        )
                    }
                } else {
                    Text("مفيش حاجة تتعمل هنا.", color = Mist, fontSize = 11.sp)
                }
            }

            Spacer(Modifier.height(4.dp))
            Text("اختر مفتاحك السري", color = CreamSoft, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(
                "هو وحده الذي يفتح شاشة الحماية إن احتجت. لا يوجد مفتاح افتراضي، ولا يمكن قراءته بعد الحفظ، فلا تنسه.",
                color = Mist,
                fontSize = 12.sp,
                lineHeight = 20.sp
            )
            SecretKeyFields(
                key = key,
                confirm = confirm,
                onKey = { key = it.filter(Char::isDigit).take(8); error = "" },
                onConfirm = { confirm = it.filter(Char::isDigit).take(8); error = "" }
            )
            if (error.isNotEmpty()) {
                Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            }
            Button(
                onClick = {
                    when {
                        key.length < 4 -> error = "المفتاح 4 أرقام على الأقل."
                        key != confirm -> error = "المفتاحان غير متطابقين."
                        else -> {
                            SecretKey.save(context, key)
                            onStart()
                        }
                    }
                },
                enabled = ready,
                colors = ButtonDefaults.buttonColors(
                    containerColor = GoldBright,
                    contentColor = Ink,
                    disabledContainerColor = GoldBright.copy(alpha = 0.35f),
                    disabledContentColor = Ink.copy(alpha = 0.6f)
                ),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text("احفظ المفتاح وابدأ", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun OnboardingPoint(title: String, body: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier
                .padding(top = 7.dp)
                .size(8.dp)
                .clip(RoundedCornerShape(50))
                .background(GoldBright)
        )
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = CreamSoft, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(body, color = Mist, fontSize = 13.sp, lineHeight = 22.sp)
        }
    }
}

/**
 * The two key fields. Their colours are set here and not left to the theme: on
 * this dark screen the inherited pair came out dark on dark, so he typed and saw
 * nothing. The text, the mask dots, the cursor and the label are all named here.
 */
@Composable
internal fun SecretKeyFields(
    key: String,
    confirm: String,
    onKey: (String) -> Unit,
    onConfirm: (String) -> Unit
) {
    val colours = OutlinedTextFieldDefaults.colors(
        focusedTextColor = CreamSoft,
        unfocusedTextColor = CreamSoft,
        focusedContainerColor = androidx.compose.ui.graphics.Color.Transparent,
        unfocusedContainerColor = androidx.compose.ui.graphics.Color.Transparent,
        cursorColor = GoldBright,
        focusedLabelColor = GoldBright,
        unfocusedLabelColor = Mist,
        focusedBorderColor = GoldBright,
        unfocusedBorderColor = Mist.copy(alpha = 0.5f),
        focusedSupportingTextColor = Mist,
        unfocusedSupportingTextColor = Mist
    )
    OutlinedTextField(
        value = key,
        onValueChange = onKey,
        label = { Text("المفتاح") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        visualTransformation = PasswordVisualTransformation(),
        colors = colours,
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = confirm,
        onValueChange = onConfirm,
        label = { Text("أعد كتابة المفتاح") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        visualTransformation = PasswordVisualTransformation(),
        colors = colours,
        modifier = Modifier.fillMaxWidth()
    )
}
