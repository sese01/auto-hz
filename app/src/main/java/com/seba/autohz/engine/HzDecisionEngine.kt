package com.seba.autohz.engine

import com.seba.autohz.model.AutoHzConfig
import com.seba.autohz.model.DeviceTelemetry
import com.seba.autohz.model.HzDecision

object HzDecisionEngine {
    fun decide(config: AutoHzConfig, t: DeviceTelemetry): HzDecision {
        config.manualOverrideHz?.let { forced ->
            return HzDecision(forced, "Modo manual fijado ($forced Hz)")
        }
        if (!t.screenOn) {
            return HzDecision(60, "Pantalla apagada / reposo")
        }
        if (t.powerSaveMode) {
            return HzDecision(60, "Ahorro de batería activo")
        }
        if (t.tempC >= config.thermalLimitC) {
            return HzDecision(60, "Protección térmica (${"%.1f".format(t.tempC)}°C)")
        }
        if (t.isCharging && config.boostOnCharge) {
            return HzDecision(120, "Cargando (${t.batteryPct}%)")
        }
        val isNight = t.hourOfDay >= 23 || t.hourOfDay < 7
        if (isNight && config.nightMode60Hz) {
            return HzDecision(60, "Modo nocturno (23:00–07:00)")
        }
        if (t.batteryPct < config.lowBatteryThreshold) {
            return HzDecision(60, "Batería baja (${t.batteryPct}%)")
        }
        if (t.batteryPct < config.highBatteryThreshold) {
            return HzDecision(90, "Modo equilibrado (${t.batteryPct}%)")
        }
        return HzDecision(120, "Batería alta (${t.batteryPct}%)")
    }
}
