package com.seba.autohz.data

import android.content.Context
import com.seba.autohz.model.AutoHzConfig
import com.seba.autohz.model.AutoHzStatus
import com.seba.autohz.model.HzLogEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ConfigStore {
    private const val FILE_NAME = "autohz_config.json"
    private const val MAX_LOGS = 12

    private val _config = MutableStateFlow(AutoHzConfig())
    val config: StateFlow<AutoHzConfig> = _config.asStateFlow()

    private val _status = MutableStateFlow(AutoHzStatus())
    val status: StateFlow<AutoHzStatus> = _status.asStateFlow()

    @Volatile
    private var loaded = false

    fun load(context: Context): AutoHzConfig {
        if (loaded) return _config.value
        val file = File(context.applicationContext.filesDir, FILE_NAME)
        val parsed = if (file.exists()) {
            runCatching {
                val j = JSONObject(file.readText())
                val override = if (j.has("manualOverrideHz") && !j.isNull("manualOverrideHz")) {
                    j.getInt("manualOverrideHz")
                } else null
                AutoHzConfig(
                    enabled = j.optBoolean("enabled", true),
                    autoStartOnBoot = j.optBoolean("autoStartOnBoot", true),
                    manualOverrideHz = override,
                    highBatteryThreshold = j.optInt("highBatteryThreshold", 60),
                    lowBatteryThreshold = j.optInt("lowBatteryThreshold", 25),
                    thermalLimitC = j.optInt("thermalLimitC", 39),
                    nightMode60Hz = j.optBoolean("nightMode60Hz", true),
                    boostOnCharge = j.optBoolean("boostOnCharge", true),
                    showFpsOverlay = j.optBoolean("showFpsOverlay", false),
                    idleDropTo60Hz = j.optBoolean("idleDropTo60Hz", false),
                    idleDelaySeconds = j.optInt("idleDelaySeconds", 15),
                    videoApps60Hz = j.optBoolean("videoApps60Hz", true),
                    gameApps144Hz = j.optBoolean("gameApps144Hz", true),
                    customAppRates = buildMap {
                        val obj = j.optJSONObject("customAppRates")
                        if (obj != null) {
                            val keys = obj.keys()
                            while (keys.hasNext()) {
                                val k = keys.next()
                                val v = obj.optInt(k, 0)
                                if (v > 0) put(k, v)
                            }
                        }
                    }
                )
            }.getOrDefault(AutoHzConfig())
        } else {
            AutoHzConfig()
        }
        _config.value = parsed
        loaded = true
        return parsed
    }

    fun update(context: Context, transform: (AutoHzConfig) -> AutoHzConfig): AutoHzConfig {
        val next = transform(load(context))
        _config.value = next
        val file = File(context.applicationContext.filesDir, FILE_NAME)
        val j = JSONObject().apply {
            put("enabled", next.enabled)
            put("autoStartOnBoot", next.autoStartOnBoot)
            if (next.manualOverrideHz == null) put("manualOverrideHz", JSONObject.NULL)
            else put("manualOverrideHz", next.manualOverrideHz)
            put("highBatteryThreshold", next.highBatteryThreshold)
            put("lowBatteryThreshold", next.lowBatteryThreshold)
            put("thermalLimitC", next.thermalLimitC)
            put("nightMode60Hz", next.nightMode60Hz)
            put("boostOnCharge", next.boostOnCharge)
            put("showFpsOverlay", next.showFpsOverlay)
            put("idleDropTo60Hz", next.idleDropTo60Hz)
            put("idleDelaySeconds", next.idleDelaySeconds)
            put("videoApps60Hz", next.videoApps60Hz)
            put("gameApps144Hz", next.gameApps144Hz)
            put("customAppRates", JSONObject().apply {
                next.customAppRates.forEach { (k, v) -> if (v > 0) put(k, v) }
            })
            put("logs", JSONArray())
        }
        runCatching { file.writeText(j.toString(2)) }
        return next
    }

    fun updateStatus(transform: (AutoHzStatus) -> AutoHzStatus) {
        _status.value = transform(_status.value)
    }

    fun addLog(hz: Int, reason: String) {
        val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        val current = _status.value.logs
        if (current.firstOrNull()?.let { it.hz == hz && it.reason == reason } == true) return
        val updated = (listOf(HzLogEntry(time, hz, reason)) + current).take(MAX_LOGS)
        _status.value = _status.value.copy(logs = updated)
    }
}
