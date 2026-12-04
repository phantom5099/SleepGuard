package com.sleepguard.monitor

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class GuardRuntimeSnapshot(
    val isServiceRunning: Boolean = false,
    val isPreviewMode: Boolean = false,
    val isScreenUnlocked: Boolean = true,
    val isInTriggerWindow: Boolean = false,
    val isInCall: Boolean = false,
    val currentForegroundPackage: String? = null,
    val isTargetAppActive: Boolean = false,
    val activePopupCount: Int = 0,
    val currentLevel: Int = 1,
    val dismissCount: Int = 0
)

object GuardRuntimeState {
    private val _snapshot = MutableStateFlow(GuardRuntimeSnapshot())
    val snapshot: StateFlow<GuardRuntimeSnapshot> = _snapshot.asStateFlow()

    fun update(block: (GuardRuntimeSnapshot) -> GuardRuntimeSnapshot) {
        _snapshot.update(block)
    }

    fun resetStopped() {
        _snapshot.value = GuardRuntimeSnapshot(isServiceRunning = false)
    }
}
