package com.dynamicnotch.app.util

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import android.provider.MediaStore
import android.provider.Settings
import android.view.KeyEvent
import android.widget.Toast
import com.dynamicnotch.app.data.IslandEventBus
import com.dynamicnotch.app.data.QuickAppInfo
import com.dynamicnotch.app.data.QuickControlId

object QuickControlActions {

    fun execute(context: Context, id: QuickControlId) {
        when (id) {
            QuickControlId.FLASHLIGHT -> toggleFlashlight(context)
            QuickControlId.RINGER -> cycleRingerMode(context)
            QuickControlId.INTERNET -> openInternetPanel(context)
            QuickControlId.BLUETOOTH -> openIntentSafe(context, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            QuickControlId.VOLUME -> openVolumePanel(context)
            QuickControlId.CAMERA -> openIntentSafe(context, Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
            QuickControlId.DND -> openDndSettings(context)
            QuickControlId.SETTINGS -> openIntentSafe(context, Intent(Settings.ACTION_SETTINGS))
        }
    }

    /** Sends standard hardware media key events (works with Spotify, YT Music, etc. without NotificationListener!) */
    fun sendMediaKey(context: Context, keyCode: Int) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val now = SystemClock.uptimeMillis()
        try {
            am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
            am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
        } catch (_: Exception) {
        }
    }

    fun isMusicActive(context: Context): Boolean {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        return am.isMusicActive
    }

    fun getMusicVolumePercent(context: Context): Int {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return 50
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val current = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        return ((current * 100f) / max).toInt().coerceIn(0, 100)
    }

    fun setMusicVolumePercent(context: Context, percent: Int) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = ((percent.coerceIn(0, 100) * max) / 100f).toInt().coerceIn(0, max)
        try {
            am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        } catch (_: Exception) {
        }
    }

    fun getAudioMode(context: Context): Int {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return AudioManager.MODE_NORMAL
        return am.mode
    }

    fun isSpeakerphoneOn(context: Context): Boolean {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        @Suppress("DEPRECATION")
        return am.isSpeakerphoneOn
    }

    fun toggleSpeakerphone(context: Context): Boolean {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        return try {
            @Suppress("DEPRECATION")
            val next = !am.isSpeakerphoneOn
            @Suppress("DEPRECATION")
            am.isSpeakerphoneOn = next
            next
        } catch (_: Exception) {
            false
        }
    }

    fun isMicrophoneMuted(context: Context): Boolean {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        return am.isMicrophoneMute
    }

    fun toggleMicrophoneMute(context: Context): Boolean {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        return try {
            val next = !am.isMicrophoneMute
            am.isMicrophoneMute = next
            next
        } catch (_: Exception) {
            false
        }
    }

    fun openDialer(context: Context) {
        openIntentSafe(context, Intent(Intent.ACTION_DIAL))
    }

    fun toggleFlashlight(context: Context) {
        try {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
            val cameraId = cm.cameraIdList.firstOrNull { id ->
                val chars = cm.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val isBack = chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
                hasFlash && isBack
            } ?: cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return

            val next = !IslandEventBus.torchEnabled.value
            cm.setTorchMode(cameraId, next)
            IslandEventBus.setTorchEnabled(next)
        } catch (_: Exception) {
            Toast.makeText(context, "Flashlight unavailable", Toast.LENGTH_SHORT).show()
        }
    }

    fun cycleRingerMode(context: Context) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val canSilent = nm?.isNotificationPolicyAccessGranted == true

        val nextMode = when (am.ringerMode) {
            AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
            AudioManager.RINGER_MODE_VIBRATE -> if (canSilent) AudioManager.RINGER_MODE_SILENT else AudioManager.RINGER_MODE_NORMAL
            else -> AudioManager.RINGER_MODE_NORMAL
        }
        try {
            am.ringerMode = nextMode
            val label = when (nextMode) {
                AudioManager.RINGER_MODE_NORMAL -> "Sound On"
                AudioManager.RINGER_MODE_VIBRATE -> "Vibrate"
                else -> "Silent"
            }
            Toast.makeText(context, label, Toast.LENGTH_SHORT).show()
        } catch (_: SecurityException) {
            openDndSettings(context)
        }
    }

    fun getRingerLabel(context: Context): String {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return "Sound"
        return when (am.ringerMode) {
            AudioManager.RINGER_MODE_NORMAL -> "Sound"
            AudioManager.RINGER_MODE_VIBRATE -> "Vibrate"
            else -> "Silent"
        }
    }

    private fun openInternetPanel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            openIntentSafe(context, Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)) {
                openIntentSafe(context, Intent(Settings.ACTION_WIFI_SETTINGS))
            }
        } else {
            openIntentSafe(context, Intent(Settings.ACTION_WIFI_SETTINGS))
        }
    }

    private fun openVolumePanel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            openIntentSafe(context, Intent(Settings.Panel.ACTION_VOLUME)) {
                openIntentSafe(context, Intent(Settings.ACTION_SOUND_SETTINGS))
            }
        } else {
            openIntentSafe(context, Intent(Settings.ACTION_SOUND_SETTINGS))
        }
    }

    private fun openDndSettings(context: Context) {
        openIntentSafe(context, Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) {
            openIntentSafe(context, Intent(Settings.ACTION_SOUND_SETTINGS))
        }
    }

    fun openMusicPlayer(context: Context, favoritePackage: String) {
        if (favoritePackage.isNotBlank()) {
            val intent = context.packageManager.getLaunchIntentForPackage(favoritePackage)
            if (intent != null) {
                openIntentSafe(context, intent)
                return
            }
        }
        val musicIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MUSIC)
        openIntentSafe(context, musicIntent) {
            Toast.makeText(context, "Pick your favorite music app in Features", Toast.LENGTH_SHORT).show()
        }
    }

    fun launchApp(context: Context, packageName: String) {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        openIntentSafe(context, intent)
    }

    /** Policy-compliant app listing using <queries> MAIN/LAUNCHER intent */
    fun getLaunchableApps(context: Context): List<QuickAppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        return resolved
            .asSequence()
            .filter { it.activityInfo.packageName != context.packageName }
            .distinctBy { it.activityInfo.packageName }
            .map { info ->
                QuickAppInfo(
                    packageName = info.activityInfo.packageName,
                    label = info.loadLabel(pm).toString(),
                    icon = try { info.loadIcon(pm) } catch (_: Exception) { null }
                )
            }
            .sortedBy { it.label.lowercase() }
            .toList()
    }

    private fun openIntentSafe(context: Context, intent: Intent, fallback: (() -> Unit)? = null) {
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: Exception) {
            fallback?.invoke()
        }
    }
}
