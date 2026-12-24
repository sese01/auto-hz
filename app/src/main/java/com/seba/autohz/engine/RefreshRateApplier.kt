package com.seba.autohz.engine

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.view.Display
import androidx.core.content.ContextCompat
import kotlin.math.roundToInt

object RefreshRateApplier {
    private val gameCache = HashMap<String, Boolean>()
    private val knownGamePrefixes = listOf(
        "com.supercell.", "com.tencent.", "com.activision.", "com.garena.",
        "com.epicgames.", "com.miHoYo.", "com.riotgames.", "com.mobile.legends",
        "com.pubg.", "com.dts.freefire"
    )

    fun deviceLabel(): String = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"

    @Suppress("DEPRECATION")
    fun isGamePackage(context: Context, packageName: String?): Boolean {
        if (packageName.isNullOrEmpty()) return false
        gameCache[packageName]?.let { return it }
        val isGame = if (knownGamePrefixes.any { packageName.startsWith(it) }) {
            true
        } else {
            runCatching {
                val ai = context.packageManager.getApplicationInfo(packageName, 0)
                ai.category == ApplicationInfo.CATEGORY_GAME ||
                    (ai.flags and ApplicationInfo.FLAG_IS_GAME) != 0
            }.getOrDefault(false)
        }
        gameCache[packageName] = isGame
        return isGame
    }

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

    fun hasUsageStats(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun getForegroundPackage(context: Context): String? {
        if (!hasUsageStats(context)) return null
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
        val end = System.currentTimeMillis()
        val events = runCatching { usm.queryEvents(end - 30_000L, end) }.getOrNull() ?: return null
        val event = UsageEvents.Event()
        var lastPkg: String? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
                lastPkg = event.packageName
            }
        }
        return lastPkg
    }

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
                // is_smart_fps=0 forces HyperOS 4 to honor exact hardware mode (60/90/120/144Hz)
                Settings.System.putInt(cr, "is_smart_fps", 0)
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
