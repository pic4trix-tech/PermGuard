package com.permguard.security

import android.os.Process
import android.util.Log
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * Servicio ejecutado con UID 2000 (shell/ADB) o UID 0 (root) a través de Shizuku.
 * Permite revocar o restaurar permisos peligrosos en cualquier aplicación instalada.
 */
class PrivilegedService : IPrivilegedService.Stub() {

    companion object {
        private const val TAG = "PrivilegedService"
    }

    override fun destroy() {
        Log.i(TAG, "Terminating PrivilegedService process (PID=${Process.myPid()})")
        System.exit(0)
    }

    override fun revokePermission(packageName: String, permission: String): Int {
        Log.i(TAG, "Revoking permission $permission from $packageName via shell")
        val cmd = "pm revoke $packageName $permission"
        val result = executeShell(cmd)
        Log.i(TAG, "Result for '$cmd': $result")
        return if (result.contains("error", ignoreCase = true) || result.contains("exception", ignoreCase = true)) {
            -1
        } else {
            0
        }
    }

    override fun grantPermission(packageName: String, permission: String): Int {
        Log.i(TAG, "Granting permission $permission to $packageName via shell")
        val cmd = "pm grant $packageName $permission"
        val result = executeShell(cmd)
        Log.i(TAG, "Result for '$cmd': $result")
        return if (result.contains("error", ignoreCase = true) || result.contains("exception", ignoreCase = true)) {
            -1
        } else {
            0
        }
    }

    override fun checkActiveAppOps(): String {
        // Ejecuta dumpsys appops filtrado para obtener las operaciones activas en tiempo real
        return executeShell("dumpsys appops | grep -E 'Active|isrunning=true|COARSE_LOCATION|FINE_LOCATION|CAMERA|RECORD_AUDIO'")
    }

    override fun getForegroundPackage(): String {
        // Obtiene la app que está actualmente en primer plano (interactuando con el usuario)
        val out = executeShell("dumpsys activity activities | grep -E 'topResumedActivity|mResumedActivity'")
        // Formato típico: topResumedActivity=ActivityRecord{... u0 com.indrive.app/...}
        val match = Regex("""([a-zA-Z0-9_]+(?:\.[a-zA-Z0-9_]+)+)/""").find(out)
        return match?.groupValues?.get(1) ?: ""
    }

    override fun executeShell(command: String): String {
        return try {
            val process = Runtime.getRuntime().exec(arrayOf("sh", "-c", command))
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            val errReader = BufferedReader(InputStreamReader(process.errorStream))
            val sb = StringBuilder()
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                sb.append(line).append("\n")
            }
            while (errReader.readLine().also { line = it } != null) {
                sb.append("ERR: ").append(line).append("\n")
            }
            process.waitFor()
            sb.toString().trim()
        } catch (e: Throwable) {
            "EXCEPTION: ${e.message}"
        }
    }
}
