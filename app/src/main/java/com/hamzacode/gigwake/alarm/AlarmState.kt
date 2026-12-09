package com.hamzacode.gigwake.alarm

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ActiveAlarmState(
    val historyEntryId: String,
    val sourcePackage: String,
    val appName: String,
    val title: String,
    val text: String,
    val readTextAloud: Boolean,
    val holdToStopSeconds: Int,
    val elapsedSeconds: Int = 0,
    val isEscalated: Boolean = false,
    val isTest: Boolean = false
)

object AlarmStateHolder {
    private val _activeAlarm = MutableStateFlow<ActiveAlarmState?>(null)
    val activeAlarm: StateFlow<ActiveAlarmState?> = _activeAlarm.asStateFlow()

    fun set(state: ActiveAlarmState?) {
        _activeAlarm.value = state
    }

    fun updateProgress(elapsedSeconds: Int, isEscalated: Boolean) {
        val current = _activeAlarm.value ?: return
        _activeAlarm.value = current.copy(
            elapsedSeconds = elapsedSeconds,
            isEscalated = isEscalated
        )
    }
}
