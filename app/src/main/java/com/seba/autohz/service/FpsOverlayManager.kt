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
    private var showing = false

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            if (displayId == Display.DEFAULT_DISPLAY) {
                refreshFromDisplay()
            }
        }
    }

    fun show() {
        if (showing || !Settings.canDrawOverlays(context)) return
        mainHandler.post {
            if (showing) return@post
            val density = context.resources.displayMetrics.density
            val dp = { v: Int -> (v * density).roundToInt() }

            val bg = GradientDrawable().apply {
                setColor(Color.parseColor("#CC000000"))
                cornerRadius = dp(10).toFloat()
                setStroke(dp(1).coerceAtLeast(1), Color.parseColor("#33FFFFFF"))
            }

            val tv = TextView(context).apply {
                background = bg
                setTextColor(Color.parseColor("#34C759"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                typeface = Typeface.MONOSPACE
                setPadding(dp(8), dp(3), dp(8), dp(3))
                text = "${readDisplayHz()} Hz"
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
                showing = true
                displayManager.registerDisplayListener(displayListener, mainHandler)
            }
        }
    }

    fun updateHint(hz: Int) {
        if (!showing) return
        mainHandler.post {
            badgeView?.text = "${readDisplayHz(fallback = hz)} Hz"
        }
    }

    fun hide() {
        if (!showing) return
        mainHandler.post {
            runCatching { displayManager.unregisterDisplayListener(displayListener) }
            badgeView?.let { runCatching { windowManager.removeView(it) } }
            badgeView = null
            showing = false
        }
    }

    private fun refreshFromDisplay() {
        badgeView?.text = "${readDisplayHz()} Hz"
    }

    private fun readDisplayHz(fallback: Int = 60): Int {
        val d = displayManager.getDisplay(Display.DEFAULT_DISPLAY) ?: return fallback
        return d.refreshRate.roundToInt()
    }
}
