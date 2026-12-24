package com.seba.autohz.engine

import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.core.content.ContextCompat

object RefreshRateApplier {
    fun hasWriteSettings(context: Context): Boolean = Settings.System.canWrite(context)

    fun hasWriteSecureSettings(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            "android.permission.WRITE_SECURE_SETTINGS"
        ) == PackageManager.PERMISSION_GRANTED

    fun readCurrentHz(context: Context): Int {
        val cr = context.contentResolver
        val secureHz = runCatching { Settings.Secure.getInt(cr, "user_refresh_rate") }.getOrDefault(0)
        if (secureHz in listOf(60, 90, 120, 144)) return secureHz
        val peak = runCatching { Settings.System.getFloat(cr, "peak_refresh_rate") }.getOrDefault(120f)
        return peak.toInt()
    }

    fun applyHz(context: Context, targetHz: Int): Boolean {
        val cr = context.contentResolver
        var wrote = false
        if (hasWriteSettings(context)) {
            runCatching {
                Settings.System.putFloat(cr, "peak_refresh_rate", targetHz.toFloat())
                Settings.System.putFloat(cr, "min_refresh_rate", 60f)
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
