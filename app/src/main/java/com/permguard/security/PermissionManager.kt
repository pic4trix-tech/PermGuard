package com.permguard.security

import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

class PermissionManager(private val context: Context) {

    companion object {
        private const val TAG = "PermissionManager"
        private const val PREFS_NAME = "permguard_prefs"
        private const val KEY_WHITELIST = "whitelist_packages"
        private const val KEY_REVOKE_COUNT = "total_revoked_count"
    }

    private val _state = MutableStateFlow(PermGuardState())
    val state: StateFlow<PermGuardState> = _state.asStateFlow()

    private var privilegedService: IPrivilegedService? = null
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val userServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            if (service != null && service.pingBinder()) {
                privilegedService = IPrivilegedService.Stub.asInterface(service)
                Log.i(TAG, "PrivilegedService connected successfully!")
                _state.update {
                    it.copy(
                        shizukuStatus = ShizukuStatus.READY_PRIVILEGED,
                        lastActionLog = "Conexión privilegiada activa (ADB / Shell)."
                    )
                }
            } else {
                Log.w(TAG, "PrivilegedService binder dead on connection")
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            Log.w(TAG, "PrivilegedService disconnected")
            privilegedService = null
            _state.update {
                it.copy(
                    shizukuStatus = ShizukuStatus.STOPPED,
                    lastActionLog = "Servicio desconectado."
                )
            }
        }
    }

    private val shizukuPermissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (grantResult == PackageManager.PERMISSION_GRANTED) {
            Log.i(TAG, "Shizuku permission granted by user")
            bindPrivilegedService()
        } else {
            Log.w(TAG, "Shizuku permission denied")
            _state.update {
                it.copy(
                    shizukuStatus = ShizukuStatus.PERMISSION_DENIED,
                    lastActionLog = "Permiso de Shizuku denegado por el usuario."
                )
            }
        }
    }

    private val shizukuBinderReceivedListener = Shizuku.OnBinderReceivedListener {
        checkShizukuState()
    }

    private val shizukuBinderDeadListener = Shizuku.OnBinderDeadListener {
        _state.update {
            it.copy(
                shizukuStatus = ShizukuStatus.STOPPED,
                lastActionLog = "Shizuku se detuvo."
            )
        }
    }

    fun init() {
        val totalCount = prefs.getInt(KEY_REVOKE_COUNT, 0)
        _state.update { it.copy(totalRevocationsCount = totalCount) }

        Shizuku.addBinderReceivedListener(shizukuBinderReceivedListener)
        Shizuku.addBinderDeadListener(shizukuBinderDeadListener)
        Shizuku.addRequestPermissionResultListener(shizukuPermissionListener)

        checkShizukuState()
    }

    fun destroy() {
        try {
            Shizuku.removeBinderReceivedListener(shizukuBinderReceivedListener)
            Shizuku.removeBinderDeadListener(shizukuBinderDeadListener)
            Shizuku.removeRequestPermissionResultListener(shizukuPermissionListener)
            unbindPrivilegedService()
        } catch (_: Throwable) {}
    }

    fun checkShizukuState() {
        try {
            if (!Shizuku.pingBinder()) {
                _state.update {
                    it.copy(
                        shizukuStatus = ShizukuStatus.STOPPED,
                        lastActionLog = "Shizuku no está en ejecución. Ábrelo y actívalo vía Wi-Fi o ADB."
                    )
                }
                return
            }

            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                bindPrivilegedService()
            } else if (Shizuku.shouldShowRequestPermissionRationale()) {
                _state.update {
                    it.copy(
                        shizukuStatus = ShizukuStatus.WAITING_PERMISSION,
                        lastActionLog = "PermGuard necesita permiso en Shizuku para protegerte."
                    )
                }
            } else {
                _state.update {
                    it.copy(
                        shizukuStatus = ShizukuStatus.WAITING_PERMISSION,
                        lastActionLog = "Pulsa 'Conectar Shizuku' para autorizar el modo silencioso."
                    )
                }
            }
        } catch (e: Throwable) {
            Log.e(TAG, "Error checking Shizuku: ${e.message}")
            _state.update {
                it.copy(
                    shizukuStatus = ShizukuStatus.NOT_INSTALLED,
                    lastActionLog = "Shizuku no detectado o no compatible."
                )
            }
        }
    }

    fun requestShizukuPermission(requestCode: Int = 101) {
        try {
            if (Shizuku.pingBinder()) {
                Shizuku.requestPermission(requestCode)
            }
        } catch (e: Throwable) {
            Log.e(TAG, "Failed requesting Shizuku permission: ${e.message}")
        }
    }

    private fun bindPrivilegedService() {
        try {
            val args = Shizuku.UserServiceArgs(
                ComponentName(context.packageName, PrivilegedService::class.java.name)
            )
                .daemon(false)
                .processNameSuffix("privileged")
                .version(1)

            Shizuku.bindUserService(args, userServiceConnection)
            _state.update {
                it.copy(
                    shizukuStatus = ShizukuStatus.READY_PRIVILEGED,
                    lastActionLog = "Conectado a Shizuku. Protección activa."
                )
            }
        } catch (e: Throwable) {
            Log.e(TAG, "Failed binding PrivilegedService: ${e.message}")
        }
    }

    private fun unbindPrivilegedService() {
        try {
            privilegedService?.destroy()
        } catch (_: Throwable) {}
        try {
            val args = Shizuku.UserServiceArgs(
                ComponentName(context.packageName, PrivilegedService::class.java.name)
            )
            Shizuku.unbindUserService(args, userServiceConnection, true)
        } catch (_: Throwable) {}
        privilegedService = null
    }

    suspend fun scanApps() = withContext(Dispatchers.IO) {
        _state.update { it.copy(isLoading = true, lastActionLog = "Escaneando permisos de aplicaciones...") }

        val pm = context.packageManager
        val installedApps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
        val whitelist = getWhitelist()

        val monitoredList = mutableListOf<MonitoredApp>()

        for (appInfo in installedApps) {
            // Ignorar nuestra propia app
            if (appInfo.packageName == context.packageName) continue

            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0

            // Analizamos los permisos peligrosos declarados y otorgados
            val permList = mutableListOf<PermissionItem>()

            try {
                val pkgInfo = pm.getPackageInfo(appInfo.packageName, PackageManager.GET_PERMISSIONS)
                val requestedPermissions = pkgInfo.requestedPermissions ?: emptyArray()

                for (danger in DangerousPermission.entries) {
                    if (requestedPermissions.contains(danger.androidPermission)) {
                        val isGranted = pm.checkPermission(danger.androidPermission, appInfo.packageName) == PackageManager.PERMISSION_GRANTED
                        permList.add(PermissionItem(danger, isGranted))
                    }
                }
            } catch (_: Throwable) {}

            // Solo agregamos apps que tengan al menos 1 permiso peligroso declarado
            if (permList.isNotEmpty()) {
                val appLabel = appInfo.loadLabel(pm).toString()
                val icon = try { appInfo.loadIcon(pm) } catch (_: Throwable) { null }
                val isWhitelisted = whitelist.contains(appInfo.packageName)

                monitoredList.add(
                    MonitoredApp(
                        packageName = appInfo.packageName,
                        appName = appLabel,
                        icon = icon,
                        permissions = permList,
                        isSystemApp = isSystem,
                        isWhitelisted = isWhitelisted,
                        isAutoRevokeEnabled = !isWhitelisted
                    )
                )
            }
        }

        // Ordenar primero las que tienen permisos activos (ubicación, cámara, mic) y que no son del sistema
        val sorted = monitoredList.sortedWith(
            compareByDescending<MonitoredApp> { !it.isSystemApp && it.activeDangerousCount > 0 }
                .thenByDescending { it.activeDangerousCount }
                .thenBy { it.appName.lowercase() }
        )

        _state.update {
            it.copy(
                apps = sorted,
                isLoading = false,
                lastActionLog = "Escaneo completado: ${sorted.size} apps con permisos sensibles encontradas."
            )
        }
    }

    suspend fun revokePermission(packageName: String, permission: DangerousPermission): Boolean = withContext(Dispatchers.IO) {
        val service = privilegedService
        if (service != null && _state.value.shizukuStatus == ShizukuStatus.READY_PRIVILEGED) {
            val result = service.revokePermission(packageName, permission.androidPermission)
            val success = result == 0
            if (success) {
                incrementRevocationCounter()
                updateAppPermissionInState(packageName, permission, isGranted = false)
                _state.update {
                    it.copy(lastActionLog = "✅ Permiso ${permission.displayName} revocado a $packageName.")
                }
            } else {
                _state.update {
                    it.copy(lastActionLog = "⚠️ Error al revocar ${permission.displayName} en $packageName.")
                }
            }
            success
        } else {
            // Si Shizuku no está listo, abrir la pantalla de Ajustes de la App para que el usuario lo quite con 1 toque
            openAppPermissionSettings(packageName)
            _state.update {
                it.copy(lastActionLog = "Abriendo Ajustes de $packageName para revocación manual.")
            }
            false
        }
    }

    suspend fun grantPermission(packageName: String, permission: DangerousPermission): Boolean = withContext(Dispatchers.IO) {
        val service = privilegedService
        if (service != null && _state.value.shizukuStatus == ShizukuStatus.READY_PRIVILEGED) {
            val result = service.grantPermission(packageName, permission.androidPermission)
            val success = result == 0
            if (success) {
                updateAppPermissionInState(packageName, permission, isGranted = true)
                _state.update {
                    it.copy(lastActionLog = "Restaurado ${permission.displayName} en $packageName.")
                }
            }
            success
        } else {
            openAppPermissionSettings(packageName)
            false
        }
    }

    suspend fun revokeAllDangerousFromApp(packageName: String): Int = withContext(Dispatchers.IO) {
        val app = _state.value.apps.firstOrNull { it.packageName == packageName } ?: return@withContext 0
        var count = 0
        for (item in app.permissions) {
            if (item.isGranted) {
                val ok = revokePermission(packageName, item.permission)
                if (ok) count++
            }
        }
        count
    }

    suspend fun auditAndRevokeBackgroundAbusers(): List<SensorAbuseAlert> = withContext(Dispatchers.IO) {
        val alerts = mutableListOf<SensorAbuseAlert>()
        val service = privilegedService

        // 1. Obtener la app que el usuario está usando en pantalla en este instante
        val foregroundPackage = try {
            service?.foregroundPackage?.trim() ?: ""
        } catch (_: Throwable) { "" }

        // 2. Obtener operaciones activas del sistema (dumpsys appops)
        val activeOpsOutput = try {
            service?.checkActiveAppOps() ?: ""
        } catch (_: Throwable) { "" }

        // 3. Revisar cada app registrada
        val appsToAudit = _state.value.apps.filter { !it.isWhitelisted && !it.isSystemApp }

        for (app in appsToAudit) {
            val isAppInForeground = foregroundPackage.isNotBlank() &&
                    (app.packageName == foregroundPackage || foregroundPackage.startsWith(app.packageName))

            // Si la app está en segundo plano (NO está en pantalla)
            if (!isAppInForeground) {
                for (permItem in app.permissions) {
                    if (!permItem.isGranted) continue

                    // Verificamos si esta app específica está ejecutando activamente la operación
                    val opKeyword = when (permItem.permission) {
                        DangerousPermission.LOCATION -> "FINE_LOCATION"
                        DangerousPermission.COARSE_LOCATION -> "COARSE_LOCATION"
                        DangerousPermission.CAMERA -> "CAMERA"
                        DangerousPermission.RECORD_AUDIO -> "RECORD_AUDIO"
                        else -> null
                    }

                    val isActivelyAbusing = if (opKeyword != null && activeOpsOutput.isNotBlank()) {
                        activeOpsOutput.contains(app.packageName) && activeOpsOutput.contains(opKeyword)
                    } else {
                        // En modo preventivo: la app no está en pantalla y tiene el permiso activo
                        true
                    }

                    if (isActivelyAbusing) {
                        // Revocamos inmediatamente para cortar el acceso
                        val revoked = revokePermission(app.packageName, permItem.permission)
                        val alert = SensorAbuseAlert(
                            packageName = app.packageName,
                            appName = app.appName,
                            permission = permItem.permission,
                            timestampMs = System.currentTimeMillis(),
                            isAutoRevoked = revoked
                        )
                        alerts.add(alert)
                    }
                }
            }
        }

        if (alerts.isNotEmpty()) {
            _state.update { curr ->
                curr.copy(
                    recentAlerts = (alerts + curr.recentAlerts).take(30),
                    lastActionLog = "🚨 ¡Alerta de Privacidad! ${alerts.size} accesos abusivos detectados y neutralizados."
                )
            }
        }

        alerts
    }

    suspend fun revokeAllBackgroundInactiveApps(): Int = withContext(Dispatchers.IO) {
        val alerts = auditAndRevokeBackgroundAbusers()
        alerts.count { it.isAutoRevoked }
    }

    fun toggleWhitelist(packageName: String) {
        val currentWhitelist = getWhitelist().toMutableSet()
        val willBeWhitelisted = !currentWhitelist.contains(packageName)
        if (willBeWhitelisted) {
            currentWhitelist.add(packageName)
        } else {
            currentWhitelist.remove(packageName)
        }
        prefs.edit().putStringSet(KEY_WHITELIST, currentWhitelist).apply()

        _state.update { curr ->
            val updated = curr.apps.map {
                if (it.packageName == packageName) {
                    it.copy(
                        isWhitelisted = willBeWhitelisted,
                        isAutoRevokeEnabled = !willBeWhitelisted
                    )
                } else it
            }
            curr.copy(apps = updated)
        }
    }

    private fun updateAppPermissionInState(packageName: String, permission: DangerousPermission, isGranted: Boolean) {
        _state.update { curr ->
            val updated = curr.apps.map { app ->
                if (app.packageName == packageName) {
                    val newPerms = app.permissions.map { p ->
                        if (p.permission == permission) p.copy(isGranted = isGranted) else p
                    }
                    app.copy(permissions = newPerms)
                } else app
            }
            curr.copy(apps = updated)
        }
    }

    private fun incrementRevocationCounter() {
        val newCount = _state.value.totalRevocationsCount + 1
        prefs.edit().putInt(KEY_REVOKE_COUNT, newCount).apply()
        _state.update { it.copy(totalRevocationsCount = newCount) }
    }

    private fun getWhitelist(): Set<String> {
        return prefs.getStringSet(KEY_WHITELIST, emptySet()) ?: emptySet()
    }

    fun openAppPermissionSettings(packageName: String) {
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        } catch (_: Throwable) {}
    }

    // ── CAMUFLAJE Y SEÑUELO DE UBICACIÓN (MOCK LOCATION) ──

    fun toggleLocationSpoofing(preset: SpoofPreset = SpoofPreset.NORTH_POLE) {
        val currentlyActive = _state.value.isLocationSpoofingActive
        if (currentlyActive) {
            FakeDataEngine.disableMockLocation(context)
            _state.update {
                it.copy(
                    isLocationSpoofingActive = false,
                    lastActionLog = "Ubicación señuelo desactivada."
                )
            }
        } else {
            // Intentar conceder appops mock_location a nuestra app si Shizuku está listo
            try {
                privilegedService?.executeShell("appops set ${context.packageName} android:mock_location allow")
            } catch (_: Throwable) {}

            val ok = FakeDataEngine.enableMockLocation(context, preset)
            _state.update {
                it.copy(
                    isLocationSpoofingActive = true,
                    activeSpoofPreset = preset,
                    lastActionLog = if (ok) "🛰️ Ubicación señuelo activa: ${preset.title}."
                    else "⚠️ Para ubicación señuelo, activa 'Elegir aplicación para simular ubicación' en Opciones de Desarrollador."
                )
            }
        }
    }

    // ── INSPECCIÓN DE TRÁFICO Y SERVIDORES DESTINO (¿A dónde envían tus datos?) ──

    fun inspectTrafficForApp(packageName: String): List<TrafficDestination> {
        val destinations = NetworkTrafficAnalyzer.getKnownDestinationsForApp(packageName)
        _state.update { curr ->
            val updated = curr.inspectedAppDestinations.toMutableMap()
            updated[packageName] = destinations
            curr.copy(
                inspectedAppDestinations = updated,
                lastActionLog = "Inspeccionados ${destinations.size} destinos de datos para $packageName."
            )
        }
        return destinations
    }
}
