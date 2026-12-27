package com.dynamicnotch.app.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.dynamicnotch.app.data.IslandEventBus
import com.dynamicnotch.app.data.IslandPrefs
import com.dynamicnotch.app.data.MediaCommand
import com.dynamicnotch.app.data.MediaInfo
import com.dynamicnotch.app.data.NotificationInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class IslandNotificationListener : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var mediaSessionManager: MediaSessionManager? = null
    private var activeController: MediaController? = null

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        attachBestController(controllers)
    }

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            publishCurrentMedia()
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            publishCurrentMedia()
        }

        override fun onSessionDestroyed() {
            activeController = null
            IslandEventBus.updateMedia(MediaInfo())
            refreshSessions()
        }
    }

    private val progressUpdater = object : Runnable {
        override fun run() {
            val ctrl = activeController
            val state = ctrl?.playbackState
            if (ctrl != null && state?.state == PlaybackState.STATE_PLAYING) {
                publishCurrentMedia()
                mainHandler.postDelayed(this, 1000L)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        IslandPrefs.init(this)
        serviceScope.launch {
            IslandEventBus.mediaCommands.collect { cmd ->
                handleMediaCommand(cmd)
            }
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        IslandEventBus.setListenerConnected(true)
        try {
            mediaSessionManager = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
            val cn = ComponentName(this, IslandNotificationListener::class.java)
            mediaSessionManager?.addOnActiveSessionsChangedListener(sessionsListener, cn)
            refreshSessions()
        } catch (_: SecurityException) {
            // Permission not granted yet
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        IslandEventBus.setListenerConnected(false)
        cleanupMedia()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn == null) return

        val config = IslandPrefs.config.value
        if (!config.notificationsEnabled) return

        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return
        if (config.blockedNotifPackages.contains(pkg)) return
        if (sbn.isOngoing) return

        val notification = sbn.notification ?: return
        // Skip media-style notifications (handled natively by MediaSession)
        if (notification.extras?.containsKey(Notification.EXTRA_MEDIA_SESSION) == true) return
        // Skip group summary duplicates
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
            ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
            ?: ""

        if (title.isBlank() && text.isBlank()) return

        val pm = packageManager
        val appName = try {
            val info = pm.getApplicationInfo(pkg, 0)
            pm.getApplicationLabel(info).toString()
        } catch (_: Exception) {
            pkg
        }
        val appIcon = try {
            pm.getApplicationIcon(pkg)
        } catch (_: Exception) {
            null
        }

        IslandEventBus.postNotification(
            NotificationInfo(
                key = sbn.key ?: "$pkg-${System.currentTimeMillis()}",
                packageName = pkg,
                appName = appName,
                title = title.ifBlank { appName },
                text = text,
                appIcon = appIcon,
                contentIntent = notification.contentIntent,
                postedAtMs = System.currentTimeMillis()
            )
        )
    }

    override fun onDestroy() {
        cleanupMedia()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun refreshSessions() {
        try {
            val cn = ComponentName(this, IslandNotificationListener::class.java)
            val list = mediaSessionManager?.getActiveSessions(cn)
            attachBestController(list)
        } catch (_: Exception) {
        }
    }

    private fun attachBestController(controllers: List<MediaController>?) {
        val list = controllers.orEmpty()
        val best = list.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: list.firstOrNull {
            it.metadata != null
        } ?: list.firstOrNull()

        if (best?.sessionToken == activeController?.sessionToken) {
            publishCurrentMedia()
            return
        }

        activeController?.unregisterCallback(controllerCallback)
        activeController = best
        activeController?.registerCallback(controllerCallback, mainHandler)
        publishCurrentMedia()
    }

    private fun publishCurrentMedia() {
        val ctrl = activeController
        if (ctrl == null) {
            IslandEventBus.updateMedia(MediaInfo())
            mainHandler.removeCallbacks(progressUpdater)
            return
        }

        val metadata = ctrl.metadata
        val playbackState = ctrl.playbackState
        val isPlaying = playbackState?.state == PlaybackState.STATE_PLAYING

        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: ""
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            ?: ""
        val duration = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        val art = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val position = playbackState?.position?.coerceAtLeast(0L) ?: 0L

        IslandEventBus.updateMedia(
            MediaInfo(
                packageName = ctrl.packageName ?: "",
                title = title,
                artist = artist,
                isPlaying = isPlaying,
                positionMs = position,
                durationMs = duration,
                albumArt = art,
                updatedAtMs = System.currentTimeMillis()
            )
        )

        mainHandler.removeCallbacks(progressUpdater)
        if (isPlaying) {
            mainHandler.postDelayed(progressUpdater, 1000L)
        }
    }

    private fun handleMediaCommand(command: MediaCommand) {
        val ctrl = activeController ?: return
        val tc = ctrl.transportControls
        when (command) {
            MediaCommand.PlayPause -> {
                if (ctrl.playbackState?.state == PlaybackState.STATE_PLAYING) {
                    tc.pause()
                } else {
                    tc.play()
                }
            }
            MediaCommand.Next -> tc.skipToNext()
            MediaCommand.Previous -> tc.skipToPrevious()
            is MediaCommand.SeekTo -> tc.seekTo(command.positionMs)
            MediaCommand.OpenPlayer -> {
                try {
                    val pending = ctrl.sessionActivity
                    if (pending != null) {
                        pending.send()
                    } else {
                        val pkg = ctrl.packageName
                        if (!pkg.isNullOrBlank()) {
                            val launch = packageManager.getLaunchIntentForPackage(pkg)
                            launch?.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            if (launch != null) startActivity(launch)
                        }
                    }
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun cleanupMedia() {
        mainHandler.removeCallbacks(progressUpdater)
        activeController?.unregisterCallback(controllerCallback)
        activeController = null
        try {
            mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionsListener)
        } catch (_: Exception) {
        }
    }
}
