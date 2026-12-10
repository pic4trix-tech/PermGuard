package com.permguard.security

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PermGuardViewModel(application: Application) : AndroidViewModel(application) {

    private val permissionManager = PermissionManager(application)
    val state: StateFlow<PermGuardState> = permissionManager.state
        .stateIn(viewModelScope, SharingStarted.Eagerly, PermGuardState())

    init {
        permissionManager.init()
        scanApps()
        // Iniciar protección en segundo plano automática
        AutoRevokeWorker.schedule(application)
    }

    fun scanApps() {
        viewModelScope.launch {
            permissionManager.scanApps()
        }
    }

    fun requestShizukuPermission() {
        permissionManager.requestShizukuPermission()
    }

    fun checkShizukuState() {
        permissionManager.checkShizukuState()
    }

    fun revokePermission(packageName: String, permission: DangerousPermission) {
        viewModelScope.launch {
            permissionManager.revokePermission(packageName, permission)
        }
    }

    fun grantPermission(packageName: String, permission: DangerousPermission) {
        viewModelScope.launch {
            permissionManager.grantPermission(packageName, permission)
        }
    }

    fun revokeAllFromApp(packageName: String) {
        viewModelScope.launch {
            permissionManager.revokeAllDangerousFromApp(packageName)
        }
    }

    fun revokeAllBackgroundInactiveApps() {
        viewModelScope.launch {
            permissionManager.revokeAllBackgroundInactiveApps()
        }
    }

    fun toggleWhitelist(packageName: String) {
        permissionManager.toggleWhitelist(packageName)
    }

    fun openSettings(packageName: String) {
        permissionManager.openAppPermissionSettings(packageName)
    }

    fun toggleLocationSpoofing(preset: SpoofPreset = SpoofPreset.NORTH_POLE) {
        permissionManager.toggleLocationSpoofing(preset)
    }

    fun inspectAppTraffic(packageName: String) {
        permissionManager.inspectTrafficForApp(packageName)
    }

    override fun onCleared() {
        super.onCleared()
        permissionManager.destroy()
    }
}
