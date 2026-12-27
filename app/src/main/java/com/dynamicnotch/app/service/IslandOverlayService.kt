package com.dynamicnotch.app.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.TypedValue
import android.view.Gravity
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.dynamicnotch.app.DynamicNotchApp
import com.dynamicnotch.app.MainActivity
import com.dynamicnotch.app.R
import com.dynamicnotch.app.data.AlertType
import com.dynamicnotch.app.data.BatteryInfo
import com.dynamicnotch.app.data.CallInfo
import com.dynamicnotch.app.data.CallState
import com.dynamicnotch.app.data.IslandAlert
import com.dynamicnotch.app.data.IslandConfig
import com.dynamicnotch.app.data.IslandEventBus
import com.dynamicnotch.app.data.IslandPrefs
import com.dynamicnotch.app.data.TimerCommand
import com.dynamicnotch.app.data.TimerInfo
import com.dynamicnotch.app.overlay.DynamicIslandOverlayView
import com.dynamicnotch.app.util.PermissionUtils
import com.dynamicnotch.app.util.QuickControlActions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class IslandOverlayService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())

    private var windowManager: WindowManager? = null
    private var overlayView: DynamicIslandOverlayView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var isAdded = false
    private var lastChargingState: Boolean? = null
    private var lowBatteryWarned = false

    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            val cfg = IslandPrefs.config.value
            when (intent?.action) {
                Intent.ACTION_BATTERY_CHANGED -> {
                    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                    val percent = ((level * 100f) / scale).toInt().coerceIn(0, 100)
                    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                    val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
                    val tempC = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f
                    val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                        status == BatteryManager.BATTERY_STATUS_FULL || plugged != 0
                    val isFast = plugged == BatteryManager.BATTERY_PLUGGED_AC

                    IslandEventBus.updateBattery(
                        BatteryInfo(
                            percent = percent,
                            isCharging = isCharging,
                            isFastCharging = isFast,
                            temperatureC = tempC
                        )
                    )

                    if (cfg.chargingAlertsEnabled) {
                        if (lastChargingState != null && lastChargingState != isCharging) {
                            if (isCharging) {
                                IslandEventBus.emitAlert(
                                    IslandAlert(
                                        type = AlertType.CHARGING,
                                        title = if (percent >= 100) "Fully Charged" else "Charging · $percent%",
                                        subtitle = if (isFast) "Fast Charger Connected" else "Power Connected",
                                        badgeText = "⚡",
                                        accentColor = Color.parseColor("#34D399")
                                    )
                                )
                            } else {
                                IslandEventBus.emitAlert(
                                    IslandAlert(
                                        type = AlertType.CHARGING,
                                        title = "Charger Unplugged",
                                        subtitle = "Battery at $percent%",
                                        badgeText = "🔋",
                                        accentColor = Color.parseColor("#9EA2B5")
                                    )
                                )
                            }
                        }
                        if (!isCharging && percent in 1..20 && !lowBatteryWarned) {
                            lowBatteryWarned = true
                            IslandEventBus.emitAlert(
                                IslandAlert(
                                    type = AlertType.BATTERY_LOW,
                                    title = "Low Battery · $percent%",
                                    subtitle = "Connect your charger soon",
                                    badgeText = "🪫",
                                    accentColor = Color.parseColor("#F87171")
                                )
                            )
                        } else if (isCharging || percent > 25) {
                            lowBatteryWarned = false
                        }
                    }
                    lastChargingState = isCharging
                }

                Intent.ACTION_HEADSET_PLUG -> {
                    if (!cfg.headsetAlertsEnabled) return
                    val state = intent.getIntExtra("state", -1)
                    if (state == 1) {
                        IslandEventBus.emitAlert(
                            IslandAlert(
                                type = AlertType.HEADSET,
                                title = "Headphones Connected",
                                subtitle = "Audio output ready",
                                badgeText = "🎧",
                                accentColor = Color.parseColor("#4F8CFF")
                            )
                        )
                    } else if (state == 0) {
                        IslandEventBus.emitAlert(
                            IslandAlert(
                                type = AlertType.HEADSET,
                                title = "Headphones Disconnected",
                                subtitle = "Switched to speaker",
                                badgeText = "🔊",
                                accentColor = Color.parseColor("#9EA2B5")
                            )
                        )
                    }
                }
            }
        }
    }

    private var callStartedAtMs: Long = 0L
    private var lastCallState: CallState = CallState.IDLE

    private val audioPollRunnable = object : Runnable {
        override fun run() {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
            if (pm?.isInteractive != false) {
                val active = QuickControlActions.isMusicActive(this@IslandOverlayService)
                IslandEventBus.setMusicActive(active)

                val cfg = IslandPrefs.config.value
                if (cfg.callAlertsEnabled) {
                    val mode = QuickControlActions.getAudioMode(this@IslandOverlayService)
                    val newState = when (mode) {
                        AudioManager.MODE_RINGTONE -> CallState.RINGING
                        AudioManager.MODE_IN_CALL,
                        AudioManager.MODE_IN_COMMUNICATION -> CallState.ACTIVE
                        else -> CallState.IDLE
                    }
                    val isVoip = mode == AudioManager.MODE_IN_COMMUNICATION

                    when (newState) {
                        CallState.IDLE -> {
                            callStartedAtMs = 0L
                            if (lastCallState != CallState.IDLE) {
                                IslandEventBus.updateCall(CallInfo(state = CallState.IDLE))
                            }
                        }
                        CallState.RINGING -> {
                            callStartedAtMs = 0L
                            IslandEventBus.updateCall(
                                CallInfo(
                                    state = CallState.RINGING,
                                    isMuted = QuickControlActions.isMicrophoneMuted(this@IslandOverlayService),
                                    isSpeaker = QuickControlActions.isSpeakerphoneOn(this@IslandOverlayService),
                                    isVoip = false
                                )
                            )
                        }
                        CallState.ACTIVE -> {
                            if (lastCallState != CallState.ACTIVE || callStartedAtMs == 0L) {
                                callStartedAtMs = System.currentTimeMillis()
                            }
                            val elapsed = ((System.currentTimeMillis() - callStartedAtMs) / 1000L).toInt().coerceAtLeast(0)
                            IslandEventBus.updateCall(
                                CallInfo(
                                    state = CallState.ACTIVE,
                                    elapsedSeconds = elapsed,
                                    isMuted = QuickControlActions.isMicrophoneMuted(this@IslandOverlayService),
                                    isSpeaker = QuickControlActions.isSpeakerphoneOn(this@IslandOverlayService),
                                    isVoip = isVoip
                                )
                            )
                        }
                    }
                    lastCallState = newState
                } else if (lastCallState != CallState.IDLE) {
                    lastCallState = CallState.IDLE
                    callStartedAtMs = 0L
                    IslandEventBus.updateCall(CallInfo(state = CallState.IDLE))
                }
            }
            handler.postDelayed(this, 800L)
        }
    }

    private val timerTickRunnable = object : Runnable {
        override fun run() {
            val cur = IslandEventBus.timerInfo.value
            if (!cur.isRunning || cur.remainingSeconds <= 0) return

            val next = cur.remainingSeconds - 1
            if (next <= 0) {
                IslandEventBus.updateTimer(TimerInfo())
                buzzFinished()
                IslandEventBus.emitAlert(
                    IslandAlert(
                        type = AlertType.TIMER_DONE,
                        title = "Timer Complete!",
                        subtitle = cur.label,
                        badgeText = "⏰",
                        accentColor = Color.parseColor("#FBBF24")
                    )
                )
            } else {
                IslandEventBus.updateTimer(cur.copy(remainingSeconds = next))
                handler.postDelayed(this, 1000L)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        IslandPrefs.init(this)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager

        startAsForeground()
        IslandEventBus.setServiceRunning(true)

        if (!PermissionUtils.hasOverlayPermission(this)) {
            stopSelf()
            return
        }

        setupOverlay()
        registerSystemReceivers()
        observeState()
        handler.post(audioPollRunnable)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val cfg = IslandPrefs.config.value
        val landscape = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
        overlayView?.visibility = if (cfg.hideInLandscape && landscape) {
            android.view.View.GONE
        } else {
            android.view.View.VISIBLE
        }
        updateWindowPosition(cfg)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        try {
            unregisterReceiver(systemReceiver)
        } catch (_: Exception) {
        }
        scope.cancel()
        removeOverlay()
        IslandEventBus.setServiceRunning(false)
        super.onDestroy()
    }

    private fun registerSystemReceivers() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_HEADSET_PLUG)
        }
        registerReceiver(systemReceiver, filter)
    }

    private fun startAsForeground() {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification: Notification = NotificationCompat.Builder(this, DynamicNotchApp.CHANNEL_ID_SERVICE)
            .setSmallIcon(R.drawable.ic_island_notif)
            .setContentTitle(getString(R.string.fgs_title))
            .setContentText(getString(R.string.fgs_text))
            .setContentIntent(pi)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun setupOverlay() {
        val cfg = IslandPrefs.config.value
        val view = DynamicIslandOverlayView(this) { w, h, _ -> resizeWindow(w, h) }
        overlayView = view

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED

        val params = WindowManager.LayoutParams(
            dp(cfg.widthDp),
            dp(cfg.heightDp),
            type,
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = dp(cfg.offsetXDp)
            y = dp(cfg.offsetYDp)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        layoutParams = params

        try {
            windowManager?.addView(view, params)
            isAdded = true
            view.updateConfig(cfg)
        } catch (_: Exception) {
            stopSelf()
        }
    }

    private fun observeState() {
        scope.launch {
            IslandPrefs.config.collect { cfg ->
                overlayView?.updateConfig(cfg)
                updateWindowPosition(cfg)
                val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
                overlayView?.visibility = when {
                    !cfg.enabled -> android.view.View.GONE
                    cfg.hideInLandscape && landscape -> android.view.View.GONE
                    else -> android.view.View.VISIBLE
                }
            }
        }
        scope.launch {
            IslandEventBus.isMusicActive.collect { active ->
                overlayView?.updateMusicActive(active)
            }
        }
        scope.launch {
            IslandEventBus.callInfo.collect { call ->
                overlayView?.updateCall(call)
            }
        }
        scope.launch {
            IslandEventBus.batteryInfo.collect { info ->
                overlayView?.updateBattery(info)
            }
        }
        scope.launch {
            IslandEventBus.timerInfo.collect { info ->
                overlayView?.updateTimer(info)
            }
        }
        scope.launch {
            IslandEventBus.alertEvents.collect { alert ->
                overlayView?.showAlert(alert)
            }
        }
        scope.launch {
            IslandEventBus.torchEnabled.collect { on ->
                overlayView?.updateTorchState(on)
            }
        }
        scope.launch {
            IslandEventBus.timerCommands.collect { cmd ->
                handleTimerCommand(cmd)
            }
        }
    }

    private fun handleTimerCommand(cmd: TimerCommand) {
        handler.removeCallbacks(timerTickRunnable)
        when (cmd) {
            is TimerCommand.Start -> {
                IslandEventBus.updateTimer(
                    TimerInfo(
                        totalSeconds = cmd.seconds,
                        remainingSeconds = cmd.seconds,
                        isRunning = true,
                        label = cmd.label
                    )
                )
                handler.postDelayed(timerTickRunnable, 1000L)
            }
            TimerCommand.TogglePause -> {
                val cur = IslandEventBus.timerInfo.value
                if (cur.isActive) {
                    val running = !cur.isRunning
                    IslandEventBus.updateTimer(cur.copy(isRunning = running))
                    if (running) handler.postDelayed(timerTickRunnable, 1000L)
                }
            }
            is TimerCommand.AddSeconds -> {
                val cur = IslandEventBus.timerInfo.value
                val base = if (cur.isActive) cur else TimerInfo(totalSeconds = 0, remainingSeconds = 0, isRunning = false)
                val updated = base.copy(
                    totalSeconds = base.totalSeconds + cmd.seconds,
                    remainingSeconds = base.remainingSeconds + cmd.seconds
                )
                IslandEventBus.updateTimer(updated)
                if (updated.isRunning) handler.postDelayed(timerTickRunnable, 1000L)
            }
            TimerCommand.Reset -> {
                IslandEventBus.updateTimer(TimerInfo())
            }
        }
    }

    private fun buzzFinished() {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 140, 80, 140), -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(longArrayOf(0, 140, 80, 140), -1)
            }
        } catch (_: Exception) {
        }
    }

    private fun resizeWindow(widthPx: Int, heightPx: Int) {
        val params = layoutParams ?: return
        val view = overlayView ?: return
        if (!isAdded) return
        params.width = widthPx
        params.height = heightPx
        try {
            windowManager?.updateViewLayout(view, params)
        } catch (_: Exception) {
        }
    }

    private fun updateWindowPosition(cfg: IslandConfig) {
        val params = layoutParams ?: return
        val view = overlayView ?: return
        if (!isAdded) return
        params.x = dp(cfg.offsetXDp)
        params.y = dp(cfg.offsetYDp)
        if (overlayView?.isExpanded() == false) {
            params.width = dp(cfg.widthDp)
            params.height = dp(cfg.heightDp)
        }
        try {
            windowManager?.updateViewLayout(view, params)
        } catch (_: Exception) {
        }
    }

    private fun removeOverlay() {
        if (isAdded && overlayView != null) {
            try {
                windowManager?.removeView(overlayView)
            } catch (_: Exception) {
            }
            isAdded = false
        }
        overlayView = null
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    companion object {
        private const val NOTIF_ID = 1001
        const val ACTION_STOP = "com.dynamicnotch.app.ACTION_STOP"

        fun start(context: Context) {
            val intent = Intent(context, IslandOverlayService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, IslandOverlayService::class.java))
        }
    }
}
