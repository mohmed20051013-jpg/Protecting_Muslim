package com.sakina.app

import androidx.compose.material3.Surface
import androidx.compose.foundation.clickable
import androidx.compose.material3.TextButton
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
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

            // The city comes first, because the whole year of times is downloaded for
            // it and the qibla is measured from it: one choice, one source of truth.
            OnboardCityStep()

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
                    if (adminActive) stringResource(R.string.admin_on) else stringResource(R.string.admin_title),
                    color = CreamSoft,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    if (adminActive) {
                        stringResource(R.string.admin_body_on)
                    } else {
                        stringResource(R.string.admin_body_off)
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
                                    context.getString(R.string.admin_explanation)
                                )
                            runCatching { context.startActivity(request) }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GoldBright,
                            contentColor = Ink
                        ),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text(stringResource(R.string.admin_button), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        stringResource(R.string.admin_miui_note),
                        color = Mist,
                        fontSize = 11.sp,
                        lineHeight = 18.sp
                    )
                    if (adminTried && !adminActive) {
                        Text(
                            stringResource(R.string.admin_rejected),
                            color = WarmAmber,
                            fontSize = 11.sp,
                            lineHeight = 18.sp
                        )
                    }
                } else {
                    Text(stringResource(R.string.admin_nothing), color = Mist, fontSize = 11.sp)
                }
            }

            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.secret_title), color = CreamSoft, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(
                stringResource(R.string.secret_body),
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
                        key.length < 4 -> error = context.getString(R.string.key_error_short)
                        key != confirm -> error = context.getString(R.string.key_error_mismatch)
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
                Text(stringResource(R.string.key_save), fontSize = 16.sp, fontWeight = FontWeight.Bold)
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
        label = { Text(stringResource(R.string.onboard_key_field)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        visualTransformation = PasswordVisualTransformation(),
        colors = colours,
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = confirm,
        onValueChange = onConfirm,
        label = { Text(stringResource(R.string.onboard_key_confirm)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        visualTransformation = PasswordVisualTransformation(),
        colors = colours,
        modifier = Modifier.fillMaxWidth()
    )
}

/**
 * The city step: what the whole year of prayer times is downloaded for, and the place
 * the qibla is measured from. It writes the same stored place the prayer-times picker
 * writes, marked as chosen, so nothing later overrides it with a stale default.
 */
@Composable
private fun OnboardCityStep() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val current = remember(PrayerSettings.revision.intValue) { PrayerSettings.read(context) }
    var query by remember { mutableStateOf("") }
    var hits by remember { mutableStateOf<List<PlaceSearch.Hit>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(GoldBright.copy(alpha = 0.10f))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            stringResource(R.string.onboard_city_title),
            color = GoldBright,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            stringResource(R.string.onboard_city_body),
            color = CreamSoft.copy(alpha = 0.85f),
            fontSize = 12.sp
        )
        Text(
            stringResource(R.string.onboard_city_now, current.label),
            color = CreamSoft,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = { text ->
                    query = text
                    if (text.trim().length >= 2) {
                        busy = true
                        scope.launch {
                            val found = withContext(Dispatchers.IO) { PlaceSearch.find(context, text) }
                            hits = found
                            busy = false
                        }
                    } else hits = emptyList()
                },
                label = { Text(stringResource(R.string.onboard_city_field)) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        if (busy) {
            Text(stringResource(R.string.onboard_city_searching), color = CreamSoft.copy(alpha = 0.7f), fontSize = 11.sp)
        }
        hits.take(5).forEach { hit ->
            Surface(
                color = CreamSoft.copy(alpha = 0.12f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().clickable {
                    PrayerSettings.saveLocation(
                        context, hit.latitude, hit.longitude, hit.label, PrayerSettings.PICKED
                    )
                    PrayerCalendar.ensure(context)
                    Scheduler.scheduleAll(context)
                    query = ""
                    hits = emptyList()
                }
            ) {
                Text(
                    hit.label,
                    color = CreamSoft,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }
        }
        TextButton(
            onClick = {
                PrayerSettings.lastKnown(context)?.let { fix ->
                    PrayerSettings.saveLocation(
                        context, fix.first, fix.second,
                        context.getString(R.string.prayer_my_location), PrayerSettings.FROM_FIX
                    )
                    PrayerCalendar.ensure(context)
                    Scheduler.scheduleAll(context)
                }
            }
        ) { Text(stringResource(R.string.prayer_use_my_location), color = GoldBright, fontSize = 12.sp) }
    }
}

/** The city step on its own, with a place already chosen, for the promo frame. */
@Composable
internal fun SnapshotOnboardCity(dark: Boolean = true) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Forest, Ink)))
            .padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        OnboardCityStep()
    }
}
