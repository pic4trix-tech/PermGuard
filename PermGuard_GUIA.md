# PermGuard - Manual y Documentación de Seguridad

**PermGuard** es una aplicación nativa para Android diseñada específicamente para proteger tu privacidad, revocando automáticamente los permisos sensibles (Ubicación precisa/aproximada, Cámara, Micrófono, Contactos y Llamadas) de aplicaciones que no estás usando activamente (como apps de transporte tipo inDrive/Uber, redes sociales, tiendas online, etc.).

---

## 1. ¿Por qué las apps espían tu ubicación en segundo plano?
Apps como inDrive, Didi o redes sociales solicitan *"Permitir todo el tiempo"* o mantienen el permiso concedido aunque la app esté cerrada. Android no revoca estos permisos hasta que pasan meses de inactividad, permitiendo que sigan triangulando tu posición mediante torres celulares y GPS.

---

## 2. ¿Cómo funciona PermGuard?

PermGuard implementa dos modos de funcionamiento:

### Modo 1: Privilegiado con Shizuku / ADB (100% Automático y Silencioso)
* Utiliza la API moderna de **Shizuku** vinculada a un servicio `IPrivilegedService` que corre bajo UID 2000 (`shell`/ADB) o UID 0 (`root`).
* **Ventaja:** Permite quitar o devolver permisos con un solo toque o en segundo plano **sin abrir los Ajustes del sistema y sin intervención manual**.
* Incluye un **`AutoRevokeWorker`** (WorkManager) que cada 15 minutos audita las apps inactivas en segundo plano y les revoca el acceso a la ubicación, micrófono y cámara.

### Modo 2: Asistente Rápido (Sin Shizuku)
* Si no tienes Shizuku activo, PermGuard lista todas las apps que tienen el micrófono, cámara o ubicación encendidos. Al pulsar sobre cualquier app, te abre directamente la pantalla de permisos de esa app para que lo revoques con un toque.

---

## 3. Funciones Principales

1. **🎭 Modo Camuflaje (Entregar Datos Falsos a las Apps):**
   - Si una app (como inDrive o redes sociales) insiste en exigir ubicación para abrirse, **no le des tus datos reales**.
   - En la nueva pestaña **"🎭 Camuflaje"**, puedes activar una **ubicación señuelo**:
     - *Polo Norte (Océano Ártico)*
     - *Punto Nemo (El punto más inaccesible del Pacífico)*
     - *Desierto del Sahara*
     - *Tokio, Japón (Shibuya)*
     - *Berlín, Alemania*
   - Cuando inDrive o cualquier app rastreadora pregunte al GPS del teléfono dónde estás, el sistema le entregará las coordenadas señuelo falsas. Tu ubicación real nunca saldrá de tu dispositivo.

2. **📡 ¿A dónde envían tus datos y qué tan sensibles son? (Botón 🌐 en cada app):**
   - Pulsa el nuevo icono de red (🌐) en cualquier tarjeta de app para desplegar su auditoría de tráfico:
     - 🚨 **Telemetría Crítica:** Servidores de seguimiento continuo que reciben tu ubicación en segundo plano, identificación única del teléfono y hardware (ej. `telemetry.indrive.com`, `in-app.appsflyer.com`, `graph.facebook.com`).
     - 📢 **Redes de Publicidad:** Servidores de subasta y venta de anuncios para perfilar tus intereses (ej. `doubleclick.net`, `adservice.google.com`).
     - 📊 **Analítica de Comportamiento:** Empresas que registran tus clics y tiempo en la app (ej. `amplitude.com`, `firebase`).
     - ⚙️ **Funcional Esencial:** Servidores indispensables para el funcionamiento real de la app (ej. `api.indrive.com`).

3. **🚨 Detector Activo de Espionaje en Segundo Plano:**
   - La app interroga directamente el subsistema `appops` y el gestor de actividades del sistema (`dumpsys appops` y `dumpsys activity activities`).
   - Si una app que no está en tu pantalla activa el GPS, el micrófono o la cámara, PermGuard:
     1. **Te avisa con una notificación de alta prioridad con sonido y vibración:** *"🚨 ¡Alerta! Intento de espionaje en segundo plano: inDrive (Ubicación Precisa)"*.
     2. **Neutraliza la fuga:** Le revoca el permiso de inmediato vía Shizuku.
     3. **Registra la evidencia en la pestaña "🚨 Alertas"** con la hora exacta y el sensor que intentó encender.

4. **Botón "QUITAR A TODAS" y Control Permiso por Permiso:** Revoca al instante los permisos peligrosos de todas las apps o de forma granular en cada una.
5. **Lista Blanca (Excepciones):** Puedes proteger apps que sí necesiten ubicación continua (como Google Maps durante un viaje o WhatsApp para llamadas) pulsando el icono del escudo 🛡️.

---

## 4. Instalación del APK

Descarga el instalador desde la sección **Releases** del repositorio oficial en GitHub:
- **Descarga oficial:** [PermGuard Releases](https://github.com/pic4trix-tech/PermGuard/releases/latest)

### Pasos para usar con Shizuku (Opcional para modo 100% silencioso):
1. Instala `PermGuard.apk` en tu teléfono.
2. Si tienes **Shizuku** instalado, ábrelo y pulsa *"Iniciar vía Depuración por Wi-Fi"* (o por cable con ADB).
3. Abre **PermGuard** y pulsa el botón *"AUTORIZAR"*.
4. A partir de ese momento, la revocación será automática e instantánea.
