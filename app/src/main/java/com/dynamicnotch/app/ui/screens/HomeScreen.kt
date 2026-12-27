package com.dynamicnotch.app.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dynamicnotch.app.data.BatteryInfo
import com.dynamicnotch.app.data.IslandConfig
import com.dynamicnotch.app.ui.components.GlassCard
import com.dynamicnotch.app.ui.components.SectionHeader
import com.dynamicnotch.app.ui.components.StatusChip
import com.dynamicnotch.app.ui.theme.AccentAmber
import com.dynamicnotch.app.ui.theme.AccentBlue
import com.dynamicnotch.app.ui.theme.AccentGreen
import com.dynamicnotch.app.ui.theme.AccentPink
import com.dynamicnotch.app.ui.theme.AccentPurple
import com.dynamicnotch.app.ui.theme.BorderSubtle
import com.dynamicnotch.app.ui.theme.SurfaceCardElevated
import com.dynamicnotch.app.ui.theme.TextPrimary
import com.dynamicnotch.app.ui.theme.TextSecondary

@Composable
fun HomeScreen(
    config: IslandConfig,
    battery: BatteryInfo,
    hasOverlay: Boolean,
    serviceRunning: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onTestChargingAlert: () -> Unit,
    onStartQuickTimer: () -> Unit,
    onTestHeadsetAlert: () -> Unit,
    onApplyPocoPreset: () -> Unit,
    onGoToSetup: () -> Unit
) {
    var previewMode by remember { mutableIntStateOf(1) } // 0=Idle, 1=Music, 2=Charging

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Dynamic Island", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                Text("v2.0 · Poco C65 · Direct Install Edition", color = TextSecondary, fontSize = 13.sp)
            }
            StatusChip(
                text = if (serviceRunning && config.enabled) "Active" else "Off",
                active = serviceRunning && config.enabled
            )
        }

        // Interactive live preview hero card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF141826), Color(0xFF0E1017))))
                .border(1.dp, BorderSubtle, RoundedCornerShape(26.dp))
                .padding(18.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text("Tap the island to preview states", color = TextSecondary, fontSize = 11.5.sp)
                Spacer(modifier = Modifier.height(14.dp))

                Box(
                    modifier = Modifier
                        .animateContentSize(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                        .clip(RoundedCornerShape(if (previewMode == 0) 24.dp else 28.dp))
                        .background(Color.Black)
                        .border(1.dp, Color(0xFF2E3142), RoundedCornerShape(if (previewMode == 0) 24.dp else 28.dp))
                        .clickable { previewMode = (previewMode + 1) % 3 }
                        .padding(
                            horizontal = if (previewMode == 0) 14.dp else 16.dp,
                            vertical = if (previewMode == 0) 9.dp else 14.dp
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    when (previewMode) {
                        0 -> {
                            Row(
                                modifier = Modifier.width(116.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF1D263B))
                                        .border(1.dp, AccentBlue.copy(alpha = 0.6f), CircleShape)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF2C2F3E))
                                )
                            }
                        }
                        1 -> {
                            Column(modifier = Modifier.width(268.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Brush.linearGradient(listOf(AccentPurple, AccentBlue))),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.MusicNote, null, tint = Color.White, modifier = Modifier.size(22.dp))
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Now Playing", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                                        Text("Media keys + volume · ${battery.percent}%", color = TextSecondary, fontSize = 11.sp)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                                        listOf(10, 16, 8, 13).forEachIndexed { idx, h ->
                                            val c = listOf(AccentPurple, AccentBlue, AccentGreen, AccentPink)[idx]
                                            Box(modifier = Modifier.width(3.dp).height(h.dp).clip(CircleShape).background(c))
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.SkipPrevious, null, tint = Color.White, modifier = Modifier.size(22.dp))
                                    Spacer(modifier = Modifier.width(20.dp))
                                    Box(
                                        modifier = Modifier.size(34.dp).clip(CircleShape).background(Color.White),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, null, tint = Color.Black, modifier = Modifier.size(22.dp))
                                    }
                                    Spacer(modifier = Modifier.width(20.dp))
                                    Icon(Icons.Rounded.SkipNext, null, tint = Color.White, modifier = Modifier.size(22.dp))
                                }
                            }
                        }
                        else -> {
                            Row(modifier = Modifier.width(250.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier.size(34.dp).clip(CircleShape).background(AccentGreen.copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.BatteryChargingFull, null, tint = AccentGreen, modifier = Modifier.size(19.dp))
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text("Charging · ${battery.percent}%", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Text("Fast Charger Connected", color = TextSecondary, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Idle", "Music", "Charge").forEachIndexed { idx, label ->
                        val selected = previewMode == idx
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (selected) Color.White else SurfaceCardElevated)
                                .clickable { previewMode = idx }
                                .padding(horizontal = 14.dp, vertical = 5.dp)
                        ) {
                            Text(label, color = if (selected) Color.Black else TextSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Master Toggle
        GlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Enable Dynamic Island", color = TextPrimary, fontSize = 16.5.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = if (hasOverlay) "Show floating notch overlay" else "Grant overlay permission in Setup first",
                        color = TextSecondary,
                        fontSize = 12.5.sp
                    )
                }
                Switch(
                    checked = config.enabled,
                    onCheckedChange = { wantOn ->
                        if (wantOn && !hasOverlay) onGoToSetup() else onToggleEnabled(wantOn)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = AccentGreen,
                        uncheckedThumbColor = TextSecondary,
                        uncheckedTrackColor = SurfaceCardElevated
                    )
                )
            }
            if (!hasOverlay) {
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onGoToSetup,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentBlue)
                ) {
                    Text("Enable Overlay & MIUI Settings", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Quick Test Buttons
        SectionHeader("Try It Live")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onTestChargingAlert,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SurfaceCardElevated)
            ) {
                Icon(Icons.Rounded.BatteryChargingFull, null, tint = AccentGreen, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Charge", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            Button(
                onClick = onStartQuickTimer,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SurfaceCardElevated)
            ) {
                Icon(Icons.Rounded.Timer, null, tint = AccentAmber, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Timer", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            Button(
                onClick = onTestHeadsetAlert,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SurfaceCardElevated)
            ) {
                Icon(Icons.Rounded.Headphones, null, tint = AccentBlue, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Audio", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        OutlinedButton(
            onClick = onApplyPocoPreset,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle)
        ) {
            Icon(Icons.Rounded.PhoneAndroid, null, tint = AccentPurple, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Apply Poco C65 Teardrop Fit Preset", color = TextPrimary, fontWeight = FontWeight.SemiBold)
        }

        SectionHeader("What’s Included", "Play-Protect-safe · Installs straight on your phone")
        GlassCard {
            SummaryRow(Icons.Rounded.MusicNote, AccentPurple, "Music Control", "Play, pause, skip, volume slider & equalizer wave")
            Spacer(modifier = Modifier.height(10.dp))
            SummaryRow(Icons.Rounded.BatteryChargingFull, AccentGreen, "Charging & Low Battery", "Live plug-in & battery alert popups")
            Spacer(modifier = Modifier.height(10.dp))
            SummaryRow(Icons.Rounded.Timer, AccentAmber, "Live Focus Timer", "Ticking countdown pill with Pause / +1m / Reset")
            Spacer(modifier = Modifier.height(10.dp))
            SummaryRow(Icons.Rounded.Headphones, AccentBlue, "Headset Alerts", "Popup when wired headphones connect or unplug")
            Spacer(modifier = Modifier.height(10.dp))
            SummaryRow(Icons.Rounded.Tune, AccentGreen, "Quick Controls", "Torch, Sound/Vibrate, Internet, Bluetooth, Volume, Camera")
            Spacer(modifier = Modifier.height(10.dp))
            SummaryRow(Icons.Rounded.Apps, AccentPink, "Quick Apps", "Pin up to 6 favorite apps inside the island")
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun SummaryRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    title: String,
    subtitle: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = TextSecondary, fontSize = 12.sp)
        }
    }
}
