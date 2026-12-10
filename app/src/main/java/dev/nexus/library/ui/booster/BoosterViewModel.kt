package dev.nexus.library.ui.booster

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.nexus.library.booster.ActiveSession
import dev.nexus.library.booster.BoosterPermission
import dev.nexus.library.booster.BoosterPermissions
import dev.nexus.library.booster.BoosterSettings
import dev.nexus.library.booster.BoosterStore
import dev.nexus.library.booster.DeviceStats
import dev.nexus.library.booster.DeviceStatsReader
import dev.nexus.library.booster.GameSessionManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class BoosterViewModel @Inject constructor(
    private val store: BoosterStore,
    private val permissions: BoosterPermissions,
    private val statsReader: DeviceStatsReader,
    private val sessions: GameSessionManager,
) : ViewModel() {

    val settings: StateFlow<BoosterSettings> =
        store.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BoosterSettings())

    val activeSession: StateFlow<ActiveSession?> =
        sessions.activeSession.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _granted = MutableStateFlow<Map<BoosterPermission, Boolean>>(emptyMap())
    val granted = _granted.asStateFlow()

    private val _stats = MutableStateFlow<DeviceStats?>(null)
    val stats = _stats.asStateFlow()

    init {
        viewModelScope.launch {
            while (isActive) {
                _stats.value = statsReader.read()
                delay(5_000)
            }
        }
    }

    /** Al volver de una pantalla de permisos del sistema. */
    fun refreshPermissions() {
        _granted.value = BoosterPermission.entries.associateWith(permissions::isGranted)
        _batteryUnrestricted.value = permissions.isIgnoringBatteryOptimizations()
    }

    fun update(transform: (BoosterSettings) -> BoosterSettings) {
        viewModelScope.launch { store.update(transform) }
    }

    private val _batteryUnrestricted = MutableStateFlow(true)
    val batteryUnrestricted = _batteryUnrestricted.asStateFlow()

    fun permissionIntent(permission: BoosterPermission): Intent = permissions.settingsIntent(permission)

    fun batteryIntent(): Intent = permissions.batteryOptimizationIntent()

    fun endSession() {
        viewModelScope.launch { sessions.end() }
    }
}
