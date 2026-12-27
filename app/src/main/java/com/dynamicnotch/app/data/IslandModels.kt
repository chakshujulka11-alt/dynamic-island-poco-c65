package com.dynamicnotch.app.data

import android.graphics.drawable.Drawable

enum class IslandMode {
    IDLE,
    COMPACT_MUSIC,
    COMPACT_TIMER,
    ALERT_BANNER,
    EXPANDED_MUSIC,
    EXPANDED_CONTROLS,
    EXPANDED_APPS,
    EXPANDED_TIMER
}

enum class QuickControlId(val label: String) {
    FLASHLIGHT("Torch"),
    RINGER("Sound"),
    INTERNET("Internet"),
    BLUETOOTH("Bluetooth"),
    VOLUME("Volume"),
    CAMERA("Camera"),
    DND("DND"),
    SETTINGS("Settings")
}

enum class AlertType {
    CHARGING,
    BATTERY_LOW,
    HEADSET,
    TIMER_DONE,
    CUSTOM
}

data class IslandAlert(
    val id: String = System.currentTimeMillis().toString(),
    val type: AlertType = AlertType.CUSTOM,
    val title: String = "",
    val subtitle: String = "",
    val badgeText: String = "",
    val accentColor: Int = 0xFF34D399.toInt()
)

data class BatteryInfo(
    val percent: Int = 100,
    val isCharging: Boolean = false,
    val isFastCharging: Boolean = false,
    val temperatureC: Float = 0f
)

data class TimerInfo(
    val totalSeconds: Int = 0,
    val remainingSeconds: Int = 0,
    val isRunning: Boolean = false,
    val label: String = "Focus Timer"
) {
    val isActive: Boolean
        get() = totalSeconds > 0 && remainingSeconds > 0

    fun formatted(): String {
        val m = (remainingSeconds / 60).coerceAtLeast(0)
        val s = (remainingSeconds % 60).coerceAtLeast(0)
        return "%02d:%02d".format(m, s)
    }
}

data class QuickAppInfo(
    val packageName: String,
    val label: String,
    val icon: Drawable? = null
)

data class IslandConfig(
    val enabled: Boolean = false,
    val startOnBoot: Boolean = true,

    // Poco C65 (waterdrop notch, 720x1600 HD+) tuned defaults
    val widthDp: Int = 128,
    val heightDp: Int = 34,
    val offsetXDp: Int = 0,
    val offsetYDp: Int = 4,
    val cornerRadiusDp: Int = 24,
    val borderGlowEnabled: Boolean = true,
    val borderGlowColor: Int = 0xFF2D2D36.toInt(),

    // Behavior
    val hideInLandscape: Boolean = true,
    val hapticFeedback: Boolean = true,
    val autoCollapseSeconds: Int = 4,
    val showMediaWave: Boolean = true,

    // Feature toggles (all 100% Play-Protect-safe, no restricted permissions!)
    val musicEnabled: Boolean = true,
    val chargingAlertsEnabled: Boolean = true,
    val headsetAlertsEnabled: Boolean = true,
    val timerEnabled: Boolean = true,
    val quickControlsEnabled: Boolean = true,
    val quickAppsEnabled: Boolean = true,

    // Optional preferred music player package (e.g. Spotify, YT Music)
    val favoriteMusicPackage: String = "",

    // Quick Apps list (package names, max 6)
    val quickAppPackages: List<String> = emptyList(),

    // Active quick controls order
    val quickControls: List<QuickControlId> = listOf(
        QuickControlId.FLASHLIGHT,
        QuickControlId.RINGER,
        QuickControlId.INTERNET,
        QuickControlId.BLUETOOTH,
        QuickControlId.VOLUME,
        QuickControlId.CAMERA
    ),

    // Prominent disclosure accepted flag
    val disclosureAccepted: Boolean = false
) {
    companion object {
        fun pocoC65Preset(current: IslandConfig): IslandConfig = current.copy(
            widthDp = 128,
            heightDp = 34,
            offsetXDp = 0,
            offsetYDp = 4,
            cornerRadiusDp = 24
        )
    }
}
