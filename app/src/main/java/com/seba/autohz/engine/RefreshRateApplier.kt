package com.seba.autohz.engine

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.provider.Settings
import android.view.Display
import androidx.core.content.ContextCompat
import kotlin.math.roundToInt

object RefreshRateApplier {
    fun deviceLabel(): String = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"

    fun detectSupportedRates(context: Context): List<Int> {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
        val rates = display?.supportedModes
            ?.map { it.refreshRate.roundToInt() }
            ?.filter { it >= 30 }
            ?.distinct()
            ?.sorted()
        return if (!rates.isNullOrEmpty()) rates else listOf(60, 120)
    }

    fun hasWriteSettings(context: Context): Boolean = Settings.System.canWrite(context)

    fun hasWriteSecureSettings(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            "android.permission.WRITE_SECURE_SETTINGS"
        ) == PackageManager.PERMISSION_GRANTED

    fun readCurrentHz(context: Context): Int {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val active = dm?.getDisplay(Display.DEFAULT_DISPLAY)?.refreshRate?.roundToInt() ?: 0
        if (active in listOf(60, 90, 120, 144)) return active
        val cr = context.contentResolver
        val secureHz = runCatching { Settings.Secure.getInt(cr, "user_refresh_rate") }.getOrDefault(0)
        if (secureHz in listOf(60, 90, 120, 144)) return secureHz
        val peak = runCatching { Settings.System.getFloat(cr, "peak_refresh_rate") }.getOrDefault(120f)
        return peak.roundToInt()
    }

    fun applyHz(context: Context, targetHz: Int): Boolean {
        val cr = context.contentResolver
        var wrote = false
        if (hasWriteSettings(context)) {
            runCatching {
                Settings.System.putFloat(cr, "peak_refresh_rate", targetHz.toFloat())
                Settings.System.putFloat(cr, "min_refresh_rate", 60f)
                Settings.System.putInt(cr, "is_smart_fps", if (targetHz == 90 || targetHz == 144) 0 else 1)
                wrote = true
            }
        }
        if (hasWriteSecureSettings(context)) {
            runCatching {
                Settings.Secure.putInt(cr, "user_refresh_rate", targetHz)
                Settings.Secure.putInt(cr, "miui_refresh_rate", targetHz)
                wrote = true
            }
        }
        return wrote
    }
}
