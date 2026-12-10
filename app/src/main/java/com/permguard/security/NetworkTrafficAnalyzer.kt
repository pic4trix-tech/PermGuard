package com.permguard.security

enum class SensitivityCategory(val label: String, val badge: String, val description: String) {
    CRITICAL_TELEMETRY("Telemetría Crítica", "🚨", "Envía identificación del dispositivo, posición o audio a servidores"),
    AD_NETWORK("Redes de Publicidad", "📢", "Monetización y perfilado de tus intereses para vender anuncios"),
    ANALYTICS("Analítica y Rastreo", "📊", "Rastreo de comportamiento, clics y tiempo de uso"),
    ESSENTIAL_FUNCTIONAL("Funcional Esencial", "⚙️", "Servidores necesarios para el funcionamiento de la app (APIs oficiales)")
}

data class TrafficDestination(
    val domain: String,
    val category: SensitivityCategory,
    val company: String,
    val isSensitive: Boolean
)

object NetworkTrafficAnalyzer {

    // Diccionario de dominios comunes a los que las apps móviles envían datos
    private val KNOWN_TRACKERS = mapOf(
        "graph.facebook.com" to TrafficDestination("graph.facebook.com", SensitivityCategory.CRITICAL_TELEMETRY, "Meta / Facebook", true),
        "app-measurement.com" to TrafficDestination("app-measurement.com", SensitivityCategory.ANALYTICS, "Google Firebase Analytics", true),
        "crashlytics.com" to TrafficDestination("crashlytics.com", SensitivityCategory.ANALYTICS, "Google Crashlytics", false),
        "api2.amplitude.com" to TrafficDestination("api2.amplitude.com", SensitivityCategory.ANALYTICS, "Amplitude Tracking", true),
        "in-app.appsflyer.com" to TrafficDestination("in-app.appsflyer.com", SensitivityCategory.CRITICAL_TELEMETRY, "AppsFlyer Attribution (Rastreo)", true),
        "adjust.com" to TrafficDestination("adjust.com", SensitivityCategory.CRITICAL_TELEMETRY, "Adjust (Rastreo de instalación y uso)", true),
        "adservice.google.com" to TrafficDestination("adservice.google.com", SensitivityCategory.AD_NETWORK, "Google Ads", true),
        "doubleclick.net" to TrafficDestination("doubleclick.net", SensitivityCategory.AD_NETWORK, "Google DoubleClick", true),
        "unityads.unity3d.com" to TrafficDestination("unityads.unity3d.com", SensitivityCategory.AD_NETWORK, "Unity Ads", true),
        "telemetry.indrive.com" to TrafficDestination("telemetry.indrive.com", SensitivityCategory.CRITICAL_TELEMETRY, "inDrive Telemetry (GPS / Device ID)", true),
        "api.indrive.com" to TrafficDestination("api.indrive.com", SensitivityCategory.ESSENTIAL_FUNCTIONAL, "inDrive Servidor Principal", false),
        "maps.googleapis.com" to TrafficDestination("maps.googleapis.com", SensitivityCategory.ESSENTIAL_FUNCTIONAL, "Google Maps API", false),
        "location.services.mozilla.com" to TrafficDestination("location.services.mozilla.com", SensitivityCategory.CRITICAL_TELEMETRY, "Triangulación Wi-Fi/Celdas", true)
    )

    /**
     * Deduce la naturaleza del tráfico que una app envía según su paquete y dominios comunes.
     */
    fun getKnownDestinationsForApp(packageName: String): List<TrafficDestination> {
        val list = mutableListOf<TrafficDestination>()

        if (packageName.contains("indrive", ignoreCase = true)) {
            list.add(TrafficDestination("telemetry.indrive.com", SensitivityCategory.CRITICAL_TELEMETRY, "inDrive Servidor de Rastreo (Coordenadas en segundo plano)", true))
            list.add(TrafficDestination("in-app.appsflyer.com", SensitivityCategory.CRITICAL_TELEMETRY, "AppsFlyer (Huella de dispositivo y viajes)", true))
            list.add(TrafficDestination("graph.facebook.com", SensitivityCategory.AD_NETWORK, "Meta SDK (Perfil publicitario)", true))
            list.add(TrafficDestination("api.indrive.com", SensitivityCategory.ESSENTIAL_FUNCTIONAL, "inDrive API (Solicitudes de viaje)", false))
        } else if (packageName.contains("uber", ignoreCase = true) || packageName.contains("didi", ignoreCase = true)) {
            list.add(TrafficDestination("telemetry.didi.com", SensitivityCategory.CRITICAL_TELEMETRY, "Telemetría de posición continua", true))
            list.add(TrafficDestination("api2.amplitude.com", SensitivityCategory.ANALYTICS, "Rastreo de sesión", true))
            list.add(TrafficDestination("app-measurement.com", SensitivityCategory.ANALYTICS, "Google Analytics", false))
        } else if (packageName.contains("instagram", ignoreCase = true) || packageName.contains("facebook", ignoreCase = true)) {
            list.add(TrafficDestination("graph.facebook.com", SensitivityCategory.CRITICAL_TELEMETRY, "Meta Telemetría (Cámara/Mic/Ubicación)", true))
            list.add(TrafficDestination("b-graph.facebook.com", SensitivityCategory.AD_NETWORK, "Perfil publicitario y subasta de anuncios", true))
        } else if (packageName.contains("tiktok", ignoreCase = true)) {
            list.add(TrafficDestination("log.tiktokv.com", SensitivityCategory.CRITICAL_TELEMETRY, "TikTok Telemetría y Portapapeles", true))
            list.add(TrafficDestination("mon.byteoversea.com", SensitivityCategory.CRITICAL_TELEMETRY, "ByteDance Servidor de Monitoreo", true))
        } else {
            // Apps generales: incluir los trackers universales que incorporan casi todos los SDKs
            list.add(TrafficDestination("app-measurement.com", SensitivityCategory.ANALYTICS, "Google Firebase Analytics", false))
            list.add(TrafficDestination("adservice.google.com", SensitivityCategory.AD_NETWORK, "Redes publicitarias para anuncios", true))
        }

        return list
    }
}
