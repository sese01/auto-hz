package com.seba.autohz.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.seba.autohz.MainActivity
import com.seba.autohz.R
import com.seba.autohz.data.ConfigStore
import com.seba.autohz.engine.HzDecisionEngine
import com.seba.autohz.engine.RefreshRateApplier
import com.seba.autohz.model.DeviceTelemetry
import java.util.Calendar

class AutoHzService : Service() {
    companion object {
        const val CHANNEL_ID = "autohz_engine"
        const val NOTIF_ID = 1001
        const val ACTION_REEVALUATE = "com.seba.autohz.REEVALUATE"

        fun start(context: Context) {
            val intent = Intent(context, AutoHzService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun triggerEvaluate(context: Context) {
            val intent = Intent(context, AutoHzService::class.java).apply { action = ACTION_REEVALUATE }
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, AutoHzService::class.java))
        }
    }

    private var lastAppliedHz: Int = -1
    private var isIdle: Boolean = false
    private var lastForegroundPkg: String? = null
    private var lastFgCheckMs: Long = 0L
    private lateinit var overlayManager: FpsOverlayManager
    private lateinit var idleMonitor: TouchIdleMonitor
    private lateinit var workerThread: HandlerThread
    private lateinit var workerHandler: Handler

    private val fgCheckRunnable = object : Runnable {
        override fun run() {
            val fg = RefreshRateApplier.getForegroundPackage(this@AutoHzService)
            if (fg != lastForegroundPkg) {
                lastForegroundPkg = fg
                evaluateAndApply(null)
            }
            val cfg = ConfigStore.load(this@AutoHzService)
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            if (cfg.enabled && pm.isInteractive && (cfg.videoApps60Hz || cfg.gameApps144Hz)) {
                workerHandler.postDelayed(this, 4000L)
            }
        }
    }

