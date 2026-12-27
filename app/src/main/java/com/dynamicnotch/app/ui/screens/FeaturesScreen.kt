package com.dynamicnotch.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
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
    var showAppPicker by remember { mutableStateOf(false) }
    var installedApps by remember { mutableStateOf<List<QuickAppInfo>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Features",
            color = TextPrimary,
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Text(
            text = "Choose what lives inside your Dynamic Island.",
            color = TextSecondary,
            fontSize = 13.sp
        )

        GlassCard {
            SwitchSettingRow(
                title = "Music Control",
                subtitle = "Spotify, YouTube Music, Apple Music & local players",
                checked = config.musicEnabled,
                onCheckedChange = { c -> onUpdateConfig { it.copy(musicEnabled = c) } },
                icon = Icons.Rounded.MusicNote,
                iconTint = AccentPurple
            )
            SwitchSettingRow(
                title = "Smart Notifications",
                subtitle = "Pop-up pill previews with Open & Dismiss actions",
                checked = config.notificationsEnabled,
                onCheckedChange = { c -> onUpdateConfig { it.copy(notificationsEnabled = c) } },
                icon = Icons.Rounded.NotificationsActive,
                iconTint = AccentBlue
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
                    showAppPicker = true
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

        SectionHeader("Quick Control Tiles", "Built with compliant Android Settings Panels & Torch API.")
        GlassCard {
            Text(
                text = "Tap the island and switch to the Controls tab anytime for:\n• Torch (Flashlight)\n• Sound / Vibrate toggle\n• Internet & Wi-Fi panel\n• Bluetooth settings\n• Volume panel\n• Quick Camera",
                color = TextSecondary,
                fontSize = 13.sp,
                lineHeight = 20.sp
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
    }

    if (showAppPicker) {
        val filtered = installedApps.filter {
            searchQuery.isBlank() || it.label.contains(searchQuery, ignoreCase = true)
        }
        AlertDialog(
            onDismissRequest = { showAppPicker = false },
            containerColor = SurfaceCard,
            title = {
                Text("Select Quick Apps (max 6)", color = TextPrimary, fontWeight = FontWeight.Bold)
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(filtered, key = { it.packageName }) { app ->
                            val selected = config.quickAppPackages.contains(app.packageName)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) AccentBlue.copy(alpha = 0.16f) else SurfaceCardElevated)
                                    .clickable {
                                        onUpdateConfig { cfg ->
                                            val current = cfg.quickAppPackages.toMutableList()
                                            if (selected) {
                                                current.remove(app.packageName)
                                            } else if (current.size < 6) {
                                                current.add(app.packageName)
                                            }
                                            cfg.copy(quickAppPackages = current)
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
                TextButton(onClick = { showAppPicker = false }) {
                    Text("Done", color = AccentBlue, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}
