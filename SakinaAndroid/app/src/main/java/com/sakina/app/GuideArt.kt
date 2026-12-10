package com.sakina.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The how-to picture inside a readiness card, drawn as a phone screen instead of
 * shipped as a screenshot. Every word on it is a string resource, so the picture
 * follows the language the reader chose instead of being frozen in Arabic.
 *
 * The target row is marked with a ring around it, never with a drawn finger: a
 * hand in the picture is wrong on half the phones it is meant to help with.
 */
@Composable
internal fun MockPhone(kind: String, modifier: Modifier = Modifier) {
    val inApp = kind == "key"
    val bg = if (inApp) Color(0xFF0E1728) else Color(0xFFF5F6F8)
    val ink = if (inApp) Color(0xFFF3EFE4) else Color(0xFF171A1F)
    val soft = if (inApp) Color(0xFF9FB2CC) else Color(0xFF6C7480)
    val hair = if (inApp) Color(0xFF24314A) else Color(0xFFE3E6EB)
    val accent = if (inApp) Color(0xFF2FB59A) else Color(0xFF2F7FE0)
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
    ) {
        MockStatus(ink, soft)
        when (kind) {
            "key" -> MockKey(ink, soft, hair, accent)
            "notifications" -> MockSettings(
                title = stringResource(R.string.guide_mock_notif_title),
                ink = ink, soft = soft, hair = hair, accent = accent,
                rows = listOf(
                    MockRowData(stringResource(R.string.guide_mock_notif_row), stringResource(R.string.guide_mock_notif_row_sub), true, false),
                    MockRowData(stringResource(R.string.guide_mock_notif_lock), null, true, false),
                    MockRowData(stringResource(R.string.guide_mock_notif_popup), stringResource(R.string.guide_mock_notif_popup_sub), false, true)
                )
            )
            "exact" -> MockSettings(
                title = stringResource(R.string.guide_mock_exact_title),
                ink = ink, soft = soft, hair = hair, accent = accent,
                rows = listOf(
                    MockRowData(stringResource(R.string.guide_mock_exact_row), stringResource(R.string.guide_mock_exact_row_sub), false, true)
                )
            )
            "fullscreen" -> MockSettings(
                title = stringResource(R.string.guide_mock_notif_title),
                ink = ink, soft = soft, hair = hair, accent = accent,
                rows = listOf(
                    MockRowData(stringResource(R.string.guide_mock_notif_row), null, true, false),
                    MockRowData(stringResource(R.string.guide_mock_notif_popup), stringResource(R.string.guide_mock_notif_popup_sub), false, true)
                )
            )
            "battery" -> MockSettings(
                title = stringResource(R.string.guide_mock_battery_title),
                ink = ink, soft = soft, hair = hair, accent = accent,
                rows = listOf(
                    MockRowData(stringResource(R.string.guide_mock_battery_row), stringResource(R.string.guide_mock_battery_row_sub), false, true)
                )
            )
            else -> MockSettings(
                title = stringResource(R.string.guide_mock_pin_title),
                ink = ink, soft = soft, hair = hair, accent = accent,
                rows = listOf(
                    MockRowData(stringResource(R.string.guide_mock_pin_row), stringResource(R.string.guide_mock_pin_row_sub), false, true)
                )
            )
        }
    }
}

/** The status bar of the mock: a clock and a battery, small enough to read as chrome. */
@Composable
private fun MockStatus(ink: Color, soft: Color) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("9:41", fontSize = 6.sp, color = soft, fontWeight = FontWeight.Medium)
        Spacer(Modifier.weight(1f))
        Box(Modifier.width(11.dp).height(5.dp).clip(RoundedCornerShape(1.5.dp)).background(soft))
        Spacer(Modifier.width(3.dp))
        Box(Modifier.size(5.dp).clip(CircleShape).background(soft))
    }
}

private data class MockRowData(val title: String, val sub: String?, val on: Boolean, val target: Boolean)

@Composable
private fun MockSettings(
    title: String,
    ink: Color,
    soft: Color,
    hair: Color,
    accent: Color,
    rows: List<MockRowData>
) {
    Column(Modifier.fillMaxSize()) {
        Text(
            title,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = ink,
            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 0.dp, bottom = 6.dp)
        )
        // A settings page carries a search field under its title on every phone this
        // guide is written for, so the mock has one too and reads as a page.
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp)
                .height(14.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(hair.copy(alpha = 0.55f)),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                stringResource(R.string.guide_mock_search),
                fontSize = 6.sp,
                color = soft,
                modifier = Modifier.padding(start = 7.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(R.string.guide_mock_general),
            fontSize = 6.sp,
            color = soft,
            modifier = Modifier.padding(start = 12.dp, bottom = 4.dp)
        )
        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            rows.forEach { row -> MockSettingRow(row, ink, soft, hair, accent) }
        }
    }
}

@Composable
private fun MockSettingRow(row: MockRowData, ink: Color, soft: Color, hair: Color, accent: Color) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (row.target) accent.copy(alpha = 0.10f) else Color.Transparent)
            .then(if (row.target) Modifier.border(1.5.dp, accent, RoundedCornerShape(10.dp)) else Modifier)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(row.title, fontSize = 8.sp, fontWeight = FontWeight.SemiBold, color = ink)
            if (row.sub != null) Text(row.sub, fontSize = 6.sp, color = soft)
        }
        Spacer(Modifier.width(8.dp))
        MockSwitch(row.on, accent, hair)
    }
}

/** A switch drawn as two shapes, so it reads as a switch at any size without an asset. */
@Composable
private fun MockSwitch(on: Boolean, accent: Color, hair: Color) {
    Box(
        Modifier
            .width(22.dp)
            .height(13.dp)
            .clip(CircleShape)
            .background(if (on) accent else hair),
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Box(Modifier.padding(2.dp).size(9.dp).clip(CircleShape).background(Color.White))
    }
}

/** The app's own key screen, drawn the way it looks inside Sakina. */
@Composable
private fun MockKey(ink: Color, soft: Color, hair: Color, accent: Color) {
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        Text(
            stringResource(R.string.guide_mock_key_title),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = ink
        )
        Spacer(Modifier.height(10.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, hair, RoundedCornerShape(14.dp))
                .background(if (hair == Color.Unspecified) Color.Transparent else Color(0xFF16233A))
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("••••", fontSize = 15.sp, color = ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Text(
                stringResource(R.string.guide_mock_key_hint),
                fontSize = 7.sp,
                color = soft,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(accent)
                .padding(vertical = 9.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                stringResource(R.string.guide_mock_key_save),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF06121F)
            )
        }
    }
}

/** Every mock screen at once, so one render shows all five before they ship. */
@Composable
internal fun SnapshotMockPhones() {
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Rtl
    ) {
        androidx.compose.material3.MaterialTheme {
            androidx.compose.foundation.layout.Column(
                Modifier
                    .fillMaxSize()
                    .background(Color(0xFFF7F4EC))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf(
                    listOf("key", "notifications"),
                    listOf("exact", "fullscreen"),
                    listOf("battery", "pinning")
                ).forEach { row ->
                    androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { kind ->
                            MockPhone(kind, Modifier.height(300.dp).aspectRatio(9f / 16f))
                        }
                    }
                }
            }
        }
    }
}