    private val eventReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            evaluateAndApply(intent)
        }
    }

    override fun onCreate() {
        super.onCreate()
        ConfigStore.load(this)
        workerThread = HandlerThread("AutoHzWorker").apply { start() }
        workerHandler = Handler(workerThread.looper)
        overlayManager = FpsOverlayManager(this)
        idleMonitor = TouchIdleMonitor(
            context = this,
            onUserActive = {
                workerHandler.post {
                    val wasIdle = isIdle
                    isIdle = false
                    val now = System.currentTimeMillis()
                    val fgChanged = if (now - lastFgCheckMs > 1200L) {
                        lastFgCheckMs = now
                        val fg = RefreshRateApplier.getForegroundPackage(this)
                        val changed = fg != lastForegroundPkg
                        lastForegroundPkg = fg
                        changed
                    } else false
                    if (wasIdle || fgChanged) evaluateAndApply(null)
                }
            },
            onUserIdle = {
                workerHandler.post {
                    if (!isIdle) {
                        isIdle = true
                        evaluateAndApply(null)
                    }
                }
            }
        )
        ensureChannel()
        val notif = buildNotification(RefreshRateApplier.readCurrentHz(this), "Iniciando...")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notif)
        }

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            addAction(Intent.ACTION_TIME_TICK)
        }
        ContextCompat.registerReceiver(this, eventReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        ConfigStore.updateStatus { it.copy(serviceRunning = true) }
        evaluateAndApply(null)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        evaluateAndApply(null)
        return START_STICKY
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(eventReceiver) }
        workerHandler.removeCallbacksAndMessages(null)
        workerThread.quitSafely()
        idleMonitor.stop()
        overlayManager.hide()
        ConfigStore.updateStatus { it.copy(serviceRunning = false) }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun evaluateAndApply(batteryIntent: Intent?) {
        val cfg = ConfigStore.load(this)
        val bIntent = batteryIntent?.takeIf { it.action == Intent.ACTION_BATTERY_CHANGED }
            ?: registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))

        val level = bIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, 100) ?: 100
        val scale = bIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (scale > 0) (level * 100) / scale else level
        val status = bIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val tempTenths = bIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 280) ?: 280
        val tempC = tempTenths / 10f

        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        val screenOn = pm.isInteractive
        if (batteryIntent?.action == Intent.ACTION_SCREEN_OFF) {
            isIdle = true
            idleMonitor.stop()
            workerHandler.removeCallbacks(fgCheckRunnable)
            return
        } else if (batteryIntent?.action == Intent.ACTION_SCREEN_ON) {
            isIdle = false
            lastForegroundPkg = RefreshRateApplier.getForegroundPackage(this)
            lastFgCheckMs = System.currentTimeMillis()
        }

        val isGame = RefreshRateApplier.isGamePackage(this, lastForegroundPkg)
        val telemetry = DeviceTelemetry(
            batteryPct = pct,
            isCharging = charging,
            tempC = tempC,
            powerSaveMode = pm.isPowerSaveMode,
            screenOn = screenOn,
            hourOfDay = Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
            isIdle = isIdle,
            foregroundPackage = lastForegroundPkg,
            isForegroundGame = isGame
        )

        val hasWs = RefreshRateApplier.hasWriteSettings(this)
        val hasWss = RefreshRateApplier.hasWriteSecureSettings(this)
        val hasOverlay = Settings.canDrawOverlays(this)
        val hasUsage = RefreshRateApplier.hasUsageStats(this)
        val supportedRates = RefreshRateApplier.detectSupportedRates(this)
        val deviceLabel = RefreshRateApplier.deviceLabel()

        if (cfg.enabled && screenOn && hasOverlay && cfg.idleDropTo60Hz) {
            idleMonitor.start(cfg.idleDelaySeconds * 1000L)
        } else {
            idleMonitor.stop()
        }

        workerHandler.removeCallbacks(fgCheckRunnable)
        if (cfg.enabled && screenOn && !cfg.idleDropTo60Hz && (cfg.videoApps60Hz || cfg.gameApps144Hz)) {
            workerHandler.postDelayed(fgCheckRunnable, 4000L)
        }

        if (!cfg.enabled) {
            overlayManager.hide()
            val current = RefreshRateApplier.readCurrentHz(this)
            ConfigStore.updateStatus {
                it.copy(
                    currentHz = current,
                    reason = "Motor en pausa",
                    telemetry = telemetry,
                    hasWriteSettings = hasWs,
                    hasWriteSecureSettings = hasWss,
                    hasOverlayPermission = hasOverlay,
                    hasUsageStats = hasUsage,
                    supportedRates = supportedRates,
                    deviceLabel = deviceLabel
                )
            }
            updateNotification(current, "Motor en pausa")
            return
        }

        val decision = HzDecisionEngine.decide(cfg, telemetry, supportedRates)
        if (decision.targetHz != lastAppliedHz) {
            val applied = RefreshRateApplier.applyHz(this, decision.targetHz)
            if (applied) {
                lastAppliedHz = decision.targetHz
                ConfigStore.addLog(decision.targetHz, decision.reason)
            }
        }

        val shownHz = if (hasWs || hasWss) decision.targetHz else RefreshRateApplier.readCurrentHz(this)
        val shownReason = if (hasWs || hasWss) decision.reason else "Faltan permisos ADB"

        if (cfg.showFpsOverlay && hasOverlay) {
            overlayManager.show()
            overlayManager.updateHint(shownHz)
        } else {
            overlayManager.hide()
        }

        ConfigStore.updateStatus {
            it.copy(
                currentHz = shownHz,
                reason = shownReason,
                telemetry = telemetry,
                hasWriteSettings = hasWs,
                hasWriteSecureSettings = hasWss,
                hasOverlayPermission = hasOverlay,
                hasUsageStats = hasUsage,
                supportedRates = supportedRates,
                deviceLabel = deviceLabel
            )
        }
        updateNotification(shownHz, shownReason)
    }

    private fun ensureChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "AutoHz Motor",
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            setShowBadge(false)
            description = "Mantiene el control autónomo de Hz con consumo mínimo"
        }
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification(hz: Int, reason: String): Notification {
        val pi = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tile_hz)
            .setContentTitle("AutoHz · $hz Hz")
            .setContentText(reason)
            .setContentIntent(pi)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
    }

    private fun updateNotification(hz: Int, reason: String) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID, buildNotification(hz, reason))
    }
}
