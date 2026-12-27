package com.dynamicnotch.app.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.util.TypedValue
import android.view.Gravity
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.dynamicnotch.app.DynamicNotchApp
import com.dynamicnotch.app.MainActivity
import com.dynamicnotch.app.R
import com.dynamicnotch.app.data.IslandConfig
import com.dynamicnotch.app.data.IslandEventBus
import com.dynamicnotch.app.data.IslandPrefs
import com.dynamicnotch.app.overlay.DynamicIslandOverlayView
import com.dynamicnotch.app.util.PermissionUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class IslandOverlayService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var windowManager: WindowManager? = null
    private var overlayView: DynamicIslandOverlayView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var isAdded = false
    private var lastNotifKey: String? = null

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
        observeState()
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
        scope.cancel()
        removeOverlay()
        IslandEventBus.setServiceRunning(false)
        super.onDestroy()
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
        val view = DynamicIslandOverlayView(this) { w, h, _ ->
            resizeWindow(w, h)
        }
        overlayView = view

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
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
            IslandEventBus.mediaInfo.collect { media ->
                overlayView?.updateMedia(media)
            }
        }

        scope.launch {
            IslandEventBus.latestNotification.collect { notif ->
                if (notif != null && notif.key != lastNotifKey) {
                    lastNotifKey = notif.key
                    overlayView?.showNotification(notif)
                }
            }
        }

        scope.launch {
            IslandEventBus.testNotificationTrigger.collect { notif ->
                lastNotifKey = notif.key
                overlayView?.showNotification(notif)
            }
        }

        scope.launch {
            IslandEventBus.torchEnabled.collect { on ->
                overlayView?.updateTorchState(on)
            }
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
