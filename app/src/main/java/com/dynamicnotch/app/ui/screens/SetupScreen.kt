package com.dynamicnotch.app.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dynamicnotch.app.data.IslandConfig
import com.dynamicnotch.app.ui.components.GlassCard
import com.dynamicnotch.app.ui.components.SectionHeader
import com.dynamicnotch.app.ui.theme.AccentAmber
import com.dynamicnotch.app.ui.theme.AccentBlue
import com.dynamicnotch.app.ui.theme.AccentGreen
import com.dynamicnotch.app.ui.theme.AccentPurple
import com.dynamicnotch.app.ui.theme.BorderSubtle
import com.dynamicnotch.app.ui.theme.SurfaceCard
import com.dynamicnotch.app.ui.theme.TextPrimary
import com.dynamicnotch.app.ui.theme.TextSecondary
import com.dynamicnotch.app.util.PermissionUtils

@Composable
fun SetupScreen(
    config: IslandConfig,
    hasOverlay: Boolean,
    hasNotifAccess: Boolean,
    hasPostNotif: Boolean,
    ignoringBattery: Boolean,
    onAcceptDisclosure: () -> Unit,
    onRequestPostNotif: () -> Unit
) {
    val context = LocalContext.current
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun guardWithDisclosure(action: () -> Unit) {
        if (config.disclosureAccepted) {
            action()
        } else {
            pendingAction = action
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Setup & Privacy",
            color = TextPrimary,
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Text(
            text = "Follow these steps so Dynamic Island stays smooth and never gets killed by MIUI.",
            color = TextSecondary,
            fontSize = 13.sp
        )

        SectionHeader("Required Permissions")
        PermissionCard(
            icon = Icons.Rounded.Layers,
            tint = AccentBlue,
            title = "Display Over Other Apps",
            description = "Draws the Dynamic Island pill over your status bar & notch.",
            granted = hasOverlay,
            buttonLabel = "Grant",
            onClick = { guardWithDisclosure { PermissionUtils.openOverlaySettings(context) } }
        )

        PermissionCard(
            icon = Icons.Rounded.NotificationsActive,
            tint = AccentPurple,
            title = "Notification & Media Access",
            description = "Reads active music playback & alerts so you can control them from the island. 100% on-device.",
            granted = hasNotifAccess,
            buttonLabel = "Grant",
            onClick = { guardWithDisclosure { PermissionUtils.openNotificationListenerSettings(context) } }
        )

        PermissionCard(
            icon = Icons.Rounded.Security,
            tint = AccentGreen,
            title = "Service Notification (Android 13+)",
            description = "Keeps the foreground service status notification visible so Android doesn't pause the island.",
            granted = hasPostNotif,
            buttonLabel = "Allow",
            onClick = onRequestPostNotif
        )

        PermissionCard(
            icon = Icons.Rounded.BatterySaver,
            tint = AccentAmber,
            title = "No Battery Restrictions",
            description = "Prevents MIUI from closing the Dynamic Island when your screen locks.",
            granted = ignoringBattery,
            buttonLabel = "Configure",
            onClick = { PermissionUtils.openBatteryOptimizationSettings(context) }
        )

        SectionHeader(
            "Poco C65 / MIUI Guide",
            "Important on Xiaomi, Redmi & Poco phones running MIUI 14 / HyperOS."
        )
        GlassCard {
            Text(
                text = "1. Enable Autostart so the island starts automatically.\n" +
                    "2. Open Other Permissions → enable 'Display pop-up windows while running in the background'.\n" +
                    "3. In Recents, long-press Dynamic Island and tap the Lock icon so 'Clear All' won't kill it.",
                color = TextSecondary,
                fontSize = 13.sp,
                lineHeight = 20.sp
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { PermissionUtils.openMiuiAutostart(context) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentPurple)
                ) {
                    Icon(Icons.Rounded.RocketLaunch, null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Autostart", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = { PermissionUtils.openMiuiOtherPermissions(context) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle)
                ) {
                    Text("MIUI Pop-ups", color = TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        SectionHeader("Google Play Policy & Privacy")
        GlassCard {
            Row(verticalAlignment = Alignment.Top) {
                Icon(Icons.Rounded.PrivacyTip, null, tint = AccentGreen, modifier = Modifier.size(22.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "• No AccessibilityService abuse\n" +
                        "• No INTERNET permission — zero data ever leaves your phone\n" +
                        "• No QUERY_ALL_PACKAGES permission (uses standard launcher query)\n" +
                        "• Compliant Android Settings Panels for quick controls\n" +
                        "• No ads, trackers, or background analytics",
                    color = TextSecondary,
                    fontSize = 12.5.sp,
                    lineHeight = 19.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }

    if (pendingAction != null) {
        AlertDialog(
            onDismissRequest = { pendingAction = null },
            containerColor = SurfaceCard,
            title = {
                Text("Permission Disclosure", color = TextPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    text = "Dynamic Island uses:\n\n" +
                        "• Display Over Other Apps to draw the floating pill at the top of your screen.\n" +
                        "• Notification Access solely to show incoming notification previews and control your currently playing music.\n\n" +
                        "All data stays strictly on your device and is never stored, uploaded, or shared. This app does not request internet access or Accessibility permissions.",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val action = pendingAction
                        pendingAction = null
                        onAcceptDisclosure()
                        action?.invoke()
                    }
                ) {
                    Text("I Understand", color = AccentBlue, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingAction = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun PermissionCard(
    icon: ImageVector,
    tint: Color,
    title: String,
    description: String,
    granted: Boolean,
    buttonLabel: String,
    onClick: () -> Unit
) {
    GlassCard(contentPadding = 14) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(21.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, color = TextPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                        contentDescription = null,
                        tint = if (granted) AccentGreen else AccentAmber,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(description, color = TextSecondary, fontSize = 12.sp)
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (!granted) {
                Button(
                    onClick = onClick,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentBlue)
                ) {
                    Text(buttonLabel, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            } else {
                Text("OK", color = AccentGreen, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
