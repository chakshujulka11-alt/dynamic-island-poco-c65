package com.dynamicnotch.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dynamicnotch.app.data.IslandConfig
import com.dynamicnotch.app.data.QuickAppInfo
import com.dynamicnotch.app.ui.components.GlassCard
import com.dynamicnotch.app.ui.components.SectionHeader
import com.dynamicnotch.app.ui.components.SwitchSettingRow
import com.dynamicnotch.app.ui.theme.AccentAmber
import com.dynamicnotch.app.ui.theme.AccentBlue
import com.dynamicnotch.app.ui.theme.AccentGreen
import com.dynamicnotch.app.ui.theme.AccentPink
import com.dynamicnotch.app.ui.theme.AccentPurple
import com.dynamicnotch.app.ui.theme.BorderSubtle
import com.dynamicnotch.app.ui.theme.SurfaceCard
import com.dynamicnotch.app.ui.theme.SurfaceCardElevated
import com.dynamicnotch.app.ui.theme.TextPrimary
import com.dynamicnotch.app.ui.theme.TextSecondary
import com.dynamicnotch.app.util.QuickControlActions

@Composable
fun FeaturesScreen(
    config: IslandConfig,
    onUpdateConfig: ((IslandConfig) -> IslandConfig) -> Unit
) {
    val context = LocalContext.current
    var pickerMode by remember { mutableStateOf<String?>(null) } // "quick" or "music"
    var installedApps by remember { mutableStateOf<List<QuickAppInfo>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Features", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
        Text("Everything inside your Dynamic Island — zero blocked permissions.", color = TextSecondary, fontSize = 13.sp)

        GlassCard {
            SwitchSettingRow(
                title = "Music Control",
                subtitle = "Double-tap pill to Play/Pause · Swipe L/R for volume",
                checked = config.musicEnabled,
                onCheckedChange = { c -> onUpdateConfig { it.copy(musicEnabled = c) } },
                icon = Icons.Rounded.MusicNote,
                iconTint = AccentPurple
            )
            SwitchSettingRow(
                title = "Call Dynamic Island",
                subtitle = "Phone, WhatsApp & Instagram calls with timer, Mute & Speaker",
                checked = config.callAlertsEnabled,
                onCheckedChange = { c -> onUpdateConfig { it.copy(callAlertsEnabled = c) } },
                icon = Icons.Rounded.Headphones,
                iconTint = AccentGreen
            )
            SwitchSettingRow(
                title = "Charging & Low Battery",
                subtitle = "Dynamic popup when charger plugs in/out or ≤20%",
                checked = config.chargingAlertsEnabled,
                onCheckedChange = { c -> onUpdateConfig { it.copy(chargingAlertsEnabled = c) } },
                icon = Icons.Rounded.BatteryChargingFull,
                iconTint = AccentGreen
            )
            SwitchSettingRow(
                title = "Headset Alerts",
                subtitle = "Popup when wired earphones connect or disconnect",
                checked = config.headsetAlertsEnabled,
                onCheckedChange = { c -> onUpdateConfig { it.copy(headsetAlertsEnabled = c) } },
                icon = Icons.Rounded.Headphones,
                iconTint = AccentBlue
            )
            SwitchSettingRow(
                title = "Live Focus Timer",
                subtitle = "Countdown pill with 1m/5m/15m/25m presets",
                checked = config.timerEnabled,
                onCheckedChange = { c -> onUpdateConfig { it.copy(timerEnabled = c) } },
                icon = Icons.Rounded.Timer,
                iconTint = AccentAmber
            )
            SwitchSettingRow(
                title = "Quick Controls",
                subtitle = "Torch, Sound/Vibrate, Internet, Bluetooth, Volume, Camera",
                checked = config.quickControlsEnabled,
                onCheckedChange = { c -> onUpdateConfig { it.copy(quickControlsEnabled = c) } },
                icon = Icons.Rounded.Tune,
                iconTint = AccentGreen
            )
            SwitchSettingRow(
                title = "Quick Apps",
                subtitle = "Fast launcher drawer inside the expanded island",
                checked = config.quickAppsEnabled,
                onCheckedChange = { c -> onUpdateConfig { it.copy(quickAppsEnabled = c) } },
                icon = Icons.Rounded.Apps,
                iconTint = AccentPink
            )
            SwitchSettingRow(
                title = "Start on Boot",
                subtitle = "Automatically launch the island after restart",
                checked = config.startOnBoot,
                onCheckedChange = { c -> onUpdateConfig { it.copy(startOnBoot = c) } },
                icon = Icons.Rounded.PowerSettingsNew,
                iconTint = AccentAmber
            )
        }

        SectionHeader("Favorite Music App", "Tap the header in Music tab to open this app.")
        GlassCard {
            val fav = config.favoriteMusicPackage
            Text(
                text = if (fav.isBlank()) "Default music player" else fav,
                color = if (fav.isBlank()) TextSecondary else AccentPurple,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    installedApps = QuickControlActions.getLaunchableApps(context)
                    searchQuery = ""
                    pickerMode = "music"
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle)
            ) {
                Icon(Icons.Rounded.MusicNote, null, tint = AccentPurple)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Select Music Player", color = TextPrimary, fontWeight = FontWeight.SemiBold)
            }
        }

        SectionHeader("Quick Apps Drawer", "Select up to 6 favorite apps to launch from the island.")
        GlassCard {
            val count = config.quickAppPackages.size
            Text(
                text = if (count == 0) "No apps selected yet" else "$count / 6 apps pinned",
                color = if (count == 0) TextSecondary else AccentGreen,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = {
                    installedApps = QuickControlActions.getLaunchableApps(context)
                    searchQuery = ""
                    pickerMode = "quick"
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AccentBlue)
            ) {
                Icon(Icons.Rounded.Apps, null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Choose Quick Apps", fontWeight = FontWeight.SemiBold)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }

    if (pickerMode != null) {
        val isMusic = pickerMode == "music"
        val filtered = installedApps.filter {
            searchQuery.isBlank() || it.label.contains(searchQuery, ignoreCase = true)
        }
        AlertDialog(
            onDismissRequest = { pickerMode = null },
            containerColor = SurfaceCard,
            title = {
                Text(
                    text = if (isMusic) "Choose Music Player" else "Select Quick Apps (max 6)",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search apps...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(filtered, key = { it.packageName }) { app ->
                            val selected = if (isMusic) {
                                config.favoriteMusicPackage == app.packageName
                            } else {
                                config.quickAppPackages.contains(app.packageName)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) AccentBlue.copy(alpha = 0.16f) else SurfaceCardElevated)
                                    .clickable {
                                        if (isMusic) {
                                            onUpdateConfig { it.copy(favoriteMusicPackage = app.packageName) }
                                            pickerMode = null
                                        } else {
                                            onUpdateConfig { cfg ->
                                                val current = cfg.quickAppPackages.toMutableList()
                                                if (selected) current.remove(app.packageName)
                                                else if (current.size < 6) current.add(app.packageName)
                                                cfg.copy(quickAppPackages = current)
                                            }
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(app.label, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                    Text(app.packageName, color = TextSecondary, fontSize = 11.sp, maxLines = 1)
                                }
                                Icon(
                                    imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (selected) AccentGreen else TextSecondary
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pickerMode = null }) {
                    Text("Done", color = AccentBlue, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}
