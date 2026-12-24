package com.seba.autohz.model

data class AutoHzConfig(
    val enabled: Boolean = true,
    val autoStartOnBoot: Boolean = true,
    val manualOverrideHz: Int? = null,
    val highBatteryThreshold: Int = 60,
    val lowBatteryThreshold: Int = 25,
    val thermalLimitC: Int = 39,
    val nightMode60Hz: Boolean = true,
    val boostOnCharge: Boolean = true,
    val showFpsOverlay: Boolean = false,
    val idleDropTo60Hz: Boolean = false,
    val idleDelaySeconds: Int = 15,
    val videoApps60Hz: Boolean = true,
    val gameApps144Hz: Boolean = true,
    val customAppRates: Map<String, Int> = emptyMap()
)

data class DeviceTelemetry(
    val batteryPct: Int = 100,
    val isCharging: Boolean = false,
    val tempC: Float = 28.0f,
    val powerSaveMode: Boolean = false,
    val screenOn: Boolean = true,
    val hourOfDay: Int = 12,
    val isIdle: Boolean = false,
    val foregroundPackage: String? = null,
    val isForegroundGame: Boolean = false
)

data class HzDecision(
    val targetHz: Int,
    val reason: String
)

data class HzLogEntry(
    val time: String,
    val hz: Int,
    val reason: String
)

data class AutoHzStatus(
    val currentHz: Int = 120,
    val reason: String = "Iniciando motor...",
    val telemetry: DeviceTelemetry = DeviceTelemetry(),
    val serviceRunning: Boolean = false,
    val hasWriteSettings: Boolean = false,
    val hasWriteSecureSettings: Boolean = false,
    val hasOverlayPermission: Boolean = false,
    val hasUsageStats: Boolean = false,
    val supportedRates: List<Int> = listOf(60, 90, 120, 144),
    val deviceLabel: String = "",
    val logs: List<HzLogEntry> = emptyList()
)
