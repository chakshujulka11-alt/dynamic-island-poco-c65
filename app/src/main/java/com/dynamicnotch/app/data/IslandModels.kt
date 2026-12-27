package com.dynamicnotch.app.data

import android.app.PendingIntent
import android.graphics.Bitmap
import android.graphics.drawable.Drawable

enum class IslandMode {
    IDLE,
    COMPACT_MUSIC,
    NOTIFICATION,
    EXPANDED_MUSIC,
    EXPANDED_CONTROLS,
    EXPANDED_APPS,
    EXPANDED_NOTIFICATION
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

data class MediaInfo(
    val packageName: String = "",
    val title: String = "",
    val artist: String = "",
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val albumArt: Bitmap? = null,
    val accentColor: Int = 0xFF4F8CFF.toInt(),
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    val hasTrack: Boolean
        get() = title.isNotBlank() || artist.isNotBlank()
}

data class NotificationInfo(
    val key: String = "",
    val packageName: String = "",
    val appName: String = "",
    val title: String = "",
    val text: String = "",
    val appIcon: Drawable? = null,
    val contentIntent: PendingIntent? = null,
    val postedAtMs: Long = System.currentTimeMillis()
)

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
    val autoCollapseSeconds: Int = 6,
    val showMediaWave: Boolean = true,

    // Feature toggles
    val musicEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val quickControlsEnabled: Boolean = true,
    val quickAppsEnabled: Boolean = true,
    val alwaysShowIdlePill: Boolean = true,

    // Quick Apps list (package names)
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

    // Ignored notification packages (comma separated stored)
    val blockedNotifPackages: Set<String> = emptySet(),

    // Prominent disclosure accepted flag (Google Play compliance)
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
