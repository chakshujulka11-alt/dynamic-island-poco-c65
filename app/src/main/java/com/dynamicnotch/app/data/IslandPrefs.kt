package com.dynamicnotch.app.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object IslandPrefs {
    private const val PREFS_NAME = "dynamic_notch_prefs"

    private const val KEY_ENABLED = "enabled"
    private const val KEY_START_ON_BOOT = "start_on_boot"
    private const val KEY_WIDTH = "width_dp"
    private const val KEY_HEIGHT = "height_dp"
    private const val KEY_OFFSET_X = "offset_x_dp"
    private const val KEY_OFFSET_Y = "offset_y_dp"
    private const val KEY_CORNER_RADIUS = "corner_radius_dp"
    private const val KEY_BORDER_GLOW = "border_glow"
    private const val KEY_HIDE_LANDSCAPE = "hide_landscape"
    private const val KEY_HAPTIC = "haptic_feedback"
    private const val KEY_AUTO_COLLAPSE = "auto_collapse_sec"
    private const val KEY_SHOW_WAVE = "show_media_wave"
    private const val KEY_MUSIC_ENABLED = "music_enabled"
    private const val KEY_CALL_ENABLED = "call_alerts_enabled"
    private const val KEY_CHARGING_ENABLED = "charging_alerts_enabled"
    private const val KEY_HEADSET_ENABLED = "headset_alerts_enabled"
    private const val KEY_TIMER_ENABLED = "timer_enabled"
    private const val KEY_CONTROLS_ENABLED = "controls_enabled"
    private const val KEY_APPS_ENABLED = "apps_enabled"
    private const val KEY_FAV_MUSIC_PKG = "fav_music_pkg"
    private const val KEY_QUICK_APPS = "quick_apps_csv"
    private const val KEY_DISCLOSURE_ACCEPTED = "disclosure_accepted"

    private lateinit var prefs: SharedPreferences
    private val _config = MutableStateFlow(IslandConfig())
    val config: StateFlow<IslandConfig> = _config.asStateFlow()

    fun init(context: Context) {
        if (!::prefs.isInitialized) {
            prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            _config.value = load()
        }
    }

    private fun load(): IslandConfig {
        val appsCsv = prefs.getString(KEY_QUICK_APPS, "") ?: ""
        return IslandConfig(
            enabled = prefs.getBoolean(KEY_ENABLED, false),
            startOnBoot = prefs.getBoolean(KEY_START_ON_BOOT, true),
            widthDp = prefs.getInt(KEY_WIDTH, 104),
            heightDp = prefs.getInt(KEY_HEIGHT, 28),
            offsetXDp = prefs.getInt(KEY_OFFSET_X, 0),
            offsetYDp = prefs.getInt(KEY_OFFSET_Y, 3),
            cornerRadiusDp = prefs.getInt(KEY_CORNER_RADIUS, 20),
            borderGlowEnabled = prefs.getBoolean(KEY_BORDER_GLOW, true),
            hideInLandscape = prefs.getBoolean(KEY_HIDE_LANDSCAPE, true),
            hapticFeedback = prefs.getBoolean(KEY_HAPTIC, true),
            autoCollapseSeconds = prefs.getInt(KEY_AUTO_COLLAPSE, 4),
            showMediaWave = prefs.getBoolean(KEY_SHOW_WAVE, true),
            musicEnabled = prefs.getBoolean(KEY_MUSIC_ENABLED, true),
            callAlertsEnabled = prefs.getBoolean(KEY_CALL_ENABLED, true),
            chargingAlertsEnabled = prefs.getBoolean(KEY_CHARGING_ENABLED, true),
            headsetAlertsEnabled = prefs.getBoolean(KEY_HEADSET_ENABLED, true),
            timerEnabled = prefs.getBoolean(KEY_TIMER_ENABLED, true),
            quickControlsEnabled = prefs.getBoolean(KEY_CONTROLS_ENABLED, true),
            quickAppsEnabled = prefs.getBoolean(KEY_APPS_ENABLED, true),
            favoriteMusicPackage = prefs.getString(KEY_FAV_MUSIC_PKG, "") ?: "",
            quickAppPackages = appsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
            disclosureAccepted = prefs.getBoolean(KEY_DISCLOSURE_ACCEPTED, false)
        )
    }

    fun update(transform: (IslandConfig) -> IslandConfig) {
        val updated = transform(_config.value)
        _config.value = updated
        if (::prefs.isInitialized) {
            prefs.edit()
                .putBoolean(KEY_ENABLED, updated.enabled)
                .putBoolean(KEY_START_ON_BOOT, updated.startOnBoot)
                .putInt(KEY_WIDTH, updated.widthDp)
                .putInt(KEY_HEIGHT, updated.heightDp)
                .putInt(KEY_OFFSET_X, updated.offsetXDp)
                .putInt(KEY_OFFSET_Y, updated.offsetYDp)
                .putInt(KEY_CORNER_RADIUS, updated.cornerRadiusDp)
                .putBoolean(KEY_BORDER_GLOW, updated.borderGlowEnabled)
                .putBoolean(KEY_HIDE_LANDSCAPE, updated.hideInLandscape)
                .putBoolean(KEY_HAPTIC, updated.hapticFeedback)
                .putInt(KEY_AUTO_COLLAPSE, updated.autoCollapseSeconds)
                .putBoolean(KEY_SHOW_WAVE, updated.showMediaWave)
                .putBoolean(KEY_MUSIC_ENABLED, updated.musicEnabled)
                .putBoolean(KEY_CALL_ENABLED, updated.callAlertsEnabled)
                .putBoolean(KEY_CHARGING_ENABLED, updated.chargingAlertsEnabled)
                .putBoolean(KEY_HEADSET_ENABLED, updated.headsetAlertsEnabled)
                .putBoolean(KEY_TIMER_ENABLED, updated.timerEnabled)
                .putBoolean(KEY_CONTROLS_ENABLED, updated.quickControlsEnabled)
                .putBoolean(KEY_APPS_ENABLED, updated.quickAppsEnabled)
                .putString(KEY_FAV_MUSIC_PKG, updated.favoriteMusicPackage)
                .putString(KEY_QUICK_APPS, updated.quickAppPackages.joinToString(","))
                .putBoolean(KEY_DISCLOSURE_ACCEPTED, updated.disclosureAccepted)
                .apply()
        }
    }
}
