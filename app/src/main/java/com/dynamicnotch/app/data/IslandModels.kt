package com.dynamicnotch.app.data

import android.graphics.drawable.Drawable

enum class IslandMode {
    IDLE,
    COMPACT_MUSIC,
    COMPACT_TIMER,
    COMPACT_CALL,
    VOLUME_OSD,
    ALERT_BANNER,
    EXPANDED_MUSIC,
    EXPANDED_CONTROLS,
    EXPANDED_APPS,
    EXPANDED_TIMER,
    EXPANDED_CALL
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
    CALL_RINGING,
    CUSTOM
}

enum class CallState {
    IDLE,
    RINGING,
    ACTIVE
}

data class CallInfo(
    val state: CallState = CallState.IDLE,
    val elapsedSeconds: Int = 0,
    val isMuted: Boolean = false,
    val isSpeaker: Boolean = false,
    val isVoip: Boolean = false
) {
    fun formattedDuration(): String {
        val m = (elapsedSeconds / 60).coerceAtLeast(0)
        val s = (elapsedSeconds % 60).coerceAtLeast(0)
        return "%02d:%02d".format(m, s)
    }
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

    // Poco C65 (720x1600, teardrop notch) refined compact defaults
    // Keeps clear space away from MIUI network speed ("0.46 KB/s") & status icons
    val widthDp: Int = 104,
    val heightDp: Int = 28,
    val offsetXDp: Int = 0,
    val offsetYDp: Int = 3,
    val cornerRadiusDp: Int = 20,
    val borderGlowEnabled: Boolean = true,
    val borderGlowColor: Int = 0xFF232530.toInt(),

    // Behavior
    val hideInLandscape: Boolean = true,
    val hapticFeedback: Boolean = true,
    val autoCollapseSeconds: Int = 4,
    val showMediaWave: Boolean = true,

    // Feature toggles (all Play-Protect-safe, zero blocked permissions)
    val musicEnabled: Boolean = true,
    val callAlertsEnabled: Boolean = true,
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
            widthDp = 104,
            heightDp = 28,
            offsetXDp = 0,
            offsetYDp = 3,
            cornerRadiusDp = 20
        )
    }
}
