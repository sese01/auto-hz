package com.seba.autohz.engine

import com.seba.autohz.model.AutoHzConfig
import com.seba.autohz.model.DeviceTelemetry
import com.seba.autohz.model.HzDecision

object HzDecisionEngine {
    val VIDEO_PACKAGES = setOf(
        "com.google.android.youtube",
        "com.netflix.mediaclient",
        "com.amazon.avod.thirdpartyclient",
        "com.disney.disneyplus",
        "com.peacocktv.peacockandroid",
        "com.zhiliaoapp.musically",
        "com.google.android.videos",
        "com.miui.videoplayer",
        "tv.twitch.android.app",
        "org.videolan.vlc"
    )

    fun decide(
        config: AutoHzConfig,
        t: DeviceTelemetry,
        supportedRates: List<Int> = listOf(60, 90, 120, 144)
    ): HzDecision {
        val minHz = supportedRates.minOrNull() ?: 60
        val maxHz = supportedRates.maxOrNull() ?: 144
        val midHz = if (90 in supportedRates) 90 else minHz

        config.manualOverrideHz?.let { forced ->
            val valid = if (forced in supportedRates) forced else supportedRates.minByOrNull { kotlin.math.abs(it - forced) } ?: midHz
            return HzDecision(valid, "Modo manual fijado ($valid Hz)")
        }
        if (!t.screenOn) {
            return HzDecision(minHz, "Pantalla apagada / reposo")
        }
        if (t.powerSaveMode) {
            return HzDecision(minHz, "Ahorro de batería activo")
        }
        if (t.tempC >= config.thermalLimitC) {
            return HzDecision(minHz, "Protección térmica (${"%.1f".format(t.tempC)}°C)")
        }
        val customHz = t.foregroundPackage?.let { config.customAppRates[it] }
        if (customHz != null && customHz > 0) {
            return HzDecision(customHz, "Regla de app ($customHz Hz)")
        }
        if (config.gameApps144Hz && t.isForegroundGame) {
            return HzDecision(maxHz, "Juego detectado ($maxHz Hz)")
        }
        if (config.videoApps60Hz && t.foregroundPackage != null && t.foregroundPackage in VIDEO_PACKAGES) {
            return HzDecision(minHz, "Video detectado ($minHz Hz)")
        }
        if (config.idleDropTo60Hz && t.isIdle) {
            return HzDecision(minHz, "Pantalla quieta (${config.idleDelaySeconds}s)")
        }
        val isNight = t.hourOfDay >= 23 || t.hourOfDay < 7
        if (isNight && config.nightMode60Hz) {
            return HzDecision(minHz, "Modo nocturno (23:00–07:00)")
        }
        if (t.batteryPct < config.lowBatteryThreshold) {
            return HzDecision(minHz, "Batería baja (${t.batteryPct}%)")
        }
        return HzDecision(midHz, "Uso diario (${midHz} Hz · ${t.batteryPct}%)")
    }
}
