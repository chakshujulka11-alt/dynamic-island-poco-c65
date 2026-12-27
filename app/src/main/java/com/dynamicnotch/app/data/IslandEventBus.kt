package com.dynamicnotch.app.data

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

sealed class MediaCommand {
    data object PlayPause : MediaCommand()
    data object Next : MediaCommand()
    data object Previous : MediaCommand()
    data class SeekTo(val positionMs: Long) : MediaCommand()
    data object OpenPlayer : MediaCommand()
}

object IslandEventBus {
    private val _mediaInfo = MutableStateFlow(MediaInfo())
    val mediaInfo: StateFlow<MediaInfo> = _mediaInfo.asStateFlow()

    private val _latestNotification = MutableStateFlow<NotificationInfo?>(null)
    val latestNotification: StateFlow<NotificationInfo?> = _latestNotification.asStateFlow()

    private val _listenerConnected = MutableStateFlow(false)
    val listenerConnected: StateFlow<Boolean> = _listenerConnected.asStateFlow()

    private val _serviceRunning = MutableStateFlow(false)
    val serviceRunning: StateFlow<Boolean> = _serviceRunning.asStateFlow()

    private val _torchEnabled = MutableStateFlow(false)
    val torchEnabled: StateFlow<Boolean> = _torchEnabled.asStateFlow()

    private val _mediaCommands = MutableSharedFlow<MediaCommand>(extraBufferCapacity = 16)
    val mediaCommands: SharedFlow<MediaCommand> = _mediaCommands.asSharedFlow()

    private val _testNotificationTrigger = MutableSharedFlow<NotificationInfo>(extraBufferCapacity = 4)
    val testNotificationTrigger: SharedFlow<NotificationInfo> = _testNotificationTrigger.asSharedFlow()

    fun updateMedia(info: MediaInfo) {
        _mediaInfo.value = info
    }

    fun postNotification(info: NotificationInfo) {
        _latestNotification.value = info
    }

    fun clearNotification() {
        _latestNotification.value = null
    }

    fun setListenerConnected(connected: Boolean) {
        _listenerConnected.value = connected
    }

    fun setServiceRunning(running: Boolean) {
        _serviceRunning.value = running
    }

    fun setTorchEnabled(enabled: Boolean) {
        _torchEnabled.value = enabled
    }

    fun sendMediaCommand(command: MediaCommand) {
        _mediaCommands.tryEmit(command)
    }

    fun triggerTestNotification(info: NotificationInfo) {
        _latestNotification.value = info
        _testNotificationTrigger.tryEmit(info)
    }
}
