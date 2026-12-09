package com.sakina.app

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The first minute with the app: what it does, what it never does, and the one
 * thing it needs from the owner before it can ever lock the phone: a secret key
 * of their own. There is no default key, so nothing on this screen can open a lock.
 */
@Composable
internal fun OnboardingScreen(onStart: () -> Unit) {
    val context = LocalContext.current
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
                    Text("سَكِينَة", color = CreamSoft, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                    Text("وقتك لله، وهاتفك ينتظر", color = GoldBright, fontSize = 13.sp)
                }
            }

            OnboardingPoint(
                "حماية وقت الصلاة",
                "تنبيه هادئ قبل الأذان، ثم شاشة سكينة بدل التمرير حتى تنتهي الصلاة."
            )
            OnboardingPoint(
                "مواقيت تعمل بدون إنترنت",
                "تُنزّل سنة كاملة لمدينتك مرة واحدة، ويبقى الحساب على الهاتف لو انقطعت الشبكة."
            )
            OnboardingPoint(
                "مكانك يبقى عندك",
                "لا حساب ولا إعلانات ولا تتبّع. اسم مدينتك يُرسل مرة للتنزيل، ثم لا شيء."
            )
            OnboardingPoint(
                "لا تُغلق هاتفك أبداً",
                "المكالمات والطوارئ تبقى متاحة، والوقت ينتهي وحده، والخروج بمفتاحك السري وحده."
            )

            Spacer(Modifier.height(4.dp))
            Text("اختر مفتاحك السري", color = CreamSoft, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(
                "هو وحده الذي يفتح شاشة الحماية إن احتجت. لا يوجد مفتاح افتراضي، ولا يمكن قراءته بعد الحفظ، فلا تنسه.",
                color = Mist,
                fontSize = 12.sp,
                lineHeight = 20.sp
            )
            OutlinedTextField(
                value = key,
                onValueChange = { key = it.filter(Char::isDigit).take(8); error = "" },
                label = { Text("المفتاح") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = confirm,
                onValueChange = { confirm = it.filter(Char::isDigit).take(8); error = "" },
                label = { Text("أعد كتابة المفتاح") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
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
