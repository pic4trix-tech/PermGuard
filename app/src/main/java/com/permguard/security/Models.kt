package com.permguard.security

import android.graphics.drawable.Drawable

enum class DangerousPermission(
    val androidPermission: String,
    val displayName: String,
    val icon: String,
    val dangerLevel: String
) {
    LOCATION(
        "android.permission.ACCESS_FINE_LOCATION",
        "Ubicación Precisa",
        "📍",
        "ALTO"
    ),
    COARSE_LOCATION(
        "android.permission.ACCESS_COARSE_LOCATION",
        "Ubicación Aproximada",
        "🗺️",
        "MEDIO"
    ),
    CAMERA(
        "android.permission.CAMERA",
        "Cámara",
        "📷",
        "CRÍTICO"
    ),
    RECORD_AUDIO(
        "android.permission.RECORD_AUDIO",
        "Micrófono",
        "🎙️",
        "CRÍTICO"
    ),
    READ_CONTACTS(
        "android.permission.READ_CONTACTS",
        "Contactos",
        "👥",
        "ALTO"
    ),
    READ_CALL_LOG(
        "android.permission.READ_CALL_LOG",
        "Registro de Llamadas",
        "📞",
        "ALTO"
    ),
    BODY_SENSORS(
        "android.permission.BODY_SENSORS",
        "Sensores Corporales",
        "💓",
        "MEDIO"
    );

    companion object {
        fun fromAndroidPermission(perm: String): DangerousPermission? {
            return entries.firstOrNull { it.androidPermission == perm }
        }
    }
}

data class PermissionItem(
    val permission: DangerousPermission,
    val isGranted: Boolean
)

data class MonitoredApp(
    val packageName: String,
    val appName: String,
    val icon: Drawable? = null,
    val permissions: List<PermissionItem> = emptyList(),
    val isSystemApp: Boolean = false,
    val isWhitelisted: Boolean = false,
    val isAutoRevokeEnabled: Boolean = true,
    val lastUsedTimestamp: Long = 0L,
    val isCurrentlyRunning: Boolean = false
) {
    val activeDangerousCount: Int
        get() = permissions.count { it.isGranted }
}

enum class ShizukuStatus {
    NOT_INSTALLED,
    STOPPED,
    WAITING_PERMISSION,
    PERMISSION_DENIED,
    READY_PRIVILEGED
}

data class SensorAbuseAlert(
    val packageName: String,
    val appName: String,
    val permission: DangerousPermission,
    val timestampMs: Long = System.currentTimeMillis(),
    val isAutoRevoked: Boolean = false
)

data class PermGuardState(
    val shizukuStatus: ShizukuStatus = ShizukuStatus.STOPPED,
    val isAutoRevokeServiceRunning: Boolean = false,
    val apps: List<MonitoredApp> = emptyList(),
    val isLoading: Boolean = false,
    val searchQuery: String = "",
    val filterOnlyWithPermissions: Boolean = true,
    val totalRevocationsCount: Int = 0,
    val lastActionLog: String = "Iniciando PermGuard...",
    val recentAlerts: List<SensorAbuseAlert> = emptyList(),
    val isLocationSpoofingActive: Boolean = false,
    val activeSpoofPreset: SpoofPreset = SpoofPreset.NORTH_POLE,
    val inspectedAppDestinations: Map<String, List<TrafficDestination>> = emptyMap()
)
