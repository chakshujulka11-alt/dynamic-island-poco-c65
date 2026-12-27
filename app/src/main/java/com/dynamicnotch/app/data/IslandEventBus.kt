package com.dynamicnotch.app.data

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

sealed class TimerCommand {
    data class Start(val seconds: Int, val label: String = "Focus Timer") : TimerCommand()
    data object TogglePause : TimerCommand()
    data class AddSeconds(val seconds: Int) : TimerCommand()
    data object Reset : TimerCommand()
}

object IslandEventBus {
    private val _serviceRunning = MutableStateFlow(false)
    val serviceRunning: StateFlow<Boolean> = _serviceRunning.asStateFlow()

    private val _isMusicActive = MutableStateFlow(false)
    val isMusicActive: StateFlow<Boolean> = _isMusicActive.asStateFlow()

    private val _torchEnabled = MutableStateFlow(false)
    val torchEnabled: StateFlow<Boolean> = _torchEnabled.asStateFlow()

    private val _batteryInfo = MutableStateFlow(BatteryInfo())
    val batteryInfo: StateFlow<BatteryInfo> = _batteryInfo.asStateFlow()

    private val _timerInfo = MutableStateFlow(TimerInfo())
    val timerInfo: StateFlow<TimerInfo> = _timerInfo.asStateFlow()

    private val _callInfo = MutableStateFlow(CallInfo())
    val callInfo: StateFlow<CallInfo> = _callInfo.asStateFlow()

    private val _alertEvents = MutableSharedFlow<IslandAlert>(extraBufferCapacity = 8)
    val alertEvents: SharedFlow<IslandAlert> = _alertEvents.asSharedFlow()

    private val _timerCommands = MutableSharedFlow<TimerCommand>(extraBufferCapacity = 8)
    val timerCommands: SharedFlow<TimerCommand> = _timerCommands.asSharedFlow()

    fun setServiceRunning(running: Boolean) { _serviceRunning.value = running }
    fun setMusicActive(active: Boolean) { _isMusicActive.value = active }
    fun setTorchEnabled(enabled: Boolean) { _torchEnabled.value = enabled }
    fun updateBattery(info: BatteryInfo) { _batteryInfo.value = info }
    fun updateTimer(info: TimerInfo) { _timerInfo.value = info }
    fun updateCall(info: CallInfo) { _callInfo.value = info }
    fun emitAlert(alert: IslandAlert) { _alertEvents.tryEmit(alert) }
    fun sendTimerCommand(command: TimerCommand) { _timerCommands.tryEmit(command) }
}
