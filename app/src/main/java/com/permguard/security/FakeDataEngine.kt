package com.permguard.security

import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.SystemClock
import android.util.Log

enum class SpoofPreset(
    val title: String,
    val description: String,
    val latitude: Double,
    val longitude: Double,
    val countryOrPlace: String
) {
    NORTH_POLE("Polo Norte (Ártico)", "En medio del océano ártico, sin torres ni caminos", 85.0, 0.0, "Océano Ártico"),
    PACIFIC_OCEAN("Punto Nemo (Pacífico)", "El lugar más inaccesible del planeta tierra", -48.8767, -123.3933, "Océano Pacífico Sur"),
    SAHARA_DESERT("Desierto del Sahara", "Arenas vacías sin presencia de comercios ni rutas", 23.4162, 25.6628, "Sahara Central"),
    TOKYO("Tokio, Japón", "Shibuya Crossing, millones de personas de camuflaje", 35.6595, 139.7005, "Japón"),
    BERLIN("Berlín, Alemania", "Plaza Alexanderplatz", 52.5219, 13.4132, "Alemania")
}

/**
 * Motor para alimentar con coordenadas señuelo (falsas) a apps que insisten en pedir ubicación
 * (como inDrive, redes sociales o rastreadores).
 */
object FakeDataEngine {

    private const val TAG = "FakeDataEngine"
    private var isSpoofingActive = false
    private var currentPreset = SpoofPreset.NORTH_POLE

    fun enableMockLocation(context: Context, preset: SpoofPreset = SpoofPreset.NORTH_POLE): Boolean {
        currentPreset = preset
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)

        try {
            for (p in providers) {
                try {
                    lm.removeTestProvider(p)
                } catch (_: Throwable) {}

                lm.addTestProvider(
                    p,
                    false, false, false, false,
                    true, true, true,
                    1, 1
                )
                lm.setTestProviderEnabled(p, true)
            }
            isSpoofingActive = true
            pushLocation(context, preset.latitude, preset.longitude)
            Log.i(TAG, "Mock provider enabled successfully at: ${preset.title}")
            return true
        } catch (e: Throwable) {
            Log.w(TAG, "Could not enable test provider directly: ${e.message}")
            return false
        }
    }

    fun pushLocation(context: Context, lat: Double, lon: Double) {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)

        for (p in providers) {
            try {
                val mockLoc = Location(p).apply {
                    latitude = lat
                    longitude = lon
                    altitude = 15.0
                    time = System.currentTimeMillis()
                    elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
                    accuracy = 5.0f
                    speed = 0.0f
                    bearing = 0.0f
                }
                lm.setTestProviderLocation(p, mockLoc)
            } catch (e: Throwable) {
                Log.w(TAG, "Error pushing location to $p: ${e.message}")
            }
        }
    }

    fun disableMockLocation(context: Context) {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        for (p in providers) {
            try {
                lm.removeTestProvider(p)
            } catch (_: Throwable) {}
        }
        isSpoofingActive = false
        Log.i(TAG, "Mock provider disabled.")
    }

    fun isSpoofing(): Boolean = isSpoofingActive
    fun getActivePreset(): SpoofPreset = currentPreset
}
