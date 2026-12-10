<p align="center">
  <img src="docs/permguard_banner.jpg" alt="PermGuard" width="100%" />
</p>

# 🛡️ PermGuard — Android Privacy & Permission Auto-Revoker (Shizuku)

**PermGuard** es una aplicación nativa para Android (Kotlin + Jetpack Compose) que protege tu privacidad revocando automáticamente permisos sensibles (**Ubicación, Cámara, Micrófono, Contactos y Llamadas**) cuando las aplicaciones no están en primer plano.

> **¿Por qué fuera de Google Play?**  
> Las políticas de Google Play restringen herramientas que auditan todos los paquetes (`QUERY_ALL_PACKAGES`) y automatizan la revocación de permisos vía **Shizuku** (`pm revoke` / `dumpsys appops`). Aquí tienes el código fuente completo y el APK directo.

---

## 💛 Apoya el proyecto / Support the project

PermGuard es **gratuito, sin anuncios y sin rastreadores**, y seguirá así. Si te sirve, puedes apoyar su desarrollo con **la cantidad que quieras**:

[![Donar](https://img.shields.io/badge/Donar%20%2F%20Donate-Support%20PermGuard-635BFF?style=for-the-badge&logo=stripe&logoColor=white)](https://buy.stripe.com/aFa3cu4JGggk2ENfuibbG01)

El enlace detecta tu moneda automáticamente (**pesos mexicanos** en México, **dólares** en el resto del mundo; desde 1 USD / 20 MXN). Si prefieres pagar en MXN desde fuera de México: [donar en MXN](https://buy.stripe.com/cNi8wO5NK9RWenv4PEbbG02).

> *Payments are handled by **Stripe** (no account needed). Donations are voluntary and grant no exclusive features or priority.*

---

## ✨ Funciones reales implementadas

1. **Revocación automática con Shizuku (`PrivilegedService.kt`)**
   - Ejecuta `pm revoke` y `pm grant` bajo UID 2000 (`shell`) o UID 0 (`root`) sin modificar el sistema ni requerir root.
   - Botón **"Quitar a todas"** y control granular permiso por permiso.
2. **Vigilancia en segundo plano (`AutoRevokeWorker.kt`)**
   - Worker periódico cada 15 minutos con `WorkManager`.
   - Consulta `dumpsys appops` y `dumpsys activity activities` para detectar apps inactivas usando GPS, cámara o micrófono en segundo plano, revoca el permiso y envía una alerta local.
3. **Modo Camuflaje GPS (`FakeDataEngine.kt`)**
   - Inyecta coordenadas señuelo (*Polo Norte, Punto Nemo, Sahara, Tokio, Berlín*) usando `LocationManager` (`TestProvider`).
   - *Requisito:* seleccionar PermGuard en *Opciones de desarrollador → Seleccionar app para simular ubicación*.
4. **Modo Asistente (sin Shizuku)**
   - Lista las apps con permisos sensibles activos y abre directamente su pantalla de permisos en Ajustes.
5. **Lista Blanca (Excepciones)**
   - Protege apps esenciales (ej. Maps, WhatsApp) para que nunca sean revocadas automáticamente.

---

## 📥 Instalación

1. Descarga `PermGuard.apk` desde [Releases](../../releases).
2. *(Opcional, recomendado)* Instala e inicia [Shizuku](https://shizuku.rikka.app/) mediante Depuración inalámbrica.
3. Abre **PermGuard** y concede acceso a Shizuku cuando lo solicite.

---

## 🛠️ Compilación desde código fuente

```bash
./gradlew assembleDebug
```

Requisitos: Android Studio / JDK 17+, Android SDK.

---

## 📄 Licencia y Apoyo

Publicado bajo licencia **GNU General Public License v3.0 (GPLv3)** — consulta el archivo [LICENSE](LICENSE). Si te ayuda a proteger tu privacidad, deja una ⭐ en el repositorio.
