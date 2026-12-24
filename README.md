# AutoHz

> [!IMPORTANT]
> **Compatibilidad / Dispositivo de prueba**: Todas las pruebas de esta aplicación se realizaron **únicamente en un Xiaomi 17T Pro (`2602EPTC0G`, HyperOS 4 / Android 17, panel `60 / 90 / 120 / 144 Hz`)**. Las claves internas de tasa de refresco y el comportamiento pueden variar en otros dispositivos o capas de Android.

Aplicación Android autónoma y ultraligera (Kotlin + Jetpack Compose) que gestiona dinámicamente la tasa de refresco de la pantalla para extender la autonomía de la batería.

## Características (`v1.6.0`)

- **Sin permiso `INTERNET`**: cero telemetría, cero anuncios y lógica ejecutada en un `HandlerThread` en segundo plano.
- **Detección dinámica de hardware**: lee los modos reales soportados desde `Display.supportedModes` (`60 / 90 / 120 / 144 Hz` en Xiaomi 17T Pro).
- **Perfil autónomo fluido (sin micro-pausas)**:
  - Uso diario por defecto: **`90 Hz`** estables (sin cambio cada 2 s por defecto para evitar frenos de SurfaceFlinger en paneles no-LTPO).
  - Apps de video (**YouTube, Netflix, Prime Video, Disney+, Peacock, TikTok, Google TV, Mi Video, Twitch, VLC**): baja automáticamente a **`60 Hz`**.
  - Juegos detectados automáticamente: sube a **`144 Hz`**.
  - Protección térmica, modo nocturno y batería baja: bajan a **`60 Hz`**.
- **Reglas por aplicación**: toca cualquier app en *Reglas por aplicación* para alternar **`Auto → 60 Hz → 144 Hz`**.
- **Píldora flotante opcional de Hz** en la esquina superior derecha con código de color (Verde `60 Hz`, Ámbar `90 Hz`, Blanco `120 Hz`, Cian `144 Hz`).
- **Auto-inicio con Android** (`BootReceiver`) y **Quick Settings Tile** en el Centro de Control.

## Compilar, instalar y conceder permisos por ADB

```powershell
gradle assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk

# Permisos requeridos (una sola vez)
adb shell pm grant com.seba.autohz android.permission.WRITE_SECURE_SETTINGS
adb shell appops set com.seba.autohz WRITE_SETTINGS allow
adb shell appops set com.seba.autohz SYSTEM_ALERT_WINDOW allow
adb shell appops set com.seba.autohz GET_USAGE_STATS allow
adb shell pm grant com.seba.autohz android.permission.POST_NOTIFICATIONS
```

En HyperOS, activa **Inicio automático** y **Ahorro de batería → Sin restricciones** para **AutoHz**.
