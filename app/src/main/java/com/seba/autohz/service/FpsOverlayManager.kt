package com.seba.autohz.service

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Display
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import kotlin.math.roundToInt

class FpsOverlayManager(private val context: Context) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var badgeView: TextView? = null
    @Volatile
    private var enabled = false
    private var lastFallbackHz = 60

    private val delayedRefreshRunnable = Runnable { refreshFromDisplay(lastFallbackHz) }

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            if (displayId == Display.DEFAULT_DISPLAY) {
                refreshFromDisplay(lastFallbackHz)
            }
        }
    }

    fun show() {
        if (!Settings.canDrawOverlays(context)) return
        enabled = true
        mainHandler.post {
            if (!enabled || badgeView != null) return@post
            val density = context.resources.displayMetrics.density
            val dp = { v: Int -> (v * density).roundToInt() }

            val bg = GradientDrawable().apply {
                setColor(Color.parseColor("#CC000000"))
                cornerRadius = dp(10).toFloat()
                setStroke(dp(1).coerceAtLeast(1), Color.parseColor("#33FFFFFF"))
            }

            val tv = TextView(context).apply {
                background = bg
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                typeface = Typeface.MONOSPACE
                setPadding(dp(8), dp(3), dp(8), dp(3))
            }

            val statusBarHeight = run {
                val resId = context.resources.getIdentifier("status_bar_height", "dimen", "android")
                if (resId > 0) context.resources.getDimensionPixelSize(resId) else dp(28)
            }

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.END
                x = dp(14)
                y = statusBarHeight + dp(4)
            }

            runCatching {
                windowManager.addView(tv, params)
                badgeView = tv
                displayManager.registerDisplayListener(displayListener, mainHandler)
                refreshFromDisplay(lastFallbackHz)
            }
        }
    }

    fun updateHint(hz: Int) {
        lastFallbackHz = hz
        if (!enabled) return
        mainHandler.post {
            refreshFromDisplay(hz)
            mainHandler.removeCallbacks(delayedRefreshRunnable)
            mainHandler.postDelayed(delayedRefreshRunnable, 300L)
            mainHandler.postDelayed({ if (enabled) refreshFromDisplay(lastFallbackHz) }, 800L)
        }
    }

    fun hide() {
        enabled = false
        mainHandler.post {
            mainHandler.removeCallbacksAndMessages(null)
            runCatching { displayManager.unregisterDisplayListener(displayListener) }
            badgeView?.let { runCatching { windowManager.removeView(it) } }
            badgeView = null
        }
    }

    private fun refreshFromDisplay(fallback: Int) {
        val tv = badgeView ?: return
        val hz = readDisplayHz(fallback)
        tv.text = "$hz Hz"
        tv.setTextColor(
            when {
                hz <= 65 -> Color.parseColor("#34C759")  // Verde: ahorrando batería (60 Hz)
                hz <= 95 -> Color.parseColor("#FFD60A")  // Ámbar: equilibrado (90 Hz)
                hz >= 135 -> Color.parseColor("#64D2FF") // Cian: máximo panel (144 Hz)
                else -> Color.parseColor("#FFFFFF")      // Blanco: fluidez alta (120 Hz)
            }
        )
    }

    private fun readDisplayHz(fallback: Int): Int {
        val d = displayManager.getDisplay(Display.DEFAULT_DISPLAY) ?: return fallback
        return d.refreshRate.roundToInt()
    }
}
