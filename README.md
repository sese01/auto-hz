# AutoHz

Aplicación Android autónoma y ultraligera (Kotlin + Jetpack Compose) que gestiona dinámicamente la tasa de refresco de la pantalla (**60 / 90 / 120 Hz**) para extender la autonomía de la batería en Xiaomi HyperOS 4 / Android 17.

## Características

- **Sin permiso `INTERNET`**: cero telemetría, cero anuncios y cero polling en segundo plano.
- **Motor autónomo basado en eventos**: escucha cambios de batería, temperatura, carga, ahorro de energía, encendido/apagado de pantalla y horario nocturno.
- **Auto-inicio con Android**: `BootReceiver` inicia automáticamente `AutoHzService` tras reiniciar el equipo.
- **Quick Settings Tile**: botón en el Centro de Control de HyperOS para alternar `Auto / 60 / 90 / 120 Hz`.
- **Reglas configurables**: umbrales `120 → 90 Hz` y `90 → 60 Hz`, límite térmico, modo nocturno y boost al cargar.

## Permisos ADB requeridos (una sola vez)

```powershell
adb shell pm grant com.seba.autohz android.permission.WRITE_SECURE_SETTINGS
adb shell appops set com.seba.autohz WRITE_SETTINGS allow
adb shell pm grant com.seba.autohz android.permission.POST_NOTIFICATIONS
```

En HyperOS, activa también **Auto-inicio** para **AutoHz** y pon su ahorro de batería en **Sin restricciones**.
