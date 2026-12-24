package com.seba.autohz.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager

class TouchIdleMonitor(
    private val context: Context,
    private val onUserActive: () -> Unit,
    private val onUserIdle: () -> Unit
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private var sensorView: View? = null
    private var delayMs = 2000L
    private var active = false

    private val idleRunnable = Runnable {
        if (active) onUserIdle()
    }

    @SuppressLint("ClickableViewAccessibility")
    fun start(idleDelayMs: Long) {
        delayMs = idleDelayMs.coerceAtLeast(1000L)
        if (!Settings.canDrawOverlays(context)) return
        if (active) {
            armIdleTimer()
            return
        }
        active = true
        handler.post {
            if (!active || sensorView != null) return@post
            val v = View(context).apply {
                setOnTouchListener { _, event ->
                    if (event.action == MotionEvent.ACTION_OUTSIDE) {
                        handler.removeCallbacks(idleRunnable)
                        onUserActive()
                        handler.postDelayed(idleRunnable, delayMs)
                    }
                    false
                }
            }
            val params = WindowManager.LayoutParams(
                1,
                1,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
            }
            runCatching {
                windowManager.addView(v, params)
                sensorView = v
                armIdleTimer()
            }
        }
    }

    fun armIdleTimer() {
        if (!active) return
        handler.removeCallbacks(idleRunnable)
        handler.postDelayed(idleRunnable, delayMs)
    }

    fun stop() {
        active = false
        handler.removeCallbacks(idleRunnable)
        handler.post {
            sensorView?.let { runCatching { windowManager.removeView(it) } }
            sensorView = null
        }
    }
}
