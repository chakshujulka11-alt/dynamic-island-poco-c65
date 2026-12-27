package com.dynamicnotch.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dynamicnotch.app.data.IslandConfig
import com.dynamicnotch.app.ui.components.GlassCard
import com.dynamicnotch.app.ui.components.SectionHeader
import com.dynamicnotch.app.ui.components.SliderSettingRow
import com.dynamicnotch.app.ui.components.SwitchSettingRow
import com.dynamicnotch.app.ui.theme.AccentBlue
import com.dynamicnotch.app.ui.theme.AccentGreen
import com.dynamicnotch.app.ui.theme.AccentPurple
import com.dynamicnotch.app.ui.theme.TextPrimary
import com.dynamicnotch.app.ui.theme.TextSecondary

@Composable
fun CustomizeScreen(
    config: IslandConfig,
    onUpdateConfig: ((IslandConfig) -> IslandConfig) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Customize",
            color = TextPrimary,
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Text(
            text = "Align the island perfectly around your Poco C65 teardrop notch.",
            color = TextSecondary,
            fontSize = 13.sp
        )

        GlassCard {
            Button(
                onClick = { onUpdateConfig { IslandConfig.pocoC65Preset(it) } },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AccentPurple)
            ) {
                Icon(Icons.Rounded.PhoneAndroid, null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Apply Poco C65 Teardrop Preset", fontWeight = FontWeight.SemiBold)
            }
        }

        SectionHeader("Size & Position", "Changes apply live while the island is active.")
        GlassCard {
            SliderSettingRow(
                title = "Pill Width",
                value = config.widthDp,
                range = 96..220,
                onValueChange = { v -> onUpdateConfig { it.copy(widthDp = v) } }
            )
            SliderSettingRow(
                title = "Pill Height",
                value = config.heightDp,
                range = 26..56,
                onValueChange = { v -> onUpdateConfig { it.copy(heightDp = v) } }
            )
            SliderSettingRow(
                title = "Vertical Offset (Y)",
                value = config.offsetYDp,
                range = -10..48,
                onValueChange = { v -> onUpdateConfig { it.copy(offsetYDp = v) } }
            )
            SliderSettingRow(
                title = "Horizontal Offset (X)",
                value = config.offsetXDp,
                range = -80..80,
                onValueChange = { v -> onUpdateConfig { it.copy(offsetXDp = v) } }
            )
            SliderSettingRow(
                title = "Corner Radius",
                value = config.cornerRadiusDp,
                range = 10..36,
                onValueChange = { v -> onUpdateConfig { it.copy(cornerRadiusDp = v) } }
            )
        }

        SectionHeader("Appearance & Behavior")
        GlassCard {
            SliderSettingRow(
                title = "Notification Auto-Collapse",
                value = config.autoCollapseSeconds,
                unit = "sec",
                range = 3..15,
                onValueChange = { v -> onUpdateConfig { it.copy(autoCollapseSeconds = v) } }
            )
            SwitchSettingRow(
                title = "Subtle Border Glow",
                subtitle = "Thin rim outline so the pill pops cleanly",
                checked = config.borderGlowEnabled,
                onCheckedChange = { c -> onUpdateConfig { it.copy(borderGlowEnabled = c) } },
                icon = Icons.Rounded.AutoAwesome,
                iconTint = AccentPurple
            )
            SwitchSettingRow(
                title = "Animated Music Wave",
                subtitle = "Colorful equalizer bars while music plays",
                checked = config.showMediaWave,
                onCheckedChange = { c -> onUpdateConfig { it.copy(showMediaWave = c) } },
                icon = Icons.Rounded.GraphicEq,
                iconTint = AccentBlue
            )
            SwitchSettingRow(
                title = "Hide in Landscape",
                subtitle = "Auto-hide during videos and full-screen games",
                checked = config.hideInLandscape,
                onCheckedChange = { c -> onUpdateConfig { it.copy(hideInLandscape = c) } },
                icon = Icons.Rounded.ScreenRotation,
                iconTint = AccentGreen
            )
            SwitchSettingRow(
                title = "Haptic Feedback",
                subtitle = "Subtle vibration when tapping the island",
                checked = config.hapticFeedback,
                onCheckedChange = { c -> onUpdateConfig { it.copy(hapticFeedback = c) } },
                icon = Icons.Rounded.Vibration,
                iconTint = AccentBlue
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}
